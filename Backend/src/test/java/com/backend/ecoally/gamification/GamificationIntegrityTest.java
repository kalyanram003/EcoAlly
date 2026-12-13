package com.backend.ecoally.gamification;

import com.backend.ecoally.model.Quest;
import com.backend.ecoally.model.Quiz;
import com.backend.ecoally.model.Student;
import com.backend.ecoally.repository.QuestRepository;
import com.backend.ecoally.repository.QuizRepository;
import com.backend.ecoally.repository.StudentRepository;
import com.backend.ecoally.service.PointsService;
import com.backend.ecoally.support.IntegrationTest;
import com.backend.ecoally.support.TestUsers;
import com.backend.ecoally.support.TestUsers.Registered;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GamificationIntegrityTest extends IntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired StudentRepository students;
    @Autowired QuestRepository quests;
    @Autowired QuizRepository quizzes;
    @Autowired PointsService pointsService;

    private void giveCoins(Registered s, int coins) {
        Student st = students.findById(s.roleId()).orElseThrow();
        st.setCoins(coins);
        students.save(st);
    }

    // ── Store: the server owns the price list ───────────────────────────────

    @Test
    void storeChargesServerPriceNotClientPrice() throws Exception {
        Registered s = TestUsers.student(mvc);
        giveCoins(s, 600);

        // golden_frame costs 500; the client claims it costs 1
        mvc.perform(post("/api/store/purchase").header("Authorization", s.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"itemId\":\"golden_frame\",\"cost\":1}"))
                .andExpect(status().isOk());

        assertThat(students.findById(s.roleId()).orElseThrow().getCoins()).isEqualTo(100);
    }

    @Test
    void storeRejectsUnknownItemAndInsufficientCoins() throws Exception {
        Registered s = TestUsers.student(mvc);
        giveCoins(s, 200);

        mvc.perform(post("/api/store/purchase").header("Authorization", s.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"itemId\":\"free_money\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/store/purchase").header("Authorization", s.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"itemId\":\"rainbow_frame\",\"cost\":1}"))
                .andExpect(status().isBadRequest());

        assertThat(students.findById(s.roleId()).orElseThrow().getCoins()).isEqualTo(200);
    }

    // ── Quests ──────────────────────────────────────────────────────────────

    private Quiz firstQuiz() {
        return quizzes.findByIsPublishedTrueOrderByCreatedAtDesc().get(0);
    }

    private JsonNode submitQuiz(Registered s, Quiz quiz, boolean allCorrect) throws Exception {
        Map<String, Integer> answers = new HashMap<>();
        quiz.getQuestions().forEach(q -> answers.put(q.getId().toString(),
                allCorrect ? q.getCorrectAnswer() : (q.getCorrectAnswer() + 1) % 4));
        return TestUsers.json(mvc.perform(post("/api/quizzes/" + quiz.getId() + "/submit")
                        .header("Authorization", s.bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(TestUsers.toJson(Map.of("answers", answers, "timeTaken", 30))))
                .andExpect(status().isCreated()).andReturn());
    }

    private JsonNode questEntry(Registered s, String title) throws Exception {
        JsonNode list = TestUsers.json(mvc.perform(get("/api/gamification/quests")
                .header("Authorization", s.bearer())).andReturn()).path("data");
        for (JsonNode e : list) if (title.equals(e.path("quest").path("title").asText())) return e;
        throw new AssertionError("quest not found: " + title);
    }

    @Test
    void quizAdvancesOnlyQuizQuests() throws Exception {
        Registered s = TestUsers.student(mvc);
        submitQuiz(s, firstQuiz(), false);

        assertThat(questEntry(s, "Daily Quiz Champion").path("progress").path("progress").asInt()).isEqualTo(1);
        assertThat(questEntry(s, "Photo Challenger").path("progress").path("progress").asInt()).isZero();
        assertThat(questEntry(s, "Eco Warrior").path("progress").path("progress").asInt()).isZero();
        assertThat(questEntry(s, "Perfect Score").path("progress").path("progress").asInt()).isZero();
    }

    @Test
    void perfectScoreCompletesPerfectScoreQuest() throws Exception {
        Registered s = TestUsers.student(mvc);
        submitQuiz(s, firstQuiz(), true);
        assertThat(questEntry(s, "Perfect Score").path("progress").path("completed").asBoolean()).isTrue();
    }

    @Test
    void questRewardCanBeClaimedOnlyOnceAndPaysCoins() throws Exception {
        Registered s = TestUsers.student(mvc);
        submitQuiz(s, firstQuiz(), false);
        Quest daily = quests.findByIsActiveTrue().stream()
                .filter(q -> q.getTitle().equals("Daily Quiz Champion")).findFirst().orElseThrow();

        Student before = students.findById(s.roleId()).orElseThrow();
        mvc.perform(post("/api/gamification/quests/" + daily.getId() + "/claim")
                .header("Authorization", s.bearer())).andExpect(status().isOk());
        Student after = students.findById(s.roleId()).orElseThrow();
        assertThat(after.getPoints() - before.getPoints()).isEqualTo(daily.getPoints());
        assertThat(after.getCoins() - before.getCoins()).isEqualTo(daily.getCoins());

        mvc.perform(post("/api/gamification/quests/" + daily.getId() + "/claim")
                .header("Authorization", s.bearer())).andExpect(status().isBadRequest());
        assertThat(students.findById(s.roleId()).orElseThrow().getPoints()).isEqualTo(after.getPoints());
    }

    // ── Quizzes: replaying a quiz cannot farm points ────────────────────────

    @Test
    void repeatedQuizAttemptEarnsNoPoints() throws Exception {
        Registered s = TestUsers.student(mvc);
        Quiz quiz = firstQuiz();
        JsonNode first = submitQuiz(s, quiz, true);
        int afterFirst = students.findById(s.roleId()).orElseThrow().getPoints();
        assertThat(first.path("data").path("attempt").path("pointsEarned").asInt()).isPositive();

        JsonNode second = submitQuiz(s, quiz, true);
        assertThat(second.path("data").path("attempt").path("pointsEarned").asInt()).isZero();
        assertThat(students.findById(s.roleId()).orElseThrow().getPoints()).isEqualTo(afterFirst);
    }

    // ── Concurrency: no lost updates on points/coins ────────────────────────

    @Test
    void concurrentPointAwardsAreNotLost() throws Exception {
        Registered s = TestUsers.student(mvc);
        int threads = 50, pointsEach = 10;
        ExecutorService pool = Executors.newFixedThreadPool(16);
        CountDownLatch start = new CountDownLatch(1);
        for (int i = 0; i < threads; i++) {
            pool.submit(() -> {
                start.await();
                pointsService.addPoints(s.roleId(), pointsEach, 1);
                return null;
            });
        }
        start.countDown();
        pool.shutdown();
        assertThat(pool.awaitTermination(60, TimeUnit.SECONDS)).isTrue();

        Student st = students.findById(s.roleId()).orElseThrow();
        assertThat(st.getPoints()).isEqualTo(threads * pointsEach);
        assertThat(st.getCoins()).isEqualTo(threads);
        assertThat(st.getLevel()).isEqualTo(pointsService.calculateLevel(threads * pointsEach));
    }
}
