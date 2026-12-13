package com.backend.ecoally.kafka;

import com.backend.ecoally.config.KafkaConfig;
import com.backend.ecoally.dto.response.MLAnalysisResult;
import com.backend.ecoally.events.ChallengeSubmissionEvent;
import com.backend.ecoally.model.ChallengeSubmission;
import com.backend.ecoally.repository.ChallengeSubmissionRepository;
import com.backend.ecoally.service.ChallengeSubmissionService;
import com.backend.ecoally.service.EcoLensService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Calls EcoLens off the request thread. Safe to receive the same event twice
 * (at-least-once delivery): applyMlResult only acts on PROCESSING submissions.
 * A database failure is thrown, retried, then parked on the dead-letter topic.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "kafka.enabled", havingValue = "true")
public class ChallengeSubmissionConsumer {

    private final EcoLensService ecoLensService;
    private final ChallengeSubmissionService submissionService;
    private final ChallengeSubmissionRepository submissionRepository;

    @KafkaListener(topics = KafkaConfig.SUBMISSIONS_TOPIC, groupId = "ecoally-backend")
    public void processSubmission(ChallengeSubmissionEvent event) {
        log.info("[Kafka Consumer] Processing submissionId={}", event.getSubmissionId());

        ChallengeSubmission submission = submissionRepository.findById(event.getSubmissionId()).orElse(null);
        if (submission == null) {
            log.error("[Kafka Consumer] Submission {} not found, skipping", event.getSubmissionId());
            return;
        }
        if (submission.getStatus() != ChallengeSubmission.SubmissionStatus.PROCESSING) {
            // Duplicate delivery: skip before spending an ML call
            log.info("[Kafka Consumer] submissionId={} already {}, skipping",
                    event.getSubmissionId(), submission.getStatus());
            return;
        }

        // Takes seconds; returns null when EcoLens is down (then a teacher reviews)
        MLAnalysisResult ml = ecoLensService.analyzeImage(event.getPrimaryImageUrl(), event.getGeoLat(),
                event.getGeoLng(), event.getStudentId().toString(), event.getChallengeId().toString(),
                event.getExpectedCategory());

        submissionService.applyMlResult(event.getSubmissionId(), ml, event.getChallengeBasePoints());
    }
}
