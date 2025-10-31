package com.mycom.services;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Properties;
import java.util.stream.Collectors;

import org.apache.commons.lang3.StringUtils;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.mycom.process.wlanUserData;
import com.mycom.utils.EmailConfig;
import com.mycom.utils.eduoid;
import com.mycom.utils.utils;

import jakarta.mail.Authenticator;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.PasswordAuthentication;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;

/**
 * Email service that handles sending notifications.
 */
public class EmailService {
    private static final Logger logger = LoggerFactory.getLogger(EmailService.class);
    private final EmailConfig config;
    private boolean isConfigured = false;
    
    public EmailService(String configFile) {
        logger.info("Initializing EmailService with config file: {}", configFile);
        
        EmailConfig tempConfig = null;
        try {
            tempConfig = new EmailConfig(configFile);
            
            // Simple validation of configuration
            if (tempConfig != null && 
                !StringUtils.isBlank(tempConfig.getSmtpHost()) && 
                tempConfig.getSmtpPort() > 0 && tempConfig.getSmtpPort() <= 65535 &&
                !StringUtils.isBlank(tempConfig.getFromAddress())) {
                
                isConfigured = true;
                logger.info("Email configuration loaded: Server={}:{}, Auth={}, From={}",
                    tempConfig.getSmtpHost(), tempConfig.getSmtpPort(),
                    tempConfig.isAuthEnabled(), tempConfig.getFromAddress());
                
            } else {
                logConfigurationError(tempConfig);
                isConfigured = false;
            }
        } catch (Exception e) {
            logger.error("Failed to initialize email configuration from {}: {}", configFile, e.getMessage());
            tempConfig = null;
            isConfigured = false;
        }
        
        this.config = tempConfig;
        logger.info("Email service initialized, configured: {}", isConfigured);
    }
    
    private void logConfigurationError(EmailConfig cfg) {
        if (cfg == null) {
             logger.warn("Email configuration file could not be loaded.");
             return;
        }
        if (StringUtils.isBlank(cfg.getSmtpHost())) {
            logger.warn("Email configuration missing required value: smtp.host");
        }
        if (cfg.getSmtpPort() <= 0 || cfg.getSmtpPort() > 65535) {
            logger.warn("Email configuration has invalid port: smtp.port={}", cfg.getSmtpPort());
        }
        if (StringUtils.isBlank(cfg.getFromAddress())) {
             logger.warn("Email configuration missing required value: mail.from");
        }
    }

    /**
     * Check if the email service is properly configured and ready to send.
     */
    public boolean isReady() {
        return isConfigured && config != null;
    }

