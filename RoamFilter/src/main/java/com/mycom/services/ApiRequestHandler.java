package com.mycom.services;

import com.mycom.process.CsvModel;
import com.mycom.process.DataHandler;
import com.mycom.process.RoamDataModel;
import com.mycom.process.NoDataInfo;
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
  private static final String VDOM_DEVIP = "163.17.38.222";//updated at 2025/10/07
  private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
  // Markers that indicate the API is disabled server-side (e.g. expired License MA)
  // rather than simply returning an empty result set.
  private static final String LICENSE_EXPIRED_MARKER = "License MA has expired";
  private static final String API_DISABLED_MARKER = "API functionality has been disabled";
  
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
    connection.setConnectTimeout(60000); // Increased timeout to 60 seconds
    connection.setReadTimeout(60000);    // Increased timeout to 60 seconds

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
        String responseStr = response.toString();
        // A 200 response can still carry an application-level error body when the
        // API is disabled (e.g. expired License MA). Detect it before returning.
        checkApiAvailability(responseStr);
        return responseStr;
      }
    } else {
      try (var br = new BufferedReader(
          new InputStreamReader(connection.getErrorStream(), StandardCharsets.UTF_8))) {
        StringBuilder errorResponse = new StringBuilder();
        String responseLine;
        while ((responseLine = br.readLine()) != null) {
          errorResponse.append(responseLine.trim());
        }
        String errorMsg;
        String errorResponseStr = errorResponse.toString();
        // Surface the "API disabled" condition even when returned with an error code.
        checkApiAvailability(errorResponseStr);
        if (errorResponseStr.isEmpty()) {
            errorMsg = "Server returned an empty error response";
        } else {
            try {
                JSONObject errorJson = new JSONObject(errorResponseStr);
                errorMsg = errorJson.optString("msg", errorResponseStr);
            } catch (org.json.JSONException e) {
                errorMsg = errorResponseStr;
            }
        }
        throw new Exception(String.format("API Error (HTTP %d): %s", responseCode, errorMsg));
      }
    }
  }

  /**
   * Detects responses that indicate the API is disabled server-side (e.g. the
   * License MA has expired) and raises {@link ApiUnavailableException} so callers
   * can fall back to locally stored records instead of treating it as no data.
   */
  private void checkApiAvailability(String body) throws ApiUnavailableException {
    if (StringUtils.isEmpty(body)) {
      return;
    }
    if (!StringUtils.containsIgnoreCase(body, LICENSE_EXPIRED_MARKER)
        && !StringUtils.containsIgnoreCase(body, API_DISABLED_MARKER)) {
      return;
    }
    String message = body.trim();
    try {
      // The message is typically wrapped as {"result": "ERROR. ..."}.
      message = new JSONObject(body.trim()).optString("result", message);
    } catch (org.json.JSONException ignored) {
      // Body is not JSON; fall back to the raw text.
    }
    logger.error("NCloud API unavailable: {}", message);
    throw new ApiUnavailableException(message);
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
        // Extract the event type from the lk_reason, removing the [IPS] prefix
        // All records should contain [IPS] as they are filtered by database query
        String lkReason = netflow.getLk_reason();
        String event = "";
        
        if (StringUtils.isNotEmpty(lkReason)) {
            // Handle patterns like "[IPS]Malware.Sinkhole"
            if (lkReason.contains("[IPS]")) {
                event = lkReason.replace("[IPS]", "").trim();
                logger.debug("Extracted event '{}' from lk_reason '{}'", event, lkReason);
            } else {
                // This should not happen if database queries are filtering correctly
                logger.warn("Record without [IPS] prefix found: '{}' for IP: {}", lkReason, srcip);
                event = lkReason.trim();
            }
        }

        if (StringUtils.isEmpty(srcip)) {
          logger.warn("Skipping record with empty source IP");
          continue;
        }

        logger.info("Processing netflow record: IP={}, event={}, stime={}, etime={}", 
                    srcip, event, stime, etime);

        // Step 1: Find dst_ip using netflow ip as srcip
        JSONObject step1Request = new JSONObject()
            .put("stime", stime)
            .put("etime", etime)
            .put("type", 1)
            .put("devip", IPS_DEVIP)
            .put("srcip", srcip);
            
        // Only add keyword if event is not empty
        if (StringUtils.isNotEmpty(event)) {
            step1Request.put("keyword", event);
        }
        step1Request.put("group_id", 0);
        
        logger.info("Step 1 request for IP {}: {}", srcip, step1Request);
        logger.info("Step 1 request string: {}", step1Request);

        String step1Response = sendPostRequest(API_BASE_URL, step1Request.toString());
        
        if (StringUtils.isEmpty(step1Response)) {
          logger.warn("Empty response received for step 1 request for IP: {}", srcip);
          // Try without keyword if we got an empty response and had a keyword
          if (StringUtils.isNotEmpty(event)) {
              logger.info("Retrying step 1 without keyword for IP: {}", srcip);
              step1Request.remove("keyword");
              step1Response = sendPostRequest(API_BASE_URL, step1Request.toString());
              
              if (StringUtils.isEmpty(step1Response)) {
                  logger.warn("Empty response received on retry for IP: {}", srcip);
                  continue;
              }
              logger.info("Step 1 response string: {}", step1Response);
          } else {
              continue;
          }
        }

        List<CsvModel> step1CsvData = parser.parseCsvResponse(step1Response);
        if (step1CsvData.isEmpty()) {
          logger.error("No data found in step 1 for srcip: {}", srcip);
          continue;
        }

        logger.info("Found {} records in step 1 for srcip: {}", step1CsvData.size(), srcip);
        logger.info("Step 1 CSV data: {}", step1CsvData);
        // Process all destination IPs from step 1, not just the first one
        for (CsvModel csvModel : step1CsvData) {
            String dstIp = csvModel.getDstIp();
            
            if (StringUtils.isEmpty(dstIp)) {
                logger.debug("Skipping record with empty dstIP in step 1 results");
                continue;
            }
            
            // Step 2: Use dst_ip to find WLAN user information
            JSONObject step2Request = new JSONObject()
                .put("stime", stime)
                .put("etime", etime)
                .put("type", 1)
                .put("devip", VDOM_DEVIP)
                .put("dstip", dstIp)
                .put("group_id", 0);

            logger.info("Step 2 request for dstIP {}: {}", dstIp, step2Request);
            logger.info("Step 2 request string: {}", step2Request);
            
            String step2Response = sendPostRequest(API_BASE_URL, step2Request.toString());

            if (StringUtils.isEmpty(step2Response)) {
              logger.warn("Empty response received for step 2 request for dstIP: {}", dstIp);
              continue;
            }
            logger.info("Step 2 response string: {}", step2Response);
            List<CsvModel> step2CsvData = parser.parseCsvResponse(step2Response);
            if (!step2CsvData.isEmpty()) {
              logger.info("Found {} records in step 2 for dstIP: {}", step2CsvData.size(), dstIp);
              
              // Set the netflow lk_reason on all CSV records for fallback when event is empty
              for (CsvModel csvRecord : step2CsvData) {
                csvRecord.setNetflowReason(lkReason);
              }
              
              allCsvData.addAll(step2CsvData);
              
              logger.info("step2CsvData: {}", step2CsvData);
              logger.info("All CSV data: {}", allCsvData);
            }
        }
      } catch (ApiUnavailableException e) {
        // API is disabled server-side (e.g. expired License MA). Propagate so the
        // caller can stop retrying and fall back to locally stored records.
        throw e;
      } catch (Exception e) {
        logger.error("Error processing ncloud record for IP {}: {}", netflow.getIp_addr(), e.getMessage());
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
