# EcoAlly 🌍

[![CI](https://github.com/kalyanram003/EcoAlly/actions/workflows/ci.yml/badge.svg)](https://github.com/kalyanram003/EcoAlly/actions/workflows/ci.yml)

A gamified environmental-education platform for students and teachers: quizzes, photo challenges
verified by an ML service (EcoLens), points, streaks, a store and class leaderboards.

**Live demo:** https://eco-ally.vercel.app

| Role | Email | Password |
|---|---|---|
| Student | student@gmail.com | Student@123 |
| Teacher | teacher@gmail.com | teacher@123 |

> The backend and ML service run on Render's free plan and sleep when idle, so the first request can take up to a minute.

![Student home](docs/screenshots/student-home.png)

## ✨ Engineering highlights

All numbers are measured by tests in this repo. Details and how to reproduce: [BENCHMARKS.md](BENCHMARKS.md).

- **Concurrency:** 50 concurrent point awards kept only 4 before the fix; row locks make every one count (Testcontainers + real PostgreSQL).
- **Security:** anyone could register as admin, and the store trusted prices sent by the client. Fixed with server-side access codes, server-side prices, ownership checks and proper 401/403 responses, each covered by a test.
- **Performance:** SQL statements per request 567 → 6 on the leaderboard and 2,006 → 2 on the teacher dashboard; teacher dashboard p95 628 → 68 ms. A query-budget test fails if N+1 queries come back.
- **Async pipeline:** photo submissions go through Kafka (dead-letter topic, idempotent consumer, points paid exactly once). Redis caches the leaderboard with transaction-aware eviction. Both are integration-tested and switched off on the free deployment.
- **ML:** found a dataset shortcut behind the original model's "100%" accuracy. Retrained with 239 hard negatives and a 0.90 confidence gate: non-plant photos wrongly approved fell from 19 to 1 of 68 on an unseen 116-photo test set.
- **Tests:** 31 backend integration tests, 24 EcoLens tests, a 60-check API smoke test, and an upgrade test from the previous release's database. CI runs them on every push.

| Teacher review queue (EcoLens score, species, confidence) | Student challenges |
|---|---|
| ![Teacher review](docs/screenshots/teacher-review.png) | ![Challenge](docs/screenshots/student-challenges.png) |

## 🌟 What the Project Does

EcoAlly bridges the gap between environmental education and actionable real-world habits through a dual-role system (Students and Teachers):

1. **Gamified Learning Experience (Students)**
   - **Quizzes & Challenges:** Students participate in educational quizzes and daily environmental challenges to earn points.
   - **Quest System:** Structured, phase-based quests that guide students through various ecological topics.
   - **Real-World Proof:** Integration with image uploads (via Cloudinary) allows students to submit photographic proof of their real-world environmental actions.
   - **Rewards & Progression:** Points earned can be spent in the **Virtual Store** to unlock custom avatars, profile badges, and special items.
   - **Leaderboards:** Fosters healthy, engaging competition among peers.

2. **Monitoring & Analytics (Teachers)**
   - **Teacher Dashboard:** Educators get a high-level overview of class performance.
   - **Progress Tracking:** Teachers can monitor individual student progress, module completion rates, and overall engagement with the platform's eco-challenges.

## 🚀 The Impact

EcoAlly seeks to instill lifelong sustainable habits and promote environmental stewardship in the younger generation. By combining structured education with gamification and tangible real-world challenges, it transforms passive learning into active environmental participation, cultivating a more eco-conscious society for the future.

## 💻 Tech Stack

### Frontend
- **Framework:** React 18 + Vite
- **Styling:** Tailwind CSS v4 + Radix UI Primitives, with an EcoAlly design system in `src/styles/globals.css` (palette, type, leaf shape)
- **Typeface:** Bricolage Grotesque (self-hosted variable font)
- **Animations:** GSAP (ScrollTrigger, SplitText) and Lenis on the landing page, Framer Motion inside the app
- **Photos:** openly licensed photos from Wikimedia Commons, credited in the site footer ("Photo credits")
- **Data Visualization:** Recharts
- **State Management & Forms:** React Hook Form

### Backend
- **Framework:** Java 21, Spring Boot 3.5 (Web, Security, Data JPA, Validation)
- **Database:** PostgreSQL (Supabase in production), Hibernate 6
- **Authentication:** Spring Security with JWT, role checks with `@PreAuthorize`
- **Media:** Cloudinary (challenge photo uploads)
- **Messaging (optional):** Apache Kafka, a `challenge-submissions` topic (3 partitions, keyed by student) with a dead-letter topic. Off in production (`kafka.enabled=false`).
- **Cache (optional):** Redis leaderboard cache, 60 s TTL, evicted on every point change. Off in production (`spring.cache.type=none`).
- **Tests:** JUnit 5, MockMvc, Testcontainers (PostgreSQL, Kafka, Redis), JaCoCo

### ML service (EcoLens)
- **Framework:** Python, FastAPI, PyTorch
- **Model:** MobileNetV2 (ImageNet backbone) with a 2-class head (`irrelevant`, `plant`)
- **Extras:** PlantNet species lookup, native-species bonus (1.5x points), anti-cheat heuristics (blank image, screenshot-sized with UI bands, clip-art colours, overexposed screen photo)

## 🏗️ Architecture

```mermaid
flowchart LR
    U[React + Vite<br/>Vercel] -- JWT --> API[Spring Boot API<br/>Render]
    API --> DB[(PostgreSQL<br/>Supabase)]
    API -- photo upload --> C[Cloudinary]
    API -- direct call with timeouts --> ML[EcoLens FastAPI<br/>MobileNetV2, Render]
    API -. optional .-> K[[Kafka<br/>challenge-submissions + DLT]]
    K -.-> ML
    API -. optional .-> R[(Redis<br/>leaderboard cache)]
    ML -- plant species --> P[PlantNet API]
```

A photo submission is saved as `PROCESSING`. EcoLens returns `AUTO_APPROVED`, `AUTO_REJECTED` or
`PENDING_REVIEW`. It only auto-decides when the challenge's `expectedCategory` is a class the
model was trained on (`plant`) and the model is at least 90% confident; anything else goes to a
teacher. If EcoLens is down or slow, the submission goes to teacher review.

## 📊 Tests and results

See [BENCHMARKS.md](BENCHMARKS.md): concurrency, security, SQL statements per request (before/after),
Redis, Kafka, and the EcoLens evaluation on photos it never saw in training.

## 🛠️ Getting Started

### Prerequisites
- [Node.js](https://nodejs.org/) (v18 or higher recommended)
- [Java Development Kit (JDK) 21](https://adoptium.net/)
- [Maven](https://maven.apache.org/)
- PostgreSQL (or a Supabase project)
- Docker (only to run the backend tests)
- Cloudinary Account (for media uploads)

### Running the Backend
1. Navigate to the `Backend` directory:
   ```bash
   cd Backend
   ```
2. Set the environment variables (see `src/main/resources/application-prod.properties`):

   | Variable | Purpose |
   |---|---|
   | `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | PostgreSQL connection |
   | `JWT_SECRET` | Signing key for tokens |
   | `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, `CLOUDINARY_API_SECRET` | Photo uploads |
   | `ML_SERVICE_URL` | EcoLens base URL |
   | `ML_CONNECT_TIMEOUT_MS`, `ML_READ_TIMEOUT_MS` | EcoLens timeouts (default 5000 / 30000) |
   | `TEACHER_ACCESS_CODE` | Code a teacher must enter to sign up; empty = teacher sign-up closed |
   | `ADMIN_ACCESS_CODE` | Same for admins; leave empty to keep admin sign-up closed |
   | `CORS_ALLOWED_ORIGINS` | Comma-separated origins allowed to call the API |
   | `KAFKA_BOOTSTRAP_SERVERS` | Only if Kafka is enabled |
3. Start the Spring Boot application:
   ```bash
   ./mvnw spring-boot:run
   ```
   *(Runs on `http://localhost:8080`, or 9090 with the `prod` profile, which the frontend expects by default)*
4. Run the tests (needs Docker; they start their own PostgreSQL, Kafka and Redis and never touch your database):
   ```bash
   ./mvnw test
   ```

### API smoke test (local only)
With the backend running locally on demo data:
```bash
API_URL=http://localhost:9090 TEACHER_ACCESS_CODE=<your code> python scripts/api_smoke_test.py
```

### Running the ML service
```bash
cd ml-service
pip install -r requirements-dev.txt
uvicorn main:app --port 5000
pytest -q                     # 24 tests
```

### Running the Frontend
1. Navigate to the `Frontend` directory:
   ```bash
   cd Frontend
   ```
2. Install the dependencies:
   ```bash
   npm install
   ```
3. Set `VITE_API_URL` in `.env` to the backend URL (default `http://localhost:9090`).
4. Start the Vite development server:
   ```bash
   npm run dev
   ```
   *(The frontend typically runs on `http://localhost:5173`)*

Ref:
![1000126283](https://github.com/user-attachments/assets/1e3b10fd-312f-400c-aec7-3c1b404b281f)
