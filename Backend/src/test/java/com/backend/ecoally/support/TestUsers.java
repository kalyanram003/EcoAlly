package com.backend.ecoally.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/** Registers users through the real API and returns their token and ids. */
public final class TestUsers {

    public record Registered(String token, long userId, long roleId, int status, JsonNode body) {
        public String bearer() { return "Bearer " + token; }
    }

    private static final ObjectMapper JSON = new ObjectMapper();

    private TestUsers() {}

    public static Registered student(MockMvc mvc) throws Exception {
        return register(mvc, "STUDENT", Map.of());
    }

    public static Registered teacher(MockMvc mvc) throws Exception {
        return register(mvc, "TEACHER", Map.of("rolePassword", "test-teacher-code"));
    }

    public static Registered register(MockMvc mvc, String userType, Map<String, Object> extra) throws Exception {
        String name = "u" + UUID.randomUUID().toString().substring(0, 8);
        Map<String, Object> body = new HashMap<>(Map.of(
                "username", name, "password", "secret123", "userType", userType,
                "firstName", "Test", "lastName", name, "email", name + "@example.com"));
        body.putAll(extra);
        MvcResult res = mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(body)))
                .andReturn();
        JsonNode json = JSON.readTree(res.getResponse().getContentAsString());
        JsonNode data = json.path("data");
        return new Registered(data.path("token").asText(null),
                data.path("user").path("id").asLong(),
                data.path("roleRecord").path("id").asLong(),
                res.getResponse().getStatus(), json);
    }

    public static JsonNode json(MvcResult res) throws Exception {
        return JSON.readTree(res.getResponse().getContentAsString());
    }

    public static String toJson(Object o) throws Exception {
        return JSON.writeValueAsString(o);
    }
}
