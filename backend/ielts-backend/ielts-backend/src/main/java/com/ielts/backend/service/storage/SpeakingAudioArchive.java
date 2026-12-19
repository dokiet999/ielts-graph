package com.ielts.backend.service.storage;

import java.nio.file.Path;
import java.util.Locale;
import java.util.UUID;

/**
 * Abstraction for archiving Final Test Speaking audio files in object storage (Cloudflare R2).
 */
public interface SpeakingAudioArchive {

    boolean isEnabled();

    void upload(String objectKey, Path localFile, String contentType);

    void download(String objectKey, Path targetFile);

    PresignedAudioUrl presignGet(String objectKey);

    static String buildFinalTestKey(UUID exerciseId, UUID userId, UUID submissionId, String extension) {
        String cleanExt = "webm";
        if (extension != null) {
            String trimmed = extension.trim().toLowerCase(Locale.ROOT);
            while (trimmed.startsWith(".")) {
                trimmed = trimmed.substring(1);
            }
            if (!trimmed.isEmpty()) {
                cleanExt = trimmed;
            }
        }
        return "final-tests/" + exerciseId + "/" + userId + "/" + submissionId + "." + cleanExt;
    }
}
