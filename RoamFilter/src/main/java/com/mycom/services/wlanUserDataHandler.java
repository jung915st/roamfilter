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

import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.mycom.process.CsvModel;
import com.mycom.process.RoamDataModel;
import com.mycom.process.wlanUserData;

public class wlanUserDataHandler {
  private static final Logger logger = LoggerFactory.getLogger(wlanUserDataHandler.class);
  private final EmailService emailService;
  private boolean sendEmailNotifications = false;

  public wlanUserDataHandler() {
    // Initialize email service with default config
    this.emailService = new EmailService("email.properties");
    this.sendEmailNotifications = true;
  }

  public wlanUserDataHandler(String emailConfigFile, boolean enableEmails) {
    // Initialize email service with custom config
    this.emailService = new EmailService(emailConfigFile);
    this.sendEmailNotifications = enableEmails;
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

    // First process any wlan_users from roamDataList
    if (roamDataList != null && !roamDataList.isEmpty()) {
      for (RoamDataModel roamData : roamDataList) {
        if (roamData.getWlan_user() != null && !roamData.getWlan_user().isEmpty()) {
          String username = roamData.getWlan_user();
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
          String event = roamData.getLk_reason() != null ? roamData.getLk_reason() : "";
          String timestamp = roamData.getS_dt() != null ? roamData.getS_dt() : "";
          
          if (!event.isEmpty()) {
            userData.addEventWithTime(event, timestamp);
            logger.debug("Added event for {}: {} at {}", username, event, timestamp);
          }
        }
      }
    }

    // Process all users from csvDataList
    if (csvDataList != null && !csvDataList.isEmpty()) {
      for (CsvModel csvData : csvDataList) {
        // Process source user
        if (csvData.getSrc_user() != null && !csvData.getSrc_user().isEmpty()) {
          String srcUser = csvData.getSrc_user();
          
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
          
          // Get or create wlanUserData for this user
          wlanUserData userData = userDataMap.computeIfAbsent(srcUser, k -> {
            wlanUserData newData = new wlanUserData();
            newData.setSrcUser(srcUser);
            newData.setSrcUserInfo(userInfoMap.get(srcUser));
            return newData;
          });
          
          // Add event with timestamp if it exists
          String event = csvData.getEvent() != null ? csvData.getEvent() : "";
          String timestamp = csvData.getLogTime() != null ? csvData.getLogTime() : "";
          
          if (!event.isEmpty()) {
            // Create a detailed event description
            StringBuilder detailedEvent = new StringBuilder();
            
            // Add source IP if available
            if (csvData.getSrcIp() != null && !csvData.getSrcIp().isEmpty()) {
              detailedEvent.append("Source IP: ").append(csvData.getSrcIp()).append(" ");
            }
            
            // Add destination IP if available
            if (csvData.getDstIp() != null && !csvData.getDstIp().isEmpty()) {
              detailedEvent.append("Destination IP: ").append(csvData.getDstIp()).append(" ");
            }
            
            // Add the original event
            detailedEvent.append(event);
            
            // Always add the event regardless of timestamp comparison
            userData.addEventWithTime(detailedEvent.toString(), timestamp);
            logger.info("Added event for user {}: {} at {}", srcUser, detailedEvent.toString(), timestamp);
            
            // Update latest timestamp for sorting purposes
            if (userData.getEarliestTimestamp() == null || 
                userData.getEarliestTimestamp().isEmpty() ||
                wlanUserData.compareTimestamps(timestamp, userData.getEarliestTimestamp()) > 0) {
              userData.setEarliestTimestamp(timestamp);
              logger.debug("Updated latest timestamp for user {} to {}", srcUser, timestamp);
            }
          } else {
            logger.debug("Skipping empty event for user {} at time {}", srcUser, timestamp);
          }
        }
        
        // Process destination user
        if (csvData.getDst_user() != null && !csvData.getDst_user().isEmpty()) {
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
          String event = csvData.getEvent() != null ? csvData.getEvent() : "";
          String timestamp = csvData.getLogTime() != null ? csvData.getLogTime() : "";
          
          if (!event.isEmpty()) {
            userData.addEventWithTime(event, timestamp);
            logger.debug("Added event for {}: {} at {}", dstUser, event, timestamp);
          }
        }
      }
    }

    // Create list from the user map values
    wlanUsers.addAll(userDataMap.values());

    // Send email notifications if enabled
    if (sendEmailNotifications && !wlanUsers.isEmpty()) {
      sendEmailNotifications(wlanUsers);
    }

    logger.info("Completed handleWlanUserData processing. Total users processed: {}", wlanUsers.size());
    return wlanUsers;
  }

  /**
   * Send email notifications to all users in the list
   * @param wlanUsers List of users to notify
   */
  private void sendEmailNotifications(List<wlanUserData> wlanUsers) {
    try {
      int sentCount = 0;
      for (wlanUserData user : wlanUsers) {
        if (emailService.sendEmail(user)) {
          sentCount++;
        }
      }
      logger.info("Sent {} email notifications out of {} users", sentCount, wlanUsers.size());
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
      return emailService.sendEmail(userData);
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
    String apiUrl = "https://service-api.tc.edu.tw/misc-func";
    
    try {
      URL url = new URL(apiUrl);
      HttpURLConnection connection = (HttpURLConnection) url.openConnection();

      // Set basic auth
      String auth = "tc_info:aOL^^KLPP";
      String encodedAuth = Base64.getEncoder().encodeToString(auth.getBytes());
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
