package com.mycom.services;

import com.mycom.process.CsvModel;
import com.mycom.process.DataHandler;
import com.mycom.process.RoamDataModel;
import com.mycom.utils.csvParser;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import org.json.JSONObject;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;

public class ApiRequestHandler {
  private static final Logger logger = LoggerFactory.getLogger(ApiRequestHandler.class);
  public String sendPostRequest(String urlString, String jsonInputString) throws Exception {
    URL url = new URL(urlString);
    HttpURLConnection connection = (HttpURLConnection) url.openConnection();
    connection.setRequestMethod("POST");
    connection.setRequestProperty("Content-Type", "application/json");
    connection.setRequestProperty("Accept", "application/json");
    connection.setDoOutput(true);

    try (var os = connection.getOutputStream()) {
      byte[] input = jsonInputString.getBytes(StandardCharsets.UTF_8);
      os.write(input, 0, input.length);
    }

    int responseCode = connection.getResponseCode();
    if (responseCode == HttpURLConnection.HTTP_OK) {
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

  public List<CsvModel> retrieveCsvData(String stime, String etime) throws Exception {
    disableSSLVerification();
    // Step 1: Find dst_ip using netflow ip as srcip, and devip=163.17.40.32(IPS)
    List<RoamDataModel> netflowList = DataHandler.getDataList();
    List<CsvModel> allCsvData = new ArrayList<>();
    for (RoamDataModel netflow : netflowList) {
      String srcip = netflow.getIp_addr();
      String event = netflow.getLk_reason().replaceAll("\\[.*?\\]", "").trim();

      String step1RequestBody = new JSONObject()
          .put("stime", stime)
          .put("etime", etime)
          .put("type", 1)
          .put("devip", "163.17.40.32")
          .put("srcip", srcip)
          .put("keyword", event)
          .put("group_id", 0)
          .toString();
      logger.error("Step 1 request: " + step1RequestBody);
      String step1Response = sendPostRequest("https://ncloud.tc.edu.tw/api/events/search",
          step1RequestBody);
      System.out.println("Step 1 request: " + step1RequestBody);
      System.out.println("Step 1 response: " + step1Response);
      logger.error("Step 1 response: " + step1Response);
      csvParser parser = new csvParser();
      List<CsvModel> step1CsvData = parser.parseCsvResponse(step1Response);
      if (step1CsvData.size() <=1 ) {
        throw new Exception("No data found in step 1 response for srcip" + srcip);

      }
      List<CsvModel> rawData1 = step1CsvData.subList(1, step1CsvData.size());
      String dstIp = rawData1.get(0).getDstIp();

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
      if (step2CsvData.size() <= 1) {
        throw new Exception("No data found in step 2 response for dstip" + dstIp);
      }
      List<CsvModel> rawData2 = step2CsvData.subList(1, step2CsvData.size());
      allCsvData.addAll(rawData2);
    }
    return allCsvData;
  }

  public String createJsonRequestBodyFromList(List<RoamDataModel> roamDataList) {
    JSONObject jsonObject = new JSONObject();
    if (!roamDataList.isEmpty()) {
      RoamDataModel roamData = roamDataList.get(0); // Assuming we use the first item for parameters
      jsonObject.put("stime", roamData.getS_dt());
      jsonObject.put("etime", roamData.getE_dt());
      jsonObject.put("type", 1); // fixed type value for syslog
      jsonObject.put("srcip", roamData.getIp_addr());
      jsonObject.put("devip", "163.17.40.32");// a fixed devip value for IPS-VDOM
      jsonObject.put("event", roamData.getLk_reason().replaceAll("\\[.*?\\]", "").trim());
      jsonObject.put("group_id", 0); // a fixed group_id value
    }
    return jsonObject.toString();
  }

  private void disableSSLVerification() {
    try {
      // Create a trust manager that does not validate certificate chains
      TrustManager[] trustAllCerts = new TrustManager[]{
          new X509TrustManager() {
            public X509Certificate[] getAcceptedIssuers() {
              return null;
            }

            public void checkClientTrusted(X509Certificate[] certs, String authType) {
            }

            public void checkServerTrusted(X509Certificate[] certs, String authType) {
            }
          }
      };

      // Install the all-trusting trust manager
      SSLContext sc = SSLContext.getInstance("SSL");
      sc.init(null, trustAllCerts, new SecureRandom());
      HttpsURLConnection.setDefaultSSLSocketFactory(sc.getSocketFactory());
      HttpsURLConnection.setDefaultHostnameVerifier((hostname, session) -> true);
    } catch (Exception e) {
      e.printStackTrace();
    }
  }

  public static String addSecondsToTime(String timeStr, int seconds) {
    DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    LocalDateTime dateTime = LocalDateTime.parse(timeStr, formatter);
    LocalDateTime newDateTime = dateTime.plus(seconds, ChronoUnit.SECONDS);
    return newDateTime.format(formatter);
  }

}
