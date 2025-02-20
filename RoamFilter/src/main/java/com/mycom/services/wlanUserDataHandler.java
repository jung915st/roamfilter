package com.mycom.services;

import com.mycom.process.CsvModel;
import com.mycom.process.RoamDataModel;
import com.mycom.process.wlanUserData;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import org.json.JSONObject;

public class wlanUserDataHandler {

  public wlanUserData handleWlanUserData(List<RoamDataModel> roamDataList,
      List<CsvModel> csvDataList) throws Exception {
    wlanUserData wlanuser = new wlanUserData();

    if (!roamDataList.isEmpty()) {
      RoamDataModel roamData = roamDataList.get(0);
      if (roamData.getWlan_user() != null && !roamData.getWlan_user().isEmpty()) {
        // Case 1: wlan_user is present
        String userInfo = lookupUserInfo(roamData.getWlan_user());
        wlanuser.setWlanUser(roamData.getWlan_user());
        wlanuser.setWlanUserInfo(userInfo);
      } else {
        // Case 2: wlan_user is empty, lookup API response
        if (!csvDataList.isEmpty()) {
          CsvModel csvData = csvDataList.get(0);
          if (csvData.getSrc_user() != null && !csvData.getSrc_user().isEmpty()) {
            String srcInfo = lookupUserInfo(csvData.getSrc_user());
            wlanuser.setSrcUser(csvData.getSrc_user());
            wlanuser.setSrcUserInfo(srcInfo);
          }
          if (csvData.getDst_user() != null && !csvData.getDst_user().isEmpty()) {
            String dstInfo = lookupUserInfo(csvData.getDst_user());
            wlanuser.setDstUser(csvData.getDst_user());
            wlanuser.setDstUserInfo(dstInfo);
          }
          //wlanuser.setSrcUser(csvData.getSrc_user());
          //wlanuser.setDstUser(csvData.getDst_user());
        }
      }
    }

    return wlanuser;
  }

  private String lookupUserInfo(String username) throws Exception {
    String apiUrl = "https://service-api.tc.edu.tw/misc-func";
    URL url = new URL(apiUrl);
    HttpURLConnection connection = (HttpURLConnection) url.openConnection();

    // Set basic auth
    String auth = "tc_info:aOL^^KLPP";
    String encodedAuth = Base64.getEncoder().encodeToString(auth.getBytes());
    connection.setRequestProperty("Authorization", "Basic " + encodedAuth);

    // Set request properties
    connection.setRequestMethod("POST");
    connection.setRequestProperty("Content-Type", "application/json; utf-8");
    connection.setRequestProperty("Accept", "application/json");
    connection.setDoOutput(true);

    // Create request body
    JSONObject requestBody = new JSONObject()
        .put("action", "getUserAccount")
        .put("username", username);

    // Send request
    try (var os = connection.getOutputStream()) {
      byte[] input = requestBody.toString().getBytes(StandardCharsets.UTF_8);
      os.write(input, 0, input.length);
    }

    // Read response
    try( BufferedReader br = new BufferedReader(new InputStreamReader(
        connection.getInputStream(), StandardCharsets.UTF_8))) {
      StringBuilder response = new StringBuilder();
      String responseLine;
      while ((responseLine = br.readLine()) != null) {
        response.append(responseLine.trim());
      }
      return response.toString();
    }
  }
}
