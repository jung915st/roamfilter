package com.mycom;

import java.io.FileInputStream;
import java.io.IOException;
import java.util.List;
import java.util.Properties;

import com.mycom.model.NetflowData;
import com.mycom.process.CsvModel;
import com.mycom.services.ApiRequestHandler;

public class TestMain {

  public static void main(String[] args) {
    //private static final Logger logger = LoggerFactory.getLogger(DaoManager.class);
    verifyDbProperties();
    try {
      List<NetflowData> roamData = NetflowData.getDataByIpAddress("120.109.249.102");
      //roamData.setWlan_user("wlan_user");

      ApiRequestHandler apiRequest = new ApiRequestHandler();
      List<CsvModel> csvData = apiRequest.retrieveCsvData(
          "2025-01-14 10:01:00",
          "2025-01-14 10:02:00"
      );
      System.out.println("request string: "+ apiRequest.retrieveCsvData("2025-01-14 10:01:00", "2025-01-14 10:02:00").toString());
      for (CsvModel csvModel : csvData) {
        System.out.println(csvModel.getSrc_user());
        System.out.println(csvModel.getDst_user());
        System.out.println(csvModel);
      }
    } catch (Exception e) {
      e.printStackTrace();
      e.getMessage();
    }

    System.out.println("----test ends here----");
  }

  private static void verifyDbProperties() {
    Properties properties = new Properties();
    try (FileInputStream input = new FileInputStream("/opt/settings/db.properties")) {
      properties.load(input);
      System.out.println("dbusername: " + properties.getProperty("dbusername"));
      System.out.println("dbpassword: " + properties.getProperty("dbpassword"));
      System.out.println("connectionstring: " + properties.getProperty("connectionstring"));
    } catch (IOException e) {
      e.printStackTrace();
    }
  }

}
