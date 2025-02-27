package com.mycom.process;

import com.mycom.services.ApiRequestHandler;
import com.mycom.services.DaoManager;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.List;
import java.util.ArrayList;
import java.util.Collections;

public class DataHandler {
  private static final Logger logger = LoggerFactory.getLogger(DataHandler.class);
  private static List<CsvModel> csvData;
  private static ApiRequestHandler requestHandler = new ApiRequestHandler();

  public DataHandler() {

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

  public static List<CsvModel> getCsvData() throws Exception {
    DaoManager dao = new DaoManager("db.properties");
    List<RoamDataModel> data = dao.CheckData();
    logger.error("data: " + data.toString());

    for (RoamDataModel raw : data) {
      String stime = raw.getS_dt();
      logger.error("stime: " + stime);
      String etime = ApiRequestHandler.addSecondsToTime(stime, 50);
      logger.error("etime: " + etime);
      if (!StringUtils.isEmpty(stime) && !StringUtils.isEmpty(etime)) {
        csvData = requestHandler.retrieveCsvData(stime, etime);
        if (csvData == null) {
          logger.warn("Warning: CSV response is null. Returning empty CSV data.");
          csvData = new ArrayList<>();
        }
      } else {
        logger.error("Error: stime or etime is empty");
        csvData = new ArrayList<>();
      }
    }
    return csvData;
  }

  public static List<CsvModel> getApiData() throws Exception {
    DaoManager dao = new DaoManager("db.properties");
    List<RoamDataModel> netflow = dao.CheckData();
    List<CsvModel> apiData = Collections.emptyList();

    for (RoamDataModel raw : netflow) {
      String stime = raw.getS_dt();
      String etime = ApiRequestHandler.addSecondsToTime(stime, 50);
      apiData = requestHandler.retrieveCsvData(stime, etime);
    }
    return apiData;
  }

}
