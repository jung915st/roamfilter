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

    List<NetflowData> netflowList = DataHandler.getDataList();
    if (netflowList.isEmpty()) {
      logger.warn("No netflow data found");
      return new ArrayList<>();
    }

    List<CsvModel> allCsvData = new ArrayList<>();
    csvParser parser = new csvParser();

    for (NetflowData netflow : netflowList) {
      try {
        String srcipFromNetflow = netflow.getIpAddress();
        String lkReason = netflow.getReason();
        String eventKeyword = "";
        
        if (StringUtils.isNotEmpty(lkReason)) {
            if (lkReason.contains("[IPS]")) {
                eventKeyword = lkReason.replace("[IPS]", "").trim();
            } else {
                eventKeyword = lkReason.trim();
            }
            logger.debug("Extracted event keyword '{}' from lk_reason '{}'", eventKeyword, lkReason);
        }

        if (StringUtils.isEmpty(srcipFromNetflow)) {
          logger.warn("Skipping netflow record with empty source IP for lk_reason: {}", lkReason);
          continue;
        }

        logger.info("Processing netflow record: IP={}, eventKeyword={}, stime={}, etime={}", 
                    srcipFromNetflow, eventKeyword, stime, etime);

        // Step 1: Call IPS device
        JSONObject ipsRequest = new JSONObject()
          .put("stime", stime)
          .put("etime", etime)
          .put("type", 1)
          .put("devip", IPS_DEVIP)
          .put("srcip", srcipFromNetflow);
            
        if (StringUtils.isNotEmpty(eventKeyword)) {
            ipsRequest.put("keyword", eventKeyword);
        }
        ipsRequest.put("group_id", 0);
        
        logger.info("IPS device request for srcIP {}: {}", srcipFromNetflow, ipsRequest.toString());
        String ipsResponse = "";
        try {
            ipsResponse = sendPostRequest(API_BASE_URL, ipsRequest.toString());
            logger.debug("Raw IPS Response for srcIP {}: {}\n{}", srcipFromNetflow, eventKeyword, ipsResponse);
        } catch (Exception e) {
            logger.error("Error calling IPS device for srcIP {}: {}. Attempting without keyword if applicable.", srcipFromNetflow, e.getMessage());
            if (StringUtils.isNotEmpty(eventKeyword)) {
                ipsRequest.remove("keyword");
                logger.info("Retrying IPS device request without keyword for srcIP {}: {}", srcipFromNetflow, ipsRequest.toString());
                try {
                    ipsResponse = sendPostRequest(API_BASE_URL, ipsRequest.toString());
                    logger.debug("Raw IPS Response (retry) for srcIP {}: {}\n{}", srcipFromNetflow, eventKeyword, ipsResponse);
                } catch (Exception e2) {
                    logger.error("Error on retry calling IPS device for srcIP {}: {}", srcipFromNetflow, e2.getMessage());
                    continue; // Skip to next netflow record if IPS call fails completely
                }
            } else {
                logger.info("No keyword to remove for srcIP {}. Skipping to next netflow record.", srcipFromNetflow);
                continue; // Skip to next netflow record if IPS call fails and no keyword to remove
            }
        }
        
        if (StringUtils.isEmpty(ipsResponse)) {
          logger.warn("Empty response from IPS device for srcIP: {}. Event: '{}'", srcipFromNetflow, eventKeyword);
          continue; 
        }

        List<CsvModel> ipsDeviceResults = parser.parseCsvResponse(ipsResponse);
        if (ipsDeviceResults.isEmpty()) {
          logger.warn("No data parsed from IPS device response for srcIP: {}. Event: '{}'", srcipFromNetflow, eventKeyword);
          // continue; // Decided not to continue here, as VDOM might still yield results if dst_ip was somehow populated or if the logic changes.
                       // For now, if IPS has no results, we effectively skip to the next netflow item.
        }
        logger.info("Found {} records from IPS device for srcIP: {}", ipsDeviceResults.size(), srcipFromNetflow);

        for (CsvModel ipsRecord : ipsDeviceResults) {
            // Ensure essential fields from IPS log are carried over or initialized
            ipsRecord.setSrcIp(ipsRecord.getSrcIp() != null ? ipsRecord.getSrcIp() : srcipFromNetflow); // Prefer IPS src_ip, fallback to netflow's
            ipsRecord.setEvent(ipsRecord.getEvent() != null ? ipsRecord.getEvent() : eventKeyword); // Prefer IPS event, fallback to parsed lk_reason
            ipsRecord.setLogTime(ipsRecord.getLogTime() != null ? ipsRecord.getLogTime() : stime); // Fallback to query start time if not in log

            if (StringUtils.isEmpty(ipsRecord.getSrc_user()) && StringUtils.isNotEmpty(ipsRecord.getDstIp())) {
                logger.info("Src_user missing for IPS record (srcIP: {}, dstIP: {}). Querying VDOM device.", ipsRecord.getSrcIp(), ipsRecord.getDstIp());
                
                JSONObject vdomRequest = new JSONObject()
                    .put("stime", stime)
                    .put("etime", etime)
                    .put("type", 1)
                    .put("devip", VDOM_DEVIP)
                    .put("dstip", ipsRecord.getDstIp())
                    .put("group_id", 0);
                // Per README, VDOM query for src_user does not use srcip or event keyword from the initial IPS phase.

                logger.info("VDOM device request for dstIP {}: {}", ipsRecord.getDstIp(), vdomRequest.toString());
                String vdomResponse = "";
                try {
                    vdomResponse = sendPostRequest(API_BASE_URL, vdomRequest.toString());
                    logger.debug("Raw VDOM Response for dstIP {}: {}\n{}", ipsRecord.getDstIp(), eventKeyword, vdomResponse);
                } catch (Exception e) {
                    logger.error("Error calling VDOM device for dstIP {}: {}", ipsRecord.getDstIp(), e.getMessage());
                    allCsvData.add(ipsRecord); // Add the IPS record even if VDOM call fails
                    continue; // Next IPS record
                }

                if (StringUtils.isNotEmpty(vdomResponse)) {
                    List<CsvModel> vdomDeviceResults = parser.parseCsvResponse(vdomResponse);
                    if (!vdomDeviceResults.isEmpty()) {
                        CsvModel vdomRecord = vdomDeviceResults.get(0); // Assuming the first VDOM record is the most relevant
                        logger.info("Found src_user '{}' from VDOM for original srcIP {}, dstIP {}", 
                                    vdomRecord.getSrc_user(), ipsRecord.getSrcIp(), ipsRecord.getDstIp());
                        ipsRecord.setSrc_user(vdomRecord.getSrc_user());
                        // Optionally update other fields from VDOM if necessary, e.g., a more precise src_ip or log_time
                        if (StringUtils.isNotEmpty(vdomRecord.getSrcIp()) && !vdomRecord.getSrcIp().equals(ipsRecord.getSrcIp())) {
                            logger.info("VDOM src_ip {} differs from IPS src_ip {}. Updating.", vdomRecord.getSrcIp(), ipsRecord.getSrcIp());
                            ipsRecord.setSrcIp(vdomRecord.getSrcIp());
                        }
                         if (StringUtils.isNotEmpty(vdomRecord.getLogTime())) {
                            ipsRecord.setLogTime(vdomRecord.getLogTime());
                        }
                        // If VDOM provided an event description and IPS didn't, or if it's more specific.
                        if (StringUtils.isEmpty(ipsRecord.getEvent()) && StringUtils.isNotEmpty(vdomRecord.getEvent())) {
                           ipsRecord.setEvent(vdomRecord.getEvent());
                        }

                    } else {
                        logger.warn("No data parsed from VDOM device response for dstIP: {}", ipsRecord.getDstIp());
                    }
                } else {
                    logger.warn("Empty response from VDOM device for dstIP: {}", ipsRecord.getDstIp());
                }
            }
            allCsvData.add(ipsRecord);
        }
      } catch (Exception e) {
        logger.error("Error processing netflow record with IP {}: {}", netflow.getIpAddress(), e.getMessage(), e);
      }
    }
    logger.info("Total CSV records retrieved and processed: {}", allCsvData.size());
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

