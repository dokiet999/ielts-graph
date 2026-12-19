package com.ielts.backend.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Configuration properties for Cloudflare R2 (S3-compatible) storage of Final Test Speaking audio.
 */
@ConfigurationProperties(prefix = "app.storage.r2")
@Getter
@Setter
public class R2StorageProperties {

    private boolean enabled = false;
    private String accountId;
    private String endpoint;
    private String accessKeyId;
    private String secretAccessKey;
    private String bucket;
    private Duration presignTtl = Duration.ofMinutes(15);

    /**
     * Resolves the R2 S3 endpoint URL from an explicit endpoint override or from the Cloudflare account ID.
     */
    public String resolvedEndpoint() {
        if (endpoint != null && !endpoint.isBlank()) {
            return endpoint.trim();
        }
        if (accountId != null && !accountId.isBlank()) {
            return "https://" + accountId.trim() + ".r2.cloudflarestorage.com";
        }
        throw new IllegalStateException(
                "R2 storage is enabled but neither app.storage.r2.endpoint nor app.storage.r2.account-id is configured");
    }

    /**
     * Validates that all required settings are present when R2 storage is enabled.
     */
    public void validateRequired() {
        resolvedEndpoint();
        if (accessKeyId == null || accessKeyId.isBlank()) {
            throw new IllegalStateException("R2 storage is enabled but app.storage.r2.access-key-id is blank");
        }
        if (secretAccessKey == null || secretAccessKey.isBlank()) {
            throw new IllegalStateException("R2 storage is enabled but app.storage.r2.secret-access-key is blank");
        }
        if (bucket == null || bucket.isBlank()) {
            throw new IllegalStateException("R2 storage is enabled but app.storage.r2.bucket is blank");
        }
        if (presignTtl == null || presignTtl.isZero() || presignTtl.isNegative()) {
            throw new IllegalStateException("R2 storage is enabled but app.storage.r2.presign-ttl must be positive");
        }
    }
}
