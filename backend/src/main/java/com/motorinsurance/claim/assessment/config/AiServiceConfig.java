package com.motorinsurance.claim.assessment.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Configuration for the AI damage assessment integration.
 *
 * Creates a configured RestClient bean that the DamageAssessmentService
 * uses to communicate with the Python AI service.
 */
@Configuration
@EnableConfigurationProperties(AiServiceProperties.class)
public class AiServiceConfig {

    /**
     * Creates a RestClient pre-configured with the AI service base URL
     * and sensible connection/read timeouts.
     *
     * @param properties AI service configuration properties
     * @return configured RestClient for AI service communication
     */
    @Bean
    public RestClient aiServiceRestClient(AiServiceProperties properties) {

        // Configure connection and read timeouts.
        SimpleClientHttpRequestFactory requestFactory =
                new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(properties.getConnectTimeoutMs());
        requestFactory.setReadTimeout(properties.getReadTimeoutMs());

        return RestClient.builder()
                .baseUrl(properties.getBaseUrl())
                .requestFactory(requestFactory)
                .build();
    }
}
