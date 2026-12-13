# EcoLens evaluation (/tmp/claude-1000/s/721077291442/scratchpad/test2)

Images: 116 total, 116 evaluated ({'irrelevant': 68, 'plant': 48}).

## Classifier

| Metric | Value |
|---|---|
| Accuracy | 93.97% |
| Balanced accuracy | 93.63% |
| irrelevant: precision / recall / F1 | 0.9420 / 0.9559 / 0.9489 |
| plant: precision / recall / F1 | 0.9362 / 0.9167 / 0.9263 |

Confusion matrix (rows = true ['irrelevant', 'plant'], cols = predicted): [[65, 3], [4, 44]]

## Auto-decision pipeline

| Metric | Value |
|---|---|
| Decided without a teacher (approve + reject) | 93.1% |
| Sent to teacher review | 6.9% |
| Auto-approve precision (approved = really a plant) | 97.73% |
| Auto-reject precision (rejected = really irrelevant) | 96.88% |
| Irrelevant photos wrongly auto-approved | 1 |
| CPU latency per image p50 / p95 | 102.6 / 174.7 ms |

Decisions per true class: {"irrelevant": {"AUTO_REJECTED": 62, "PENDING_REVIEW": 5, "AUTO_APPROVED": 1}, "plant": {"AUTO_APPROVED": 43, "PENDING_REVIEW": 3, "AUTO_REJECTED": 2}}
