package com.mycom.services;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.commons.lang3.StringUtils;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.mycom.dao.WlanUserDataDao;
import com.mycom.process.CsvModel;
import com.mycom.process.RoamDataModel;
import com.mycom.process.wlanUserData;
import com.mycom.services.EmailResult;

public class wlanUserDataHandler {
  private static final Logger logger = LoggerFactory.getLogger(wlanUserDataHandler.class);
  private final EmailService emailService;
  private boolean sendEmailNotifications = false;
  private final WlanUserDataDao wlanUserDataDao;

  public wlanUserDataHandler() {
    // Initialize email service with default config
    this.emailService = new EmailService("email.properties");
    this.sendEmailNotifications = true;
    this.wlanUserDataDao = new WlanUserDataDao("db.properties");
  }

  public wlanUserDataHandler(String emailConfigFile, boolean enableEmails) {
    // Initialize email service with custom config
    this.emailService = new EmailService(emailConfigFile);
    this.sendEmailNotifications = enableEmails;
    this.wlanUserDataDao = new WlanUserDataDao("db.properties");
  }

  public List<wlanUserData> handleWlanUserData(List<RoamDataModel> roamDataList,
      List<CsvModel> csvDataList) throws Exception {
    logger.info("Starting handleWlanUserData processing");
    logger.debug("Input data - roamDataList size: {}, csvDataList size: {}", 
        roamDataList != null ? roamDataList.size() : 0,
        csvDataList != null ? csvDataList.size() : 0);

    List<wlanUserData> wlanUsers = new ArrayList<>();
    
    // Maps to track user information
    Map<String, String> userInfoMap = new HashMap<>();     // username -> userInfo JSON
    Map<String, wlanUserData> userDataMap = new HashMap<>(); // username -> wlanUserData object
    // Map to track IP addresses and usernames
    Map<String, String> ipToUsernameMap = new HashMap<>(); // IP -> username

    // First process any wlan_users from roamDataList and map IPs to usernames if available
    if (roamDataList != null && !roamDataList.isEmpty()) {
      logger.info("Processing {} roam data records for user information", roamDataList.size());
      
      for (RoamDataModel roamData : roamDataList) {
        String ipAddr = roamData.getIp_addr();
        String username = roamData.getWlan_user();
        String timestamp = roamData.getS_dt();
        String reason = roamData.getLk_reason();
        
        logger.info("Processing roam data record: IP={}, user={}, time={}, reason={}", 
            ipAddr, username, timestamp, reason);
        
        // Map IP to username for later use with CSV data
        if (StringUtils.isNotEmpty(ipAddr)) {
          // IP mapping functionality disabled
          /*
          // Convert internal IP format (120.109.x.y) to the format used in CSV (10.255.x.y)
          String mappedIp = mapInternalToExternalIP(ipAddr);
          if (StringUtils.isNotEmpty(username)) {
            ipToUsernameMap.put(mappedIp, username);
            logger.debug("Mapped IP {} to username {}", mappedIp, username);
          }
          */
          // Use original IP without mapping
          if (StringUtils.isNotEmpty(username)) {
            ipToUsernameMap.put(ipAddr, username);
            logger.info("Associated IP {} with username {}", ipAddr, username);
          }
        }
        
        if (StringUtils.isNotEmpty(username)) {
          logger.info("Processing wlan_user: {}", username);
          
          // Only lookup API info if not already processed
          if (!userInfoMap.containsKey(username)) {
            try {
              String userInfo = lookupUserInfo(username);
              userInfoMap.put(username, userInfo);
            } catch (Exception e) {
              logger.error("Error looking up info for wlan_user {}: {}", username, e.getMessage());
              userInfoMap.put(username, ""); // Store empty on error
            }
          }
          
          // Get or create wlanUserData for this user
          wlanUserData userData = userDataMap.computeIfAbsent(username, k -> {
            wlanUserData newData = new wlanUserData();
            newData.setWlanUser(username);
            newData.setWlanUserInfo(userInfoMap.get(username));
            return newData;
          });
          
          // Add event with timestamp if it exists
          String event = reason != null ? reason : "";
          
          if (!event.isEmpty() && StringUtils.isNotEmpty(timestamp)) {
            userData.addEventWithTime(event, timestamp);
            logger.debug("Added event for {}: {} at {}", username, event, timestamp);
            
            // Update latest timestamp for sorting purposes
            if (userData.getEarliestTimestamp() == null || 
                userData.getEarliestTimestamp().isEmpty() ||
                wlanUserData.compareTimestamps(timestamp, userData.getEarliestTimestamp()) > 0) {
              userData.setEarliestTimestamp(timestamp);
              logger.debug("Updated timestamp for user {} to {}", username, timestamp);
            }
          }
        }
      }
    }

    // Process all records from csvDataList
    if (csvDataList != null && !csvDataList.isEmpty()) {
      logger.info("Processing {} CSV records", csvDataList.size());
      
      for (CsvModel csvData : csvDataList) {
        // Process source user/IP
        String srcIp = csvData.getSrcIp();
        String srcUser = csvData.getSrc_user();
        String logTime = csvData.getLogTime();
        String event = csvData.getEvent();
        String srcMac = csvData.getSrcMac(); // Extract MAC address
        
        // Use netflow lk_reason as fallback when event is empty
        if (StringUtils.isEmpty(event) && StringUtils.isNotEmpty(csvData.getNetflowReason())) {
          event = "[Netflow] " + csvData.getNetflowReason();
          logger.debug("Using netflow reason as event fallback: {}", event);
        }
        
        logger.info("Processing CSV record: src_user={}, src_ip={}, dst_ip={}, mac={}, time={}, event={}", 
            srcUser, srcIp, csvData.getDstIp(), srcMac, logTime, event);
        
        // If we have an IP but no username, check our IP to username map
        if (StringUtils.isEmpty(srcUser) && StringUtils.isNotEmpty(srcIp) && ipToUsernameMap.containsKey(srcIp)) {
          srcUser = ipToUsernameMap.get(srcIp);
          logger.info("Found username {} for IP {} from IP mapping", srcUser, srcIp);
        }
        
        // Process source user
        if (StringUtils.isNotEmpty(srcUser)) {
          // Only lookup API info if not already processed
          if (!userInfoMap.containsKey(srcUser)) {
            logger.info("Processing src_user from CSV: {}", srcUser);
            try {
              String srcInfo = lookupUserInfo(srcUser);
              userInfoMap.put(srcUser, srcInfo);
            } catch (Exception e) {
              logger.error("Error looking up info for src_user {}: {}", srcUser, e.getMessage());
              userInfoMap.put(srcUser, ""); // Store empty on error
            }
          }
          
          // Make final copies of variables for use in lambda
          final String finalSrcUser = srcUser;
          final String finalSrcMac = srcMac;
          
          // Get or create wlanUserData for this user
          wlanUserData userData = userDataMap.computeIfAbsent(finalSrcUser, k -> {
            wlanUserData newData = new wlanUserData();
            newData.setSrcUser(finalSrcUser);
            newData.setSrcUserInfo(userInfoMap.get(finalSrcUser));
            // Set MAC address if available
            if (StringUtils.isNotEmpty(finalSrcMac)) {
              newData.setMacAddress(finalSrcMac);
              logger.info("Setting MAC address {} for user {}", finalSrcMac, finalSrcUser);
            }
            return newData;
          });
          
          // Update MAC address if it's not already set and this record has one
          if ((userData.getMacAddress() == null || userData.getMacAddress().isEmpty()) && 
              StringUtils.isNotEmpty(srcMac)) {
            userData.setMacAddress(srcMac);
            logger.info("Updated MAC address to {} for user {}", srcMac, srcUser);
          }
          
          // Add event with timestamp if available
          if (StringUtils.isNotEmpty(event) && StringUtils.isNotEmpty(logTime)) {
            // Create a detailed event description
            StringBuilder detailedEvent = new StringBuilder();
            
            // Add source IP if available
            if (StringUtils.isNotEmpty(srcIp)) {
              detailedEvent.append("Source IP: ").append(srcIp).append(" ");
            }
            
            // Add destination IP if available
            if (StringUtils.isNotEmpty(csvData.getDstIp())) {
              detailedEvent.append("Destination IP: ").append(csvData.getDstIp()).append(" ");
            }
            
            // Add MAC address if available
            if (StringUtils.isNotEmpty(srcMac)) {
              detailedEvent.append("MAC: ").append(srcMac).append(" ");
            }
            
            // Add the original event
            detailedEvent.append(event);
            
            // Add the event with timestamp
            userData.addEventWithTime(detailedEvent.toString(), logTime);
            logger.info("Added event for user {}: {} at {}", srcUser, detailedEvent.toString(), logTime);
            
            // Update latest timestamp for sorting purposes
            if (userData.getEarliestTimestamp() == null || 
                userData.getEarliestTimestamp().isEmpty() ||
                wlanUserData.compareTimestamps(logTime, userData.getEarliestTimestamp()) > 0) {
              userData.setEarliestTimestamp(logTime);
              logger.debug("Updated timestamp for user {} to {}", srcUser, logTime);
            }
          } else {
            logger.debug("Skipping empty event or missing timestamp for user {}", srcUser);
          }
        } else if (StringUtils.isNotEmpty(srcIp)) {
          // If we don't have a username but have a source IP, create a placeholder entry
          String placeholderId = "ip-" + srcIp;
          
          // Make final copy of MAC for lambda
          final String finalSrcMac = srcMac;
          
          wlanUserData userData = userDataMap.computeIfAbsent(placeholderId, k -> {
            wlanUserData newData = new wlanUserData();
            newData.setSrcUser(srcIp); // Use IP as username
            // Set MAC address if available for IP-based entries too
            if (StringUtils.isNotEmpty(finalSrcMac)) {
              newData.setMacAddress(finalSrcMac);
              logger.info("Setting MAC address {} for IP {}", finalSrcMac, srcIp);
            }
            return newData;
          });
          
          // Update MAC address if needed
          if ((userData.getMacAddress() == null || userData.getMacAddress().isEmpty()) && 
              StringUtils.isNotEmpty(srcMac)) {
            userData.setMacAddress(srcMac);
            logger.info("Updated MAC address to {} for IP {}", srcMac, srcIp);
          }
          
          // Add the event if we have one
          if (StringUtils.isNotEmpty(event) && StringUtils.isNotEmpty(logTime)) {
            StringBuilder detailedEvent = new StringBuilder();
            detailedEvent.append("Source IP: ").append(srcIp).append(" ");
            
            if (StringUtils.isNotEmpty(csvData.getDstIp())) {
              detailedEvent.append("Destination IP: ").append(csvData.getDstIp()).append(" ");
            }
            
            // Add MAC address to event if available
            if (StringUtils.isNotEmpty(srcMac)) {
              detailedEvent.append("MAC: ").append(srcMac).append(" ");
            }
            
            detailedEvent.append(event);
            
            userData.addEventWithTime(detailedEvent.toString(), logTime);
            logger.debug("Added event for IP {}: {} at {}", srcIp, detailedEvent.toString(), logTime);
            
            if (userData.getEarliestTimestamp() == null || 
                userData.getEarliestTimestamp().isEmpty() ||
                wlanUserData.compareTimestamps(logTime, userData.getEarliestTimestamp()) > 0) {
              userData.setEarliestTimestamp(logTime);
            }
          }
        }
        
        // Process destination user (much simpler as it's less important)
        if (StringUtils.isNotEmpty(csvData.getDst_user())) {
          String dstUser = csvData.getDst_user();
          
          // Only lookup API info if not already processed
          if (!userInfoMap.containsKey(dstUser)) {
            logger.info("Processing dst_user from CSV: {}", dstUser);
            try {
              String dstInfo = lookupUserInfo(dstUser);
              userInfoMap.put(dstUser, dstInfo);
            } catch (Exception e) {
              logger.error("Error looking up info for dst_user {}: {}", dstUser, e.getMessage());
              userInfoMap.put(dstUser, ""); // Store empty on error
            }
          }
          
          // Get or create wlanUserData for this user
          wlanUserData userData = userDataMap.computeIfAbsent(dstUser, k -> {
            wlanUserData newData = new wlanUserData();
            newData.setDstUser(dstUser);
            newData.setDstUserInfo(userInfoMap.get(dstUser));
            return newData;
          });
          
          // Add event with timestamp if it exists
          if (StringUtils.isNotEmpty(event) && StringUtils.isNotEmpty(logTime)) {
            userData.addEventWithTime(event, logTime);
            logger.debug("Added event for {}: {} at {}", dstUser, event, logTime);
          }
        }
      }
    }

    // Create list from the user map values
    wlanUsers.addAll(userDataMap.values());

    // Save processed data to the database
    logger.info("Attempting to save/update {} wlan user records to the database.", wlanUsers.size());
    for (wlanUserData user : wlanUsers) {
        try {
            wlanUserDataDao.saveOrUpdateWlanUserData(user);
        } catch (Exception e) {
            logger.error("Failed to save user data for identifier {}: {}", user.getSrcUser(), e.getMessage(), e);
            // Decide if you want to stop processing or continue with others
        }
    }
    logger.info("Finished saving/updating wlan user records to the database.");

    // Send email notifications if enabled
    if (sendEmailNotifications && !wlanUsers.isEmpty()) {
      sendEmailNotifications(wlanUsers);
    }

    logger.info("Completed handleWlanUserData processing. Total users processed: {}", wlanUsers.size());
    return wlanUsers;
  }

