package com.motorinsurance.claim.assessment.config;

import lombok.Getter;
import lombok.Setter;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configurable properties for the AI damage assessment service.
 *
 * Values come from application.yaml under app.ai.damage-assessment.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "app.ai.damage-assessment")
public class AiServiceProperties {

    /**
     * Base URL of the Python AI damage assessment service.
     * Defaults to http://localhost:8000 for local development.
     */
    private String baseUrl = "http://localhost:8000";

    /**
     * Connection timeout in milliseconds.
     * How long to wait when establishing a connection to the AI service.
     */
    private int connectTimeoutMs = 5000;

    /**
     * Read timeout in milliseconds.
     * How long to wait for a response after the connection is established.
     * AI inference can take several seconds, so this is set higher.
     */
    private int readTimeoutMs = 30000;
}
