package com.example.blogai.mail;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Dev and tests: writes the email to the log instead of sending it (open the link from there). */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.mail.provider", havingValue = "log", matchIfMissing = true)
public class LoggingMailSender implements MailSender {
    @Override
    public void send(String to, String subject, String textBody, String htmlBody) {
        log.info("[mail] to={} subject=\"{}\"\n{}", to, subject, textBody);
    }
}
