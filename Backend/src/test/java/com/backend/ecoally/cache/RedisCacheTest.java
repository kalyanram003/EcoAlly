package com.backend.ecoally.cache;

import com.backend.ecoally.model.Student;
import com.backend.ecoally.repository.StudentRepository;
import com.backend.ecoally.service.PointsService;
import com.backend.ecoally.support.IntegrationTest;
import com.backend.ecoally.support.TestUsers;
import com.backend.ecoally.support.TestUsers.Registered;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.GenericContainer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Caching against a real Redis, as docker-compose runs it locally. */
class RedisCacheTest extends IntegrationTest {

    @ServiceConnection(name = "redis")
    static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7.2-alpine").withExposedPorts(6379);

    static {
        REDIS.start();
    }

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("spring.cache.type", () -> "redis");
    }

    @Autowired MockMvc mvc;
    @Autowired StudentRepository students;
    @Autowired PointsService pointsService;
    @Autowired EntityManagerFactory emf;

    @Test
    void cachedListEndpointsWorkTwice() throws Exception {
        Registered s = TestUsers.student(mvc);
        for (int i = 0; i < 2; i++) {
            mvc.perform(get("/api/challenges").header("Authorization", s.bearer())).andExpect(status().isOk());
            mvc.perform(get("/api/quizzes").header("Authorization", s.bearer())).andExpect(status().isOk());
        }
    }

    @Test
    void leaderboardIsServedFromCacheAndRefreshedWhenPointsChange() throws Exception {
        Registered s = TestUsers.student(mvc);
        var stats = emf.unwrap(SessionFactory.class).getStatistics();

        mvc.perform(get("/api/leaderboard?limit=5").header("Authorization", s.bearer())).andExpect(status().isOk());
        stats.clear();
        mvc.perform(get("/api/leaderboard?limit=5").header("Authorization", s.bearer())).andExpect(status().isOk());
        long cachedStatements = stats.getPrepareStatementCount();
        System.out.println("[BENCH] leaderboard statements with warm Redis cache: " + cachedStatements);

        // Ranked rows and total count come from Redis; only the caller's own lookups hit Postgres
        assertThat(cachedStatements).isLessThanOrEqualTo(3);

        pointsService.addPoints(s.roleId(), 50_000_000, 0);
        JsonNode first = TestUsers.json(mvc.perform(get("/api/leaderboard?limit=5")
                .header("Authorization", s.bearer())).andReturn()).path("data").path("entries").get(0);
        assertThat(first.path("id").asLong()).isEqualTo(s.roleId());
        assertThat(first.path("points").asInt()).isEqualTo(50_000_000);
    }
}
