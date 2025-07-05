package com.mycom.dao; // Assuming a dao package

import java.io.InputStream;
import java.io.Serializable;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.mycom.process.wlanUserData;

public class WlanUserDataDao implements Serializable {
    private static final long serialVersionUID = 1L;
    private static final Logger logger = LoggerFactory.getLogger(WlanUserDataDao.class);
    private static final DateTimeFormatter DB_TIMESTAMP_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private String dbUrl;
    private String dbUsername;
    private String dbPassword;
    private String dbDriver;

    public WlanUserDataDao(String propertiesFile) {
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(propertiesFile)) {
            if (input == null) {
                logger.error("Unable to find " + propertiesFile);
                throw new RuntimeException("Database properties file not found: " + propertiesFile);
            }
            Properties prop = new Properties();
            prop.load(input);

            // Load MariaDB properties
            dbUrl = resolveEnvVars(prop.getProperty("mariadb.url"));
            dbUsername = resolveEnvVars(prop.getProperty("mariadb.username"));
            dbPassword = resolveEnvVars(prop.getProperty("mariadb.password"));
            dbDriver = prop.getProperty("mariadb.driver");

            logger.info("WlanUserDataDao initialized with DB URL: {}", dbUrl);
            // Add logging to verify the resolved URL
            logger.info("Resolved DB URL before loading driver: {}", dbUrl); 
            
            // Load the driver class
            Class.forName(dbDriver);

        } catch (Exception e) {
            logger.error("Error initializing WlanUserDataDao: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to initialize WlanUserDataDao", e);
        }
    }

    // Helper to resolve environment variables in property strings
    // Handles ${VAR:default} syntax more robustly.
    private String resolveEnvVars(String input) {
        if (input == null) {
            return null;
        }
        // Pattern to find ${VAR:default} or ${VAR}
        Pattern pattern = Pattern.compile("\\$\\{([^}]+?)(?::([^}]*))?\\}");
        Matcher matcher = pattern.matcher(input);
        StringBuffer sb = new StringBuffer();
        while (matcher.find()) {
            String envVarName = matcher.group(1);
            String defaultValue = matcher.group(2); // Will be null if :default is not present
            String envValue = System.getenv(envVarName);
            
            String resolvedValue;
            if (envValue != null) {
                resolvedValue = envValue;
                logger.debug("Resolved env var '{}' to value: '{}'", envVarName, resolvedValue);
            } else if (defaultValue != null) {
                resolvedValue = defaultValue;
                logger.debug("Using default value for env var '{}': '{}'", envVarName, resolvedValue);
            } else {
                // If no env var and no default, keep the original placeholder or log an error
                logger.warn("Environment variable '{}' not found and no default value provided. Keeping placeholder.", envVarName);
                resolvedValue = matcher.group(0); // Keep the original ${...}
            }
            // Important: Escape backslashes and dollar signs for appendReplacement
            matcher.appendReplacement(sb, Matcher.quoteReplacement(resolvedValue));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    private Connection getConnection() throws SQLException {
        return DriverManager.getConnection(dbUrl, dbUsername, dbPassword);
    }

    /**
     * Inserts or updates wlanUserData and its associated events in the database.
     * Uses ON DUPLICATE KEY UPDATE for the main table and handles events separately.
     */
    public void saveOrUpdateWlanUserData(wlanUserData userData) {
        if (userData == null || userData.getSrcUser() == null) { // Use srcUser as the key basis
            logger.warn("Cannot save null wlanUserData or data without a srcUser/identifier.");
            return;
        }

        // Determine the unique identifier (srcUser or IP-based)
        String userIdentifier = userData.getSrcUser(); // Assuming srcUser is the primary identifier
        logger.debug("Saving/Updating data for user identifier: {}", userIdentifier);

        String upsertUserDataSql = "INSERT INTO wlan_user_data (user_identifier, wlan_user, wlan_user_info, src_user_info, dst_user, dst_user_info, mac_address, latest_timestamp) " +
                                 "VALUES (?, ?, ?, ?, ?, ?, ?, ?) " +
                                 "ON DUPLICATE KEY UPDATE " +
                                 "wlan_user = VALUES(wlan_user), wlan_user_info = VALUES(wlan_user_info), src_user_info = VALUES(src_user_info), " +
                                 "dst_user = VALUES(dst_user), dst_user_info = VALUES(dst_user_info), mac_address = VALUES(mac_address), latest_timestamp = VALUES(latest_timestamp)";

        String insertEventSql = "INSERT INTO wlan_user_events (user_identifier, event_description, event_timestamp) VALUES (?, ?, ?)";
        // Optimization: Delete existing events for this user within the timeframe of new events to avoid duplicates if reprocessing
        String deleteExistingEventsSql = "DELETE FROM wlan_user_events WHERE user_identifier = ? AND event_timestamp >= ? AND event_timestamp <= ?";

        Connection conn = null;
        try {
            conn = getConnection();
            conn.setAutoCommit(false); // Start transaction

            // 1. Upsert the main user data
            try (PreparedStatement psUserData = conn.prepareStatement(upsertUserDataSql)) {
                psUserData.setString(1, userIdentifier);
                psUserData.setString(2, userData.getWlanUser());
                psUserData.setString(3, userData.getWlanUserInfo());
                psUserData.setString(4, userData.getSrcUserInfo());
                psUserData.setString(5, userData.getDstUser());
                psUserData.setString(6, userData.getDstUserInfo());
                psUserData.setString(7, userData.getMacAddress());
                psUserData.setTimestamp(8, parseTimestamp(userData.getEarliestTimestamp())); // Use latest_timestamp

                psUserData.executeUpdate();
                logger.debug("Upserted user data for identifier: {}", userIdentifier);
            }

            // 2. Handle events: Delete existing overlapping events then insert new ones
            if (userData.getEventTimeMap() != null && !userData.getEventTimeMap().isEmpty()) {
                LocalDateTime minTimestamp = null;
                LocalDateTime maxTimestamp = null;

                // Find min/max timestamps from the current batch of events
                for (Map.Entry<String, String> entry : userData.getEventTimeMap().entrySet()) {
                    LocalDateTime eventTime = parseLocalDateTime(entry.getValue());
                    if (eventTime != null) {
                        if (minTimestamp == null || eventTime.isBefore(minTimestamp)) {
                            minTimestamp = eventTime;
                        }
                        if (maxTimestamp == null || eventTime.isAfter(maxTimestamp)) {
                            maxTimestamp = eventTime;
                        }
                    }
                }

                // Delete existing events in the range to prevent duplicates on reprocessing
                if (minTimestamp != null && maxTimestamp != null) {
                    try (PreparedStatement psDeleteEvents = conn.prepareStatement(deleteExistingEventsSql)) {
                        psDeleteEvents.setString(1, userIdentifier);
                        psDeleteEvents.setTimestamp(2, Timestamp.valueOf(minTimestamp));
                        psDeleteEvents.setTimestamp(3, Timestamp.valueOf(maxTimestamp));
                        int deletedCount = psDeleteEvents.executeUpdate();
                        if (deletedCount > 0) {
                           logger.debug("Deleted {} existing events for {} between {} and {}", deletedCount, userIdentifier, minTimestamp, maxTimestamp);
                        }
                    }
                }

                // Insert new events
                try (PreparedStatement psEvent = conn.prepareStatement(insertEventSql)) {
                    for (Map.Entry<String, String> entry : userData.getEventTimeMap().entrySet()) {
                        String eventKey = entry.getKey();
                        String timestampStr = entry.getValue();
                        // Extract the actual event description from the key
                        String eventDescription = eventKey.contains("_") ? eventKey.substring(eventKey.indexOf('_') + 1) : eventKey;
                        Timestamp eventTimestamp = parseTimestamp(timestampStr);

                        if (eventTimestamp != null) {
                            psEvent.setString(1, userIdentifier);
                            psEvent.setString(2, eventDescription);
                            psEvent.setTimestamp(3, eventTimestamp);
                            psEvent.addBatch();
                        } else {
                            logger.warn("Skipping event with invalid timestamp for {}: {}", userIdentifier, eventKey);
                        }
                    }
                    int[] results = psEvent.executeBatch();
                    logger.debug("Inserted {} events for identifier: {}", results.length, userIdentifier);
                }
            }

            conn.commit(); // Commit transaction

        } catch (SQLException e) {
            logger.error("Database error saving data for identifier {}: {}", userIdentifier, e.getMessage(), e);
            if (conn != null) {
                try {
                    conn.rollback(); // Rollback on error
                } catch (SQLException ex) {
                    logger.error("Error rolling back transaction: {}", ex.getMessage(), ex);
                }
            }
        } finally {
            if (conn != null) {
                try {
                    conn.setAutoCommit(true);
                    conn.close();
                } catch (SQLException e) {
                    logger.error("Error closing connection: {}", e.getMessage(), e);
                }
            }
        }
    }

    // Placeholder method to read data - implement as needed for WlanController
    public List<wlanUserData> getAllWlanUserData() {
        List<wlanUserData> users = new ArrayList<>();
        String sql = "SELECT * FROM wlan_user_data ORDER BY updated_at DESC"; // Example query

        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            while (rs.next()) {
                wlanUserData user = new wlanUserData();
                user.setSrcUser(rs.getString("user_identifier")); // Assuming user_identifier holds srcUser or ip-...
                user.setWlanUser(rs.getString("wlan_user"));
                user.setWlanUserInfo(rs.getString("wlan_user_info"));
                user.setSrcUserInfo(rs.getString("src_user_info"));
                user.setDstUser(rs.getString("dst_user"));
                user.setDstUserInfo(rs.getString("dst_user_info"));
                user.setMacAddress(rs.getString("mac_address"));
                Timestamp ts = rs.getTimestamp("latest_timestamp");
                user.setEarliestTimestamp(ts != null ? ts.toLocalDateTime().format(DB_TIMESTAMP_FORMATTER) : null);
                
                // TODO: Optionally load events for each user here if needed immediately
                 loadEventsForUser(user); 
                users.add(user);
            }
            logger.info("Retrieved {} wlan user records from database.", users.size());

        } catch (SQLException e) {
            logger.error("Database error retrieving all wlan user data: {}", e.getMessage(), e);
        }
        return users;
    }
    
    // Helper to load events for a specific user (can be called from getAllWlanUserData or separately)
    public void loadEventsForUser(wlanUserData user) {
        if (user == null || user.getSrcUser() == null) return;
        String userIdentifier = user.getSrcUser();
        String sql = "SELECT event_description, event_timestamp FROM wlan_user_events WHERE user_identifier = ? ORDER BY event_timestamp DESC";
        
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
             
            pstmt.setString(1, userIdentifier);
            ResultSet rs = pstmt.executeQuery();
            
            while (rs.next()) {
                String description = rs.getString("event_description");
                Timestamp ts = rs.getTimestamp("event_timestamp");
                String timestampStr = (ts != null) ? ts.toLocalDateTime().format(DB_TIMESTAMP_FORMATTER) : "";
                // Need a way to reconstruct the original key or just add description + timestamp
                user.addEventWithTime(description, timestampStr); 
            }
            logger.debug("Loaded {} events for user identifier: {}", user.getEventTimeMap().size(), userIdentifier);
            
        } catch (SQLException e) {
            logger.error("Database error loading events for user identifier {}: {}", userIdentifier, e.getMessage(), e);
        }
    }

    // Helper method to safely parse timestamp strings
    private Timestamp parseTimestamp(String timestampStr) {
        if (timestampStr == null || timestampStr.isEmpty()) {
            return null;
        }
        try {
            LocalDateTime ldt = LocalDateTime.parse(timestampStr, DB_TIMESTAMP_FORMATTER);
            return Timestamp.valueOf(ldt);
        } catch (Exception e) {
            logger.warn("Could not parse timestamp string: {}", timestampStr);
            return null;
        }
    }
    
    // Helper method to safely parse timestamp strings to LocalDateTime
    private LocalDateTime parseLocalDateTime(String timestampStr) {
        if (timestampStr == null || timestampStr.isEmpty()) {
            return null;
        }
        try {
            return LocalDateTime.parse(timestampStr, DB_TIMESTAMP_FORMATTER);
        } catch (Exception e) {
            logger.warn("Could not parse timestamp string to LocalDateTime: {}", timestampStr);
            return null;
        }
    }

    /**
     * Retrieves a list of MAC addresses that should be blacklisted based on 
     * records in the database. All MAC addresses in the wlan_user_data table
     * should be considered for blacklisting.
     * 
     * @return A list of MAC addresses to be blacklisted
     */
    public List<String> getMacAddressesToBlock() {
        List<String> macAddresses = new ArrayList<>();
        String sql = "SELECT DISTINCT mac_address FROM wlan_user_data " +
                     "WHERE mac_address IS NOT NULL AND mac_address != ''";
        
        logger.info("Retrieving MAC addresses to blacklist from database");
        
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            
            while (rs.next()) {
                String macAddress = rs.getString("mac_address");
                if (macAddress != null && !macAddress.isEmpty()) {
                    macAddresses.add(macAddress);
                }
            }
            
            logger.info("Retrieved {} MAC addresses to blacklist from database", macAddresses.size());
            
        } catch (SQLException e) {
            logger.error("Database error retrieving MAC addresses to blacklist: {}", e.getMessage(), e);
        }
        
        return macAddresses;
    }
    
    /**
     * Updates the blacklist status for a list of wlanUserData objects based on a status map.
     * 
     * @param wlanUsers The list of wlanUserData objects to update
     * @param macStatusMap A map of MAC addresses to their blacklist status ("success", "failure", "pending")
     * @return The updated list of wlanUserData objects
     */
    public List<wlanUserData> updateBlacklistStatus(List<wlanUserData> wlanUsers, Map<String, String> macStatusMap) {
        if (wlanUsers == null || wlanUsers.isEmpty() || macStatusMap == null || macStatusMap.isEmpty()) {
            return wlanUsers;
        }
        
        for (wlanUserData user : wlanUsers) {
            String macAddress = user.getMacAddress();
            if (macAddress != null && !macAddress.isEmpty() && macStatusMap.containsKey(macAddress)) {
                user.setBlacklistStatus(macStatusMap.get(macAddress));
                logger.debug("Updated blacklist status for MAC {}: {}", macAddress, macStatusMap.get(macAddress));
            }
        }
        
        return wlanUsers;
    }

    // Method to update the removal status of a MAC address
    public boolean updateMacRemovalStatus(String macAddress, boolean isRequested, String status) {
        String sql = "UPDATE wlan_user_data SET is_removal_requested = ?, blacklist_removal_status = ?, removal_requested_at = ? WHERE mac_address = ?";
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setBoolean(1, isRequested);
            pstmt.setString(2, status);
            pstmt.setTimestamp(3, new Timestamp(System.currentTimeMillis()));
            pstmt.setString(4, macAddress);
            int affectedRows = pstmt.executeUpdate();
            return affectedRows > 0;
        } catch (SQLException e) {
            logger.error("Error updating MAC removal status for {}: {}", macAddress, e.getMessage(), e);
            return false;
        }
    }

    // Method to get all MAC addresses that should remain in the blacklist
    public List<String> getMacAddressesToKeepInBlacklist() {
        List<String> macsToKeep = new ArrayList<>();
        String sql = "SELECT mac_address FROM wlan_user_data WHERE is_removal_requested = FALSE";
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                macsToKeep.add(rs.getString("mac_address"));
            }
        } catch (SQLException e) {
            logger.error("Error getting MAC addresses to keep in blacklist: {}", e.getMessage(), e);
        }
        return macsToKeep;
    }

    // Method to mark a MAC address for removal
    public boolean markMacForRemoval(String macAddress) {
        String sql = "UPDATE wlan_user_data SET is_removal_requested = TRUE, blacklist_removal_status = 'pending', removal_requested_at = ? WHERE mac_address = ?";
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setTimestamp(1, new Timestamp(System.currentTimeMillis()));
            pstmt.setString(2, macAddress);
            int affectedRows = pstmt.executeUpdate();
            return affectedRows > 0;
        } catch (SQLException e) {
            logger.error("Error marking MAC for removal {}: {}", macAddress, e.getMessage(), e);
            return false;
        }
    }

    // Method to get the removal status of a MAC address
    public String getMacRemovalStatus(String macAddress) {
        String sql = "SELECT blacklist_removal_status FROM wlan_user_data WHERE mac_address = ?";
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, macAddress);
            ResultSet rs = pstmt.executeQuery();
            if (rs.next()) {
                return rs.getString("blacklist_removal_status");
            }
        } catch (SQLException e) {
            logger.error("Error getting MAC removal status for {}: {}", macAddress, e.getMessage(), e);
        }
        return null;
    }
} 