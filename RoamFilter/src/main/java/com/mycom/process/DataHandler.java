package com.mycom.process;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.mycom.services.ApiRequestHandler;
import com.mycom.services.DaoManager;

public class DataHandler {
  private static final Logger logger = LoggerFactory.getLogger(DataHandler.class);
  private List<CsvModel> csvData;
  private List<NoDataInfo> noDataList;
  private ApiRequestHandler requestHandler;

  public DataHandler() {
    this.csvData = new ArrayList<>();
    this.noDataList = new ArrayList<>();
    this.requestHandler = new ApiRequestHandler();
  }

  public static List<RoamDataModel> getRoamDataByUID(String id) {
    DaoManager dao = new DaoManager("db.properties");
    return dao.CheckDataByUID(id);
  }

  public static List<RoamDataModel> getRoamDataByIP(String ip) {
    DaoManager dao = new DaoManager("db.properties");
    return dao.CheckDataByIP(ip);
  }

  public static List<RoamDataModel> getDataListByIP(String ip) {
    DaoManager dao = new DaoManager("db.properties");
    return dao.CheckDataByIP(ip);
  }

  public static List<RoamDataModel> getDataListByUID(String id) {
    DaoManager dao = new DaoManager("db.properties");
    return dao.CheckDataByUID(id);
  }

  //get u_id = 895 教網中心無線網路
  public static List<RoamDataModel> getDataList() {
    DaoManager dao = new DaoManager("db.properties");
    return dao.CheckData();
  }

  public CsvDataResult getCsvDataWithNoDataInfo() throws Exception {
    DaoManager dao = new DaoManager("db.properties");
    List<RoamDataModel> data = dao.CheckData();
    logger.debug("Processing data entries: {}", data.size());
    
    CsvDataResult result = new CsvDataResult();

    if (dao.getLastError() != null) {
      result.setDbStatusMessage(dao.getLastError());
      logger.error("Aborting NCloud lookup due to Netflow MySQL connection issue: {}", dao.getLastError());
      return result;
    }

    if (data.isEmpty()) {
      logger.warn("No data found in database");
      return result;
    }

    List<CsvModel> allCsvData = new ArrayList<>();
    List<NoDataInfo> noDataInfoList = new ArrayList<>();
    int processedRecords = 0;
    int successfulRecords = 0;
    // Once the API reports it is disabled server-side (e.g. expired License MA)
    // we stop calling it and fall back to locally stored records for every record.
    boolean apiUnavailable = false;
    String apiStatusMessage = null;

    for (RoamDataModel raw : data) {
      String stime = raw.getS_dt();
      String etime = null;

      if (StringUtils.isEmpty(stime)) {
        logger.warn("Skipping record with empty start time: {}", raw.getLk_pid_id());
        continue;
      }

      // Log each record we're processing, particularly noting IPs of interest
      logger.info("Processing netflow record: ID={}, IP={}, reason={}, time={}",
          raw.getLk_pid_id(), raw.getIp_addr(), raw.getLk_reason(), stime);

      processedRecords++;

      try {
        // Add 60 seconds instead of 50 to ensure we capture all relevant events
        etime = requestHandler.addSecondsToTime(stime, 120);
        if (etime == null) {
          logger.error("Failed to calculate end time for start time: {}", stime);
          continue;
        }

        // API already known to be disabled: skip live calls, surface local records.
        if (apiUnavailable) {
          noDataInfoList.add(buildNoDataInfo(dao, raw, stime, etime));
          continue;
        }

        List<CsvModel> recordData = requestHandler.retrieveCsvData(stime, etime);
        if (recordData != null && !recordData.isEmpty()) {
          allCsvData.addAll(recordData);
          successfulRecords++;
          logger.info("Successfully retrieved {} CSV records for IP={}", 
              recordData.size(), raw.getIp_addr());
          dao.updateIpsUnlockState(raw.getIp_addr(), stime, etime);
        } else {
          logger.warn("No CSV data found for IP={}, reason={}, time={}", 
              raw.getIp_addr(), raw.getLk_reason(), stime);
          
          // If we failed with the 60 second window, try with a larger window (5 minutes)
          logger.info("Retrying with a 5-minute window for IP={}", raw.getIp_addr());
          String etimeExtended = requestHandler.addSecondsToTime(stime, 300);
          if (etimeExtended != null) {
            List<CsvModel> extendedData = requestHandler.retrieveCsvData(stime, etimeExtended);
            if (extendedData != null && !extendedData.isEmpty()) {
              allCsvData.addAll(extendedData);
              successfulRecords++;
              logger.info("Successfully retrieved {} CSV records with extended window for IP={}", 
                  extendedData.size(), raw.getIp_addr());
              dao.updateIpsUnlockState(raw.getIp_addr(), stime, etimeExtended);
            } else {
              // Both attempts failed - create NoDataInfo and query existing records
              logger.warn("No NCloud data found for srcip: {} with reason: {}", raw.getIp_addr(), raw.getLk_reason());
              noDataInfoList.add(buildNoDataInfo(dao, raw, stime, etimeExtended));
            }
          }
        }
      } catch (com.mycom.services.ApiUnavailableException e) {
        // API disabled server-side (e.g. expired License MA). Record the reason,
        // switch to fallback mode, and surface locally stored records instead.
        apiUnavailable = true;
        apiStatusMessage = e.getMessage();
        logger.error("NCloud API unavailable ({}). Falling back to local records for IP={}",
            e.getMessage(), raw.getIp_addr());
        noDataInfoList.add(buildNoDataInfo(dao, raw, stime, etime));
      } catch (Exception e) {
        logger.error("Error processing record {}: {}", raw.getLk_pid_id(), e.getMessage());
      }
    }

    logger.info("CSV data processing complete: {} records processed, {} successful, {} CSV records retrieved, {} no-data cases", 
        processedRecords, successfulRecords, allCsvData.size(), noDataInfoList.size());
    
    result.setCsvData(allCsvData);
    result.setNoDataList(noDataInfoList);
    result.setApiStatusMessage(apiStatusMessage);

    this.csvData = allCsvData;
    this.noDataList = noDataInfoList;

    return result;
  }

