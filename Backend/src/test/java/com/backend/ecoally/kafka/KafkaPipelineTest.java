package com.backend.ecoally.kafka;

import com.backend.ecoally.config.KafkaConfig;
import com.backend.ecoally.events.ChallengeSubmissionEvent;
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
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.kafka.KafkaContainer;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;

/** The asynchronous path against a real Kafka broker in Docker. */
class KafkaPipelineTest extends IntegrationTest {

    @ServiceConnection
    static final KafkaContainer KAFKA = new KafkaContainer("apache/kafka:3.9.1");

    static {
        KAFKA.start();
    }

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("kafka.enabled", () -> "true");
        r.add("ml.service.url", MlStub::url);
        r.add("ml.service.read-timeout-ms", () -> "10000");
    }

    @Autowired MockMvc mvc;
    @Autowired ChallengeRepository challenges;
    @Autowired ChallengeSubmissionRepository submissions;
    @Autowired StudentRepository students;
    @Autowired KafkaTemplate<String, Object> kafka;
    @MockitoBean StorageService storage;

    Challenge photo;

    @BeforeEach
    void setUp() throws Exception {
        when(storage.uploadImage(any(), anyString())).thenReturn("https://res.cloudinary.com/demo/tree.jpg");
        photo = challenges.findAll().stream()
                .filter(c -> c.getTitle().equals("Plant a Native Tree")).findFirst().orElseThrow();
    }

    MvcResult submit(Registered s) throws Exception {
        return mvc.perform(multipart("/api/challenges/" + photo.getId() + "/submit")
                .file(new MockMultipartFile("media", "tree.jpg", "image/jpeg", new byte[] {1, 2, 3}))
                .header("Authorization", s.bearer())).andReturn();
    }

    ChallengeSubmission awaitDecided(long id, Duration max) throws InterruptedException {
        long end = System.nanoTime() + max.toNanos();
        while (System.nanoTime() < end) {
            ChallengeSubmission s = submissions.findById(id).orElseThrow();
            if (s.getStatus() != SubmissionStatus.PROCESSING) return s;
            Thread.sleep(100);
        }
        throw new AssertionError("submission " + id + " still PROCESSING");
    }

    @Test
    void submitReturns202ImmediatelyAndTheConsumerDecides() throws Exception {
        Registered s = TestUsers.student(mvc);
        MlStub.respond("AUTO_APPROVED", 1.5, 1500); // EcoLens takes 1.5 s

        long t0 = System.nanoTime();
        MvcResult res = submit(s);
        long ms = (System.nanoTime() - t0) / 1_000_000;

        assertThat(res.getResponse().getStatus()).isEqualTo(202);
        assertThat(ms).isLessThan(1500); // the request did not wait for EcoLens
        long id = TestUsers.json(res).path("data").path("submissionId").asLong();

        ChallengeSubmission done = awaitDecided(id, Duration.ofSeconds(60));
        assertThat(done.getStatus()).isEqualTo(SubmissionStatus.APPROVED);
        assertThat(students.findById(s.roleId()).orElseThrow().getPoints()).isEqualTo(150);
    }

    @Test
    void redeliveredEventDoesNotPayTwiceOrCallEcoLensAgain() throws Exception {
        Registered s = TestUsers.student(mvc);
        MlStub.respond("AUTO_APPROVED", 1.0, 0);
        JsonNode body = TestUsers.json(submit(s));
        long id = body.path("data").path("submissionId").asLong();
        awaitDecided(id, Duration.ofSeconds(60));
        int points = students.findById(s.roleId()).orElseThrow().getPoints();
        int mlCalls = MlStub.CALLS.get();

        // At-least-once delivery: the same event arrives again
        ChallengeSubmissionEvent replay = new ChallengeSubmissionEvent(id, s.roleId(), photo.getId(),
                List.of("https://res.cloudinary.com/demo/tree.jpg"), "https://res.cloudinary.com/demo/tree.jpg",
                null, null, photo.getPoints(), "plant", LocalDateTime.now());
        kafka.send(KafkaConfig.SUBMISSIONS_TOPIC, String.valueOf(s.roleId()), replay).get();
        Thread.sleep(3000);

        assertThat(students.findById(s.roleId()).orElseThrow().getPoints()).isEqualTo(points);
        assertThat(MlStub.CALLS.get()).isEqualTo(mlCalls);
    }
}
