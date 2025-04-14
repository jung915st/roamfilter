package com.mycom.utils;

import java.io.File;
import java.io.InputStream;
import java.util.Properties;

import org.apache.commons.configuration2.Configuration;
import org.apache.commons.configuration2.MapConfiguration;
import org.apache.commons.configuration2.PropertiesConfiguration;
import org.apache.commons.configuration2.builder.FileBasedConfigurationBuilder;
import org.apache.commons.configuration2.builder.fluent.Parameters;
import org.apache.commons.configuration2.convert.DefaultListDelimiterHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class EmailConfig {
    private static final Logger logger = LoggerFactory.getLogger(EmailConfig.class);
    
    private String smtpHost;
    private int smtpPort;
    private String fromAddress;
    private String senderName;
    private String emailDomain;
    private boolean enableSsl;
    private boolean enableAuth;
    private boolean enableStartTls;
    private String username;
    private String password;
    private String emailSubjectPrefix;
    private boolean emailEnabled;
    
    public EmailConfig(String configFile) {
        loadConfig(configFile);
    }
    
    private void loadConfig(String configFile) {
        try {
            InputStream input = getClass().getClassLoader().getResourceAsStream(configFile);
            if (input == null) {
                File propertiesFile = new File("/opt/settings/".concat(configFile));
                if (!propertiesFile.exists()) {
                    propertiesFile = new File(configFile);
                }
                
                if (!propertiesFile.exists()) {
                    logger.warn("Email configuration file not found in classpath or filesystem: {}", configFile);
                    setDefaultValues();
                    return;
                } else {
                    logger.info("Loading email config from filesystem: {}", propertiesFile.getAbsolutePath());
                    Parameters parameters = new Parameters();
                    FileBasedConfigurationBuilder<PropertiesConfiguration> builder =
                        new FileBasedConfigurationBuilder<>(PropertiesConfiguration.class)
                            .configure(parameters.fileBased()
                                .setListDelimiterHandler(new DefaultListDelimiterHandler(','))
                                .setFile(propertiesFile));
                    Configuration config = builder.getConfiguration();
                    loadProperties(config);
                    return;
                }
            } 
            
            logger.info("Loading email config from classpath resource: {}", configFile);
            Properties prop = new Properties();
            prop.load(input);
            input.close();
            Configuration config = new MapConfiguration(prop);
            loadProperties(config);

        } catch (Exception e) {
            logger.error("Error loading email configuration from {}: {}", configFile, e.getMessage(), e);
            setDefaultValues();
        }
    }

    private void loadProperties(Configuration config) {
        this.smtpHost = config.getString("smtp.host", "163.17.40.53");
        this.smtpPort = config.getInt("smtp.port", 25);
        this.fromAddress = config.getString("mail.from", "noreply@tc.edu.tw");
        this.senderName = config.getString("email.sender.name", "RoamFilter Notification");
        this.emailDomain = config.getString("email.domain", "tc.edu.tw");
        this.enableSsl = config.getBoolean("smtp.ssl.enable", false);
        this.enableAuth = config.getBoolean("smtp.auth", false);
        this.enableStartTls = config.get(Boolean.class, "smtp.starttls.enable", false);
        try {
            String startTlsValue = config.getString("smtp.starttls.enable");
            if (startTlsValue != null) {
                this.enableStartTls = Boolean.parseBoolean(startTlsValue.trim());
            } else {
                 this.enableStartTls = false; // Default if property is missing
            }
        } catch (Exception e) {
             logger.warn("Could not parse smtp.starttls.enable, defaulting to false: {}", e.getMessage());
             this.enableStartTls = false;
        }
        this.username = config.getString("smtp.username", "");
        this.password = config.getString("smtp.password", "");
        this.emailSubjectPrefix = config.getString("email.subject.prefix", "[Security Incident] ");
        this.emailEnabled = config.getBoolean("email.enabled", true);
        logger.info("Email configuration properties loaded.");
    }
    
    private void setDefaultValues() {
        this.smtpHost = "163.17.40.53";
        this.smtpPort = 25;
        this.fromAddress = "noreply@tc.edu.tw";
        this.senderName = "RoamFilter Notification";
        this.emailDomain = "tc.edu.tw";
        this.enableSsl = false;
        this.enableAuth = false;
        this.enableStartTls = false;
        this.username = "root";
        this.password = "abc";
        this.emailSubjectPrefix = "[Security Incident] ";
        this.emailEnabled = true;
        
        logger.warn("Using default email configuration values.");
    }
    
    public String getSmtpHost() {
        return smtpHost;
    }
    
    public int getSmtpPort() {
        return smtpPort;
    }
    
    public String getFromAddress() {
        return fromAddress;
    }
    
    public String getSenderName() {
        return senderName;
    }
    
    public String getEmailDomain() {
        return emailDomain;
    }
    
    public boolean isSslEnabled() {
        return enableSsl;
    }
    
    public boolean isAuthEnabled() {
        return enableAuth;
    }
    
    public boolean isStartTlsEnabled() {
        return enableStartTls;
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