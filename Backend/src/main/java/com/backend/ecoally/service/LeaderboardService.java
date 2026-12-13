package com.backend.ecoally.service;

import com.backend.ecoally.repository.StudentRepository;
import com.backend.ecoally.repository.StudentStatsRow;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The ranked leaderboard. Built with one SQL statement for the rows and one
 * count, and cached under "leaderboard". Any change to points evicts the
 * cache (see PointsService), so the board is never more stale than the cache TTL
 * allows and is usually exact.
 */
@Service
@RequiredArgsConstructor
public class LeaderboardService {

    public static final String CACHE = "leaderboard";

    private final StudentRepository studentRepository;

    /** Plain records so they serialise to JSON in Redis. */
    public record Entry(Long id, String name, String username, String avatarUrl, int points, int streak,
                        long quizzesCompleted, long challengesCompleted, int rank) {
        public Map<String, Object> toMap() {
            Map<String, Object> m = new HashMap<>();
            m.put("id", id);
            m.put("name", name);
            m.put("username", username);
            m.put("avatarUrl", avatarUrl);
            m.put("points", points);
            m.put("streak", streak);
            m.put("quizzesCompleted", quizzesCompleted);
            m.put("challengesCompleted", challengesCompleted);
            m.put("rank", rank);
            return m;
        }
    }

    public record Board(List<Entry> entries, long total) {}

    @Cacheable(value = CACHE, key = "#limit")
    public Board top(int limit) {
        List<StudentStatsRow> rows = studentRepository.findRanked(PageRequest.of(0, limit));
        List<Entry> entries = new ArrayList<>(rows.size());
        int rank = 1;
        for (StudentStatsRow r : rows) {
            entries.add(new Entry(r.getId(), r.getFullName(), r.getUsername(), r.getAvatarUrl(), r.getPoints(),
                    r.getCurrentStreak(), r.getQuizzesCompleted(), r.getChallengesCompleted(), rank++));
        }
        return new Board(entries, studentRepository.count());
    }
}
