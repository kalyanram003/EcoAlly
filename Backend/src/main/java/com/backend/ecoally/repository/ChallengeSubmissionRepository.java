package com.backend.ecoally.repository;

import com.backend.ecoally.model.ChallengeSubmission;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ChallengeSubmissionRepository extends JpaRepository<ChallengeSubmission, Long> {
    /** Row lock so a submission is decided exactly once (ML result, Kafka redelivery or two reviewers). */
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select s from ChallengeSubmission s where s.id = :id")
    Optional<ChallengeSubmission> lockById(@org.springframework.data.repository.query.Param("id") Long id);

    boolean existsByStudentIdAndChallengeIdAndStatusIn(Long studentId, Long challengeId,
            java.util.Collection<ChallengeSubmission.SubmissionStatus> statuses);

    List<ChallengeSubmission> findByStudentId(Long studentId);

    List<ChallengeSubmission> findByStudentIdOrderByCreatedAtDesc(Long studentId);

    List<ChallengeSubmission> findByChallengeId(Long challengeId);

    List<ChallengeSubmission> findByStatus(ChallengeSubmission.SubmissionStatus status);

    List<ChallengeSubmission> findByStatusOrderByCreatedAtDesc(ChallengeSubmission.SubmissionStatus status);

    List<ChallengeSubmission> findTop5ByOrderByCreatedAtDesc();

    Optional<ChallengeSubmission> findByStudentIdAndChallengeId(Long studentId, Long challengeId);

    long countByStudentIdAndStatus(Long studentId, ChallengeSubmission.SubmissionStatus status);

    long countByChallengeId(Long challengeId);

    long countByStatus(ChallengeSubmission.SubmissionStatus status);
    long countByStatusAndCreatedAtAfter(ChallengeSubmission.SubmissionStatus status, java.time.LocalDateTime after);
    long countByStatusAndGeoLatIsNotNullAndGeoLngIsNotNull(ChallengeSubmission.SubmissionStatus status);
    long countByStatusAndGeoLatIsNotNullAndIsNativeSpeciesTrue(ChallengeSubmission.SubmissionStatus status);

    @org.springframework.data.jpa.repository.Query("""
            select count(distinct s.detectedSpecies) from ChallengeSubmission s
            where s.status = :status and s.geoLat is not null and s.detectedSpecies is not null""")
    long countDistinctSpecies(@org.springframework.data.repository.query.Param("status") ChallengeSubmission.SubmissionStatus status);

    // Type-safe derived method — replaces fragile @Query string literal
    List<ChallengeSubmission> findByStatusAndGeoLatIsNotNullAndGeoLngIsNotNullOrderByCreatedAtDesc(
            ChallengeSubmission.SubmissionStatus status, Pageable pageable);
}
