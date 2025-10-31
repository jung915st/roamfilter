-- Create the main table for WLAN user data
CREATE TABLE IF NOT EXISTS wlan_user_data (
    user_identifier VARCHAR(255) PRIMARY KEY, -- Use src_user or 'ip-' + src_ip as the primary identifier
    wlan_user VARCHAR(255) DEFAULT NULL,
    wlan_user_info TEXT DEFAULT NULL,
    src_user_info TEXT DEFAULT NULL,
    dst_user VARCHAR(255) DEFAULT NULL,
    dst_user_info TEXT DEFAULT NULL,
    mac_address VARCHAR(17) DEFAULT NULL, -- Standard MAC address format XX:XX:XX:XX:XX:XX
    latest_timestamp TIMESTAMP NULL DEFAULT NULL, -- Tracks the latest event time for this user
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    -- Add an index on src_user (which is part of user_identifier) for potential lookups
    INDEX idx_wlan_user (wlan_user)
);

-- Create a separate table for events associated with each user
-- This helps normalize the data as one user can have many events
CREATE TABLE IF NOT EXISTS wlan_user_events (
    event_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_identifier VARCHAR(255) NOT NULL,
    event_description TEXT NOT NULL,
    event_timestamp TIMESTAMP NOT NULL,
    FOREIGN KEY (user_identifier) REFERENCES wlan_user_data(user_identifier) ON DELETE CASCADE, -- Link to the main user table
    -- Add combined index for efficient event retrieval per user
    INDEX idx_user_event_time (user_identifier, event_timestamp)
);

-- Add index for faster lookups on event timestamps across all users
CREATE INDEX idx_event_timestamp ON wlan_user_events(event_timestamp);

-- Note: user_identifier in both tables will store the srcUser or 'ip-<ip_address>' value 
-- from wlanUserDataHandler to uniquely identify the record set. 

-- Add new columns to existing wlan_user_data table
ALTER TABLE wlan_user_data
ADD COLUMN blacklist_removal_status VARCHAR(20) DEFAULT NULL COMMENT 'Status of removal request: pending, success, failure',
ADD COLUMN is_removal_requested BOOLEAN DEFAULT FALSE COMMENT 'Flag indicating if removal was requested for this MAC',
ADD COLUMN removal_requested_at TIMESTAMP NULL DEFAULT NULL COMMENT 'When removal was requested';

-- Add index for efficient removal status queries
CREATE INDEX idx_removal_requested ON wlan_user_data(is_removal_requested, blacklist_removal_status);

-- Add email notification tracking columns
ALTER TABLE wlan_user_data
ADD COLUMN email_notification_sent BOOLEAN DEFAULT FALSE COMMENT 'Flag indicating if email notification was sent',
ADD COLUMN email_notification_status VARCHAR(20) DEFAULT NULL COMMENT 'Status of email notification: pending, sent, failed',
ADD COLUMN email_notification_sent_at TIMESTAMP NULL DEFAULT NULL COMMENT 'When email notification was sent',
ADD COLUMN email_notification_recipient VARCHAR(255) DEFAULT NULL COMMENT 'Email address where notification was sent',
ADD COLUMN email_notification_attempts INT DEFAULT 0 COMMENT 'Number of email send attempts',
ADD COLUMN last_email_error TEXT DEFAULT NULL COMMENT 'Last email sending error message';

-- Add index for efficient email notification queries
CREATE INDEX idx_email_notification ON wlan_user_data(email_notification_sent, email_notification_status); 