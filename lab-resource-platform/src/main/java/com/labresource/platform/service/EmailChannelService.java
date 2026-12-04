package com.labresource.platform.service;

import com.labresource.platform.entity.Notification;
import com.labresource.platform.entity.User;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailChannelService {

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final NotificationLinkResolver linkResolver;
    private final String mailHost;
    private final String mailFrom;
    private final String frontendBaseUrl;

    public EmailChannelService(
            ObjectProvider<JavaMailSender> mailSenderProvider,
            NotificationLinkResolver linkResolver,
            @Value("${spring.mail.host:}") String mailHost,
            @Value("${spring.mail.from:no-reply@labresource.local}") String mailFrom,
            @Value("${app.frontend.base-url:http://localhost:5173}") String frontendBaseUrl) {
        this.mailSenderProvider = mailSenderProvider;
        this.linkResolver = linkResolver;
        this.mailHost = mailHost;
        this.mailFrom = mailFrom;
        this.frontendBaseUrl = frontendBaseUrl;
    }

    public record EmailDispatchResult(boolean sent, String detail) {
    }

    public EmailDispatchResult sendNotificationEmail(Notification notification, User recipient) {
        if (recipient == null || recipient.getEmail() == null || recipient.getEmail().isBlank()) {
            return new EmailDispatchResult(false, "Recipient email address is missing");
        }

        if (mailHost == null || mailHost.isBlank()) {
            return new EmailDispatchResult(false, "Email SMTP host is not configured (MAIL_HOST)");
        }

        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null) {
            return new EmailDispatchResult(false, "JavaMailSender bean is unavailable");
        }

        try {
            String normalizedBase = frontendBaseUrl.endsWith("/")
                    ? frontendBaseUrl.substring(0, frontendBaseUrl.length() - 1)
                    : frontendBaseUrl;
            String link = normalizedBase + linkResolver.resolveRelativePath(notification);

            SimpleMailMessage mailMessage = new SimpleMailMessage();
            mailMessage.setFrom(mailFrom);
            mailMessage.setTo(recipient.getEmail().trim());
            mailMessage.setSubject("[LabResource] " + notification.getTitle());
            mailMessage.setText(
                    notification.getTitle() + "\n\n"
                    + notification.getMessage() + "\n\n"
                    + "Open in LabResource: " + link + "\n"
            );

            mailSender.send(mailMessage);
            return new EmailDispatchResult(true, null);
        } catch (Exception ex) {
            String reason = ex.getMessage() != null && !ex.getMessage().isBlank()
                    ? ex.getMessage()
                    : ex.getClass().getSimpleName();
            return new EmailDispatchResult(false, truncate(reason));
        }
    }

    private String truncate(String value) {
        if (value == null) {
            return null;
        }
        return value.length() > 950 ? value.substring(0, 950) : value;
    }
}
