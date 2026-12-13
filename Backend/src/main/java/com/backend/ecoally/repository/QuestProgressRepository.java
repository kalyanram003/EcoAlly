package com.backend.ecoally.repository;

import com.backend.ecoally.model.QuestProgress;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface QuestProgressRepository extends JpaRepository<QuestProgress, Long> {
        /** Row lock so two parallel claim requests cannot both pay out. */
        @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
        @org.springframework.data.jpa.repository.Query("select p from QuestProgress p where p.studentId = :studentId and p.questId = :questId and p.periodStart = :periodStart")
        Optional<QuestProgress> lockByStudentIdAndQuestIdAndPeriodStart(
                        @org.springframework.data.repository.query.Param("studentId") Long studentId,
                        @org.springframework.data.repository.query.Param("questId") Long questId,
                        @org.springframework.data.repository.query.Param("periodStart") LocalDateTime periodStart);

        List<QuestProgress> findByStudentId(Long studentId);

        Optional<QuestProgress> findByStudentIdAndQuestIdAndPeriodStart(
                        Long studentId, Long questId, LocalDateTime periodStart);

        Optional<QuestProgress> findByStudentIdAndQuestIdAndPeriodStartAndPeriodEnd(
                        Long studentId, Long questId, LocalDateTime periodStart, LocalDateTime periodEnd);

        List<QuestProgress> findByStudentIdAndPeriodStartLessThanEqualAndPeriodEndGreaterThanEqual(
                        Long studentId, LocalDateTime date1, LocalDateTime date2);
}
