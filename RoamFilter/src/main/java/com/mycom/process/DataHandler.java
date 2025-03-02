package com.mycom.process;

import com.mycom.services.ApiRequestHandler;
import com.mycom.services.DaoManager;
import com.mycom.utils.csvParser;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import com.mycom.process.RoamDataModel;
import com.mycom.process.CsvModel;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class DataHandler {
  private static final Logger logger = LoggerFactory.getLogger(DataHandler.class);
  private List<CsvModel> csvData;
  private ApiRequestHandler requestHandler;

  public DataHandler() {
    this.csvData = new ArrayList<>();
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

  public List<CsvModel> getCsvData() throws Exception {
    DaoManager dao = new DaoManager("db.properties");
    List<RoamDataModel> data = dao.CheckData();
    logger.debug("Processing data entries: {}", data.size());
    
    if (data.isEmpty()) {
      logger.warn("No data found in database");
      return Collections.emptyList();
    }

    List<CsvModel> allCsvData = new ArrayList<>();
    for (RoamDataModel raw : data) {
      String stime = raw.getS_dt();
      String etime = null;
      
      if (StringUtils.isEmpty(stime)) {
        logger.warn("Skipping record with empty start time: {}", raw.getLk_pid_id());
        continue;
      }
      
      try {
        etime = requestHandler.addSecondsToTime(stime, 50);
        List<CsvModel> recordData = requestHandler.retrieveCsvData(stime, etime);
        if (recordData != null && !recordData.isEmpty()) {
          allCsvData.addAll(recordData);
        }
      } catch (Exception e) {
        logger.error("Error processing record {}: {}", raw.getLk_pid_id(), e.getMessage());
      }
    }
    
    this.csvData = allCsvData;
    return allCsvData;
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
        String etime = requestHandler.addSecondsToTime(stime, 50);
        List<CsvModel> apiData = requestHandler.retrieveCsvData(stime, etime);
        if (apiData != null && !apiData.isEmpty()) {
          allApiData.addAll(apiData);
        }
      } catch (Exception e) {
        logger.error("Error retrieving API data for record {}: {}", raw.getLk_pid_id(), e.getMessage());
      }
    }
    
    return allApiData;
  }
}
