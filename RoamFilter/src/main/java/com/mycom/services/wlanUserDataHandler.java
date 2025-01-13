package com.mycom.services;

import com.mycom.process.CsvModel;
import com.mycom.process.RoamDataModel;
import com.mycom.process.wlanUserData;
import java.util.List;

public class wlanUserDataHandler {

  public wlanUserData handleWlanUserData(List<RoamDataModel> roamDataList,
      List<CsvModel> csvDataList) {
    wlanUserData wlanuser = new wlanUserData();

    if (!roamDataList.isEmpty()) {
      RoamDataModel roamData = roamDataList.get(0);
      if (roamData.getWlan_user() != null && !roamData.getWlan_user().isEmpty()) {
        // Case 1: wlan_user is present
        wlanuser.setWlanUser(roamData.getWlan_user());
      } else {
        // Case 2: wlan_user is empty, lookup API response
        if (!csvDataList.isEmpty()) {
          CsvModel csvData = csvDataList.get(0);
          wlanuser.setSrcUser(csvData.getSrc_user());
          wlanuser.setDstUser(csvData.getDst_user());
        }
      }
    }

    return wlanuser;
  }
}
