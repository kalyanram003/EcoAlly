package com.backend.ecoally.perf;

import com.backend.ecoally.model.Student;
import com.backend.ecoally.repository.StudentRepository;
import com.backend.ecoally.support.IntegrationTest;
import com.backend.ecoally.support.TestUsers;
import com.backend.ecoally.support.TestUsers.Registered;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

class LeaderboardTest extends IntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired StudentRepository students;

    void setPoints(Registered r, int points) {
        Student s = students.findById(r.roleId()).orElseThrow();
        s.setPoints(points);
        students.save(s);
    }

    @Test
    void ranksByPointsAndShowsMyRankWhenOutsideTheTop() throws Exception {
        Registered top = TestUsers.student(mvc), low = TestUsers.student(mvc);
        setPoints(top, 9_000_000);
        setPoints(low, 0);

        JsonNode data = TestUsers.json(mvc.perform(get("/api/leaderboard?limit=1")
                .header("Authorization", low.bearer())).andReturn()).path("data");
        JsonNode first = data.path("entries").get(0);
        assertThat(data.path("entries")).hasSize(1);
        assertThat(first.path("id").asLong()).isEqualTo(top.roleId());
        assertThat(first.path("rank").asInt()).isEqualTo(1);
        assertThat(first.path("isCurrentUser").asBoolean()).isFalse();
        assertThat(first.has("quizzesCompleted")).isTrue();
        assertThat(data.path("myRank").path("rank").asLong()).isGreaterThan(1);
        assertThat(data.path("total").asLong()).isGreaterThanOrEqualTo(2);

        JsonNode mine = TestUsers.json(mvc.perform(get("/api/leaderboard?limit=1")
                .header("Authorization", top.bearer())).andReturn()).path("data");
        assertThat(mine.path("entries").get(0).path("isCurrentUser").asBoolean()).isTrue();
        assertThat(mine.path("myRank").isNull()).isTrue();
    }

    @Test
    void limitIsCapped() throws Exception {
        Registered s = TestUsers.student(mvc);
        JsonNode data = TestUsers.json(mvc.perform(get("/api/leaderboard?limit=100000")
                .header("Authorization", s.bearer())).andReturn()).path("data");
        assertThat(data.path("entries").size()).isLessThanOrEqualTo(100);
    }
}
