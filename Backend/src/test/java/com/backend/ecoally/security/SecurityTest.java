package com.backend.ecoally.security;

import com.backend.ecoally.support.IntegrationTest;
import com.backend.ecoally.support.TestUsers;
import com.backend.ecoally.support.TestUsers.Registered;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SecurityTest extends IntegrationTest {

    @Autowired MockMvc mvc;

    // ── Registration cannot grant itself a privileged role ──────────────────

    @Test
    void cannotSelfRegisterAsAdmin() throws Exception {
        Registered r = TestUsers.register(mvc, "ADMIN", Map.of("rolePassword", "anything"));
        assertThat(r.status()).isEqualTo(403);
        assertThat(r.token()).isNull();
    }

    @Test
    void teacherNeedsTheAccessCode() throws Exception {
        assertThat(TestUsers.register(mvc, "TEACHER", Map.of()).status()).isEqualTo(403);
        assertThat(TestUsers.register(mvc, "TEACHER", Map.of("rolePassword", "wrong")).status()).isEqualTo(403);
        assertThat(TestUsers.teacher(mvc).status()).isEqualTo(201);
    }

    @Test
    void accessCodeIsNeverStoredOrReturned() throws Exception {
        Registered t = TestUsers.teacher(mvc);
        assertThat(t.body().toString()).doesNotContain("test-teacher-code").doesNotContain("rolePassword");
    }

    // ── Authentication errors are 401/403, never 500 ────────────────────────

    @Test
    void meWithoutTokenIs401() throws Exception {
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void protectedEndpointWithoutTokenIs401() throws Exception {
        mvc.perform(get("/api/leaderboard")).andExpect(status().isUnauthorized());
    }

    @Test
    void studentCallingTeacherEndpointIs403() throws Exception {
        Registered s = TestUsers.student(mvc);
        mvc.perform(get("/api/teacher/overview").header("Authorization", s.bearer()))
                .andExpect(status().isForbidden());
    }

    @Test
    void forgedTokenIsRejected() throws Exception {
        String forged = "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIiwidXNlclR5cGUiOiJURUFDSEVSIn0.invalidsig";
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + forged))
                .andExpect(status().isUnauthorized());
    }

    // ── A teacher can only change their own classes ─────────────────────────

    @Test
    void teacherCannotEditOrDeleteAnotherTeachersClass() throws Exception {
        Registered a = TestUsers.teacher(mvc), b = TestUsers.teacher(mvc);
        JsonNode created = TestUsers.json(mvc.perform(post("/api/teacher/classes")
                        .header("Authorization", a.bearer()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Grade 8\",\"subject\":\"EVS\"}"))
                .andExpect(status().isCreated()).andReturn());
        long id = created.path("data").path("id").asLong();

        mvc.perform(put("/api/teacher/classes/" + id).header("Authorization", b.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"hijacked\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/teacher/classes/" + id).header("Authorization", b.bearer()))
                .andExpect(status().isForbidden());
        // Creating with someone else's id must not overwrite their class
        mvc.perform(post("/api/teacher/classes").header("Authorization", b.bearer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"id\":" + id + ",\"name\":\"mine now\"}"))
                .andExpect(status().isCreated());
        JsonNode mine = TestUsers.json(mvc.perform(get("/api/teacher/classes")
                .header("Authorization", a.bearer())).andReturn());
        assertThat(mine.path("data").get(0).path("name").asText()).isEqualTo("Grade 8");
    }

    // ── CORS only for known frontends ───────────────────────────────────────

    @Test
    void corsAllowsOnlyConfiguredOrigins() throws Exception {
        mvc.perform(options("/api/auth/login").header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
        mvc.perform(options("/api/auth/login").header("Origin", "https://evil.example")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden());
    }

    // ── Errors do not leak internals ────────────────────────────────────────

    @Test
    void badInputIs400WithoutStackDetails() throws Exception {
        Registered s = TestUsers.student(mvc);
        JsonNode body = TestUsers.json(mvc.perform(get("/api/quizzes/not-a-number")
                .header("Authorization", s.bearer())).andExpect(status().isBadRequest()).andReturn());
        assertThat(body.toString()).doesNotContain("java.").doesNotContain("Exception");
    }
}
