# EcoLens evaluation (/tmp/claude-1000/s/721077291442/scratchpad/ood)

Images: 143 total, 143 evaluated ({'irrelevant': 81, 'plant': 62}).

## Classifier

| Metric | Value |
|---|---|
| Accuracy | 86.01% |
| Balanced accuracy | 87.65% |
| irrelevant: precision / recall / F1 | 1.0000 / 0.7531 / 0.8592 |
| plant: precision / recall / F1 | 0.7561 / 1.0000 / 0.8611 |

Confusion matrix (rows = true ['irrelevant', 'plant'], cols = predicted): [[61, 20], [0, 62]]

## Auto-decision pipeline

| Metric | Value |
|---|---|
| Decided without a teacher (approve + reject) | 100.0% |
| Sent to teacher review | 0.0% |
| Auto-approve precision (approved = really a plant) | 75.61% |
| Auto-reject precision (rejected = really irrelevant) | 100.0% |
| Irrelevant photos wrongly auto-approved | 20 |
| CPU latency per image p50 / p95 | 168.5 / 389.7 ms |

Decisions per true class: {"irrelevant": {"AUTO_APPROVED": 20, "AUTO_REJECTED": 61}, "plant": {"AUTO_APPROVED": 62}}