  /**
   * Maps internal IP (120.109.x.y) to external IP format (10.255.x.y) used in CSV records
   * @param internalIp The internal IP from netflow records
   * @return The mapped external IP if matching pattern, otherwise the original IP
   */
  private String mapInternalToExternalIP(String internalIp) {
    // Functionality disabled - return original IP without mapping
    return internalIp;
    
    /* Original implementation:
    if (StringUtils.isEmpty(internalIp)) {
      return internalIp;
    }
    
    // Map 120.109.251.113 pattern to 10.255.x.y pattern
    if (internalIp.startsWith("120.109.")) {
      String[] parts = internalIp.split("\\.");
      if (parts.length == 4) {
        // Map IP based on pattern - this is a simplified example, adjust as needed
        return "10.255." + parts[2] + "." + parts[3];
      }
    }
    
    // If not matching our pattern, return as is
    return internalIp;
    */
  }

  /**
   * Send email notifications to all users in the list
   * @param wlanUsers List of users to notify
   */
  private void sendEmailNotifications(List<wlanUserData> wlanUsers) {
    try {
      int sentCount = 0;
      int sentToUserCount = 0;
      int sentToAdminCount = 0;
      
      for (wlanUserData user : wlanUsers) {
        EmailResult result = emailService.sendEmail(user);
        if (result.isSuccess()) {
          sentCount++;
          if (result.isSentToUser()) {
            sentToUserCount++;
          } else {
            sentToAdminCount++;
          }
        }
      }
      logger.info("Sent {} email notifications out of {} users ({} to user accounts, {} to admin)", 
          sentCount, wlanUsers.size(), sentToUserCount, sentToAdminCount);
    } catch (Exception e) {
      logger.error("Error sending email notifications: {}", e.getMessage(), e);
    }
  }

