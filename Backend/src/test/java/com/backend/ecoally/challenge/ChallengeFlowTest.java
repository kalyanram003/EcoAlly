package com.backend.ecoally.challenge;

import com.backend.ecoally.model.Challenge;
import com.backend.ecoally.model.ChallengeSubmission;
import com.backend.ecoally.model.ChallengeSubmission.SubmissionStatus;
import com.backend.ecoally.repository.ChallengeRepository;
import com.backend.ecoally.repository.ChallengeSubmissionRepository;
import com.backend.ecoally.repository.StudentRepository;
import com.backend.ecoally.service.StorageService;
import com.backend.ecoally.support.IntegrationTest;
import com.backend.ecoally.support.MlStub;
import com.backend.ecoally.support.TestUsers;
import com.backend.ecoally.support.TestUsers.Registered;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/** The synchronous submission path (Kafka off), as it runs on Render today. */
class ChallengeFlowTest extends IntegrationTest {

    @DynamicPropertySource
    static void ml(DynamicPropertyRegistry r) {
        r.add("ml.service.url", MlStub::url);
        r.add("ml.service.read-timeout-ms", () -> "1000");
    }

    @Autowired MockMvc mvc;
    @Autowired ChallengeRepository challenges;
    @Autowired ChallengeSubmissionRepository submissions;
    @Autowired StudentRepository students;
    @MockitoBean StorageService storage;

    Challenge photo;

    @BeforeEach
    void setUp() throws Exception {
        when(storage.uploadImage(any(), anyString())).thenReturn("https://res.cloudinary.com/demo/tree.jpg");
        photo = challenges.findAll().stream()
                .filter(c -> c.getTitle().equals("Plant a Native Tree")).findFirst().orElseThrow();
        MlStub.respond("AUTO_APPROVED", 1.5, 0);
    }

    MvcResult submit(Registered s) throws Exception {
        return mvc.perform(multipart("/api/challenges/" + photo.getId() + "/submit")
                .file(new MockMultipartFile("media", "tree.jpg", "image/jpeg", new byte[] {1, 2, 3}))
                .param("geoLat", "17.38").param("geoLng", "78.48")
                .header("Authorization", s.bearer())).andReturn();
    }

    @Test
    void autoApprovedPaysBonusPointsAndAdvancesChallengeQuest() throws Exception {
        Registered s = TestUsers.student(mvc);
        MvcResult res = submit(s);
        assertThat(res.getResponse().getStatus()).isEqualTo(201);
        JsonNode data = TestUsers.json(res).path("data");
        assertThat(data.path("status").asText()).isEqualTo("APPROVED");
        assertThat(data.path("pointsEarned").asInt()).isEqualTo(150); // 100 x 1.5 native bonus

        var st = students.findById(s.roleId()).orElseThrow();
        assertThat(st.getPoints()).isEqualTo(150);
        assertThat(st.getCoins()).isEqualTo(30);

        JsonNode quests = TestUsers.json(mvc.perform(get("/api/gamification/quests")
                .header("Authorization", s.bearer())).andReturn()).path("data");
        for (JsonNode q : quests) {
            if (q.path("quest").path("title").asText().equals("Photo Challenger")) {
                assertThat(q.path("progress").path("progress").asInt()).isEqualTo(1);
            }
        }
    }

    @Test
    void plantChallengeAsksEcoLensToVerifyAPlantOthersDoNot() throws Exception {
        assertThat(photo.getExpectedCategory()).isEqualTo("plant");
        submit(TestUsers.student(mvc));
        assertThat(MlStub.lastRequestBody).contains("\"expectedCategory\":\"plant\"");

        // A photo challenge EcoLens was not trained for: the request carries no category,
        // so EcoLens leaves the decision to a teacher
        Challenge water = challenges.findAll().stream()
                .filter(c -> c.getTitle().equals("Water Body Guardian")).findFirst().orElseThrow();
        assertThat(water.getExpectedCategory()).isNull();
        Registered s = TestUsers.student(mvc);
        mvc.perform(multipart("/api/challenges/" + water.getId() + "/submit")
                .file(new MockMultipartFile("media", "river.jpg", "image/jpeg", new byte[] {1, 2, 3}))
                .header("Authorization", s.bearer())).andReturn();
        assertThat(MlStub.lastRequestBody).doesNotContain("expectedCategory");
    }

    @Test
    void secondSubmissionWhileActiveIsRejectedBeforeUpload() throws Exception {
        Registered s = TestUsers.student(mvc);
        assertThat(submit(s).getResponse().getStatus()).isEqualTo(201);
        assertThat(submit(s).getResponse().getStatus()).isEqualTo(409);
        verify(storage, times(1)).uploadImage(any(), anyString());
    }

    @Test
    void rejectedSubmissionCanBeRetried() throws Exception {
        Registered s = TestUsers.student(mvc);
        MlStub.respond("AUTO_REJECTED", 1.0, 0);
        assertThat(TestUsers.json(submit(s)).path("data").path("status").asText()).isEqualTo("REJECTED");
        MlStub.respond("AUTO_APPROVED", 1.0, 0);
        assertThat(TestUsers.json(submit(s)).path("data").path("status").asText()).isEqualTo("APPROVED");
    }

    @Test
    void slowMlFallsBackToTeacherReviewWithinTheTimeout() throws Exception {
        Registered s = TestUsers.student(mvc);
        MlStub.respond("AUTO_APPROVED", 1.0, 3000); // slower than the 1 s read timeout
        long t0 = System.nanoTime();
        MvcResult res = submit(s);
        long ms = (System.nanoTime() - t0) / 1_000_000;
        assertThat(TestUsers.json(res).path("data").path("status").asText()).isEqualTo("PENDING");
        assertThat(ms).isLessThan(2500);
        assertThat(students.findById(s.roleId()).orElseThrow().getPoints()).isZero();
    }

    @Test
    void twoTeachersApprovingAtOnceAwardPointsOnce() throws Exception {
        Registered s = TestUsers.student(mvc);
        MlStub.respond("PENDING_REVIEW", 1.0, 0);
        long id = TestUsers.json(submit(s)).path("data").path("id").asLong();
        Registered t1 = TestUsers.teacher(mvc), t2 = TestUsers.teacher(mvc);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Integer>> codes = new ArrayList<>();
        for (Registered t : List.of(t1, t2)) {
            codes.add(pool.submit(() -> {
                go.await();
                return mvc.perform(put("/api/challenges/submissions/" + id + "/review")
                        .header("Authorization", t.bearer()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"APPROVED\"}")).andReturn().getResponse().getStatus();
            }));
        }
        go.countDown();
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> f : codes) statuses.add(f.get(30, TimeUnit.SECONDS));
        pool.shutdown();

        assertThat(statuses).containsExactlyInAnyOrder(200, 400);
        assertThat(students.findById(s.roleId()).orElseThrow().getPoints()).isEqualTo(100);
        ChallengeSubmission sub = submissions.findById(id).orElseThrow();
        assertThat(sub.getStatus()).isEqualTo(SubmissionStatus.APPROVED);
    }
}
