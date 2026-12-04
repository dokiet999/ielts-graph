package com.ielts.backend.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "app.conversation")
@Getter
@Setter
public class ConversationConfig {

    private Lock lock = new Lock();
    private Ticket ticket = new Ticket();
    private Speech speech = new Speech();
    private Llm llm = new Llm();

    @Getter
    @Setter
    public static class Lock {
        private String mode = "memory";
        private int ttlSeconds = 60;
        private int heartbeatSeconds = 20;
    }

    @Getter
    @Setter
    public static class Ticket {
        private int ttlSeconds = 30;
    }

    @Getter
    @Setter
    public static class Speech {
        private String turnUrl = "http://127.0.0.1:8000/transcribe-turn";
        private String ttsUrl = "http://127.0.0.1:8000/synthesize";
        private boolean ttsEnabled = true;
        private int timeoutSeconds = 30;
        private boolean fake = false;
    }

    @Getter
    @Setter
    public static class Llm {
        private String streamingModel = "gemini-3.5-flash-lite";
        private boolean fake = false;
    }
}
