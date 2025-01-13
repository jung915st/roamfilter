package com.mycom.services;

import com.mycom.process.RoamDataModel;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.json.JSONObject;

public class ApiRequestHandler {

  public String sendPostRequest(String urlString, String jsonInputString) throws Exception {
    URL url = new URL(urlString);
    HttpURLConnection connection = (HttpURLConnection) url.openConnection();
    connection.setRequestMethod("POST");
    connection.setRequestProperty("Content-Type", "application/json; utf-8");
    connection.setRequestProperty("Accept", "application/json");
    connection.setDoOutput(true);

    try (var os = connection.getOutputStream()) {
      byte[] input = jsonInputString.getBytes(StandardCharsets.UTF_8);
      os.write(input, 0, input.length);
    }

    int responseCode = connection.getResponseCode();
    if (responseCode != HttpURLConnection.HTTP_OK) {
      try (var br = new BufferedReader(
          new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
        StringBuilder response = new StringBuilder();
        String responseLine;
        while ((responseLine = br.readLine()) != null) {
          response.append(responseLine.trim());
        }
        return response.toString();
      }
    } else {
      try (var br = new BufferedReader(
          new InputStreamReader(connection.getErrorStream(), StandardCharsets.UTF_8))) {
        StringBuilder errorResponse = new StringBuilder();
        String responseLine;
        while ((responseLine = br.readLine()) != null) {
          errorResponse.append(responseLine.trim());
        }
        JSONObject errorJson = new JSONObject(errorResponse.toString());
        throw new Exception("API Error: " + errorJson.getString("msg"));
      }
    }
  }

  public String createJsonRequestBodyFromList(List<RoamDataModel> roamDataList) {
    JSONObject jsonObject = new JSONObject();
    if (!roamDataList.isEmpty()) {
      RoamDataModel roamData = roamDataList.get(0); // Assuming we use the first item for parameters
      jsonObject.put("stime", roamData.getS_dt());
      jsonObject.put("etime", roamData.getE_dt());
      jsonObject.put("type", 1); // fixed type value for syslog
      jsonObject.put("srcip", roamData.getIp_addr());
      jsonObject.put("devip", "163.17.40.32"); // a fixed devip value for IPS-VDOM
      jsonObject.put("group_id", 0); // a fixed group_id value
    }
    return jsonObject.toString();
  }

}
