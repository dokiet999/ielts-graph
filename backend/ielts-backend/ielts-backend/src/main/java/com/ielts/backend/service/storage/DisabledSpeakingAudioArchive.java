package com.ielts.backend.service.storage;

import java.nio.file.Path;

/**
 * No-op archive used when Cloudflare R2 storage is disabled ({@code app.storage.r2.enabled=false}).
 */
public class DisabledSpeakingAudioArchive implements SpeakingAudioArchive {

    private static final String DISABLED_MESSAGE = "Speaking audio R2 archive is disabled";

    @Override
    public boolean isEnabled() {
        return false;
    }

    @Override
    public void upload(String objectKey, Path localFile, String contentType) {
        throw new UnsupportedOperationException(DISABLED_MESSAGE);
    }

    @Override
    public void download(String objectKey, Path targetFile) {
        throw new UnsupportedOperationException(DISABLED_MESSAGE);
    }

    @Override
    public PresignedAudioUrl presignGet(String objectKey) {
        throw new UnsupportedOperationException(DISABLED_MESSAGE);
    }
}