    /**
     * Send an email notification based on wlanUserData.
     * Determines recipient and uses Jakarta Mail for actual sending.
     *
     * @param wlanUser The user data including userInfo JSON.
     * @return EmailResult containing success status and recipient information
     */
    public EmailResult sendEmail(wlanUserData wlanUser) {
        if (!isReady()) {
            logger.warn("Email service not configured or not ready. Skipping email.");
            return new EmailResult(false, "Email service not configured");
        }

        String recipientAddress;
        boolean sentToUser = false; // Track if sent to user account or admin
        
        if (wlanUser != null && !StringUtils.isBlank(wlanUser.getSrcUser()) && !StringUtils.isBlank(wlanUser.getSrcUserInfo())) {
            try {
                JSONObject srcInfo = new JSONObject(wlanUser.getSrcUserInfo());
                String truename = srcInfo.optString("truename", "").trim();
                if (!truename.isEmpty()) {
                    recipientAddress = wlanUser.getSrcUser() + "@tc.edu.tw";
                    sentToUser = true;
                    logger.info("Found truename for user {}, setting recipient to {}", wlanUser.getSrcUser(), recipientAddress);
                } else {
                    recipientAddress = "nc.net@tc.edu.tw";
                    sentToUser = false;
                    logger.info("No truename found for user {}. Sending email to default admin: {}", wlanUser.getSrcUser(), recipientAddress);
                }
            } catch (Exception e) {
                recipientAddress = "nc.net@tc.edu.tw";
                sentToUser = false;
                logger.warn("Failed to parse srcUserInfo JSON for user {}: {}. Sending email to default admin: {}", wlanUser.getSrcUser(), e.getMessage(), recipientAddress);
            }
        } else {
            recipientAddress = "nc.net@tc.edu.tw";
            sentToUser = false;
            if (wlanUser == null || StringUtils.isBlank(wlanUser.getSrcUser())) {
                logger.warn("Cannot determine user-specific recipient because wlanUser data is null or missing srcUser. Sending email to default admin: {}", recipientAddress);
            } else {
                logger.info("No user info available for user {}. Sending email to default admin: {}", wlanUser.getSrcUser(), recipientAddress);
            }
        }

        String subject = "🔒 WLAN Security Incident Report - " + wlanUser.getSrcUser();
        String htmlContent = createHtmlEmailContent(wlanUser);
        String plainTextContent = createEmailContent(wlanUser); // Fallback

        // --- Jakarta Mail Sending Logic ---
        Properties props = new Properties();
        props.put("mail.smtp.host", config.getSmtpHost());
        props.put("mail.smtp.port", String.valueOf(config.getSmtpPort()));

        // Authentication
        Authenticator authenticator = null;
        if (config.isAuthEnabled()) {
            props.put("mail.smtp.auth", "true");
            if (config.isStartTlsEnabled()) {
                props.put("mail.smtp.starttls.enable", "true");
            }
            // If using direct SSL connection (usually port 465)
            // if (config.isSslEnabled()) {
            //     props.put("mail.smtp.socketFactory.port", String.valueOf(config.getSmtpPort()));
            //     props.put("mail.smtp.socketFactory.class", "javax.net.ssl.SSLSocketFactory"); 
            // }

            final String username = config.getUsername();
            final String password = config.getPassword();
            if (StringUtils.isBlank(username) || StringUtils.isBlank(password)) {
                 logger.error("SMTP Auth is enabled but username or password is missing in config.");
                 return new EmailResult(false, "SMTP username or password missing in configuration");
            }
            authenticator = new Authenticator() {
                @Override
                protected PasswordAuthentication getPasswordAuthentication() {
                    return new PasswordAuthentication(username, password);
                }
            };
        } else {
            props.put("mail.smtp.auth", "false");
        }

        Session session = Session.getInstance(props, authenticator);

        try {
            MimeMessage message = new MimeMessage(session);
            message.setFrom(new InternetAddress(config.getFromAddress()));
            message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(recipientAddress));
            message.setSubject(subject, "utf-8");

            // Send HTML email with plain text fallback
            if (htmlContent != null && !htmlContent.isEmpty()) {
                message.setContent(htmlContent, "text/html; charset=utf-8");
                logger.info("Email prepared with HTML content");
            } else {
                message.setText(plainTextContent, "utf-8");
                logger.info("Email prepared with plain text content (HTML template unavailable)");
            }

            logger.info("Attempting to send email to {} (sentToUser={}) via {}:{}...",
                recipientAddress, sentToUser, config.getSmtpHost(), config.getSmtpPort());
            Transport.send(message);
            logger.info("Email sent successfully to {} (sentToUser={})", recipientAddress, sentToUser);

            return new EmailResult(true, recipientAddress, sentToUser);

        } catch (MessagingException e) {
            logger.error("Failed to send email to {}: {}", recipientAddress, e.getMessage(), e);
            return new EmailResult(false, "SMTP error: " + e.getMessage());
        } catch (Exception e) {
             logger.error("An unexpected error occurred while sending email to {}: {}", recipientAddress, e.getMessage(), e);
             return new EmailResult(false, "Unexpected error: " + e.getMessage());
        }
    }

    /**
     * Load HTML email template from resources
     */
    private String loadEmailTemplate() {
        try (InputStream is = getClass().getClassLoader().getResourceAsStream("email-templates/incident-report.html");
             BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {

            return reader.lines().collect(Collectors.joining("\n"));

        } catch (IOException e) {
            logger.error("Failed to load email template: {}", e.getMessage(), e);
            return null;
        }
    }

    /**
     * Create HTML email content using template
     */
    private String createHtmlEmailContent(wlanUserData wlanUser) {
        String template = loadEmailTemplate();

        if (template == null) {
            // Fallback to plain text if template cannot be loaded
            logger.warn("HTML template not found, falling back to plain text email");
            return createEmailContent(wlanUser);
        }

        // Extract user info
        String userName = "Unknown User";
        String schoolInfo = "No school information available";

        if (!StringUtils.isBlank(wlanUser.getSrcUserInfo())) {
            try {
                JSONObject srcInfo = new JSONObject(wlanUser.getSrcUserInfo());
                userName = srcInfo.optString("truename", "Unknown User");
                String eduNo = srcInfo.optString("edu_no", "");

                if (!eduNo.isEmpty()) {
                    List<eduoid> schools = utils.initSchoolInfo(eduNo);
                    if (!schools.isEmpty()) {
                        eduoid school = schools.get(0);
                        schoolInfo = String.format("%s (%s)", school.getSchoolname(), school.getCounty());
                    }
                }
            } catch (Exception e) {
                logger.warn("Error parsing user info for email: {}", e.getMessage());
            }
        }

        // Build events list HTML
        StringBuilder eventsList = new StringBuilder();
        List<String> events = wlanUser.getFormattedEventTimeList();
        if (events.isEmpty()) {
            eventsList.append("<li class=\"event-item\">No specific events recorded in this timeframe.</li>");
        } else {
            for (String event : events) {
                // Split event into time and description
                String[] parts = event.split(" - ", 2);
                String time = parts.length > 0 ? parts[0] : "";
                String description = parts.length > 1 ? parts[1] : event;

                eventsList.append("<li class=\"event-item\">")
                          .append("<span class=\"event-time\">").append(escapeHtml(time)).append("</span>")
                          .append("<span class=\"event-description\">").append(escapeHtml(description)).append("</span>")
                          .append("</li>");
            }
        }

        // Get current date
        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        String reportDate = dateFormat.format(new Date());

        // Replace placeholders
        String html = template
            .replace("{{SRC_USER}}", escapeHtml(wlanUser.getSrcUser()))
            .replace("{{USER_NAME}}", escapeHtml(userName))
            .replace("{{SCHOOL_INFO}}", escapeHtml(schoolInfo))
            .replace("{{MAC_ADDRESS}}", escapeHtml(wlanUser.getMacAddress() != null ? wlanUser.getMacAddress() : "N/A"))
            .replace("{{WLAN_USER}}", escapeHtml(wlanUser.getWlanUser() != null ? wlanUser.getWlanUser() : "N/A"))
            .replace("{{EVENTS_LIST}}", eventsList.toString())
            .replace("{{REPORT_DATE}}", reportDate);

        return html;
    }

    /**
     * Escape HTML special characters
     */
    private String escapeHtml(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("&", "&amp;")
                   .replace("<", "&lt;")
                   .replace(">", "&gt;")
                   .replace("\"", "&quot;")
                   .replace("'", "&#39;");
    }

    /**
     * Create plain text email content for a WLAN user (fallback).
     */
    private String createEmailContent(wlanUserData wlanUser) {
        StringBuilder content = new StringBuilder();
        content.append("Incident Report Details:\n");
        content.append("------------------------\n");
        content.append("User Identifier: ").append(wlanUser.getSrcUser()).append("\n");
        if (!StringUtils.isBlank(wlanUser.getMacAddress())) {
            content.append("MAC Address: ").append(wlanUser.getMacAddress()).append("\n");
        }
        if (!StringUtils.isBlank(wlanUser.getWlanUser())) {
            content.append("WLAN Username (from Roaming Data): ").append(wlanUser.getWlanUser()).append("\n");
        }
        content.append("\nRecent Events (Latest First):\n");
        content.append("------------------------\n");
        if (wlanUser.getEventTimeMap().isEmpty()) {
            content.append("No specific events recorded in this timeframe.\n");
        } else {
            for (String event : wlanUser.getFormattedEventTimeList()) {
                content.append("- ").append(event).append("\n");
            }
        }
        content.append("\n------------------------\n");
        content.append("Please review this activity.\n");
        return content.toString();
    }
} 