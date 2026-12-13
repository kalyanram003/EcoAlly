package com.backend.ecoally.controller;

import com.backend.ecoally.dto.response.ApiResponse;
import com.backend.ecoally.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class HealthController {

    private final UserRepository userRepository;

    @GetMapping("/health")
    public ResponseEntity<ApiResponse<Map<String, String>>> health() {
        return ResponseEntity.ok(ApiResponse.success(
                "Server is running",
                Map.of("timestamp", Instant.now().toString())
        ));
    }

    // Runs a real query so the keep-alive workflow counts as database activity
    // (Supabase pauses free projects after about a week with none).
    @GetMapping("/health/db")
    public ResponseEntity<ApiResponse<Map<String, String>>> databaseHealth() {
        userRepository.count();
        return ResponseEntity.ok(ApiResponse.success(
                "Database is reachable",
                Map.of("timestamp", Instant.now().toString())
        ));
    }
}
