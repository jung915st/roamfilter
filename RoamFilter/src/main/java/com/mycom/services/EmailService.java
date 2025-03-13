package com.mycom.services;

import java.util.Date;
import java.util.Properties;

import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.mycom.process.wlanUserData;
import com.mycom.utils.EmailConfig;

import jakarta.mail.Authenticator;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.PasswordAuthentication;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;

public class EmailService {
    private static final Logger logger = LoggerFactory.getLogger(EmailService.class);
    private final EmailConfig config;

    public EmailService(String configFile) {
        this.config = new EmailConfig(configFile);
    }

    // New method to send email using local SMTP server
    public boolean sendEmail(wlanUserData wlanUser) {
        String to = wlanUser.getEmailAddress();
        if (StringUtils.isEmpty(to)) {
            logger.error("No email address found for user: {}", wlanUser.getSrcUser());
            return false;
        }

        String subject = "Incident Report for User: " + wlanUser.getSrcUser();
        String content = createEmailContent(wlanUser);

        try {
            Properties props = new Properties();
            props.put("mail.smtp.host", config.getSmtpHost());
            props.put("mail.smtp.port", config.getSmtpPort());
            props.put("mail.smtp.auth", "true");

            Session session = Session.getInstance(props, new Authenticator() {
                @Override
                protected PasswordAuthentication getPasswordAuthentication() {
                    return new PasswordAuthentication(config.getUsername(), config.getPassword());
                }
            });

            Message message = new MimeMessage(session);
            message.setFrom(new InternetAddress(config.getSenderEmail()));
            message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(to));
            message.setSubject(subject);
            message.setSentDate(new Date());
            message.setText(content);

            Transport.send(message);
            logger.info("Email sent successfully to {}", to);
            return true;
        } catch (MessagingException e) {
            logger.error("Failed to send email to {}: {}", to, e.getMessage());
            return false;
        }
    }

    private String createEmailContent(wlanUserData wlanUser) {
        StringBuilder content = new StringBuilder();
        content.append("User Information:\n");
        content.append("Username: ").append(wlanUser.getSrcUser()).append("\n");
        content.append("WLAN User: ").append(wlanUser.getWlanUser()).append("\n\n");
        content.append("Incident Events:\n");
        for (String event : wlanUser.getFormattedEventTimeList()) {
            content.append(event).append("\n");
        }
        return content.toString();
    }
} 