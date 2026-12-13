package com.backend.ecoally.service;

import com.backend.ecoally.dto.response.MLAnalysisResult;
import com.backend.ecoally.events.ChallengeSubmissionEvent;
import com.backend.ecoally.exception.AppException;
import com.backend.ecoally.kafka.ChallengeSubmissionProducer;
import com.backend.ecoally.model.Challenge;
import com.backend.ecoally.model.ChallengeSubmission;
import com.backend.ecoally.model.ChallengeSubmission.SubmissionStatus;
import com.backend.ecoally.model.Quest;
import com.backend.ecoally.model.Student;
import com.backend.ecoally.repository.ChallengeSubmissionRepository;
import com.backend.ecoally.repository.StudentRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.List;

/**
 * The challenge submission flow, shared by the synchronous path and the Kafka
 * consumer. A photo submission is saved as PROCESSING, the EcoLens result is
 * applied once under a row lock, and only APPROVED submissions pay points.
 */
@Slf4j
@Service
public class ChallengeSubmissionService {

    /** A student may have only one of these per challenge; REJECTED can be retried. */
    public static final List<SubmissionStatus> ACTIVE =
            List.of(SubmissionStatus.PENDING, SubmissionStatus.PROCESSING, SubmissionStatus.APPROVED);

    private final ChallengeSubmissionRepository submissionRepository;
    private final StudentRepository studentRepository;
    private final EcoLensService ecoLensService;
    private final PointsService pointsService;
    private final StreakService streakService;
    private final QuestService questService;
    private final ObjectProvider<ChallengeSubmissionProducer> producer;
    private final TransactionTemplate tx;

    public ChallengeSubmissionService(ChallengeSubmissionRepository submissionRepository,
            StudentRepository studentRepository, EcoLensService ecoLensService, PointsService pointsService,
            StreakService streakService, QuestService questService,
            ObjectProvider<ChallengeSubmissionProducer> producer, PlatformTransactionManager txManager) {
        this.submissionRepository = submissionRepository;
        this.studentRepository = studentRepository;
        this.ecoLensService = ecoLensService;
        this.pointsService = pointsService;
        this.streakService = streakService;
        this.questService = questService;
        this.producer = producer;
        this.tx = new TransactionTemplate(txManager);
    }

    public void ensureNoActiveSubmission(Long studentId, Long challengeId) {
        if (submissionRepository.existsByStudentIdAndChallengeIdAndStatusIn(studentId, challengeId, ACTIVE)) {
            throw AppException.conflict("You already have a submission for this challenge");
        }
    }

    public record Result(ChallengeSubmission submission, boolean async) {}

    public Result submit(Challenge challenge, Student student, List<String> mediaUrls,
            String notes, Double geoLat, Double geoLng) {
        boolean needsMl = challenge.getType() == Challenge.ChallengeType.PHOTO && !mediaUrls.isEmpty();
        ChallengeSubmissionProducer kafka = producer.getIfAvailable();
        boolean async = needsMl && kafka != null;

        // Lock the student row so two parallel submits cannot both pass the duplicate check
        ChallengeSubmission saved = tx.execute(status -> {
            studentRepository.lockById(student.getId());
            ensureNoActiveSubmission(student.getId(), challenge.getId());
            ChallengeSubmission s = new ChallengeSubmission();
            s.setStudentId(student.getId());
            s.setChallengeId(challenge.getId());
            s.setMediaUrls(mediaUrls);
            s.setNotes(notes);
            s.setGeoLat(geoLat);
            s.setGeoLng(geoLng);
            s.setStatus(needsMl ? SubmissionStatus.PROCESSING : SubmissionStatus.PENDING);
            return submissionRepository.save(s);
        });

        updateStreak(student.getId());

        if (async) {
            // Returns at once; the consumer calls EcoLens and decides later
            kafka.publishSubmission(new ChallengeSubmissionEvent(saved.getId(), student.getId(),
                            challenge.getId(), mediaUrls, mediaUrls.get(0), geoLat, geoLng,
                            challenge.getPoints(), challenge.getExpectedCategory(), LocalDateTime.now()))
                    .whenComplete((ok, err) -> {
                        if (err != null) {
                            log.error("[Kafka] Publish failed for submissionId={}; sending to manual review",
                                    saved.getId(), err);
                            applyMlResult(saved.getId(), null, challenge.getPoints());
                        }
                    });
            return new Result(saved, true);
        }

        if (needsMl) {
            // Called outside any transaction so no DB connection is held while EcoLens works
            MLAnalysisResult ml = ecoLensService.analyzeImage(mediaUrls.get(0), geoLat, geoLng,
                    student.getId().toString(), challenge.getId().toString(), challenge.getExpectedCategory());
            return new Result(applyMlResult(saved.getId(), ml, challenge.getPoints()), false);
        }
        return new Result(saved, false);
    }

