package com.example.blogai.mail;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sesv2.SesV2Client;
import software.amazon.awssdk.services.sesv2.model.Body;
import software.amazon.awssdk.services.sesv2.model.Content;
import software.amazon.awssdk.services.sesv2.model.Destination;
import software.amazon.awssdk.services.sesv2.model.EmailContent;
import software.amazon.awssdk.services.sesv2.model.Message;
import software.amazon.awssdk.services.sesv2.model.SendEmailRequest;

/**
 * Amazon SES (v2 API). Credentials come from the default AWS chain, i.e. the EC2 instance role,
 * which needs {@code ses:SendEmail} on the verified sender identity ({@code MAIL_FROM}).
 */
@Component
@ConditionalOnProperty(name = "app.mail.provider", havingValue = "ses")
public class SesMailSender implements MailSender {

    private final SesV2Client ses;
    private final String from;

    public SesMailSender(@Value("${app.mail.ses-region:${storage.s3.region:ap-southeast-1}}") String region,
                         @Value("${app.mail.from}") String from) {
        this.ses = SesV2Client.builder().region(Region.of(region)).build();
        this.from = from;
    }

    @Override
    public void send(String to, String subject, String textBody, String htmlBody) {
        ses.sendEmail(SendEmailRequest.builder()
                .fromEmailAddress(from)
                .destination(Destination.builder().toAddresses(to).build())
                .content(EmailContent.builder().simple(Message.builder()
                        .subject(Content.builder().data(subject).charset("UTF-8").build())
                        .body(Body.builder()
                                .text(Content.builder().data(textBody).charset("UTF-8").build())
                                .html(Content.builder().data(htmlBody).charset("UTF-8").build())
                                .build())
                        .build()).build())
                .build());
    }
}
