Students: 500, runs per endpoint: 30 (MockMvc, Postgres in Docker)

| Endpoint | Path | SQL statements | p50 ms | p95 ms |
|---|---|---|---|---|
| Leaderboard (top 20) | `/api/leaderboard?limit=20` | 6 | 13 | 17 |
| Student profile | `/api/students/profile` | 7 | 8 | 9 |
| Teacher: all students | `/api/teacher/students` | 2 | 55 | 68 |
| Teacher: overview | `/api/teacher/overview` | 21 | 21 | 29 |
| Teacher: pending reviews | `/api/challenges/submissions/pending` | 13 | 39 | 49 |
| EcoMap pins (100) | `/api/ecomap/pins` | 6 | 18 | 23 |
