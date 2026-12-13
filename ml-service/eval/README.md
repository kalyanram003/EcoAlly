# EcoLens evaluation

| Folder / file | Model | Data | Use |
|---|---|---|---|
| `original_model_heldout.*` | original weights | 20% split of the training data (TrashNet negatives) | shows the dataset shortcut: 100% here |
| `original_model_devset.*` | original weights | 143 Wikimedia Commons photos (`datasets/devset_manifest_*.json`) | found the problem: 20/81 non-plants auto-approved |
| `devset_after/` | retrained | same dev set | **not a clean test**: the decision rule was tuned after looking at it |
| `test/` | retrained | 118 photos never used for training or tuning (`datasets/test_manifest.json`, minus `excluded_files.txt`) | the numbers to quote |

`datasets/` holds source URLs for every image (Wikimedia Commons), the files removed
after manual review (ambiguous label, or a near-duplicate of a training image), and the
fetch script. Images are not committed; refetch them with `fetch_commons.py`.

Same test set, three systems (48 plants, 70 non-plants):

| System | Non-plants auto-approved | Plants auto-approved | Plants auto-rejected | Sent to a teacher |
|---|---|---|---|---|
| Deployed before (no weights in image, ImageNet fallback) | 4 | 27 | 4 | 27 |
| Original finetuned weights | 19 | 48 | 0 | 0 |
| Retrained + confidence gate (this version) | 1 | 43 | 2 | 8 |
