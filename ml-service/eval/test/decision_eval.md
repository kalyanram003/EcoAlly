# EcoLens evaluation (/tmp/claude-1000/s/721077291442/scratchpad/test2)

Images: 118 total, 118 evaluated ({'irrelevant': 70, 'plant': 48}).

## Classifier

| Metric | Value |
|---|---|
| Accuracy | 94.07% |
| Balanced accuracy | 93.69% |
| irrelevant: precision / recall / F1 | 0.9437 / 0.9571 / 0.9504 |
| plant: precision / recall / F1 | 0.9362 / 0.9167 / 0.9263 |

Confusion matrix (rows = true ['irrelevant', 'plant'], cols = predicted): [[67, 3], [4, 44]]

## Auto-decision pipeline

| Metric | Value |
|---|---|
| Decided without a teacher (approve + reject) | 93.22% |
| Sent to teacher review | 6.78% |
| Auto-approve precision (approved = really a plant) | 97.73% |
| Auto-reject precision (rejected = really irrelevant) | 96.97% |
| Irrelevant photos wrongly auto-approved | 1 |
| CPU latency per image p50 / p95 | 93.3 / 131.6 ms |

Decisions per true class: {"irrelevant": {"AUTO_REJECTED": 64, "PENDING_REVIEW": 5, "AUTO_APPROVED": 1}, "plant": {"AUTO_APPROVED": 43, "PENDING_REVIEW": 3, "AUTO_REJECTED": 2}}
