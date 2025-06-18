package com.mycom.process;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.mycom.model.NetflowData;
import com.mycom.services.ApiRequestHandler;
import com.mycom.services.DaoManager;

public class DataHandler {
  private static final Logger logger = LoggerFactory.getLogger(DataHandler.class);
  private List<CsvModel> csvData;
  private ApiRequestHandler requestHandler;
  private static final int FETCH_WINDOW_BEFORE_SECONDS = 60; // seconds before netflow timestamp
  private static final int FETCH_WINDOW_AFTER_SECONDS = 300;  // seconds after netflow timestamp

  public DataHandler() {
    this.csvData = new ArrayList<>();
    this.requestHandler = new ApiRequestHandler();
  }

  public static List<NetflowData> getRoamDataByUID(String id) {
    DaoManager dao = new DaoManager("db.properties");
    return dao.CheckDataByUID(id);
  }

  public static List<NetflowData> getRoamDataByIP(String ip) {
    DaoManager dao = new DaoManager("db.properties");
    return dao.CheckDataByIP(ip);
  }

  public static List<NetflowData> getDataListByIP(String ip) {
    DaoManager dao = new DaoManager("db.properties");
    return dao.CheckDataByIP(ip);
  }

  public static List<NetflowData> getDataListByUID(String id) {
    DaoManager dao = new DaoManager("db.properties");
    return dao.CheckDataByUID(id);
  }

  //get u_id = 895 教網中心無線網路
  public static List<NetflowData> getDataList() {
    DaoManager dao = new DaoManager("db.properties");
    return dao.CheckData();
  }

  public List<CsvModel> getCsvData() throws Exception {
    DaoManager dao = new DaoManager("db.properties");
    List<NetflowData> data = dao.CheckData();
    logger.debug("Processing data entries: {}", data.size());
    
    if (data.isEmpty()) {
      logger.warn("No data found in database");
      return Collections.emptyList();
    }

    List<CsvModel> allCsvData = new ArrayList<>();
    int processedRecords = 0;
    int successfulRecords = 0;
    
    for (NetflowData raw : data) {
      String stimeOriginal = raw.getStartTimeAsString();
      // Start the query earlier than the netflow timestamp to compensate for clock skew
      String stime = requestHandler.addSecondsToTime(stimeOriginal, -FETCH_WINDOW_BEFORE_SECONDS);
      if (stime == null) {
        // Fallback to original timestamp if parsing failed
        stime = stimeOriginal;
      }
      String etime = null;
      
      if (StringUtils.isEmpty(stime)) {
        logger.warn("Skipping record with empty start time: {}", raw.getId());
        continue;
      }
      
      // Log each record we're processing, particularly noting IPs of interest
      logger.info("Processing netflow record: ID={}, IP={}, reason={}, time={}", 
          raw.getId(), raw.getIpAddress(), raw.getReason(), stime);
      
      processedRecords++;
      
      try {
        // End time is AFTER the original netflow timestamp
        etime = requestHandler.addSecondsToTime(stimeOriginal, FETCH_WINDOW_AFTER_SECONDS);
        if (etime == null) {
          logger.error("Failed to calculate end time for start time: {}", stime);
          continue;
        }
        
        List<CsvModel> recordData = requestHandler.retrieveCsvData(raw, stime, etime);
        if (recordData != null && !recordData.isEmpty()) {
          allCsvData.addAll(recordData);
          successfulRecords++;
          logger.info("Successfully retrieved {} CSV records for IP={}", 
              recordData.size(), raw.getIpAddress());
      } else {
          logger.warn("No CSV data found for IP={}, reason={}, time={}", 
              raw.getIpAddress(), raw.getReason(), stime);
          
          // If we failed with the initial window, try with a larger window (5 minutes)
          logger.info("Retrying with a 5-minute window for IP={}", raw.getIpAddress());
          String etimeExtended = requestHandler.addSecondsToTime(stimeOriginal, 300);
          if (etimeExtended != null) {
            List<CsvModel> extendedData = requestHandler.retrieveCsvData(raw, stime, etimeExtended);
            if (extendedData != null && !extendedData.isEmpty()) {
              allCsvData.addAll(extendedData);
              successfulRecords++;
              logger.info("Successfully retrieved {} CSV records with extended window for IP={}", 
                  extendedData.size(), raw.getIpAddress());
  }
          }
        }
      } catch (Exception e) {
        logger.error("Error processing record {}: {}", raw.getId(), e.getMessage());
      }
    }
    
    logger.info("CSV data processing complete: {} records processed, {} successful, {} CSV records retrieved", 
        processedRecords, successfulRecords, allCsvData.size());
    
    this.csvData = allCsvData;
    return allCsvData;
  }

  public List<CsvModel> getApiData() throws Exception {
    DaoManager dao = new DaoManager("db.properties");
    List<NetflowData> netflow = dao.CheckData();
    
    if (netflow.isEmpty()) {
      logger.warn("No netflow data found");
      return Collections.emptyList();
    }

    List<CsvModel> allApiData = new ArrayList<>();
    for (NetflowData raw : netflow) {
      String stimeOriginal = raw.getStartTimeAsString();
      String stime = requestHandler.addSecondsToTime(stimeOriginal, -FETCH_WINDOW_BEFORE_SECONDS);
      if (stime == null) {
        stime = stimeOriginal;
      }
      
      if (StringUtils.isEmpty(stime)) {
        logger.warn("Skipping record with empty start time: {}", raw.getId());
        continue;
      }
      
      try {
        String etime = requestHandler.addSecondsToTime(stimeOriginal, FETCH_WINDOW_AFTER_SECONDS); // window ends after original timestamp
        if (etime == null) {
          logger.error("Failed to calculate end time for record {}", raw.getId());
          continue;
        }
        
        logger.info("Retrieving API data for IP={}, time={}", raw.getIpAddress(), stime);
        List<CsvModel> apiData = requestHandler.retrieveCsvData(raw, stime, etime);
        if (apiData != null && !apiData.isEmpty()) {
          allApiData.addAll(apiData);
          logger.info("Successfully retrieved {} API records for IP={}", 
              apiData.size(), raw.getIpAddress());
        } else {
          logger.warn("No API data found for IP={}, reason={}, time={}", 
              raw.getIpAddress(), raw.getReason(), stime);
        }
      } catch (Exception e) {
        logger.error("Error retrieving API data for record {}: {}", raw.getId(), e.getMessage());
  }
    }
    
    logger.info("Total API data records retrieved: {}", allApiData.size());
    return allApiData;
  }
}