  /**
   * Builds a {@link NoDataInfo} for a record with no live NCloud data, populating
   * it with related historical IPS records (lk_ip4_in) and blacklist records
   * (wlan_user_data) so the UI can still render the issue's related messages.
   */
  private NoDataInfo buildNoDataInfo(DaoManager dao, RoamDataModel raw, String stime, String etime) {
    NoDataInfo noDataInfo = new NoDataInfo(raw.getIp_addr(), raw.getLk_reason(), stime, etime);

    // Query BOTH old IPS records AND new blacklist records
    try {
      // 1. Query old lk_ip4_in table for historical IPS records
      List<RoamDataModel> existingIpsRecords = dao.queryIpsRecordsByIpAndReason(raw.getIp_addr(), raw.getLk_reason());

      // Convert IPS records to NoDataInfo.IpsRecord format
      for (RoamDataModel existing : existingIpsRecords) {
        NoDataInfo.IpsRecord ipsRecord = new NoDataInfo.IpsRecord();
        ipsRecord.setSrcIp(existing.getIp_addr());
        // Extract destination IP from log if available
        if (existing.getLog() != null && !existing.getLog().isEmpty()) {
          String logEntry = existing.getLog().get(0);
          ipsRecord.setDstIp(extractDstIpFromLog(logEntry));
        }
        ipsRecord.setEvent(existing.getLk_reason());
        ipsRecord.setLogTime(existing.getS_dt());
        ipsRecord.setSrcUser(existing.getWlan_user());
        ipsRecord.setBlacklistRecord(false); // Old IPS record

        noDataInfo.addExistingRecord(ipsRecord);
      }

      logger.info("Found {} existing IPS records (lk_ip4_in) for IP: {}", existingIpsRecords.size(), raw.getIp_addr());

      // 2. Query NEW wlan_user_data table for blacklist records
      com.mycom.dao.WlanUserDataDao wlanDao = new com.mycom.dao.WlanUserDataDao("db.properties");
      List<com.mycom.process.wlanUserData> blacklistRecords = wlanDao.queryBlacklistRecordsByIpOrReason(raw.getIp_addr(), raw.getLk_reason());

      // Convert blacklist records to NoDataInfo.IpsRecord format
      for (com.mycom.process.wlanUserData wlanUser : blacklistRecords) {
        NoDataInfo.IpsRecord blacklistRecord = new NoDataInfo.IpsRecord();
        // Use available data from wlan_user_data
        blacklistRecord.setSrcUser(wlanUser.getSrcUser());
        blacklistRecord.setMacAddress(wlanUser.getMacAddress());
        blacklistRecord.setUserInfo(wlanUser.getSrcUserInfo());
        blacklistRecord.setLogTime(wlanUser.getEarliestTimestamp());
        blacklistRecord.setBlacklistRecord(true); // This is a blacklist record

        // Combine events into a single string
        if (wlanUser.getEventTimeMap() != null && !wlanUser.getEventTimeMap().isEmpty()) {
          StringBuilder eventsBuilder = new StringBuilder();
          int eventCount = 0;
          for (String eventKey : wlanUser.getEventTimeMap().keySet()) {
            if (eventCount > 0) eventsBuilder.append(", ");
            // Extract event description from key (format: "timestamp_eventDescription")
            String eventDesc = eventKey.contains("_") ? eventKey.substring(eventKey.indexOf('_') + 1) : eventKey;
            eventsBuilder.append(eventDesc);
            eventCount++;
            if (eventCount >= 3) break; // Limit to first 3 events
          }
          blacklistRecord.setEvent(eventsBuilder.toString());
        }

        // Set blacklist status if available
        blacklistRecord.setBlacklistStatus("Active in blacklist");

        noDataInfo.addExistingRecord(blacklistRecord);
      }

      logger.info("Found {} blacklist records (wlan_user_data) for IP: {}", blacklistRecords.size(), raw.getIp_addr());
      logger.info("Total records found: {} (IPS: {}, Blacklist: {})",
          existingIpsRecords.size() + blacklistRecords.size(),
          existingIpsRecords.size(),
          blacklistRecords.size());

    } catch (Exception e) {
      logger.error("Error querying existing records: {}", e.getMessage(), e);
    }

    return noDataInfo;
  }
  
