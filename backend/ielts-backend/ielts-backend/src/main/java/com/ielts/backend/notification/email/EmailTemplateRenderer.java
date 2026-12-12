package com.ielts.backend.notification.email;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import java.util.Locale;
import java.util.Map;

@Component
public class EmailTemplateRenderer {

    private final TemplateEngine templateEngine;
    private final String frontendBaseUrl;

    public EmailTemplateRenderer(TemplateEngine templateEngine,
                                 @Value("${app.mail.frontend-base-url:http://localhost:5173}") String frontendBaseUrl) {
        this.templateEngine = templateEngine;
        this.frontendBaseUrl = trimTrailingSlash(frontendBaseUrl);
    }

    public String render(String templateName, Map<String, Object> payload) {
        Context context = new Context(Locale.forLanguageTag("vi-VN"));
        if (payload != null) {
            payload.forEach(context::setVariable);
        }
        context.setVariable("frontendBaseUrl", frontendBaseUrl);
        if (payload != null && payload.get("actionPath") instanceof String path && !path.isBlank()) {
            String normalized = path.startsWith("/") ? path : "/" + path;
            context.setVariable("actionUrl", frontendBaseUrl + normalized);
        }
        return templateEngine.process("email/" + templateName, context);
    }

    private static String trimTrailingSlash(String url) {
        if (url == null) {
            return "";
        }
        String trimmed = url.trim();
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed;
    }
}
