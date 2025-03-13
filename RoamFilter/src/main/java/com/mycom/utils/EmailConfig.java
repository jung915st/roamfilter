package com.mycom.utils;

import java.io.File;

import org.apache.commons.configuration2.Configuration;
import org.apache.commons.configuration2.PropertiesConfiguration;
import org.apache.commons.configuration2.builder.FileBasedConfigurationBuilder;
import org.apache.commons.configuration2.builder.fluent.Parameters;
import org.apache.commons.configuration2.convert.DefaultListDelimiterHandler;
import org.apache.commons.configuration2.ex.ConfigurationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class EmailConfig {
    private static final Logger logger = LoggerFactory.getLogger(EmailConfig.class);
    
    private String smtpHost;
    private int smtpPort;
    private String senderEmail;
    private String senderName;
    private String emailDomain;
    private boolean enableSsl;
    private boolean enableAuth;
    private String username;
    private String password;
    private String emailSubjectPrefix;
    private boolean emailEnabled;
    
    public EmailConfig(String configFile) {
        loadConfig(configFile);
    }
    
    private void loadConfig(String configFile) {
        try {
            File propertiesFile = new File("/opt/settings/".concat(configFile));
            if (!propertiesFile.exists()) {
                propertiesFile = new File(configFile);
                if (!propertiesFile.exists()) {
                    logger.warn("Email configuration file not found: {}", configFile);
                    setDefaultValues();
                    return;
                }
            }
            
            Parameters parameters = new Parameters();
            FileBasedConfigurationBuilder<PropertiesConfiguration> builder =
                    new FileBasedConfigurationBuilder<>(PropertiesConfiguration.class)
                            .configure(parameters.fileBased()
                                    .setListDelimiterHandler(new DefaultListDelimiterHandler(','))
                                    .setFile(propertiesFile));
            
            Configuration config = builder.getConfiguration();
            
            this.smtpHost = config.getString("smtp.host", "localhost");
            this.smtpPort = config.getInt("smtp.port", 25);
            this.senderEmail = config.getString("email.sender", "noreply@localhost");
            this.senderName = config.getString("email.sender.name", "RoamFilter Notification");
            //this.emailDomain = config.getString("email.domain", "tc.edu.tw");
            this.emailDomain = config.getString("email.domain", "localhost");
            this.enableSsl = config.getBoolean("smtp.ssl", false);
            this.enableAuth = config.getBoolean("smtp.auth", false);
            this.username = config.getString("smtp.username", "");
            this.password = config.getString("smtp.password", "");
            this.emailSubjectPrefix = config.getString("email.subject.prefix", "[RoamFilter] ");
            this.emailEnabled = config.getBoolean("email.enabled", true);
            
            logger.info("Email configuration loaded successfully from {}", propertiesFile.getAbsolutePath());
            
        } catch (ConfigurationException e) {
            logger.error("Error loading email configuration: {}", e.getMessage());
            setDefaultValues();
        }
    }
    
    private void setDefaultValues() {
        this.smtpHost = "localhost";
        this.smtpPort = 25;
        this.senderEmail = "noreply@localhost";
        this.senderName = "RoamFilter Notification";
        //this.emailDomain = "tc.edu.tw";
        this.emailDomain = "localhost";
        this.enableSsl = false;
        this.enableAuth = false;
        //this.username = "";
        this.username = "root";
        //this.password = "";
        this.password = "abc";
        this.emailSubjectPrefix = "[RoamFilter] ";
        this.emailEnabled = true;
        
        logger.info("Using default email configuration");
    }
    
    public String getSmtpHost() {
        return smtpHost;
    }
    
    public int getSmtpPort() {
        return smtpPort;
    }
    
    public String getSenderEmail() {
        return senderEmail;
    }
    
    public String getSenderName() {
        return senderName;
    }
    
    public String getEmailDomain() {
        return emailDomain;
    }
    
    public boolean isEnableSsl() {
        return enableSsl;
    }
    
    public boolean isEnableAuth() {
        return enableAuth;
    }
    
    public String getUsername() {
        return username;
    }
    
    public String getPassword() {
        return password;
    }
    
    public String getEmailSubjectPrefix() {
        return emailSubjectPrefix;
    }
    
    public boolean isEmailEnabled() {
        return emailEnabled;
    }
} 