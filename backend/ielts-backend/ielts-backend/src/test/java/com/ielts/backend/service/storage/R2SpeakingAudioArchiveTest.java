package com.ielts.backend.service.storage;

import com.ielts.backend.config.R2StorageConfig;
import com.ielts.backend.config.R2StorageProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.http.AbortableInputStream;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class R2SpeakingAudioArchiveTest {

    @Test
    void buildFinalTestKey_formatsAndNormalizesExtension() {
        UUID exerciseId = UUID.fromString("11111111-1111-1111-1111-111111111111");
        UUID userId = UUID.fromString("22222222-2222-2222-2222-222222222222");
        UUID submissionId = UUID.fromString("33333333-3333-3333-3333-333333333333");

        assertThat(SpeakingAudioArchive.buildFinalTestKey(exerciseId, userId, submissionId, ".MP3 "))
                .isEqualTo("final-tests/" + exerciseId + "/" + userId + "/" + submissionId + ".mp3");
        assertThat(SpeakingAudioArchive.buildFinalTestKey(exerciseId, userId, submissionId, "  "))
                .isEqualTo("final-tests/" + exerciseId + "/" + userId + "/" + submissionId + ".webm");
        assertThat(SpeakingAudioArchive.buildFinalTestKey(exerciseId, userId, submissionId, null))
                .isEqualTo("final-tests/" + exerciseId + "/" + userId + "/" + submissionId + ".webm");
    }

    @Test
    void r2StorageProperties_resolvesEndpointAndValidatesRequiredFields() {
        R2StorageProperties props = new R2StorageProperties();
        props.setEnabled(true);
        assertThatThrownBy(props::validateRequired)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("endpoint");

        props.setAccountId("test-acc");
        assertThat(props.resolvedEndpoint()).isEqualTo("https://test-acc.r2.cloudflarestorage.com");

        props.setEndpoint("https://custom.r2.example");
        assertThat(props.resolvedEndpoint()).isEqualTo("https://custom.r2.example");

        assertThatThrownBy(props::validateRequired)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("access-key-id");

        props.setAccessKeyId("ak");
        assertThatThrownBy(props::validateRequired)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("secret-access-key");

        props.setSecretAccessKey("sk");
        assertThatThrownBy(props::validateRequired)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("bucket");

        props.setBucket("ielts-audio");
        props.setPresignTtl(Duration.ZERO);
        assertThatThrownBy(props::validateRequired)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("presign-ttl");

        props.setPresignTtl(Duration.ofMinutes(15));
        props.validateRequired();
    }

    @Test
    void r2StorageConfig_returnsDisabledOrEnabledArchiveAndPresignsOffline() {
        R2StorageConfig config = new R2StorageConfig();

        R2StorageProperties disabledProps = new R2StorageProperties();
        disabledProps.setEnabled(false);
        SpeakingAudioArchive disabled = config.speakingAudioArchive(disabledProps);
        assertThat(disabled).isInstanceOf(DisabledSpeakingAudioArchive.class);
        assertThat(disabled.isEnabled()).isFalse();
        assertThatThrownBy(() -> disabled.presignGet("final-tests/a.webm"))
                .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> disabled.upload("final-tests/a.webm", Path.of("a.webm"), "audio/webm"))
                .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> disabled.download("final-tests/a.webm", Path.of("a.webm")))
                .isInstanceOf(UnsupportedOperationException.class);

        R2StorageProperties enabledProps = new R2StorageProperties();
        enabledProps.setEnabled(true);
        enabledProps.setAccountId("test-acc");
        enabledProps.setAccessKeyId("test-access-key");
        enabledProps.setSecretAccessKey("test-secret-key");
        enabledProps.setBucket("ielts-audio");
        enabledProps.setPresignTtl(Duration.ofMinutes(15));

        SpeakingAudioArchive enabled = config.speakingAudioArchive(enabledProps);
        assertThat(enabled).isInstanceOf(R2SpeakingAudioArchive.class);
        assertThat(enabled.isEnabled()).isTrue();
        try (R2SpeakingAudioArchive archive = (R2SpeakingAudioArchive) enabled) {
            PresignedAudioUrl presigned = archive.presignGet("final-tests/ex/u/sub.webm");
            assertThat(presigned.url())
                    .startsWith("https://test-acc.r2.cloudflarestorage.com/ielts-audio/final-tests/ex/u/sub.webm")
                    .contains("X-Amz-Signature=");
            assertThat(presigned.expiresAt()).isAfter(Instant.now());
        }
    }

    @Test
    void r2SpeakingAudioArchive_uploadsAndDownloadsOverwritingExistingFile(@TempDir Path tempDir) throws Exception {
        S3Client s3Client = mock(S3Client.class);
        S3Presigner s3Presigner = mock(S3Presigner.class);
        R2SpeakingAudioArchive archive = new R2SpeakingAudioArchive(
                s3Client, s3Presigner, "ielts-audio", Duration.ofMinutes(15));

        Path uploadFile = tempDir.resolve("sample.webm");
        Files.writeString(uploadFile, "fake-audio-bytes", StandardCharsets.UTF_8);

        archive.upload("final-tests/1/2/3.webm", uploadFile, "audio/webm");

        ArgumentCaptor<PutObjectRequest> putCaptor = ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(s3Client).putObject(putCaptor.capture(), any(RequestBody.class));
        assertThat(putCaptor.getValue().bucket()).isEqualTo("ielts-audio");
        assertThat(putCaptor.getValue().key()).isEqualTo("final-tests/1/2/3.webm");
        assertThat(putCaptor.getValue().contentType()).isEqualTo("audio/webm");

        Path targetFile = tempDir.resolve("nested/restored.webm");
        Files.createDirectories(targetFile.getParent());
        Files.writeString(targetFile, "old-content", StandardCharsets.UTF_8);

        byte[] downloadedBytes = "new-r2-audio".getBytes(StandardCharsets.UTF_8);
        ResponseInputStream<GetObjectResponse> responseStream = new ResponseInputStream<>(
                GetObjectResponse.builder().build(),
                AbortableInputStream.create(new ByteArrayInputStream(downloadedBytes)));
        when(s3Client.getObject(any(GetObjectRequest.class))).thenReturn(responseStream);

        archive.download("final-tests/1/2/3.webm", targetFile);

        assertThat(Files.readString(targetFile, StandardCharsets.UTF_8)).isEqualTo("new-r2-audio");
        ArgumentCaptor<GetObjectRequest> getCaptor = ArgumentCaptor.forClass(GetObjectRequest.class);
        verify(s3Client).getObject(getCaptor.capture());
        assertThat(getCaptor.getValue().bucket()).isEqualTo("ielts-audio");
        assertThat(getCaptor.getValue().key()).isEqualTo("final-tests/1/2/3.webm");
    }
}
