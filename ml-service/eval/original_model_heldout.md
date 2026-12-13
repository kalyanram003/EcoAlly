# EcoLens evaluation (held-out split, seed 42)

Images: 2504 total, 500 held out ({'irrelevant': 96, 'plant': 404}).

## Classifier

| Metric | Value |
|---|---|
| Accuracy | 100.0% |
| Balanced accuracy | 100.0% |
| irrelevant: precision / recall / F1 | 1.0000 / 1.0000 / 1.0000 |
| plant: precision / recall / F1 | 1.0000 / 1.0000 / 1.0000 |

Confusion matrix (rows = true ['irrelevant', 'plant'], cols = predicted): [[96, 0], [0, 404]]

## Auto-decision pipeline

| Metric | Value |
|---|---|
| Decided without a teacher (approve + reject) | 100.0% |
| Sent to teacher review | 0.0% |
| Auto-approve precision (approved = really a plant) | 100.0% |
| Auto-reject precision (rejected = really irrelevant) | 100.0% |
| Irrelevant photos wrongly auto-approved | 0 |
| CPU latency per image p50 / p95 | 96.4 / 137.6 ms |

Decisions per true class: {"plant": {"AUTO_APPROVED": 404}, "irrelevant": {"AUTO_REJECTED": 96}}
