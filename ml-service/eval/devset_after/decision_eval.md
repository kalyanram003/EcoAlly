# EcoLens evaluation (/tmp/claude-1000/s/721077291442/scratchpad/ood)

Images: 143 total, 143 evaluated ({'irrelevant': 81, 'plant': 62}).

## Classifier

| Metric | Value |
|---|---|
| Accuracy | 87.41% |
| Balanced accuracy | 85.48% |
| irrelevant: precision / recall / F1 | 0.8182 / 1.0000 / 0.9000 |
| plant: precision / recall / F1 | 1.0000 / 0.7097 / 0.8302 |

Confusion matrix (rows = true ['irrelevant', 'plant'], cols = predicted): [[81, 0], [18, 44]]

## Auto-decision pipeline

| Metric | Value |
|---|---|
| Decided without a teacher (approve + reject) | 91.61% |
| Sent to teacher review | 8.39% |
| Auto-approve precision (approved = really a plant) | 100.0% |
| Auto-reject precision (rejected = really irrelevant) | 84.95% |
| Irrelevant photos wrongly auto-approved | 0 |
| CPU latency per image p50 / p95 | 158.4 / 300.5 ms |

Decisions per true class: {"irrelevant": {"AUTO_REJECTED": 79, "PENDING_REVIEW": 2}, "plant": {"AUTO_APPROVED": 38, "PENDING_REVIEW": 10, "AUTO_REJECTED": 14}}
