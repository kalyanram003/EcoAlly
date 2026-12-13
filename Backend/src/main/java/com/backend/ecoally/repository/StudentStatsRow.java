package com.backend.ecoally.repository;

/** One student with their name and activity counts, read in a single query. */
public interface StudentStatsRow {
    Long getId();
    Long getUserId();
    String getFirstName();
    String getLastName();
    String getUsername();
    String getEmail();
    String getAvatarUrl();
    int getPoints();
    int getCurrentStreak();
    int getLongestStreak();
    int getLevel();
    String getTier();
    java.time.LocalDateTime getLastActiveDate();
    long getQuizzesCompleted();
    long getChallengesCompleted();

    default String getFullName() {
        String first = getFirstName() == null ? "" : getFirstName().trim();
        String last = getLastName() == null ? "" : getLastName().trim();
        String full = (first + " " + last).trim();
        return full.isEmpty() ? getUsername() : full;
    }
}
