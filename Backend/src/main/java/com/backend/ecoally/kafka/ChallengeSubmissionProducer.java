package com.backend.ecoally.kafka;

import com.backend.ecoally.config.KafkaConfig;
import com.backend.ecoally.events.ChallengeSubmissionEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "kafka.enabled", havingValue = "true")
public class ChallengeSubmissionProducer {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    /** Keyed by student id: one student's submissions land on one partition, in order. */
    public CompletableFuture<SendResult<String, Object>> publishSubmission(ChallengeSubmissionEvent event) {
        log.info("[Kafka] Publishing challenge-submission: submissionId={}, studentId={}",
                event.getSubmissionId(), event.getStudentId());
        return kafkaTemplate.send(KafkaConfig.SUBMISSIONS_TOPIC, event.getStudentId().toString(), event);
    }
}
