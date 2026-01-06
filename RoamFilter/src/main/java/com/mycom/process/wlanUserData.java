package com.mycom.process;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public class wlanUserData implements Serializable {

  private static final long serialVersionUID = 1L;
  
  private String wlanUser;
  private String wlanUserInfo;
  private String srcUser;
  private String srcUserInfo;
  private String dstUser;
  private String dstUserInfo;
  private String event;
  private String macAddress; // New field for MAC address
  
  // Earliest timestamp for sorting
  private String earliestTimestamp;
  
  // New fields to store multiple events with timestamps
  private Map<String, String> eventTimeMap = new LinkedHashMap<>(); // event -> timestamp
  private String blacklistStatus; // Added for tracking blacklist status
  private String blacklistRemovalStatus; // "pending", "success", "failure", null
  private boolean isRemovalRequested;    // Flag for removal request
  private LocalDateTime removalRequestedAt; // Timestamp of removal request
  private String emailNotificationStatus;
  private String emailNotificationRecipient;
  
  public wlanUserData() {
  }
  
  public String getWlanUser() {
    return wlanUser;
  }
  
  public void setWlanUser(String wlanUser) {
    this.wlanUser = wlanUser;
  }
  
  public String getWlanUserInfo() {
    return wlanUserInfo;
  }
  
  public void setWlanUserInfo(String wlanUserInfo) {
    this.wlanUserInfo = wlanUserInfo;
  }
  
  public String getSrcUser() {
    return srcUser;
  }
  
  public void setSrcUser(String srcUser) {
    this.srcUser = srcUser;
  }
  
  public String getSrcUserInfo() {
    return srcUserInfo;
  }
  
  public void setSrcUserInfo(String srcUserInfo) {
    this.srcUserInfo = srcUserInfo;
  }
  
  public String getDstUser() {
    return dstUser;
  }
  
  public void setDstUser(String dstUser) {
    this.dstUser = dstUser;
  }
  
  public String getDstUserInfo() {
    return dstUserInfo;
  }
  
  public void setDstUserInfo(String dstUserInfo) {
    this.dstUserInfo = dstUserInfo;
  }
  
  public String getEvent() {
    return event;
  }
  
  public void setEvent(String event) {
    this.event = event;
  }
  
  // Getter and setter for MAC address
  public String getMacAddress() {
    return macAddress;
  }
  
  public void setMacAddress(String macAddress) {
    this.macAddress = macAddress;
  }
  
  // New methods for the event-time map
  public Map<String, String> getEventTimeMap() {
    return eventTimeMap;
  }
  
  public void setEventTimeMap(Map<String, String> eventTimeMap) {
    this.eventTimeMap = eventTimeMap;
  }
  
  public void addEventWithTime(String event, String timestamp) {
    if (event != null && !event.isEmpty()) {
      // Create a unique key for the event to prevent duplicates
      String eventKey = timestamp + "_" + event;
      
      // Always add the event with its timestamp
      this.eventTimeMap.put(eventKey, timestamp != null ? timestamp : "");
      
      // Update latest timestamp for sorting only
    if (timestamp != null && !timestamp.isEmpty()) {
      if (earliestTimestamp == null || earliestTimestamp.isEmpty() || 
            compareTimestamps(timestamp, earliestTimestamp) > 0) {
        earliestTimestamp = timestamp;
        }
      }
    }
  }
  
  public String getEarliestTimestamp() {
    return earliestTimestamp;
  }
  
  public void setEarliestTimestamp(String earliestTimestamp) {
    this.earliestTimestamp = earliestTimestamp;
  }
  
  /**
   * Create a comparator for sorting wlanUserData objects by timestamp
   * Returns data in reverse chronological order (latest first)
   */
  public static Comparator<wlanUserData> getTimestampComparator() {
    return new Comparator<wlanUserData>() {
      @Override
      public int compare(wlanUserData user1, wlanUserData user2) {
        String ts1 = user1.getEarliestTimestamp();
        String ts2 = user2.getEarliestTimestamp();
        
        // Handle null or empty timestamps
        if (ts1 == null || ts1.isEmpty()) {
          return (ts2 == null || ts2.isEmpty()) ? 0 : 1; // Null timestamps go last
        }
        if (ts2 == null || ts2.isEmpty()) {
          return -1; // Non-null comes before null
        }
        
        // Compare timestamps in reverse order (latest first)
        return compareTimestamps(ts2, ts1); // Reverse order of comparison
      }
    };
  }
  
  /**
   * Create a comparator for sorting event entries by timestamp 
   * Returns data in reverse chronological order (latest first)
   */
  public Comparator<String> getEventComparator() {
    return new Comparator<String>() {
      @Override
      public int compare(String event1, String event2) {
        String timestamp1 = eventTimeMap.get(event1);
        String timestamp2 = eventTimeMap.get(event2);
        
        // If timestamps are equal or missing, compare events
        if (timestamp1 == null || timestamp2 == null || 
            timestamp1.isEmpty() || timestamp2.isEmpty() ||
            timestamp1.equals(timestamp2)) {
          return event1.compareTo(event2);
        }
        
        // Compare timestamps in reverse order (latest first)
        return compareTimestamps(timestamp2, timestamp1); // Reverse order of comparison
      }
    };
  }
  
  public List<String> getFormattedEventTimeList() {
    List<String> formattedList = new ArrayList<>();
    
    // Create a list of entries to sort
    List<Map.Entry<String, String>> entries = new ArrayList<>(eventTimeMap.entrySet());
    
    // Sort entries by timestamp in reverse chronological order (latest first)
    entries.sort((e1, e2) -> {
      String t1 = e1.getValue();
      String t2 = e2.getValue();
      
      if (t1 == null || t2 == null || t1.isEmpty() || t2.isEmpty()) {
        return 0;
      }
      
      return compareTimestamps(t2, t1); // Reverse order for latest first
    });
    
    // Create formatted list from sorted entries
    for (Map.Entry<String, String> entry : entries) {
      String eventKey = entry.getKey();
      String time = entry.getValue();
      
      // Extract the actual event from the key (remove timestamp prefix)
      String event = eventKey.substring(eventKey.indexOf('_') + 1);
      
      if (!time.isEmpty()) {
        formattedList.add(time + ": " + event);
      } else {
        formattedList.add(event);
      }
    }
    
    return formattedList;
  }
  
  /**
   * Compare two timestamp strings in the format "yyyy-MM-dd HH:mm:ss"
   * @return negative if ts1 < ts2, positive if ts1 > ts2, 0 if equal
   */
  public static int compareTimestamps(String ts1, String ts2) {
    DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    try {
      LocalDateTime dt1 = LocalDateTime.parse(ts1, formatter);
      LocalDateTime dt2 = LocalDateTime.parse(ts2, formatter);
      return dt1.compareTo(dt2);
    } catch (DateTimeParseException e) {
      // Fall back to string comparison if parsing fails
      return ts1.compareTo(ts2);
    }
  }

  @Override
  public String toString() {
    return "WlanUserData{" +
        "wlanUser='" + wlanUser + "'" +
        ", srcUser='" + srcUser + "'" +
        ", dstUser='" + dstUser + "'" +
        ", macAddress='" + macAddress + "'" +
        '}';
  }

  public String getEmailAddress() {
    if (srcUser != null && !srcUser.isEmpty()) {
        return srcUser + "@tc.edu.tw"; // Replace with actual domain
        //return "root@localhost";
    }
    return "root@localhost";
  }

  // Getter and setter for blacklistStatus
  public String getBlacklistStatus() {
    return blacklistStatus;
  }

  public void setBlacklistStatus(String blacklistStatus) {
    this.blacklistStatus = blacklistStatus;
  }

  public String getBlacklistRemovalStatus() {
    return blacklistRemovalStatus;
  }

  public void setBlacklistRemovalStatus(String blacklistRemovalStatus) {
    this.blacklistRemovalStatus = blacklistRemovalStatus;
  }

  public boolean isRemovalRequested() {
    return isRemovalRequested;
  }

  public void setRemovalRequested(boolean isRemovalRequested) {
    this.isRemovalRequested = isRemovalRequested;
  }

  public LocalDateTime getRemovalRequestedAt() {
    return removalRequestedAt;
  }

  public void setRemovalRequestedAt(LocalDateTime removalRequestedAt) {
    this.removalRequestedAt = removalRequestedAt;
  }

  public String getEmailNotificationStatus() {
    return emailNotificationStatus;
  }

  public void setEmailNotificationStatus(String emailNotificationStatus) {
    this.emailNotificationStatus = emailNotificationStatus;
  }

  public String getEmailNotificationRecipient() {
    return emailNotificationRecipient;
  }

  public void setEmailNotificationRecipient(String emailNotificationRecipient) {
    this.emailNotificationRecipient = emailNotificationRecipient;
  }

}
