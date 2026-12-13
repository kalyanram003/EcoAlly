package com.backend.ecoally.controller;

import com.backend.ecoally.dto.response.ApiResponse;
import com.backend.ecoally.model.Student;
import com.backend.ecoally.model.User;
import com.backend.ecoally.repository.StudentRepository;
import com.backend.ecoally.service.LeaderboardService;
import com.backend.ecoally.service.LeaderboardService.Entry;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/leaderboard")
@RequiredArgsConstructor
public class LeaderboardController {

    private static final int MAX_LIMIT = 100;

    private final StudentRepository studentRepository;
    private final LeaderboardService leaderboardService;

    @GetMapping
    public ResponseEntity<ApiResponse<Map<String, Object>>> getLeaderboard(
            @RequestParam(defaultValue = "total") String category,
            @RequestParam(defaultValue = "20") int limit,
            @AuthenticationPrincipal User currentUser) {
        int size = Math.max(1, Math.min(limit, MAX_LIMIT));

        // The ranked list is the same for everyone, so it is cached (Redis when enabled)
        LeaderboardService.Board board = leaderboardService.top(size);

        Student me = currentUser == null ? null
                : studentRepository.findByUserId(currentUser.getId()).orElse(null);
        Long myId = me == null ? null : me.getId();

        List<Map<String, Object>> entries = new ArrayList<>();
        boolean meInTop = false;
        for (Entry e : board.entries()) {
            Map<String, Object> m = e.toMap();
            boolean isMe = e.id().equals(myId);
            meInTop |= isMe;
            m.put("isCurrentUser", isMe);
            entries.add(m);
        }

        Map<String, Object> myRank = null;
        if (me != null && !meInTop) {
            myRank = new HashMap<>();
            myRank.put("rank", studentRepository.countByPointsGreaterThan(me.getPoints()) + 1);
            myRank.put("points", me.getPoints());
            myRank.put("name", currentUser.getFullName());
            myRank.put("avatarUrl", currentUser.getAvatarUrl());
            myRank.put("streak", me.getCurrentStreak());
            myRank.put("isCurrentUser", true);
        }

        Map<String, Object> result = new HashMap<>();
        result.put("entries", entries);
        result.put("myRank", myRank);
        result.put("total", board.total());
        return ResponseEntity.ok(ApiResponse.success(result));
    }
}
