"""
train_head.py — retrain EcoLens with hard negatives (transfer learning, head only).

Why: the first model scored 100% on its own validation split but had learned a
shortcut. Every "irrelevant" image came from one studio dataset (TrashNet,
512x384), so the model separated "TrashNet-looking" from "everything else" and
called beaches, rivers, buses and selfies "plant". This script adds varied
real-world negatives and picks the auto-approve threshold on validation data.

Method: ImageNet MobileNetV2 backbone, frozen. Features (1280-d, plus a
horizontally flipped copy of each training image) are extracted once, then the
Dropout+Linear head is trained on them with class weights (more plants than
negatives). The saved state_dict is a full MobileNetV2, loadable by
ecolens_classifier.py unchanged.

Usage:
  PLANT_DIRS=data/eco_images/plant \
  NEG_DIRS=data/eco_images/irrelevant:data/hard_negatives \
  python train_head.py
Outputs: model/weights/ecolens_finetuned.pth, class_mapping.json, model_card.json
"""

import json
import os
import random

import numpy as np
import torch
import torch.nn as nn
from PIL import Image
from torchvision import models, transforms

SEED = 42
VAL_SPLIT = 0.20
MAX_VAL_FPR = 0.01  # auto-approve threshold: at most 1% of validation negatives approved
MIN_THRESHOLD = 0.90  # policy floor: a wrong auto-approval costs more than a teacher review
OUT_DIR = os.getenv("OUT_DIR", "model/weights")
CLASSES = ["irrelevant", "plant"]  # ImageFolder order, same as the first model

random.seed(SEED)
np.random.seed(SEED)
torch.manual_seed(SEED)

TRANSFORM = transforms.Compose([
    transforms.Resize(256),
    transforms.CenterCrop(224),
    transforms.ToTensor(),
    transforms.Normalize([0.485, 0.456, 0.406], [0.229, 0.224, 0.225]),
])


def list_images(dirs):
    out = []
    for d in dirs:
        for f in sorted(os.listdir(d)):
            if f.lower().endswith((".jpg", ".jpeg", ".png", ".webp")):
                out.append(os.path.join(d, f))
    return out


def split(paths):
    paths = paths[:]
    random.Random(SEED).shuffle(paths)
    n_val = int(len(paths) * VAL_SPLIT)
    return paths[n_val:], paths[:n_val]


@torch.no_grad()
def features(backbone, paths, flip=False):
    feats = []
    for i in range(0, len(paths), 32):
        batch = []
        for p in paths[i:i + 32]:
            img = Image.open(p).convert("RGB")
            if flip:
                img = img.transpose(Image.FLIP_LEFT_RIGHT)
            batch.append(TRANSFORM(img))
        x = backbone.features(torch.stack(batch))
        feats.append(torch.flatten(nn.functional.adaptive_avg_pool2d(x, 1), 1))
    return torch.cat(feats)


def main():
    plant = list_images(os.environ["PLANT_DIRS"].split(":"))
    neg = list_images(os.environ["NEG_DIRS"].split(":"))
    p_tr, p_va = split(plant)
    n_tr, n_va = split(neg)
    print(f"plant {len(plant)} (train {len(p_tr)} / val {len(p_va)}), "
          f"irrelevant {len(neg)} (train {len(n_tr)} / val {len(n_va)})")

    model = models.mobilenet_v2(weights=models.MobileNet_V2_Weights.IMAGENET1K_V1).eval()
    for p in model.parameters():
        p.requires_grad = False

    tr_paths = n_tr + p_tr
    y_tr = torch.tensor([0] * len(n_tr) + [1] * len(p_tr))
    x_tr = torch.cat([features(model, tr_paths), features(model, tr_paths, flip=True)])
    y_tr = torch.cat([y_tr, y_tr])
    x_va = features(model, n_va + p_va)
    y_va = torch.tensor([0] * len(n_va) + [1] * len(p_va))

    head = nn.Sequential(nn.Dropout(p=0.2), nn.Linear(1280, len(CLASSES)))
    counts = torch.bincount(y_tr).float()
    loss_fn = nn.CrossEntropyLoss(weight=counts.sum() / (len(CLASSES) * counts))
    opt = torch.optim.Adam(head.parameters(), lr=1e-3, weight_decay=1e-4)
    for epoch in range(40):
        head.train()
        perm = torch.randperm(len(x_tr))
        for i in range(0, len(perm), 64):
            idx = perm[i:i + 64]
            opt.zero_grad()
            loss = loss_fn(head(x_tr[idx]), y_tr[idx])
            loss.backward()
            opt.step()

    head.eval()
    with torch.no_grad():
        p_plant = torch.softmax(head(x_va), 1)[:, 1]
    acc = float(((p_plant >= 0.5).long() == y_va).float().mean())

    # Lowest threshold that keeps validation false approvals at or under MAX_VAL_FPR
    neg_scores = np.sort(p_plant[y_va == 0].numpy())
    k = int(np.floor(MAX_VAL_FPR * len(neg_scores)))
    threshold = float(min(0.99, max(MIN_THRESHOLD, neg_scores[-(k + 1)] + 1e-4)))
    pos_kept = float((p_plant[y_va == 1] >= threshold).float().mean())
    neg_passed = float((p_plant[y_va == 0] >= threshold).float().mean())
    print(f"val accuracy @0.5: {acc:.4f} | threshold {threshold:.4f}: plants auto-approved "
          f"{pos_kept:.2%}, negatives passing {neg_passed:.2%}")

    model.classifier = head
    os.makedirs(OUT_DIR, exist_ok=True)
    torch.save(model.state_dict(), os.path.join(OUT_DIR, "ecolens_finetuned.pth"))
    with open(os.path.join(OUT_DIR, "class_mapping.json"), "w") as f:
        json.dump({str(i): c for i, c in enumerate(CLASSES)}, f, indent=2)
    card = {
        "method": "MobileNetV2 (ImageNet) frozen backbone + Dropout/Linear head, class-weighted CE, flip augmentation",
        "classes": CLASSES,
        "data": {"plant": len(plant), "irrelevant": len(neg), "val_split": VAL_SPLIT, "seed": SEED},
        "val_accuracy_at_0_5": round(acc, 4),
        "auto_approve_threshold": round(threshold, 4),
        "threshold_rule": f"max({MIN_THRESHOLD}, lowest p(plant) with <= {MAX_VAL_FPR:.0%} validation negatives above it)",
        "val_plants_above_threshold": round(pos_kept, 4),
        "val_negatives_above_threshold": round(neg_passed, 4),
    }
    with open(os.path.join(OUT_DIR, "model_card.json"), "w") as f:
        json.dump(card, f, indent=2)
    print(json.dumps(card, indent=2))


if __name__ == "__main__":
    main()
