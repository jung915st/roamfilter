package com.mycom.dao; // Assuming a dao package

import java.io.InputStream;
import java.io.Serializable;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.mycom.process.wlanUserData;
import com.mycom.utils.DbErrorSummary;

public class WlanUserDataDao implements Serializable {
    private static final long serialVersionUID = 1L;
    private static final Logger logger = LoggerFactory.getLogger(WlanUserDataDao.class);
    private static final DateTimeFormatter DB_TIMESTAMP_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private String dbUrl;
    private String dbUsername;
    private String dbPassword;
    private String dbDriver;
    private transient Boolean emailNotificationColumnsAvailable;
    private transient Boolean emailNotificationRecipientColumnAvailable;
    private transient String lastError;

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

    public String getLastError() {
        return lastError;
    }

    public String getConnectionTarget() {
        return DbErrorSummary.extractSafeTarget(dbUrl);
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
                                 "dst_user = VALUES(dst_user), dst_user_info = VALUES(dst_user_info), mac_address = VALUES(mac_address), " +
                                 "email_notification_sent = IF(wlan_user_data.latest_timestamp IS NULL OR VALUES(latest_timestamp) > wlan_user_data.latest_timestamp, FALSE, email_notification_sent), " +
                                 "email_notification_status = IF(wlan_user_data.latest_timestamp IS NULL OR VALUES(latest_timestamp) > wlan_user_data.latest_timestamp, NULL, email_notification_status), " +
                                 "email_notification_sent_at = IF(wlan_user_data.latest_timestamp IS NULL OR VALUES(latest_timestamp) > wlan_user_data.latest_timestamp, NULL, email_notification_sent_at), " +
                                 "email_notification_recipient = IF(wlan_user_data.latest_timestamp IS NULL OR VALUES(latest_timestamp) > wlan_user_data.latest_timestamp, NULL, email_notification_recipient), " +
                                 "email_notification_attempts = IF(wlan_user_data.latest_timestamp IS NULL OR VALUES(latest_timestamp) > wlan_user_data.latest_timestamp, 0, email_notification_attempts), " +
                                 "last_email_error = IF(wlan_user_data.latest_timestamp IS NULL OR VALUES(latest_timestamp) > wlan_user_data.latest_timestamp, NULL, last_email_error), " +
                                 "latest_timestamp = IF(wlan_user_data.latest_timestamp IS NULL OR VALUES(latest_timestamp) > wlan_user_data.latest_timestamp, VALUES(latest_timestamp), wlan_user_data.latest_timestamp)";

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

    // Retrieve all wlan user data from the last 8 months (matches netflow time filter)
    public List<wlanUserData> getAllWlanUserData() {
        this.lastError = null;
        List<wlanUserData> users = new ArrayList<>();
        // Add 8-month filter to match other queries for consistency
        String sql = "SELECT * FROM wlan_user_data " +
                     "WHERE latest_timestamp >= DATE_SUB(CURRENT_DATE(), INTERVAL 6 MONTH) " +
                     "ORDER BY updated_at DESC";

        logger.info("Retrieving all wlan user data from last 8 months");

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
                user.setBlacklistStatus(rs.getString("blacklist_status"));
                user.setBlacklistRemovalStatus(rs.getString("blacklist_removal_status"));
                user.setRemovalRequested(rs.getBoolean("is_removal_requested"));
                Timestamp removalTs = rs.getTimestamp("removal_requested_at");
                if (removalTs != null) {
                    user.setRemovalRequestedAt(removalTs.toLocalDateTime());
                }
                if (hasEmailNotificationColumns()) {
                    user.setEmailNotificationStatus(rs.getString("email_notification_status"));
                }
                if (hasEmailNotificationRecipientColumn()) {
                    user.setEmailNotificationRecipient(rs.getString("email_notification_recipient"));
                }
                Timestamp ts = rs.getTimestamp("latest_timestamp");
                user.setEarliestTimestamp(ts != null ? ts.toLocalDateTime().format(DB_TIMESTAMP_FORMATTER) : null);
                
                // Load events for each user
                loadEventsForUser(user); 
                users.add(user);
            }
            logger.info("Retrieved {} wlan user records from database (last 8 months).", users.size());

        } catch (SQLException e) {
            this.lastError = DbErrorSummary.formatBriefError("Local MariaDB", getConnectionTarget(), e);
            logger.error("Database error retrieving all wlan user data ({}): {}", getConnectionTarget(), e.getMessage(), e);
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
     * records in the database. Excludes MAC addresses that were successfully
     * removed via manual request.
     * 
     * @return A list of MAC addresses to be blacklisted
     */
    public List<String> getMacAddressesToBlock() {
        List<String> macAddresses = new ArrayList<>();
        String baseFilter = "mac_address IS NOT NULL AND mac_address != ''";
        String exclusionFilter = "NOT (is_removal_requested = TRUE AND blacklist_removal_status = 'success')";
        // Limit to 16 records and sort by latest created_at descending
        String sql = "SELECT mac_address FROM wlan_user_data WHERE " + baseFilter + " AND " + exclusionFilter + " GROUP BY mac_address ORDER BY MAX(created_at) DESC LIMIT 16";
        String totalCountSql = "SELECT COUNT(DISTINCT mac_address) AS total_count FROM wlan_user_data WHERE " + baseFilter;
        String filteredCountSql = "SELECT COUNT(DISTINCT mac_address) AS filtered_count FROM wlan_user_data WHERE " + baseFilter + " AND " + exclusionFilter;
        
        logger.info("Retrieving MAC addresses to blacklist from database (excluding removal success, max 16)");
        
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement()) {

            int totalCount = 0;
            int filteredCount = 0;
            try (ResultSet totalRs = stmt.executeQuery(totalCountSql)) {
                if (totalRs.next()) {
                    totalCount = totalRs.getInt("total_count");
                }
            }
            try (ResultSet filteredRs = stmt.executeQuery(filteredCountSql)) {
                if (filteredRs.next()) {
                    filteredCount = filteredRs.getInt("filtered_count");
                }
            }
            int excludedCount = Math.max(0, totalCount - filteredCount);
            if (excludedCount > 0) {
                logger.info("Excluded {} MAC addresses due to successful removal requests", excludedCount);
            }

            try (ResultSet rs = stmt.executeQuery(sql)) {
            
                while (rs.next()) {
                    String macAddress = rs.getString("mac_address");
                    if (macAddress != null && !macAddress.isEmpty()) {
                        macAddresses.add(macAddress);
                    }
                }
            }
            
            logger.info("Retrieved {} MAC addresses to blacklist from database", macAddresses.size());
            
        } catch (SQLException e) {
            logger.error("Database error retrieving MAC addresses to blacklist: {}", e.getMessage(), e);
        }
        
        return macAddresses;
    }
    
