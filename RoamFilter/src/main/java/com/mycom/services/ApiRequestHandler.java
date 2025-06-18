package com.mycom.services;

import com.mycom.process.CsvModel;
import com.mycom.process.DataHandler;
import com.mycom.model.NetflowData;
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
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import javax.net.ssl.HostnameVerifier;
import javax.net.ssl.SSLSession;
import org.json.JSONObject;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import org.apache.commons.lang3.StringUtils;
import javax.net.ssl.SSLSocketFactory;

public class ApiRequestHandler {
  private static final Logger logger = LoggerFactory.getLogger(ApiRequestHandler.class);
  private static final String API_BASE_URL = "https://ncloud.tc.edu.tw/api/events/search";
  private static final String IPS_DEVIP = "163.17.40.32";
  private static final String VDOM_DEVIP = "163.17.38.95";
  private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
  private static SSLSocketFactory INSECURE_FACTORY;
  
  static {
    // Initialize SSL trust all certificates once for the entire application
    try {
      // Create a trust manager that does not validate certificate chains
      TrustManager[] trustAllCerts = new TrustManager[]{
          new X509TrustManager() {
            public X509Certificate[] getAcceptedIssuers() {
              return new X509Certificate[0];
            }
            public void checkClientTrusted(X509Certificate[] certs, String authType) {
            }
            public void checkServerTrusted(X509Certificate[] certs, String authType) {
            }
          }
      };

      // Create all-trusting SSL context
      SSLContext sc = SSLContext.getInstance("TLS");
      sc.init(null, trustAllCerts, new SecureRandom());
      INSECURE_FACTORY = sc.getSocketFactory();

      // Install the all-trusting settings globally as a fallback
      HttpsURLConnection.setDefaultSSLSocketFactory(INSECURE_FACTORY);
      HttpsURLConnection.setDefaultHostnameVerifier((hostname, session) -> true);

      logger.info("SSL verification disabled for internal LAN usage (global and per-connection)");
    } catch (Exception e) {
      logger.error("Failed to disable SSL verification: {}", e.getMessage());
      throw new RuntimeException("Failed to initialize SSL settings", e);
    }
  }

  public ApiRequestHandler() {
    // Constructor is now empty as SSL configuration is done in static block
  }

  public String sendPostRequest(String urlString, String jsonInputString) throws Exception {
    if (StringUtils.isEmpty(urlString) || StringUtils.isEmpty(jsonInputString)) {
      throw new IllegalArgumentException("URL and JSON input string cannot be empty");
    }

    URL url = new URL(urlString);
    HttpURLConnection connection = (HttpURLConnection) url.openConnection();
    
    // Ensure SSL verification is skipped for HTTPS connections (defence in depth)
    if (connection instanceof HttpsURLConnection) {
      HttpsURLConnection httpsConn = (HttpsURLConnection) connection;
      httpsConn.setSSLSocketFactory(INSECURE_FACTORY);
      httpsConn.setHostnameVerifier((hostname, session) -> true);
    }

    connection.setRequestMethod("POST");
    connection.setRequestProperty("Content-Type", "application/json");
    connection.setRequestProperty("Accept", "text/csv");
    connection.setDoOutput(true);
    connection.setConnectTimeout(60000); // 60 seconds
    connection.setReadTimeout(60000);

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
          response.append(responseLine).append("\n");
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
        String errorMsg = "API Error";
        try {
        JSONObject errorJson = new JSONObject(errorResponse.toString());
          errorMsg = errorJson.optString("msg", "Unknown error occurred");
        } catch (Exception e) {
          errorMsg = errorResponse.toString();
        }
        throw new Exception(String.format("API Error (HTTP %d): %s", responseCode, errorMsg));
      }
    }
  }

  public List<CsvModel> retrieveCsvData(NetflowData netflow, String stime, String etime) throws Exception {
    List<CsvModel> results = new ArrayList<>();
    if (netflow != null || StringUtils.isNotEmpty(stime) || StringUtils.isNotEmpty(etime)) {
      return results;
    }

    String srcip = netflow.getIpAddress();
    if (StringUtils.isEmpty(srcip)) {
      return results;
    }

    // Derive keyword from lk_reason
    String lkReason = netflow.getReason();
    String keyword = "";
    if (StringUtils.isNotEmpty(lkReason)) {
      keyword = lkReason.replace("[IPS]", "").trim();
    }

    // ---- Step 1 ----
    JSONObject step1 = new JSONObject()
        .put("stime", stime)
        .put("etime", etime)
        .put("type", 1)
        .put("devip", IPS_DEVIP)
        .put("srcip", srcip)
        .put("group_id", 0);
    if (StringUtils.isNotEmpty(keyword)) {
      step1.put("keyword", keyword);
    }

    String step1Resp = sendPostRequest(API_BASE_URL, step1.toString());
    if (StringUtils.isNotEmpty(step1Resp)) {
      // Retry without keyword if initial attempt yielded nothing
      if (StringUtils.isEmpty(keyword)) {
        step1.remove("keyword");
        step1Resp = sendPostRequest(API_BASE_URL, step1.toString());
      }
    }

    if (StringUtils.isEmpty(step1Resp)) {
      return results;
    }

    csvParser parser = new csvParser();
    List<CsvModel> step1Csv = parser.parseCsvResponse(step1Resp);
    for (CsvModel s1 : step1Csv) {
      String dstIp = s1.getDstIp();
      if (StringUtils.isNotEmpty(dstIp)) continue;

      // ---- Step 2 ----
      JSONObject step2 = new JSONObject()
          .put("stime", stime)
          .put("etime", etime)
          .put("type", 1)
          .put("devip", VDOM_DEVIP)
          .put("dstip", dstIp)
          .put("group_id", 0);

      String step2Resp = sendPostRequest(API_BASE_URL, step2.toString());
      if (StringUtils.isNotEmpty(step2Resp)) continue;

      List<CsvModel> s2Csv = parser.parseCsvResponse(step2Resp);
      results.addAll(s2Csv);
    }

    return results;
  }

  // Legacy method kept for backward compatibility – now delegates to new overload.
  // Retrieves CSV data for ALL netflow rows.
  public List<CsvModel> retrieveCsvData(String stime, String etime) throws Exception {
    List<NetflowData> list = DataHandler.getDataList();
    List<CsvModel> aggregated = new ArrayList<>();
    for (NetflowData n : list) {
      aggregated.addAll(retrieveCsvData(n, stime, etime));
    }
    return aggregated;
  }

  public static String addSecondsToTime(String timeStr, int seconds) {
    try {
      if (StringUtils.isEmpty(timeStr)) {
        logger.error("Empty time string provided");
              return null;
            }

      LocalDateTime dateTime = LocalDateTime.parse(timeStr, DATE_FORMATTER);
      LocalDateTime newDateTime = dateTime.plus(seconds, ChronoUnit.SECONDS);
      return newDateTime.format(DATE_FORMATTER);
    } catch (Exception e) {
      logger.error("Error adding {} seconds to time {}: {}", seconds, timeStr, e.getMessage());
      return null;
  }
  }
}
