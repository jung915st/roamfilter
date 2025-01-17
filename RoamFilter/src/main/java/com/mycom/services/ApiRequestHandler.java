package com.mycom.services;

import com.mycom.process.CsvModel;
import com.mycom.process.RoamDataModel;
import com.mycom.utils.csvParser;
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

  public List<CsvModel> retrieveCsvData(String stime, String etime, String event,
      RoamDataModel roamData) throws Exception {
    // Step 1: Find dst_ip using netflow ip as srcip, event as keyword and devip=163.17.40.32(IPS)
    String step1RequestBody = new JSONObject()
        .put("stime", stime)
        .put("etime", etime)
        .put("type", 1)
        .put("devip", "163.17.40.32")
        .put("srcip", roamData.getIp_addr())
        .put("keyword", event)
        .put("group_id", 0)
        .toString();

    String step1Response = sendPostRequest("https://ncloud.tc.edu.tw/api/events/search",
        step1RequestBody);
    csvParser parser = new csvParser();
    List<CsvModel> step1CsvData = parser.parseCsvResponse(step1Response);
    if (step1CsvData.isEmpty()) {
      throw new Exception("No data found in step 1 response");
    }
    String dstIp = step1CsvData.get(0).getDstIp();

    // Step 2: Parse dst_ip as dstip value and remove event keyword, change devip=163.17.38.95(vdom) to find src_user and src_ip
    String step2RequestBody = new JSONObject()
        .put("stime", stime)
        .put("etime", etime)
        .put("type", 1)
        .put("devip", "163.17.38.95")
        .put("dstip", dstIp)
        .put("group_id", 0)
        .toString();

    String step2Response = sendPostRequest("https://ncloud.tc.edu.tw/api/events/search",
        step2RequestBody);
    List<CsvModel> step2CsvData = parser.parseCsvResponse(step2Response);
    if (step2CsvData.isEmpty()) {
      throw new Exception("No data found in step 2 response");
    }

    return step2CsvData;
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
