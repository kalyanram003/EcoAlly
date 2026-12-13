package com.backend.ecoally.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaOperations;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

@Configuration
@ConditionalOnProperty(name = "kafka.enabled", havingValue = "true")
public class KafkaConfig {

    public static final String SUBMISSIONS_TOPIC = "challenge-submissions";
    public static final String SUBMISSIONS_DLT = SUBMISSIONS_TOPIC + ".DLT";

    /** 3 partitions: up to 3 consumers share the load; the student-id key keeps per-student order. */
    @Bean
    public NewTopic challengeSubmissionTopic() {
        return TopicBuilder.name(SUBMISSIONS_TOPIC).partitions(3).replicas(1).build();
    }

    @Bean
    public NewTopic challengeSubmissionDeadLetterTopic() {
        return TopicBuilder.name(SUBMISSIONS_DLT).partitions(3).replicas(1).build();
    }

    /**
     * A message that keeps failing (e.g. the database is down) is retried twice,
     * one second apart, then published to the .DLT topic instead of blocking
     * the partition. Spring Boot plugs this bean into the listener container.
     */
    @Bean
    public DefaultErrorHandler kafkaErrorHandler(KafkaOperations<Object, Object> template) {
        return new DefaultErrorHandler(new DeadLetterPublishingRecoverer(template), new FixedBackOff(1000L, 2));
    }
}