  /**
   * Send email notification to a specific user
   * @param userData User data to use for notification
   * @return true if the email was sent successfully
   */
  public boolean sendEmailNotification(wlanUserData userData) {
    if (!sendEmailNotifications || userData == null) {
      return false;
    }
    
    try {
      EmailResult result = emailService.sendEmail(userData);
      if (result.isSuccess()) {
        if (result.isSentToUser()) {
          logger.info("Email sent to user account: {}", result.getRecipientAddress());
        } else {
          logger.info("Email sent to admin (nc.net@tc.edu.tw) for user without registered email");
        }
      }
      return result.isSuccess();
    } catch (Exception e) {
      logger.error("Error sending email notification: {}", e.getMessage(), e);
      return false;
    }
  }

  /**
   * Extract username suitable for email from wlanUserData
   * @param userData The user data
   * @return Extracted username for email
   */
  public String extractEmailUsername(wlanUserData userData) {
    if (userData == null) {
      return "";
    }
    
    // Try src_user first, then wlan_user if available
    String username = userData.getSrcUser();
    if (username == null || username.isEmpty()) {
      username = userData.getWlanUser();
    }
    
    // Just return the username - email construction is now handled by wlanUserData.getEmailAddress()
    return username;
  }

  private String lookupUserInfo(String username) throws Exception {
    logger.info("Making API call to lookup user info for username: {}", username);
    String configuredUrl = System.getenv("USER_API_URL");
    String apiUrl = StringUtils.isNotBlank(configuredUrl)
        ? configuredUrl.trim()
        : "https://service-api.tc.edu.tw/misc-func";

    String apiUser = System.getenv("USER_API_USERNAME");
    String apiPass = System.getenv("USER_API_PASSWORD");
    if (StringUtils.isBlank(apiUser) || StringUtils.isBlank(apiPass)) {
      throw new IllegalStateException(
          "User lookup API credentials not configured: set USER_API_USERNAME and USER_API_PASSWORD environment variables");
    }
    
    try {
      URL url = new URL(apiUrl);
      HttpURLConnection connection = (HttpURLConnection) url.openConnection();

      // Set basic auth from environment variables
      String auth = apiUser.trim() + ":" + apiPass;
      String encodedAuth = Base64.getEncoder().encodeToString(auth.getBytes(StandardCharsets.UTF_8));
      connection.setRequestProperty("Authorization", "Basic " + encodedAuth);

      // Set request properties
      connection.setRequestMethod("POST");
      connection.setRequestProperty("Content-Type", "application/json; utf-8");
      connection.setRequestProperty("Accept", "application/json");
      connection.setDoOutput(true);

      // Create request body
      JSONObject requestBody = new JSONObject()
          .put("action", "getUserAccount")
          .put("username", username);

      logger.info("Sending request to API with body: {}", requestBody);

      // Send request
      try (var os = connection.getOutputStream()) {
        byte[] input = requestBody.toString().getBytes(StandardCharsets.UTF_8);
        os.write(input, 0, input.length);
      }

      // Read response
      try (BufferedReader br = new BufferedReader(new InputStreamReader(
          connection.getInputStream(), StandardCharsets.UTF_8))) {
        StringBuilder response = new StringBuilder();
        String responseLine;
        while ((responseLine = br.readLine()) != null) {
          response.append(responseLine.trim());
        }
        String responseStr = response.toString();
        
        // Parse JSON and handle Unicode characters
        JSONObject jsonResponse = new JSONObject(responseStr);
        String truename = jsonResponse.optString("truename", "");
        String edu_no = jsonResponse.optString("edu_no", "");
        String boe_unit_id = jsonResponse.optString("boe_unit_id", "");
        
        // Create a formatted response with decoded Unicode
        JSONObject formattedResponse = new JSONObject()
            .put("username", username)
            .put("truename", truename)  // JSONObject automatically handles Unicode encoding
            .put("edu_no", edu_no)
            .put("boe_unit_id", boe_unit_id);
            
        logger.info("Processed API response for {}: {}", username, formattedResponse.toString());
        return formattedResponse.toString();
      }
    } catch (Exception e) {
      logger.error("Error looking up user info for {}: {}", username, e.getMessage(), e);
      throw e;
    }
  }

  /**
   * Get email address from username
   * @param username The username
   * @return Full email address
   */
  private String getEmailAddress(String username) {
    if (username == null || username.isEmpty()) {
      return "root@localhost";
    }
    return username + "@localhost";
  }
}