    /**
     * Applies an EcoLens result exactly once. Idempotent: if the submission is no
     * longer PROCESSING (already decided, e.g. a redelivered Kafka message), it
     * is left unchanged and no points are paid again.
     */
    public ChallengeSubmission applyMlResult(Long submissionId, MLAnalysisResult ml, int basePoints) {
        return tx.execute(status -> {
            ChallengeSubmission s = submissionRepository.lockById(submissionId)
                    .orElseThrow(() -> AppException.notFound("Submission not found"));
            if (s.getStatus() != SubmissionStatus.PROCESSING) {
                log.info("[EcoLens] submissionId={} already {}, skipping", submissionId, s.getStatus());
                return s;
            }
            if (ml == null || !ml.isSuccess()) {
                s.setStatus(SubmissionStatus.PENDING); // ML unavailable: a teacher decides
                return submissionRepository.save(s);
            }
            s.setEcoScore((double) ml.getEcoScore());
            s.setDetectedCategory(ml.getCategory());
            s.setDetectedSpecies(ml.getDetectedSpecies());
            s.setIsNativeSpecies(ml.getIsNativeSpecies());
            s.setBonusMultiplier(ml.getBonusMultiplier());
            s.setAutoDecisionReason(ml.getAutoDecisionReason());
            s.setAutoProcessed(true);
            switch (String.valueOf(ml.getAutoDecision())) {
                case "AUTO_APPROVED" -> approve(s, (int) (basePoints * ml.getBonusMultiplier()));
                case "AUTO_REJECTED" -> s.setStatus(SubmissionStatus.REJECTED);
                default -> s.setStatus(SubmissionStatus.PENDING);
            }
            return submissionRepository.save(s);
        });
    }

    /** Teacher decision on a PENDING submission; the row lock stops a double approval. */
    public ChallengeSubmission review(Long submissionId, SubmissionStatus decision, Long teacherId,
            String notes, int challengePoints) {
        return tx.execute(status -> {
            ChallengeSubmission s = submissionRepository.lockById(submissionId)
                    .orElseThrow(() -> AppException.notFound("Submission not found"));
            if (s.getStatus() != SubmissionStatus.PENDING) {
                throw AppException.badRequest("Submission has already been reviewed");
            }
            s.setReviewedBy(teacherId);
            s.setReviewedAt(LocalDateTime.now());
            s.setReviewNotes(notes);
            if (decision == SubmissionStatus.APPROVED) {
                approve(s, challengePoints);
            } else {
                s.setStatus(SubmissionStatus.REJECTED);
            }
            return submissionRepository.save(s);
        });
    }

    private void approve(ChallengeSubmission s, int points) {
        s.setStatus(SubmissionStatus.APPROVED);
        s.setPointsEarned(points);
        pointsService.awardChallengePoints(s.getStudentId(), points);
        questService.recordAction(s.getStudentId(), Quest.QuestAction.COMPLETE_CHALLENGE, false);
    }

    private void updateStreak(Long studentId) {
        Object streak = streakService.updateStreak(studentId).get("currentStreak");
        if (streak instanceof Integer current) questService.recordStreak(studentId, current);
    }
}
