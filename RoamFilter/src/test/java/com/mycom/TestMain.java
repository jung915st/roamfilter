package com.mycom;

import com.mycom.process.CsvModel;
import com.mycom.process.RoamDataModel;
import com.mycom.services.ApiRequestHandler;
import java.util.List;

public class TestMain {

  public static void main(String[] args) {
    try {
      RoamDataModel roamData = new RoamDataModel();
      //roamData.setWlan_user("wlan_user");
      roamData.setIp_addr("120.109.249.102");
      ApiRequestHandler apiRequest = new ApiRequestHandler();
      List<CsvModel> csvData = apiRequest.retrieveCsvData(
          "2025-01-14 10:01:00",
          "2025-01-14 10:02:00",
          "Malware.Sinkhole",
          roamData
      );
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

}
