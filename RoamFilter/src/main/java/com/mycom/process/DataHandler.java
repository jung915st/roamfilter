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
  private static List<CsvModel> csvData;
  public static ApiRequestHandler requestHandler;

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
    //List<CsvModel> csvData = new ArrayList<>();
    //logger.error("csvData: " + csvData.toString());

    //ApiRequestHandler requestHandler = new ApiRequestHandler();
/*    String jsonInputString = requestHandler.createJsonRequestBodyFromList(data);
    String response = requestHandler.sendPostRequest("https://ncloud.tc.edu.tw/api/events/search",
        jsonInputString);
    csvParser parser = new csvParser();
    List<CsvModel> csvData = parser.parseCsvResponse(response);*/
    for (RoamDataModel raw : data) {
      String stime = raw.getS_dt();
      logger.error("stime: " + stime);
      String etime = requestHandler.addSecondsToTime(stime, 50);
      //String etime = raw.getE_dt();
      logger.error("etime: " + etime);
      if (!StringUtils.isEmpty(stime) && !StringUtils.isEmpty(etime)) {
        csvData = requestHandler.retrieveCsvData(stime, etime);
      } else {
        logger.error("Error: stime or etime is empty");
        csvData = new ArrayList<>();
      }
      //csvData = requestHandler.retrieveCsvData(stime, etime);
    }
    return csvData;
  }

  public static List<CsvModel> getApiData() throws Exception {
    DaoManager dao = new DaoManager("db.properties");
    List<RoamDataModel> netflow = dao.CheckData();
    List<CsvModel> apiData = Collections.emptyList();
    ApiRequestHandler requestHandler = new ApiRequestHandler();
    //String stime = netflow.get(0).getS_dt();
    //String etime = netflow.get(0).getE_dt();
    //String event = netflow.get(0).getLk_reason().replaceAll("\\[.*?\\]", "").trim();

    //List<CsvModel> csvData = requestHandler.retrieveCsvData(stime, etime);
    for (RoamDataModel raw : netflow) {
      String stime = raw.getS_dt();
      String etime = requestHandler.addSecondsToTime(stime, 50);
      //String etime = raw.getE_dt();
      apiData = requestHandler.retrieveCsvData(stime, etime);
    }
    return apiData;
  }

}