    /**
     * Query wlan_user_data table for records matching IP address or user
     * This is used when NCloud API returns no data to show existing blacklist records
     * Filters data from the last 8 months to match netflow data time range
     * 
     * @param srcIp Source IP address to search for
     * @param reason Event reason/type to filter by (optional)
     * @return List of wlanUserData matching the criteria
     */
    public List<wlanUserData> queryBlacklistRecordsByIpOrReason(String srcIp, String reason) {
        List<wlanUserData> users = new ArrayList<>();
        
        // Build SQL with optional reason filter and 8-month time constraint
        StringBuilder sqlBuilder = new StringBuilder();
        sqlBuilder.append("SELECT * FROM wlan_user_data WHERE 1=1 ");
        
        // Filter for last 8 months to match netflow data range
        sqlBuilder.append("AND latest_timestamp >= DATE_SUB(CURRENT_DATE(), INTERVAL 6 MONTH) ");
        
        // We'll search by user_identifier which might contain IP patterns
        if (srcIp != null && !srcIp.isEmpty()) {
            sqlBuilder.append("AND (user_identifier LIKE ? OR src_user_info LIKE ?) ");
        }
        
        sqlBuilder.append("ORDER BY updated_at DESC LIMIT 10");
        
        String sql = sqlBuilder.toString();
        logger.info("Querying blacklist records (last 8 months) for srcIp: {}, reason: {} | SQL: {}", srcIp, reason, sql);
        
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            
            int paramIndex = 1;
            if (srcIp != null && !srcIp.isEmpty()) {
                pstmt.setString(paramIndex++, "%ip-" + srcIp + "%");
                pstmt.setString(paramIndex++, "%" + srcIp + "%");
            }
            
            ResultSet rs = pstmt.executeQuery();
            
            while (rs.next()) {
                wlanUserData user = new wlanUserData();
                user.setSrcUser(rs.getString("user_identifier"));
                user.setWlanUser(rs.getString("wlan_user"));
                user.setWlanUserInfo(rs.getString("wlan_user_info"));
                user.setSrcUserInfo(rs.getString("src_user_info"));
                user.setDstUser(rs.getString("dst_user"));
                user.setDstUserInfo(rs.getString("dst_user_info"));
                user.setMacAddress(rs.getString("mac_address"));
                user.setBlacklistStatus(rs.getString("blacklist_status"));
                user.setBlacklistRemovalStatus(rs.getString("blacklist_removal_status"));
                user.setRemovalRequested(rs.getBoolean("is_removal_requested"));
                Timestamp removalTs = rs.getTimestamp("removal_requested_at");
                if (removalTs != null) {
                    user.setRemovalRequestedAt(removalTs.toLocalDateTime());
                }
                
                Timestamp ts = rs.getTimestamp("latest_timestamp");
                user.setEarliestTimestamp(ts != null ? ts.toLocalDateTime().format(DB_TIMESTAMP_FORMATTER) : null);
                
                // Load events for this user
                loadEventsForUser(user);
                
                users.add(user);
            }
            
            logger.info("Found {} blacklist records for srcIp: {}", users.size(), srcIp);
            
        } catch (SQLException e) {
            logger.error("Database error querying blacklist records for srcIp {}: {}", srcIp, e.getMessage(), e);
        }
        
