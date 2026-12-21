package com.motorinsurance.claim.evidence.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Prepares the evidence storage directory at application startup.
 */
@Configuration
@EnableConfigurationProperties(FileStorageProperties.class)
public class FileStorageConfig {

    /**
     * Resolves the configured storage directory and creates it when missing.
     *
     * @param properties file storage settings
     * @return absolute, normalized storage directory
     */
    @Bean
    public Path evidenceStorageDirectory(FileStorageProperties properties) {
        Path directory = Path.of(properties.getLocation())
                .toAbsolutePath()
                .normalize();

        try {
            Files.createDirectories(directory);
        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Unable to create evidence storage directory",
                    exception
            );
        }

        return directory;
    }
}
