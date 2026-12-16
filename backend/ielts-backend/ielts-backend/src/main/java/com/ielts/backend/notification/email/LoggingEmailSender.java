package com.ielts.backend.notification.email;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@ConditionalOnProperty(name = "app.mail.enabled", havingValue = "false", matchIfMissing = true)
public class LoggingEmailSender implements EmailSender {

    @Override
    public void sendHtml(String to, String subject, String htmlBody) {
        log.info("[MAIL-LOG-ONLY] to={} | subject='{}' | bodyLength={}",
                to, subject, htmlBody != null ? htmlBody.length() : 0);
    }
}
