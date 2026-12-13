"""
evaluate_decisions.py — measure EcoLens end to end on the held-out images.

Rebuilds the same validation split train.py used (ImageFolder + random_split,
seed 42, 20%), runs the full pipeline the API runs (classifier -> anti-cheat ->
EcoScore -> auto decision) on every image, and reports:
  * classifier accuracy, per-class precision/recall/F1, confusion matrix
  * decision mix: AUTO_APPROVED / AUTO_REJECTED / PENDING_REVIEW per true class
  * auto-decision rate (share of photos a teacher never has to look at)
  * precision of auto-approve (approved photos that really show a plant)
  * CPU inference latency
PlantNet and geocoding are switched off so the run is offline and repeatable.

Usage:
  DATA_DIR=data/eco_images MODEL_WEIGHTS_PATH=model/weights/ecolens_finetuned.pth \
      python evaluate_decisions.py
Writes eval/decision_eval.json and eval/decision_eval.md.
"""

import json
import os
import statistics
import time
from collections import Counter, defaultdict

os.environ["PLANTNET_API_KEY"] = ""  # offline: species from the colour heuristic only

import torch
from PIL import Image
from sklearn.metrics import classification_report, confusion_matrix, accuracy_score, balanced_accuracy_score
from torch.utils.data import random_split
from torchvision import datasets

from model.ecolens_classifier import EcoLensClassifier

DATA_DIR = os.getenv("DATA_DIR", "data/eco_images")
VAL_SPLIT = 0.20
SEED = 42
OUT_DIR = os.getenv("OUT_DIR", "eval")


SPLIT = os.getenv("SPLIT", "val")  # "val" = train.py's held-out 20%; "all" = every image (external test set)


def val_samples():
    ds = datasets.ImageFolder(DATA_DIR)
    if SPLIT == "all":
        return list(ds.samples), ds.classes, len(ds)
    val_size = int(len(ds) * VAL_SPLIT)
    _, val = random_split(ds, [len(ds) - val_size, val_size], generator=torch.Generator().manual_seed(SEED))
    return [ds.samples[i] for i in val.indices], ds.classes, len(ds)


def pct(n, d):
    return round(100.0 * n / d, 2) if d else 0.0


def main():
    samples, class_names, total_images = val_samples()
    clf = EcoLensClassifier()
    assert clf.is_finetuned, "fine-tuned weights not found (set MODEL_WEIGHTS_PATH)"
    assert clf.classes == class_names, f"class order mismatch: {clf.classes} vs {class_names}"

    y_true, y_pred, latencies = [], [], []
    decisions = defaultdict(Counter)  # true class -> decision -> count
    for path, label in samples:
        image = Image.open(path).convert("RGB")
        t0 = time.perf_counter()
        r = clf.predict_image(image, expected_category="plant")  # every photo sent to a plant challenge
        latencies.append((time.perf_counter() - t0) * 1000)
        y_true.append(label)
        y_pred.append(class_names.index(r["category"]))
        decisions[class_names[label]][r["autoDecision"]] += 1

    n = len(samples)
    approved = sum(d["AUTO_APPROVED"] for d in decisions.values())
    rejected = sum(d["AUTO_REJECTED"] for d in decisions.values())
    pending = n - approved - rejected
    approved_ok = decisions["plant"]["AUTO_APPROVED"]
    rejected_ok = decisions["irrelevant"]["AUTO_REJECTED"]
    lat = sorted(latencies)

    result = {
        "dataset": {"total_images": total_images, "val_images": n,
                    "val_per_class": {c: sum(1 for _, l in samples if class_names[l] == c) for c in class_names}},
        "classifier": {
            "accuracy": round(accuracy_score(y_true, y_pred) * 100, 2),
            "balanced_accuracy": round(balanced_accuracy_score(y_true, y_pred) * 100, 2),
            "report": classification_report(y_true, y_pred, target_names=class_names, digits=4, output_dict=True),
            "confusion_matrix": confusion_matrix(y_true, y_pred).tolist(),
        },
        "decisions": {c: dict(d) for c, d in decisions.items()},
        "auto_decision_rate": pct(approved + rejected, n),
        "manual_review_rate": pct(pending, n),
        "auto_approve_precision": pct(approved_ok, approved),
        "auto_reject_precision": pct(rejected_ok, rejected),
        "irrelevant_wrongly_auto_approved": decisions["irrelevant"]["AUTO_APPROVED"],
        "latency_ms_cpu": {"p50": round(statistics.median(lat), 1),
                           "p95": round(lat[int(0.95 * (n - 1))], 1)},
    }

    os.makedirs(OUT_DIR, exist_ok=True)
    with open(os.path.join(OUT_DIR, "decision_eval.json"), "w") as f:
        json.dump(result, f, indent=2)

    c = result["classifier"]
    rep = c["report"]
    lines = [
        f"# EcoLens evaluation ({'held-out split, seed 42' if SPLIT == 'val' else DATA_DIR})", "",
        f"Images: {total_images} total, {n} evaluated ({result['dataset']['val_per_class']}).", "",
        "## Classifier", "",
        "| Metric | Value |", "|---|---|",
        f"| Accuracy | {c['accuracy']}% |",
        f"| Balanced accuracy | {c['balanced_accuracy']}% |",
    ]
    for cls in class_names:
        lines.append(f"| {cls}: precision / recall / F1 | {rep[cls]['precision']:.4f} / "
                     f"{rep[cls]['recall']:.4f} / {rep[cls]['f1-score']:.4f} |")
    lines += ["", f"Confusion matrix (rows = true {class_names}, cols = predicted): {c['confusion_matrix']}", "",
              "## Auto-decision pipeline", "",
              "| Metric | Value |", "|---|---|",
              f"| Decided without a teacher (approve + reject) | {result['auto_decision_rate']}% |",
              f"| Sent to teacher review | {result['manual_review_rate']}% |",
              f"| Auto-approve precision (approved = really a plant) | {result['auto_approve_precision']}% |",
              f"| Auto-reject precision (rejected = really irrelevant) | {result['auto_reject_precision']}% |",
              f"| Irrelevant photos wrongly auto-approved | {result['irrelevant_wrongly_auto_approved']} |",
              f"| CPU latency per image p50 / p95 | {result['latency_ms_cpu']['p50']} / {result['latency_ms_cpu']['p95']} ms |",
              "", "Decisions per true class: " + json.dumps(result["decisions"])]
    with open(os.path.join(OUT_DIR, "decision_eval.md"), "w") as f:
        f.write("\n".join(lines) + "\n")
    print("\n".join(lines))


if __name__ == "__main__":
    main()
