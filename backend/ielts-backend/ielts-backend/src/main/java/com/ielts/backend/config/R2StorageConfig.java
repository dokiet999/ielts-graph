package com.ielts.backend.config;

import com.ielts.backend.service.storage.DisabledSpeakingAudioArchive;
import com.ielts.backend.service.storage.R2SpeakingAudioArchive;
import com.ielts.backend.service.storage.SpeakingAudioArchive;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.checksums.RequestChecksumCalculation;
import software.amazon.awssdk.core.checksums.ResponseChecksumValidation;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.net.URI;

@Slf4j
@Configuration
@EnableConfigurationProperties(R2StorageProperties.class)
public class R2StorageConfig {

    @Bean
    public SpeakingAudioArchive speakingAudioArchive(R2StorageProperties props) {
        if (!props.isEnabled()) {
            log.info("Cloudflare R2 speaking audio archive is disabled (app.storage.r2.enabled=false)");
            return new DisabledSpeakingAudioArchive();
        }

        props.validateRequired();
        URI endpoint = URI.create(props.resolvedEndpoint());
        StaticCredentialsProvider credentials = StaticCredentialsProvider.create(
                AwsBasicCredentials.create(props.getAccessKeyId().trim(), props.getSecretAccessKey().trim()));

        S3Client s3Client = S3Client.builder()
                .endpointOverride(endpoint)
                .region(Region.of("auto"))
                .credentialsProvider(credentials)
                .serviceConfiguration(S3Configuration.builder()
                        .pathStyleAccessEnabled(true)
                        .chunkedEncodingEnabled(false)
                        .build())
                .requestChecksumCalculation(RequestChecksumCalculation.WHEN_REQUIRED)
                .responseChecksumValidation(ResponseChecksumValidation.WHEN_REQUIRED)
                .build();

        S3Presigner s3Presigner = S3Presigner.builder()
                .endpointOverride(endpoint)
                .region(Region.of("auto"))
                .credentialsProvider(credentials)
                .serviceConfiguration(S3Configuration.builder()
                        .pathStyleAccessEnabled(true)
                        .build())
                .build();

        log.info("Cloudflare R2 speaking audio archive enabled (bucket={}, endpoint={}, presignTtl={})",
                props.getBucket().trim(), endpoint, props.getPresignTtl());
        return new R2SpeakingAudioArchive(s3Client, s3Presigner, props.getBucket().trim(), props.getPresignTtl());
    }
}
