package com.mycom.services;

import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.mycom.process.wlanUserData;
import com.mycom.utils.EmailConfig;

/**
 * Email service that gracefully handles dependency and configuration issues.
 * Will not crash the application if email services are unavailable.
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
                tempConfig.getSmtpPort() > 0 && tempConfig.getSmtpPort() <= 65535) {
                
                isConfigured = true;
                logger.info("Email configuration valid with SMTP server {}:{}", 
                    tempConfig.getSmtpHost(), tempConfig.getSmtpPort());
                
            } else {
                if (StringUtils.isBlank(tempConfig.getSmtpHost())) {
                    logger.warn("Email configuration missing SMTP host");
                }
                if (tempConfig.getSmtpPort() <= 0 || tempConfig.getSmtpPort() > 65535) {
                    logger.warn("Invalid SMTP port number: {}", tempConfig.getSmtpPort());
                }
                logger.warn("Email configuration missing required values");
            }
        } catch (Exception e) {
            logger.error("Failed to initialize email configuration: {}", e.getMessage());
            tempConfig = null;
        }
        
        this.config = tempConfig;
        logger.info("Email service initialized, configured: {}", isConfigured);
    }
    
    /**
     * Check if the email service is properly configured
     */
    public boolean isReady() {
        return isConfigured && config != null;
    }

    /**
     * Send an email notification for a WLAN user
     * Only logs the email content for now to avoid dependency issues
     * 
     * @param wlanUser The user to send notification about
     * @return true if email content was successfully logged as a simulation, false otherwise
     */
    public boolean sendEmail(wlanUserData wlanUser) {
        // Check if the service is ready
        if (!isReady()) {
            logger.warn("Email service not configured - skipping email for user: {}", 
                wlanUser != null ? wlanUser.getSrcUser() : "unknown");
            return false;
        }
        
        if (wlanUser == null) {
            logger.error("Cannot send email for null user");
            return false;
        }
        
        String to = wlanUser.getEmailAddress();
        if (StringUtils.isBlank(to)) {
            logger.error("No email address found for user: {}", wlanUser.getSrcUser());
            return false;
        }

        String subject = "Incident Report for User: " + wlanUser.getSrcUser();
        String content = createEmailContent(wlanUser);

        try {
            // Instead of actually sending the email, just log it
            // This avoids the Jakarta Mail dependency issues
            logger.info("SIMULATED EMAIL TO: {} | SUBJECT: {}", to, subject);
            logger.info("EMAIL CONTENT:\n{}", content);
            
            // For logging/debugging purposes, show what SMTP settings would be used
            logger.debug("Would use SMTP server: {}:{} with auth: {}", 
                config.getSmtpHost(), 
                config.getSmtpPort(),
                !StringUtils.isBlank(config.getUsername()) && !StringUtils.isBlank(config.getPassword()));
            
            return true;
        } catch (Exception e) {
            logger.error("Failed to process email for {}: {}", to, e.getMessage());
            return false;
        }
    }

    /**
     * Create the email content for a WLAN user
     */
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