  public List<CsvModel> getCsvData() throws Exception {
    CsvDataResult result = getCsvDataWithNoDataInfo();
    return result.getCsvData();
  }
  
  public List<NoDataInfo> getNoDataList() {
    return this.noDataList;
  }
  
  /**
   * Helper method to extract destination IP from log string
   */
  private String extractDstIpFromLog(String log) {
    if (StringUtils.isEmpty(log)) {
      return "";
    }
    
    // Try to extract IP pattern from log
    // Pattern: dstip=X.X.X.X or similar
    String[] parts = log.split("dstip=");
    if (parts.length > 1) {
      String ipPart = parts[1].split("[,\\s]")[0];
      return ipPart;
    }
    
    return "";
  }

  public List<CsvModel> getApiData() throws Exception {
    DaoManager dao = new DaoManager("db.properties");
    List<RoamDataModel> netflow = dao.CheckData();
    
    if (netflow.isEmpty()) {
      logger.warn("No netflow data found");
      return Collections.emptyList();
    }

    List<CsvModel> allApiData = new ArrayList<>();
    for (RoamDataModel raw : netflow) {
      String stime = raw.getS_dt();
      if (StringUtils.isEmpty(stime)) {
        logger.warn("Skipping record with empty start time: {}", raw.getLk_pid_id());
        continue;
      }
      
      try {
        String etime = requestHandler.addSecondsToTime(stime, 120); // Increased from 50 to 60 seconds
        if (etime == null) {
          logger.error("Failed to calculate end time for record {}", raw.getLk_pid_id());
          continue;
        }
        
        logger.info("Retrieving API data for IP={}, time={}", raw.getIp_addr(), stime);
        List<CsvModel> apiData = requestHandler.retrieveCsvData(stime, etime);
        if (apiData != null && !apiData.isEmpty()) {
          allApiData.addAll(apiData);
          logger.info("Successfully retrieved {} API records for IP={}", 
              apiData.size(), raw.getIp_addr());
        } else {
          logger.warn("No API data found for IP={}, reason={}, time={}", 
              raw.getIp_addr(), raw.getLk_reason(), stime);
        }
      } catch (Exception e) {
        logger.error("Error retrieving API data for record {}: {}", raw.getLk_pid_id(), e.getMessage());
  }
    }
    
    logger.info("Total API data records retrieved: {}", allApiData.size());
    return allApiData;
  }
}
