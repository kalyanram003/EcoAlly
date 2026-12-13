Students: 500, runs per endpoint: 30 (MockMvc, Postgres in Docker)

| Endpoint | Path | SQL statements | p50 ms | p95 ms |
|---|---|---|---|---|
| Leaderboard (top 20) | `/api/leaderboard?limit=20` | 567 | 95 | 168 |
| Student profile | `/api/students/profile` | 507 | 50 | 62 |
| Teacher: all students | `/api/teacher/students` | 2006 | 300 | 628 |
| Teacher: overview | `/api/teacher/overview` | 1302 | 125 | 158 |
| Teacher: pending reviews | `/api/challenges/submissions/pending` | 1287 | 206 | 229 |
| EcoMap pins (100) | `/api/ecomap/pins` | 302 | 53 | 69 |
