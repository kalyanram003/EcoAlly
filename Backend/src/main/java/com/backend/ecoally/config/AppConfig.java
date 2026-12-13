package com.backend.ecoally.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;

@Configuration
public class AppConfig {

    /**
     * Used for EcoLens. Without timeouts a slow or sleeping ML service would hold
     * request threads indefinitely; with them the submission falls back to
     * teacher review.
     */
    @Bean
    public RestTemplate restTemplate(RestTemplateBuilder builder,
            @Value("${ml.service.connect-timeout-ms:5000}") long connectMs,
            @Value("${ml.service.read-timeout-ms:30000}") long readMs) {
        return builder
                .connectTimeout(Duration.ofMillis(connectMs))
                .readTimeout(Duration.ofMillis(readMs))
                .build();
    }
}
