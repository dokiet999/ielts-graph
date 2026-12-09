package com.ielts.backend.notification.email;

import com.ielts.backend.entity.Users;
import com.ielts.backend.notification.entity.EmailOutbox;
import com.ielts.backend.notification.enums.EmailStatus;
import com.ielts.backend.notification.repository.EmailOutboxRepository;
import com.ielts.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailOutboxService {

    private static final int MAX_SUBJECT_LENGTH = 255;
    private static final int MAX_DEDUP_LENGTH = 200;

    private final EmailOutboxRepository emailOutboxRepository;
    private final UserRepository userRepository;

    @Transactional
    public boolean enqueue(UUID recipientId,
                           String toEmail,
                           String template,
                           String subject,
                           Map<String, Object> payload,
                           String dedupKey) {
        if (toEmail == null || toEmail.isBlank() || template == null || template.isBlank()
                || subject == null || subject.isBlank()) {
            return false;
        }
        String normalizedDedup = dedupKey != null && !dedupKey.isBlank()
                ? truncate(dedupKey.trim(), MAX_DEDUP_LENGTH)
                : null;
        if (normalizedDedup != null && emailOutboxRepository.existsByDedupKey(normalizedDedup)) {
            log.debug("Skipping duplicate email outbox entry dedupKey={}", normalizedDedup);
            return false;
        }

        Map<String, Object> safePayload = payload != null ? new LinkedHashMap<>(payload) : new LinkedHashMap<>();
        EmailOutbox entry = EmailOutbox.builder()
                .recipientId(recipientId)
                .toEmail(toEmail.trim())
                .template(template.trim())
                .subject(truncate(subject.trim(), MAX_SUBJECT_LENGTH))
                .payload(safePayload)
                .status(EmailStatus.PENDING)
                .attempts(0)
                .nextAttemptAt(LocalDateTime.now())
                .dedupKey(normalizedDedup)
                .build();
        emailOutboxRepository.save(entry);
        return true;
    }

    @Transactional
    public boolean enqueueForUser(Users user,
                                  String template,
                                  String subject,
                                  Map<String, Object> payload,
                                  String dedupKey) {
        if (user == null || user.getEmail() == null || user.getEmail().isBlank()) {
            return false;
        }
        Map<String, Object> enriched = new LinkedHashMap<>();
        if (payload != null) {
            enriched.putAll(payload);
        }
        enriched.putIfAbsent("recipientName",
                user.getFullName() != null && !user.getFullName().isBlank() ? user.getFullName() : user.getUsername());
        return enqueue(user.getId(), user.getEmail(), template, subject, enriched, dedupKey);
    }

    @Transactional
    public boolean enqueueForUserId(UUID userId,
                                    String template,
                                    String subject,
                                    Map<String, Object> payload,
                                    String dedupKey) {
        if (userId == null) {
            return false;
        }
        return userRepository.findById(userId)
                .map(user -> enqueueForUser(user, template, subject, payload, dedupKey))
                .orElse(false);
    }

    private static String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength - 1) + "…";
    }
}
