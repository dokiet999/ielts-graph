package com.ielts.backend.service.storage;

import java.time.Instant;

public record PresignedAudioUrl(String url, Instant expiresAt) {
}
