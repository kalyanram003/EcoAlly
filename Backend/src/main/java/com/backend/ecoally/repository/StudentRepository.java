package com.backend.ecoally.repository;

import com.backend.ecoally.model.Student;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface StudentRepository extends JpaRepository<Student, Long> {
    /** SELECT ... FOR UPDATE: serialises concurrent changes to points, coins and streaks. */
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select s from Student s where s.id = :id")
    Optional<Student> lockById(@org.springframework.data.repository.query.Param("id") Long id);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select s from Student s where s.userId = :userId")
    Optional<Student> lockByUserId(@org.springframework.data.repository.query.Param("userId") Long userId);

    Optional<Student> findByUserId(Long userId);

    boolean existsByUserId(Long userId);

    List<Student> findAllByOrderByPointsDesc();

    long countByPointsGreaterThan(int points);

    /**
     * Students ranked by points with name and activity counts in ONE statement
     * (join + correlated counts); the Pageable puts the LIMIT in SQL.
     */
    @org.springframework.data.jpa.repository.Query("""
            select s.id as id, s.userId as userId, u.firstName as firstName, u.lastName as lastName,
                   u.username as username, u.email as email, u.avatarUrl as avatarUrl,
                   s.points as points, s.currentStreak as currentStreak, s.longestStreak as longestStreak,
                   s.level as level, s.tier as tier, s.lastActiveDate as lastActiveDate,
                   (select count(a) from QuizAttempt a where a.studentId = s.id) as quizzesCompleted,
                   (select count(c) from ChallengeSubmission c where c.studentId = s.id
                        and c.status = com.backend.ecoally.model.ChallengeSubmission.SubmissionStatus.APPROVED)
                        as challengesCompleted
            from Student s join User u on u.id = s.userId
            order by s.points desc, s.id asc""")
    List<StudentStatsRow> findRanked(org.springframework.data.domain.Pageable page);

    /** Average progress where 2000 points = 100%, computed by the database. */
    @org.springframework.data.jpa.repository.Query(
            "select coalesce(avg(case when s.points > 2000 then 2000 else s.points end), 0) from Student s")
    double averageCappedPoints();

    long countByLastActiveDateBetween(LocalDateTime from, LocalDateTime to);
}
