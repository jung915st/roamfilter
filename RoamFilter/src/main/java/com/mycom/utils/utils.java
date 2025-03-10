package com.mycom.utils;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.apache.commons.lang3.StringUtils;
import org.apache.http.HttpResponse;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.util.EntityUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

public class utils {
  private static final Logger logger = LoggerFactory.getLogger(utils.class);

  public static String ifEmpty(String str) {
    if (StringUtils.isEmpty(str)) {
      return "";
    }
    return str;
  }

  public static List<eduoid> initSchoolInfo(String schoolid) {
    List<eduoid> eduOids = new ArrayList<>();

    if (StringUtils.isNoneEmpty(schoolid)) {
      String apiUrl = "https://oidc.tanet.edu.tw/moeresource/api/v2/eduoid/single/eduid/" + schoolid;
      logger.info("Looking up school info for ID: {}", schoolid);
      
      try (CloseableHttpClient httpAsyncClient = HttpClients.createDefault()) {
        HttpGet httpGet = new HttpGet(apiUrl);
        HttpResponse response = httpAsyncClient.execute(httpGet);
        int statusCode = response.getStatusLine().getStatusCode();
        
        if (statusCode == 200) {
          String result = EntityUtils.toString(response.getEntity(), StandardCharsets.UTF_8);
          logger.debug("Received school info response: {}", result);
          
          ObjectMapper objectMapper = new ObjectMapper();
          eduOids = objectMapper.readValue(result, new TypeReference<List<eduoid>>() {});
          logger.info("Successfully parsed school info for {} schools", eduOids.size());
        } else {
          logger.error("Failed to get school info. Status code: {}", statusCode);
        }
      } catch (IOException e) {
        logger.error("Error getting school info for {}: {}", schoolid, e.getMessage(), e);
        throw new RuntimeException(e);
      }
    } else {
      logger.warn("Empty school ID provided");
    }
    return eduOids;
  }

}
