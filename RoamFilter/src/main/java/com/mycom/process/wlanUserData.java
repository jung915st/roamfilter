package com.mycom.process;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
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
  
  // Earliest timestamp for sorting
  private String earliestTimestamp;
  
  // New fields to store multiple events with timestamps
  private Map<String, String> eventTimeMap = new LinkedHashMap<>(); // event -> timestamp
  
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
  
  // New methods for the event-time map
  public Map<String, String> getEventTimeMap() {
    return eventTimeMap;
  }
  
  public void setEventTimeMap(Map<String, String> eventTimeMap) {
    this.eventTimeMap = eventTimeMap;
  }
  
  public void addEventWithTime(String event, String timestamp) {
    if (event != null && !event.isEmpty()) {
      this.eventTimeMap.put(event, timestamp != null ? timestamp : "");
      
      // Update earliest timestamp for sorting
      updateEarliestTimestamp(timestamp);
    }
  }
  
  private void updateEarliestTimestamp(String timestamp) {
    if (timestamp != null && !timestamp.isEmpty()) {
      if (earliestTimestamp == null || earliestTimestamp.isEmpty() || 
          compareTimestamps(timestamp, earliestTimestamp) < 0) {
        earliestTimestamp = timestamp;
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
    
    // Use TreeMap to sort by timestamp (latest first) if available
    Map<String, String> sortedEvents = new TreeMap<>(getEventComparator());
    
    // Add all entries to the sorted map
    sortedEvents.putAll(eventTimeMap);
    
    // Create formatted list from sorted entries
    for (Map.Entry<String, String> entry : sortedEvents.entrySet()) {
      String event = entry.getKey();
      String time = entry.getValue();
      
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
  private static int compareTimestamps(String ts1, String ts2) {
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
        "wlanUser='" + wlanUser + '\'' +
        ", srcUser='" + srcUser + '\'' +
        ", dstUser='" + dstUser + '\'' +
        '}';
  }

  public String getEmailAddress() {
    if (srcUser != null && !srcUser.isEmpty()) {
        //return srcUser + "@localhost"; // Replace with actual domain
        return "root@localhost";
    }
    return "root@localhost";
  }

}
