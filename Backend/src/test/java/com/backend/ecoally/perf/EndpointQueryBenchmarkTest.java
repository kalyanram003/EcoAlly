package com.backend.ecoally.perf;

import com.backend.ecoally.model.*;
import com.backend.ecoally.repository.*;
import com.backend.ecoally.support.IntegrationTest;
import com.backend.ecoally.support.TestUsers;
import com.backend.ecoally.support.TestUsers.Registered;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * Counts SQL statements and measures latency for the read-heavy endpoints with
 * a realistic amount of data. Results go to target/benchmarks/endpoints.md.
 * Size: -Dbench.students=500 (default).
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class EndpointQueryBenchmarkTest extends IntegrationTest {

    static final int STUDENTS = Integer.getInteger("bench.students", 500);
    static final int RUNS = 30;

    @Autowired MockMvc mvc;
    @Autowired EntityManagerFactory emf;
    @Autowired UserRepository users;
    @Autowired StudentRepository students;
    @Autowired QuizRepository quizzes;
    @Autowired QuizAttemptRepository attempts;
    @Autowired ChallengeRepository challenges;
    @Autowired ChallengeSubmissionRepository submissions;

    Registered student, teacher;
    final List<String> rows = new ArrayList<>();

    @BeforeAll
    void seed() throws Exception {
        student = TestUsers.student(mvc);
        teacher = TestUsers.teacher(mvc);
        Long quizId = quizzes.findAll().get(0).getId();
        Long challengeId = challenges.findAll().get(0).getId();
        Random rnd = new Random(42);

        List<User> us = new ArrayList<>();
        for (int i = 0; i < STUDENTS; i++) {
            User u = new User();
            u.setUsername("bench" + i);
            u.setEmail("bench" + i + "@example.com");
            u.setPassword("x");
            u.setUserType(User.UserType.STUDENT);
            u.setFirstName("Bench");
            u.setLastName("Student" + i);
            us.add(u);
        }
        us = users.saveAll(us);
        List<Student> ss = new ArrayList<>();
        for (User u : us) {
            Student s = new Student();
            s.setUserId(u.getId());
            s.setPoints(rnd.nextInt(5000));
            s.setInstituteName("Bench School");
            s.setOwnedItems(new ArrayList<>(List.of("green_frame")));
            ss.add(s);
        }
        ss = students.saveAll(ss);
        List<QuizAttempt> qa = new ArrayList<>();
        List<ChallengeSubmission> cs = new ArrayList<>();
        for (Student s : ss) {
            QuizAttempt a = new QuizAttempt();
            a.setStudentId(s.getId());
            a.setQuizId(quizId);
            a.setScore(80);
            qa.add(a);
            ChallengeSubmission sub = new ChallengeSubmission();
            sub.setStudentId(s.getId());
            sub.setChallengeId(challengeId);
            sub.setStatus(rnd.nextBoolean() ? ChallengeSubmission.SubmissionStatus.APPROVED
                    : ChallengeSubmission.SubmissionStatus.PENDING);
            sub.setGeoLat(17.0 + rnd.nextDouble());
            sub.setGeoLng(78.0 + rnd.nextDouble());
            sub.setMediaUrls(new ArrayList<>(List.of("https://res.cloudinary.com/demo/x.jpg")));
            cs.add(sub);
        }
        attempts.saveAll(qa);
        submissions.saveAll(cs);
    }

    Statistics stats() {
        return emf.unwrap(SessionFactory.class).getStatistics();
    }

    /** Returns the SQL statement count of one call, and records p50/p95 over RUNS calls. */
    long measure(String label, String path, Registered who) throws Exception {
        mvc.perform(get(path).header("Authorization", who.bearer())); // warm-up
        stats().clear();
        int status = mvc.perform(get(path).header("Authorization", who.bearer())).andReturn().getResponse().getStatus();
        assertThat(status).as(path).isEqualTo(200);
        long statements = stats().getPrepareStatementCount();

        long[] ms = new long[RUNS];
        for (int i = 0; i < RUNS; i++) {
            long t0 = System.nanoTime();
            mvc.perform(get(path).header("Authorization", who.bearer()));
            ms[i] = (System.nanoTime() - t0) / 1_000_000;
        }
        Arrays.sort(ms);
        rows.add("| %s | `%s` | %d | %d | %d |".formatted(label, path, statements,
                ms[RUNS / 2], ms[(int) Math.ceil(RUNS * 0.95) - 1]));
        return statements;
    }

    @Test
    void measureEndpoints() throws Exception {
        Map<String, Long> q = new LinkedHashMap<>();
        q.put("leaderboard", measure("Leaderboard (top 20)", "/api/leaderboard?limit=20", student));
        q.put("profile", measure("Student profile", "/api/students/profile", student));
        q.put("teacherStudents", measure("Teacher: all students", "/api/teacher/students", teacher));
        q.put("teacherOverview", measure("Teacher: overview", "/api/teacher/overview", teacher));
        q.put("pending", measure("Teacher: pending reviews", "/api/challenges/submissions/pending", teacher));
        q.put("ecomap", measure("EcoMap pins (100)", "/api/ecomap/pins", student));
        write();
        // Regression guards: statement counts must not grow with the number of students (no N+1)
        assertThat(q.get("leaderboard")).isLessThanOrEqualTo(8);
        assertThat(q.get("profile")).isLessThanOrEqualTo(8);
        assertThat(q.get("teacherStudents")).isLessThanOrEqualTo(4);
        assertThat(q.get("teacherOverview")).isLessThanOrEqualTo(25);
        assertThat(q.get("pending")).isLessThanOrEqualTo(15);
        assertThat(q.get("ecomap")).isLessThanOrEqualTo(8);
    }

    void write() throws IOException {
        Path dir = Paths.get("target/benchmarks");
        Files.createDirectories(dir);
        String table = "Students: " + STUDENTS + ", runs per endpoint: " + RUNS + " (MockMvc, Postgres in Docker)\n\n"
                + "| Endpoint | Path | SQL statements | p50 ms | p95 ms |\n|---|---|---|---|---|\n"
                + String.join("\n", rows) + "\n";
        Files.writeString(dir.resolve("endpoints.md"), table);
        System.out.println("\n[BENCH]\n" + table);
    }
}
