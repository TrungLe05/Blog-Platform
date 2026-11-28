package com.example.blogai.mail;

/** Sends transactional email. {@code app.mail.provider} picks the implementation: {@code log} (default) or {@code ses}. */
public interface MailSender {
    void send(String to, String subject, String textBody, String htmlBody);
}
