# EcoAlly: tests and measured results

Every number here comes from a test or script in this repo. The backend
tests run against real PostgreSQL, Kafka and Redis in Docker (Testcontainers),
never against the live Supabase database.

```bash
cd Backend && ./mvnw test           # 31 tests, needs Docker; writes target/benchmarks/endpoints.md
cd ml-service && pip install -r requirements-dev.txt && pytest -q   # 24 tests
python evaluate_decisions.py        # EcoLens decision metrics (see ml-service/eval/README.md)
```

## 1. Points and coins under concurrency

`GamificationIntegrityTest.concurrentPointAwardsAreNotLost`: 50 parallel requests
each add 10 points to one student.

| | Final points (expected 500) |
|---|---|
| Before (read, add, save with no lock) | 40: 46 of 50 updates lost, in 3 of 3 runs |
| After (`SELECT ... FOR UPDATE` on the student row) | 500 |

The same suite covers fixes for the other ways points or coins could be gained
without being earned:

| Problem before | Test |
|---|---|
| Store charged the price the browser sent | `storeChargesServerPriceNotClientPrice` |
| Unknown items and too few coins accepted | `storeRejectsUnknownItemAndInsufficientCoins` |
| A quest reward could be claimed again and again | `questRewardCanBeClaimedOnlyOnceAndPaysCoins` |
| Retaking the same quiz paid points every time | `repeatedQuizAttemptEarnsNoPoints` |
| Any quiz advanced every quest; "Perfect Score" ignored the score | `quizAdvancesOnlyQuizQuests`, `perfectScoreCompletesPerfectScoreQuest` |

Before the fixes all 7 tests failed. Now all 7 pass.

## 2. Security

`SecurityTest`, 10 tests. Before the fixes all 10 failed.

| Before | After |
|---|---|
| Anyone could register as ADMIN | Teacher and admin sign-up need a server-side access code (constant-time compare); no code configured means the role is closed |
| The teacher "role password" was stored in plain text and returned in API responses | Never stored, `@JsonIgnore`, old values cleared on startup |
| A request with no token got 500 | 401 JSON |
| A student calling a teacher endpoint got 500 | 403 JSON |
| A teacher could edit or delete another teacher's class | 403 (ownership check) |
| CORS allowed every origin with credentials | Only configured origins |
| Unexpected errors returned the raw exception message to the client | Logged on the server; the client gets 400 (bad input) or a generic 500 message |

## 3. SQL statements per request (N+1 removal)

`EndpointQueryBenchmarkTest`: 500 students with quiz attempts and submissions,
30 runs per endpoint. Hibernate statistics count the statements. Latency is
MockMvc on a laptop with Postgres in Docker. It varies from run to run;
statement counts do not.

| Endpoint | SQL statements before → after | p50 before → after | p95 before → after |
|---|---|---|---|
| Leaderboard (top 20) | 567 → 6 | 95 → 13 ms | 168 → 17 ms |
| Student profile | 507 → 7 | 50 → 8 ms | 62 → 9 ms |
| Teacher: all students | 2006 → 2 | 300 → 55 ms | 628 → 68 ms |
| Teacher: overview | 1302 → 21 | 125 → 21 ms | 158 → 29 ms |
| Teacher: pending reviews | 1287 → 13 | 206 → 39 ms | 229 → 49 ms |
| EcoMap pins (100) | 302 → 6 | 53 → 18 ms | 69 → 23 ms |

How: one JPQL query with an interface projection and correlated counts instead
of a query per student; rank as `COUNT(points > mine) + 1` instead of loading
every student; `findAllById` batches; `LIMIT`; `default_batch_fetch_size=100`;
`open-in-view=false`. The test fails if any endpoint goes over its budget
(e.g. leaderboard ≤ 8 statements), so the N+1 cannot return unnoticed.

Raw tables: `Backend/benchmarks/endpoints-before.md`, `endpoints-after.md`.

## 4. Redis leaderboard cache

`RedisCacheTest` (Redis 7.2 container). Before, Redis caching failed on the
first request (`ResponseEntity` and records were not serializable) and could
serve stale rankings.

