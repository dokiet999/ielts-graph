package com.ielts.backend.notification.email;

public interface EmailSender {

    void sendHtml(String to, String subject, String htmlBody) throws Exception;
}