        return users;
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

    public void updateBlacklistStatusInDatabase(Map<String, String> macStatusMap) {
        if (macStatusMap == null || macStatusMap.isEmpty()) {
            return;
        }

        String sql = "UPDATE wlan_user_data SET blacklist_status = ? WHERE mac_address = ?";
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            for (Map.Entry<String, String> entry : macStatusMap.entrySet()) {
                pstmt.setString(1, entry.getValue());
                pstmt.setString(2, entry.getKey());
                pstmt.addBatch();
            }
            int[] results = pstmt.executeBatch();
            logger.info("Updated blacklist_status for {} MAC addresses", results.length);
        } catch (SQLException e) {
            logger.error("Database error updating blacklist_status: {}", e.getMessage(), e);
        }
    }

    // Method to update the removal status of a MAC address
    public boolean updateMacRemovalStatus(String macAddress, boolean isRequested, String status) {
        long startTime = System.currentTimeMillis();
        String sql = "UPDATE wlan_user_data SET is_removal_requested = ?, blacklist_removal_status = ?, removal_requested_at = ? WHERE mac_address = ?";
        
        logger.info("DB UPDATE: Starting MAC removal status update | MAC: '{}' | Requested: {} | Status: '{}'", 
            macAddress, isRequested, status);
        
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            
            Timestamp currentTime = new Timestamp(System.currentTimeMillis());
            pstmt.setBoolean(1, isRequested);
            pstmt.setString(2, status);
            pstmt.setTimestamp(3, currentTime);
            pstmt.setString(4, macAddress);
            
            logger.debug("DB UPDATE: Executing SQL | MAC: '{}' | SQL: '{}' | Params: [{}, '{}', {}, '{}']", 
                macAddress, sql, isRequested, status, currentTime, macAddress);
            
            int affectedRows = pstmt.executeUpdate();
            long processingTime = System.currentTimeMillis() - startTime;
            
            if (affectedRows > 0) {
                logger.info("DB UPDATE SUCCESS: MAC removal status updated | MAC: '{}' | Affected rows: {} | Time: {}ms", 
                    macAddress, affectedRows, processingTime);
                return true;
            } else {
                logger.warn("DB UPDATE WARNING: No rows affected | MAC: '{}' | Time: {}ms", 
                    macAddress, processingTime);
                return false;
            }
            
        } catch (SQLException e) {
            long processingTime = System.currentTimeMillis() - startTime;
            logger.error("DB UPDATE ERROR: Failed to update MAC removal status | MAC: '{}' | Error: '{}' | Time: {}ms", 
                macAddress, e.getMessage(), processingTime, e);
            return false;
        }
    }

    // Method to get all MAC addresses that should remain in the blacklist
    public List<String> getMacAddressesToKeepInBlacklist() {
        long startTime = System.currentTimeMillis();
        List<String> macsToKeep = new ArrayList<>();
        // Group by mac_address and order by latest created_at, limit to 16
        String sql = "SELECT mac_address FROM wlan_user_data WHERE mac_address IS NOT NULL AND mac_address != '' AND is_removal_requested = FALSE GROUP BY mac_address ORDER BY MAX(created_at) DESC LIMIT 16";
        
        logger.info("DB QUERY: Starting retrieval of MACs to keep in blacklist (max 16) | SQL: '{}'", sql);
        
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            
            while (rs.next()) {
                String macAddress = rs.getString("mac_address");
                if (macAddress != null && !macAddress.isEmpty()) {
                    macsToKeep.add(macAddress);
                    logger.debug("DB QUERY: Found MAC to keep | MAC: '{}'", macAddress);
                }
            }
            
            long processingTime = System.currentTimeMillis() - startTime;
            logger.info("DB QUERY SUCCESS: Retrieved MACs to keep in blacklist | Count: {} | Time: {}ms", 
                macsToKeep.size(), processingTime);
            
            if (logger.isDebugEnabled() && !macsToKeep.isEmpty()) {
                logger.debug("DB QUERY: MACs to keep list | MACs: {}", macsToKeep);
            }
            
        } catch (SQLException e) {
            long processingTime = System.currentTimeMillis() - startTime;
            logger.error("DB QUERY ERROR: Failed to get MAC addresses to keep in blacklist | Error: '{}' | Time: {}ms", 
                e.getMessage(), processingTime, e);
        }
        
        return macsToKeep;
    }

    /**
     * Saves a manually added MAC address to the database.
     * 
     * @param macAddress The MAC address to add
     * @return true if successful, false otherwise
     */
    public boolean saveManualMacAddress(String macAddress) {
        long startTime = System.currentTimeMillis();
        String normalizedMac = macAddress.trim().toUpperCase();
        String userIdentifier = "manual_" + normalizedMac;
        String sql = "INSERT INTO wlan_user_data (user_identifier, wlan_user, wlan_user_info, mac_address, latest_timestamp, is_removal_requested, blacklist_removal_status, created_at) " +
                     "VALUES (?, 'MANUAL', 'Manually added via Home Page UI', ?, NOW(), FALSE, NULL, NOW()) " +
                     "ON DUPLICATE KEY UPDATE " +
                     "is_removal_requested = FALSE, blacklist_removal_status = NULL, latest_timestamp = NOW(), created_at = NOW()";
        
        logger.info("DB UPDATE: Saving manually added MAC address to database | MAC: '{}'", normalizedMac);
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, userIdentifier);
            ps.setString(2, normalizedMac);
            int rows = ps.executeUpdate();
            long processingTime = System.currentTimeMillis() - startTime;
            logger.info("DB UPDATE SUCCESS: Saved manual MAC address | MAC: '{}' | Rows affected: {} | Time: {}ms", 
                normalizedMac, rows, processingTime);
            return rows > 0;
        } catch (SQLException e) {
            long processingTime = System.currentTimeMillis() - startTime;
            logger.error("DB UPDATE ERROR: Failed to save manually added MAC address | MAC: '{}' | Error: '{}' | Time: {}ms", 
                normalizedMac, e.getMessage(), processingTime, e);
            return false;
        }
    }

    /**
     * Performs a monthly cleanup of blacklisted MAC addresses in MySQL.
     * Marks records older than the specified age (in days) as removed.
     * 
     * @param ageInDays The age threshold in days (e.g. 30)
     * @return List of wlanUserData records that were cleaned up
     */
    public List<wlanUserData> performMonthlyCleanupAndGetExpired(int ageInDays) {
        long startTime = System.currentTimeMillis();
        List<wlanUserData> cleanedRecords = new ArrayList<>();
        String selectSql = "SELECT user_identifier, wlan_user, mac_address, created_at, latest_timestamp FROM wlan_user_data " +
                           "WHERE mac_address IS NOT NULL AND mac_address != '' " +
                           "AND is_removal_requested = FALSE " +
                           "AND created_at < DATE_SUB(NOW(), INTERVAL ? DAY)";
        
        String updateSql = "UPDATE wlan_user_data SET is_removal_requested = TRUE, blacklist_removal_status = 'success', removal_requested_at = NOW() " +
                           "WHERE user_identifier = ?";
        
        logger.info("DB PROCESS: Starting database monthly cleanup for records older than {} days", ageInDays);
        Connection conn = null;
        try {
            conn = getConnection();
            conn.setAutoCommit(false);
            
            // 1. Find expired records
            try (PreparedStatement psSelect = conn.prepareStatement(selectSql)) {
                psSelect.setInt(1, ageInDays);
                try (ResultSet rs = psSelect.executeQuery()) {
                    while (rs.next()) {
                        wlanUserData data = new wlanUserData();
                        data.setSrcUser(rs.getString("user_identifier")); // user_identifier is mapped to srcUser in wlanUserData
                        data.setWlanUser(rs.getString("wlan_user"));
                        data.setMacAddress(rs.getString("mac_address"));
                        
                        // Store the created_at as earliestTimestamp for reporting/logging
                        Timestamp createdAt = rs.getTimestamp("created_at");
                        if (createdAt != null) {
                            data.setEarliestTimestamp(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(createdAt));
                        }
                        
                        cleanedRecords.add(data);
                    }
                }
            }
            
            // 2. Mark them as removed
            if (!cleanedRecords.isEmpty()) {
                try (PreparedStatement psUpdate = conn.prepareStatement(updateSql)) {
                    for (wlanUserData data : cleanedRecords) {
                        psUpdate.setString(1, data.getSrcUser());
                        psUpdate.addBatch();
                    }
                    psUpdate.executeBatch();
                }
                logger.info("DB PROCESS: Successfully marked {} expired MAC addresses as removed in database", cleanedRecords.size());
            } else {
                logger.info("DB PROCESS: No expired MAC addresses found in database for cleanup");
            }
            
            conn.commit();
        } catch (SQLException e) {
            logger.error("DB PROCESS ERROR: Error performing monthly database cleanup | Error: '{}'", e.getMessage(), e);
            if (conn != null) {
                try {
                    conn.rollback();
                } catch (SQLException ex) {
                    logger.error("DB PROCESS ERROR: Error rolling back transaction: {}", ex.getMessage());
                }
            }
        } finally {
            if (conn != null) {
                try {
                    conn.setAutoCommit(true);
                    conn.close();
                } catch (SQLException e) {
                    logger.error("DB PROCESS ERROR: Error closing connection: {}", e.getMessage());
                }
            }
        }
        
        long processingTime = System.currentTimeMillis() - startTime;
        logger.info("DB PROCESS SUCCESS: Monthly database cleanup completed | Cleaned count: {} | Time: {}ms", 
            cleanedRecords.size(), processingTime);
            
        return cleanedRecords;
    }

    // Method to mark a MAC address for removal
    public boolean markMacForRemoval(String macAddress) {
        long startTime = System.currentTimeMillis();
        
        // First, check if the MAC exists in the database
        String checkSql = "SELECT COUNT(*) FROM wlan_user_data WHERE mac_address = ?";
        String updateSql = "UPDATE wlan_user_data SET is_removal_requested = TRUE, blacklist_removal_status = 'pending', removal_requested_at = ? WHERE mac_address = ?";
        
        logger.info("DB MARK: Starting MAC marking for removal | MAC: '{}'", macAddress);
        
        try (Connection conn = getConnection()) {
            // Check if MAC exists
            logger.debug("DB MARK: Checking if MAC exists | MAC: '{}' | SQL: '{}'", macAddress, checkSql);
            
            try (PreparedStatement checkStmt = conn.prepareStatement(checkSql)) {
                checkStmt.setString(1, macAddress);
                ResultSet rs = checkStmt.executeQuery();
                
                if (rs.next()) {
                    int count = rs.getInt(1);
                    logger.debug("DB MARK: MAC existence check result | MAC: '{}' | Count: {}", macAddress, count);
                    
                    if (count == 0) {
                        long processingTime = System.currentTimeMillis() - startTime;
                        logger.warn("DB MARK FAILED: MAC not found in database | MAC: '{}' | Time: {}ms", 
                            macAddress, processingTime);
                        return false;
                    }
                }
            }
            
            // Mark MAC for removal
            logger.debug("DB MARK: Marking MAC for removal | MAC: '{}' | SQL: '{}'", macAddress, updateSql);
            
            try (PreparedStatement pstmt = conn.prepareStatement(updateSql)) {
                Timestamp currentTime = new Timestamp(System.currentTimeMillis());
                pstmt.setTimestamp(1, currentTime);
                pstmt.setString(2, macAddress);
                
                logger.debug("DB MARK: Executing update | MAC: '{}' | Params: [{}, '{}']", 
                    macAddress, currentTime, macAddress);
                
                int affectedRows = pstmt.executeUpdate();
                long processingTime = System.currentTimeMillis() - startTime;
                
                if (affectedRows > 0) {
                    logger.info("DB MARK SUCCESS: MAC marked for removal | MAC: '{}' | Affected rows: {} | Time: {}ms", 
                        macAddress, affectedRows, processingTime);
                    return true;
                } else {
                    logger.warn("DB MARK WARNING: No rows affected during marking | MAC: '{}' | Time: {}ms", 
                        macAddress, processingTime);
                    return false;
                }
            }
            
        } catch (SQLException e) {
            long processingTime = System.currentTimeMillis() - startTime;
            logger.error("DB MARK ERROR: Failed to mark MAC for removal | MAC: '{}' | Error: '{}' | Time: {}ms", 
                macAddress, e.getMessage(), processingTime, e);
            return false;
        }
    }

    // Method to get the removal status of a MAC address
    public String getMacRemovalStatus(String macAddress) {
        long startTime = System.currentTimeMillis();
        String sql = "SELECT blacklist_removal_status FROM wlan_user_data WHERE mac_address = ?";

        logger.info("DB STATUS: Getting MAC removal status | MAC: '{}' | SQL: '{}'", macAddress, sql);

        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, macAddress);
            logger.debug("DB STATUS: Executing query | MAC: '{}' | Param: '{}'", macAddress, macAddress);

            ResultSet rs = pstmt.executeQuery();
            long processingTime = System.currentTimeMillis() - startTime;

            if (rs.next()) {
                String status = rs.getString("blacklist_removal_status");
                logger.info("DB STATUS SUCCESS: Retrieved MAC removal status | MAC: '{}' | Status: '{}' | Time: {}ms",
                    macAddress, status, processingTime);
                return status;
            } else {
                logger.warn("DB STATUS WARNING: No record found for MAC | MAC: '{}' | Time: {}ms",
                    macAddress, processingTime);
                return null;
            }

        } catch (SQLException e) {
            long processingTime = System.currentTimeMillis() - startTime;
            logger.error("DB STATUS ERROR: Failed to get MAC removal status | MAC: '{}' | Error: '{}' | Time: {}ms",
                macAddress, e.getMessage(), processingTime, e);
        }

        return null;
    }

    /**
     * Get users who need email notification (not yet sent or failed)
     * Filters for users added/updated in the last 24 hours to avoid resending old notifications
     *
     * @return List of wlanUserData who need email notifications
     */
    public List<wlanUserData> getUsersPendingEmailNotification() {
        List<wlanUserData> users = new ArrayList<>();
        if (!hasEmailNotificationColumns()) {
            logger.warn("EMAIL QUERY: Skipping email notification query because required columns are missing");
            return users;
        }

        String sql = "SELECT * FROM wlan_user_data " +
                     "WHERE (" +
                     "email_notification_sent = FALSE " +
                     "OR email_notification_status = 'failed' " +
                     "OR email_notification_sent_at IS NULL " +
                     "OR latest_timestamp > email_notification_sent_at" +
                     ") " +
                     "AND email_notification_attempts < 3 " +  // Limit retry attempts
                     "AND updated_at >= DATE_SUB(NOW(), INTERVAL 24 HOUR) " +  // Only recent records
                     "AND latest_timestamp >= DATE_SUB(CURRENT_DATE(), INTERVAL 6 MONTH) " +  // Consistent 8-month filter
                     "ORDER BY updated_at DESC";

        logger.info("EMAIL QUERY: Retrieving users pending email notification");

        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            while (rs.next()) {
                wlanUserData user = new wlanUserData();
                user.setSrcUser(rs.getString("user_identifier"));
                user.setWlanUser(rs.getString("wlan_user"));
                user.setWlanUserInfo(rs.getString("wlan_user_info"));
                user.setSrcUserInfo(rs.getString("src_user_info"));
                user.setDstUser(rs.getString("dst_user"));
                user.setDstUserInfo(rs.getString("dst_user_info"));
                user.setMacAddress(rs.getString("mac_address"));
                Timestamp ts = rs.getTimestamp("latest_timestamp");
                user.setEarliestTimestamp(ts != null ? ts.toLocalDateTime().format(DB_TIMESTAMP_FORMATTER) : null);

                // Load events for each user
                loadEventsForUser(user);
                users.add(user);
            }

            logger.info("EMAIL QUERY SUCCESS: Found {} users pending email notification", users.size());

        } catch (SQLException e) {
            logger.error("EMAIL QUERY ERROR: Failed to retrieve users pending notification: {}", e.getMessage(), e);
        }

        return users;
    }

    private boolean hasEmailNotificationColumns() {
        if (emailNotificationColumnsAvailable != null) {
            return emailNotificationColumnsAvailable;
        }

        boolean available = false;
        try (Connection conn = getConnection()) {
            DatabaseMetaData metaData = conn.getMetaData();
            boolean sentExists = hasColumn(metaData, "wlan_user_data", "email_notification_sent");
            boolean statusExists = hasColumn(metaData, "wlan_user_data", "email_notification_status");
            boolean attemptsExists = hasColumn(metaData, "wlan_user_data", "email_notification_attempts");
            available = sentExists && statusExists && attemptsExists;
        } catch (SQLException e) {
            logger.error("EMAIL QUERY: Failed to verify email notification columns: {}", e.getMessage(), e);
            available = false;
        }

        emailNotificationColumnsAvailable = available;
        return available;
    }

    private boolean hasEmailNotificationRecipientColumn() {
        if (emailNotificationRecipientColumnAvailable != null) {
            return emailNotificationRecipientColumnAvailable;
        }

        boolean available = false;
        try (Connection conn = getConnection()) {
            DatabaseMetaData metaData = conn.getMetaData();
            available = hasColumn(metaData, "wlan_user_data", "email_notification_recipient");
        } catch (SQLException e) {
            logger.error("EMAIL QUERY: Failed to verify email notification recipient column: {}", e.getMessage(), e);
            available = false;
        }

        emailNotificationRecipientColumnAvailable = available;
        return available;
    }

    private boolean hasColumn(DatabaseMetaData metaData, String tableName, String columnName) throws SQLException {
        try (ResultSet rs = metaData.getColumns(null, null, tableName, columnName)) {
            return rs.next();
        }
    }

    /**
     * Update email notification status for a user
     *
     * @param userIdentifier User identifier
     * @param success Whether email was sent successfully
     * @param recipient Email address where notification was sent
     * @param errorMessage Error message if sending failed
     * @return true if update was successful
     */
    public boolean updateEmailNotificationStatus(String userIdentifier, boolean success, String recipient, String errorMessage) {
        long startTime = System.currentTimeMillis();
        String sql = "UPDATE wlan_user_data SET " +
                     "email_notification_sent = ?, " +
                     "email_notification_status = ?, " +
                     "email_notification_sent_at = ?, " +
                     "email_notification_recipient = ?, " +
                     "email_notification_attempts = email_notification_attempts + 1, " +
                     "last_email_error = ? " +
                     "WHERE user_identifier = ?";

        String status = success ? "sent" : "failed";
        logger.info("EMAIL UPDATE: Updating notification status | User: '{}' | Success: {} | Status: '{}'",
            userIdentifier, success, status);

        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            Timestamp currentTime = success ? new Timestamp(System.currentTimeMillis()) : null;
            pstmt.setBoolean(1, success);
            pstmt.setString(2, status);
            pstmt.setTimestamp(3, currentTime);
            pstmt.setString(4, recipient);
            pstmt.setString(5, errorMessage);
            pstmt.setString(6, userIdentifier);

            int affectedRows = pstmt.executeUpdate();
            long processingTime = System.currentTimeMillis() - startTime;

            if (affectedRows > 0) {
                logger.info("EMAIL UPDATE SUCCESS: Notification status updated | User: '{}' | Recipient: '{}' | Time: {}ms",
                    userIdentifier, recipient, processingTime);
                return true;
            } else {
                logger.warn("EMAIL UPDATE WARNING: No rows affected | User: '{}' | Time: {}ms",
                    userIdentifier, processingTime);
                return false;
            }

        } catch (SQLException e) {
            long processingTime = System.currentTimeMillis() - startTime;
            logger.error("EMAIL UPDATE ERROR: Failed to update notification status | User: '{}' | Error: '{}' | Time: {}ms",
                userIdentifier, e.getMessage(), processingTime, e);
            return false;
        }
    }

    /**
     * Reset email notification status for testing purposes
     * Use with caution - only for testing!
     *
     * @param userIdentifier User identifier to reset
     * @return true if reset was successful
     */
    public boolean resetEmailNotificationStatus(String userIdentifier) {
        String sql = "UPDATE wlan_user_data SET " +
                     "email_notification_sent = FALSE, " +
                     "email_notification_status = NULL, " +
                     "email_notification_sent_at = NULL, " +
                     "email_notification_recipient = NULL, " +
                     "email_notification_attempts = 0, " +
                     "last_email_error = NULL " +
                     "WHERE user_identifier = ?";

        logger.warn("EMAIL RESET: Resetting notification status for user: {}", userIdentifier);

        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, userIdentifier);
            int affectedRows = pstmt.executeUpdate();

            if (affectedRows > 0) {
                logger.info("EMAIL RESET SUCCESS: Notification status reset for user: {}", userIdentifier);
                return true;
            } else {
                logger.warn("EMAIL RESET WARNING: No rows affected for user: {}", userIdentifier);
                return false;
            }

        } catch (SQLException e) {
            logger.error("EMAIL RESET ERROR: Failed to reset notification status for user {}: {}",
                userIdentifier, e.getMessage(), e);
            return false;
        }
    }
} 
