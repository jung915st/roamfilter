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

public class ApiRequestHandler {
  private static final Logger logger = LoggerFactory.getLogger(ApiRequestHandler.class);
  private static final String API_BASE_URL = "https://ncloud.tc.edu.tw/api/events/search";
  private static final String IPS_DEVIP = "163.17.40.32";
  private static final String VDOM_DEVIP = "163.17.38.95";
  private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
  
  static {
    // Initialize SSL trust all certificates once for the entire application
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

      // Create all-trusting host name verifier
      HostnameVerifier allHostsValid = new HostnameVerifier() {
        public boolean verify(String hostname, SSLSession session) {
          return true;
        }
      };

      // Install the all-trusting trust manager and hostname verifier
      SSLContext sc = SSLContext.getInstance("TLS");
      sc.init(null, trustAllCerts, new SecureRandom());
      HttpsURLConnection.setDefaultSSLSocketFactory(sc.getSocketFactory());
      HttpsURLConnection.setDefaultHostnameVerifier(allHostsValid);
      
      logger.info("SSL verification disabled for internal LAN usage");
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
    
    connection.setRequestMethod("POST");
    connection.setRequestProperty("Content-Type", "application/json");
    connection.setRequestProperty("Accept", "text/csv");
    connection.setDoOutput(true);
    connection.setConnectTimeout(30000);
    connection.setReadTimeout(30000);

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

  public List<CsvModel> retrieveCsvData(String stime, String etime) throws Exception {
    if (StringUtils.isEmpty(stime) || StringUtils.isEmpty(etime)) {
      logger.error("Invalid time parameters: stime={}, etime={}", stime, etime);
      return new ArrayList<>();
    }

    List<RoamDataModel> netflowList = DataHandler.getDataList();
    if (netflowList.isEmpty()) {
      logger.warn("No netflow data found");
      return new ArrayList<>();
    }

    List<CsvModel> allCsvData = new ArrayList<>();
    csvParser parser = new csvParser();

    for (RoamDataModel netflow : netflowList) {
      try {
        String srcip = netflow.getIp_addr();
        String event = Optional.ofNullable(netflow.getLk_reason())
            .map(reason -> reason.replaceAll("\\[.*?\\]", "").trim())
            .orElse("");

        if (StringUtils.isEmpty(srcip)) {
          logger.warn("Skipping record with empty source IP");
          continue;
        }

        // Step 1: Find dst_ip using netflow ip as srcip
        JSONObject step1Request = new JSONObject()
            .put("stime", stime)
            .put("etime", etime)
            .put("type", 1)
            .put("devip", IPS_DEVIP)
            .put("srcip", srcip)
            .put("keyword", event)
            .put("group_id", 0);
        
        logger.debug("Step 1 request for IP {}: {}", srcip, step1Request);
        String step1Response = sendPostRequest(API_BASE_URL, step1Request.toString());
        
        if (StringUtils.isEmpty(step1Response)) {
          logger.warn("Empty response received for step 1 request");
          continue;
        }

        List<CsvModel> step1CsvData = parser.parseCsvResponse(step1Response);
        if (step1CsvData.isEmpty()) {
          logger.debug("No data found in step 1 for srcip: {}", srcip);
          continue;
        }

        // Get the first record after header
        Optional<String> dstIp = step1CsvData.stream()
            .map(CsvModel::getDstIp)
            .filter(StringUtils::isNotEmpty)
            .findFirst();

        if (dstIp.isEmpty()) {
          logger.warn("No valid destination IP found for srcip: {}", srcip);
          continue;
        }

        // Step 2: Use dst_ip to find WLAN user information
        JSONObject step2Request = new JSONObject()
            .put("stime", stime)
            .put("etime", etime)
            .put("type", 1)
            .put("devip", VDOM_DEVIP)
            .put("dstip", dstIp.get())
            .put("group_id", 0);

        logger.debug("Step 2 request for dstIP {}: {}", dstIp.get(), step2Request);
        String step2Response = sendPostRequest(API_BASE_URL, step2Request.toString());

        if (StringUtils.isEmpty(step2Response)) {
          logger.warn("Empty response received for step 2 request");
          continue;
        }

        List<CsvModel> step2CsvData = parser.parseCsvResponse(step2Response);
        if (!step2CsvData.isEmpty()) {
          allCsvData.addAll(step2CsvData);
        }
      } catch (Exception e) {
        logger.error("Error processing netflow record: {}", e.getMessage(), e);
      }
    }

    if (allCsvData.isEmpty()) {
      logger.warn("No CSV data collected from any netflow records");
    } else {
      logger.info("Successfully collected {} CSV records", allCsvData.size());
    }

    return allCsvData;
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
