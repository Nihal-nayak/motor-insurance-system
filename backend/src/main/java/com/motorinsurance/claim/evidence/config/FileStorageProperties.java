package com.motorinsurance.claim.evidence.config;

import lombok.Getter;
import lombok.Setter;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configurable location used to store claim evidence files.
 *
 * The value comes from app.file-storage.location and is relative
 * to the application working directory unless an absolute path is supplied.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "app.file-storage")
public class FileStorageProperties {

    /**
     * Directory where evidence files are written.
     * Defaults to uploads/evidence when the property is omitted.
     */
    private String location = "uploads/evidence";
}
