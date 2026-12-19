package com.ielts.backend.service.storage;

import lombok.extern.slf4j.Slf4j;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;

/**
 * Cloudflare R2 implementation of {@link SpeakingAudioArchive} using the S3-compatible AWS SDK v2 client.
 */
@Slf4j
public class R2SpeakingAudioArchive implements SpeakingAudioArchive, AutoCloseable {

    private final S3Client s3Client;
    private final S3Presigner s3Presigner;
    private final String bucket;
    private final Duration presignTtl;

    public R2SpeakingAudioArchive(S3Client s3Client, S3Presigner s3Presigner, String bucket, Duration presignTtl) {
        this.s3Client = s3Client;
        this.s3Presigner = s3Presigner;
        this.bucket = bucket;
        this.presignTtl = presignTtl;
    }

    @Override
    public boolean isEnabled() {
        return true;
    }

    @Override
    public void upload(String objectKey, Path localFile, String contentType) {
        PutObjectRequest.Builder builder = PutObjectRequest.builder()
                .bucket(bucket)
                .key(objectKey);
        if (contentType != null && !contentType.isBlank()) {
            builder.contentType(contentType.trim());
        }
        s3Client.putObject(builder.build(), RequestBody.fromFile(localFile));
    }

    @Override
    public void download(String objectKey, Path targetFile) {
        try {
            Path parent = targetFile.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            GetObjectRequest request = GetObjectRequest.builder()
                    .bucket(bucket)
                    .key(objectKey)
                    .build();
            try (ResponseInputStream<GetObjectResponse> in = s3Client.getObject(request)) {
                Files.copy(in, targetFile, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ex) {
            throw new UncheckedIOException("Failed to download audio object " + objectKey + " to " + targetFile, ex);
        }
    }

    @Override
    public PresignedAudioUrl presignGet(String objectKey) {
        GetObjectRequest getObjectRequest = GetObjectRequest.builder()
                .bucket(bucket)
                .key(objectKey)
                .build();
        GetObjectPresignRequest presignRequest = GetObjectPresignRequest.builder()
                .signatureDuration(presignTtl)
                .getObjectRequest(getObjectRequest)
                .build();
        PresignedGetObjectRequest presigned = s3Presigner.presignGetObject(presignRequest);
        return new PresignedAudioUrl(presigned.url().toString(), presigned.expiration());
    }

    @Override
    public void close() {
        try {
            s3Presigner.close();
        } catch (RuntimeException ex) {
            log.warn("Error closing S3Presigner: {}", ex.getMessage());
        }
        try {
            s3Client.close();
        } catch (RuntimeException ex) {
            log.warn("Error closing S3Client: {}", ex.getMessage());
        }
    }
}