- A warm cache serves the leaderboard with 3 SQL statements instead of 6 (the
  other 3 are the caller's own rank).
- Any point change evicts the cache (`@CacheEvict` in `PointsService.addPoints`,
  transaction-aware, so it never evicts for a rolled-back change). The next
  read shows the new ranking. TTL is 60 s.

In production Redis is turned off (`spring.cache.type=none`): the free Render
plan has no Redis. Setting `REDIS_URL` and `spring.cache.type=redis` turns it on.

## 5. Challenge submission pipeline (Kafka)

`KafkaPipelineTest` (Kafka 3.9 container) and `ChallengeFlowTest`.

| Scenario | Result |
|---|---|
| Kafka on: submit while EcoLens takes 1.5 s | 202 Accepted in < 1.5 s; the consumer decides later |
| The same event delivered twice (at-least-once) | Points paid once, EcoLens called once (idempotent consumer: only acts on `PROCESSING`) |
| EcoLens slower than the read timeout | Falls back to teacher review in < 2.5 s instead of hanging |
| Two teachers approve the same submission at once | Points paid once (row lock + status check) |
| Student submits twice while the first is open | 409, checked before the image upload |
| Plant challenge | Request to EcoLens carries `expectedCategory: "plant"`; other photo challenges do not |

A failing message is retried twice, then goes to `challenge-submissions.DLT`.
In production Kafka is off (`kafka.enabled=false`): the backend calls EcoLens
directly with a 5 s connect / 30 s read timeout.

## 6. EcoLens image model

Full details: `ml-service/eval/README.md`.

**What was wrong.** The original model scored 100% on its own validation split.
That number meant nothing: every "irrelevant" training image came from one
studio dataset (TrashNet, all 512×384), so the model learned "TrashNet-looking
or not". On real photos it called selfies, buses and dogs "plant". Production
did not even run it: the weights were not in the Docker image, so `/health`
reported `finetuned: false` and the ImageNet fallback (with wrong class
indices) made the decisions.

**What changed.** Retrained the head on a frozen MobileNetV2 with 239 varied
negatives and 97 extra plant photos from Wikimedia Commons. Auto-approve only
when the challenge asks for a plant and the model is at least 90% confident.
Uncertain photos go to a teacher.

**Test set:** 116 photos never used for training or tuning (48 plants, 68 non-plants).

| System | Non-plants auto-approved | Plants auto-approved | Plants auto-rejected | Sent to a teacher |
|---|---|---|---|---|
| Deployed before (ImageNet fallback) | 4 | 27 | 4 | 27 |
| Original finetuned weights | 19 | 48 | 0 | 0 |
| **This version** | **1** | **43** | **2** | **8** |

This version: accuracy 94.0%, auto-approve precision 97.7%, 93.1% of photos
decided without a teacher, CPU latency p50 103 ms / p95 175 ms per image.

Measured with PlantNet off; PlantNet can only add species points to photos the classifier already
calls a plant, it never changes the 0.90 confidence gate. Limits: 116 photos is a small test set, so ±a few points is noise. The model
knows only plant vs. not-plant; water, wildlife and litter challenges go to a
teacher by design.

## 7. End-to-end and upgrade checks

Run locally (Postgres in Docker, backend, EcoLens, frontend), never against production.

- **API smoke test** (`scripts/api_smoke_test.py`): every endpoint the frontend calls,
  as a student and a teacher, including the expected 400/401/403 cases. **60/60.**
  Examples: the store charged the server price (100 coins) when the client sent 1; a
  student calling a teacher endpoint got 403.
- **Browser walk-through** (Playwright): all 7 student tabs, the profile sections (quests,
  streaks, store, badges) and all 8 teacher screens loaded with real data and no failed API
  calls. A teacher approved a pending photo (queue 10 → 9) and created a plant challenge
  with the new checkbox (saved as `expected_category = plant`). All 14 store prices shown in
  the UI match the server's price list.
- **Backend ↔ EcoLens contract:** the real EcoLens response maps onto every field of the
  backend's `MLAnalysisResult`.
- **Upgrade from the previous release:** the old backend created and seeded a database (and
  stored a teacher's role password in plain text); the new backend then started on that same
  database. Result: new columns added with defaults, the plain-text role password cleared
  (1 → 0), "Perfect Score" fixed, only the two plant challenges marked `plant`, the old
  teacher can still log in, and the smoke test passes 60/60 on the upgraded data.

Found and fixed during this pass: the student-facing EcoLens message was based on the
score, not the decision. A photo sent to a teacher said "Great eco-action!", and a river
photo for the water challenge was told it showed no environmental action.

Not covered end to end: real Cloudinary uploads (photo submit, avatar, AwakeMap report)
were not run locally; the photo pipeline is covered by integration tests with storage
mocked. Google sign-in was not tested.

## 8. Coverage

JaCoCo, backend: 59.5% of lines overall; service 80.4%, security 97.3%,
kafka 89.5%, controller 50.4%.

## 9. Deployment checks

- `/health/db` runs a real query. A GitHub Actions cron (`keep-alive.yml`) calls
  it every 3 days so Supabase does not pause the free database.
- A cold start on the free Render plan took about 2 minutes, so the workflow
  allows 120 s per try and retries 5 times.
