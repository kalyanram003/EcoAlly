# EcoLens evaluation

| Folder / file | Model | Data | Use |
|---|---|---|---|
| `original_model_heldout.*` | original weights | 20% split of the training data (TrashNet negatives) | shows the dataset shortcut: 100% here |
| `original_model_devset.*` | original weights | 143 Wikimedia Commons photos (`datasets/devset_manifest_*.json`) | found the problem: 20/81 non-plants auto-approved |
| `devset_after/` | retrained | same dev set | **not a clean test**: the decision rule was tuned after looking at it |
| `test/` | retrained | 116 photos never used for training or tuning (`datasets/test_manifest.json`, minus `excluded_files.txt`; 6 removed as possible near-duplicates of training images by perceptual hash) | the numbers to quote |

`datasets/` holds source URLs for every image (Wikimedia Commons), the files removed
after manual review (ambiguous label, or a near-duplicate of a training image), and the
fetch script. Images are not committed; refetch them with `fetch_commons.py`.

Same test set, three systems (48 plants, 68 non-plants):

| System | Non-plants auto-approved | Plants auto-approved | Plants auto-rejected | Sent to a teacher |
|---|---|---|---|---|
| Deployed before (no weights in image, ImageNet fallback) | 4 | 27 | 4 | 27 |
| Original finetuned weights | 19 | 48 | 0 | 0 |
| Retrained + confidence gate (this version) | 1 | 43 | 2 | 8 |

All numbers are with PlantNet off (no API key), so they measure the classifier and the
decision rule. PlantNet runs only after the classifier already says "plant" with > 45%
confidence; it adds species points to the EcoScore and never changes the category or
the confidence that the 0.90 gate checks.
