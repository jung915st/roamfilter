package com.mycom.services;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpCookie;
import java.net.URL;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.net.ssl.HostnameVerifier;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSession;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.json.JSONObject;
import org.json.JSONArray;

public class ArubaApiService {
    private static final Logger logger = LoggerFactory.getLogger(ArubaApiService.class);
    private static final int API_PORT = 4343;
    private static final String API_USERNAME = "forapi";
    private static final String API_PASSWORD = "ApIG1Ts@025)40*";
    
    private static final String LOGIN_ENDPOINT = "/v1/api/login";
    private static final String BLACKLIST_ADD_ENDPOINT = "/v1/configuration/object/blmgr_blacklist_client_add?config_path=%2Fmd";
    private static final String BLACKLIST_REMOVE_ENDPOINT = "/v1/configuration/object/blmgr_blacklist_client_remove?config_path=%2Fmd";
    private static final String BLACKLIST_PURGE_ENDPOINT = "/v1/configuration/object/blmgr_blacklist_clients_purge?config_path=%2Fmd";
    
    private static final String COOKIE_NAME = "UIDARUBA";
    private static final int TOKEN_EXPIRY_MINUTES = 15;
    
    private Map<String, AuthToken> authTokens = new HashMap<>();
    
    static {
        // Initialize SSL trust all certificates for the entire application
        try {
            TrustManager[] trustAllCerts = new TrustManager[]{
                new X509TrustManager() {
                    public X509Certificate[] getAcceptedIssuers() { return null; }
                    public void checkClientTrusted(X509Certificate[] certs, String authType) { }
                    public void checkServerTrusted(X509Certificate[] certs, String authType) { }
                }
            };
            
            HostnameVerifier allHostsValid = new HostnameVerifier() {
                public boolean verify(String hostname, SSLSession session) { return true; }
            };
            
            SSLContext sc = SSLContext.getInstance("TLS");
            sc.init(null, trustAllCerts, new SecureRandom());
            HttpsURLConnection.setDefaultSSLSocketFactory(sc.getSocketFactory());
            HttpsURLConnection.setDefaultHostnameVerifier(allHostsValid);
            
            logger.info("SSL verification disabled for Aruba API communication");
        } catch (Exception e) {
            logger.error("Failed to disable SSL verification: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to initialize SSL settings for Aruba API", e);
        }
    }
    
    /**
     * Represents an authentication token for the Aruba API
     */
    private static class AuthToken {
        private final String cookie;
        private final String csrfToken;
        private final LocalDateTime expiresAt;
        
        public AuthToken(String cookie, String csrfToken) {
            this.cookie = cookie;
            this.csrfToken = csrfToken;
            this.expiresAt = LocalDateTime.now().plusMinutes(TOKEN_EXPIRY_MINUTES);
        }
        
        public boolean isExpired() {
            return LocalDateTime.now().isAfter(expiresAt);
        }
        
        public String getCookie() {
            return cookie;
        }
        
        public String getCsrfToken() {
            return csrfToken;
        }
    }
    
    /**
     * Logs in to the Aruba Controller API and returns an authentication token
     * 
     * @param managementIp The IP address of the Aruba controller
     * @return An authentication token object containing the cookie and CSRF token
     * @throws Exception If login fails
     */
    public AuthToken login(String managementIp) throws Exception {
        logger.info("Logging in to Aruba Controller at {}", managementIp);
        
        // Check if we already have a valid token
        AuthToken existingToken = authTokens.get(managementIp);
        if (existingToken != null && !existingToken.isExpired()) {
            logger.debug("Using existing valid token for {}", managementIp);
            return existingToken;
        }
        
        String loginUrl = String.format("https://%s:%d%s", managementIp, API_PORT, LOGIN_ENDPOINT);
        String loginData = String.format("username=%s&password=%s", API_USERNAME, API_PASSWORD);
        
        URL url = new URL(loginUrl);
        HttpsURLConnection connection = (HttpsURLConnection) url.openConnection();
        connection.setRequestMethod("POST");
        connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
        connection.setDoOutput(true);
        
        try (OutputStream os = connection.getOutputStream()) {
            byte[] input = loginData.getBytes("utf-8");
            os.write(input, 0, input.length);
        }
        
        int responseCode = connection.getResponseCode();
        if (responseCode != 200) {
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(connection.getErrorStream(), "utf-8"))) {
                StringBuilder response = new StringBuilder();
                String responseLine;
                while ((responseLine = br.readLine()) != null) {
                    response.append(responseLine.trim());
                }
                throw new Exception("Login failed with code " + responseCode + ": " + response.toString());
            }
        }
        
        // Extract cookie
        String cookieHeader = connection.getHeaderField("Set-Cookie");
        String cookie = null;
        if (cookieHeader != null) {
            Pattern pattern = Pattern.compile(COOKIE_NAME + "=([^;]+)");
            Matcher matcher = pattern.matcher(cookieHeader);
            if (matcher.find()) {
                cookie = COOKIE_NAME + "=" + matcher.group(1);
            }
        }
        
        if (cookie == null) {
            throw new Exception("Failed to extract cookie from login response");
        }
        
        // Extract token from response body
        try (BufferedReader br = new BufferedReader(
                new InputStreamReader(connection.getInputStream(), "utf-8"))) {
            StringBuilder response = new StringBuilder();
            String responseLine;
            while ((responseLine = br.readLine()) != null) {
                response.append(responseLine.trim());
            }
            
            JSONObject jsonResponse = new JSONObject(response.toString());
            JSONObject globalResult = jsonResponse.getJSONObject("_global_result");
            String csrfToken = globalResult.getString("X-CSRF-Token");
            
            AuthToken token = new AuthToken(cookie, csrfToken);
            authTokens.put(managementIp, token);
            
            logger.info("Successfully logged in to Aruba Controller at {}", managementIp);
            return token;
        }
    }
    
    /**
     * Gets a valid authentication token, logging in if necessary
     * 
     * @param managementIp The IP address of the Aruba controller
     * @return An authentication token object
     * @throws Exception If login fails
     */
    private AuthToken getValidToken(String managementIp) throws Exception {
        AuthToken token = authTokens.get(managementIp);
        if (token == null || token.isExpired()) {
            logger.debug("Need to login to get a valid token for {}", managementIp);
            token = login(managementIp);
        }
        return token;
    }
    
    /**
     * Adds a MAC address to the blacklist on an Aruba controller
     * 
     * @param macAddress The MAC address to blacklist
     * @param managementIp The IP address of the Aruba controller
     * @return true if successful, false otherwise
     */
    public boolean addMacToBlacklist(String macAddress, String managementIp) {
        try {
            logger.info("Adding MAC {} to blacklist on controller {}", macAddress, managementIp);
            
            AuthToken token = getValidToken(managementIp);
            String apiUrl = String.format("https://%s:%d%s", managementIp, API_PORT, BLACKLIST_ADD_ENDPOINT);
            String jsonBody = String.format("{\"client-mac\":\"%s\"}", macAddress);
            
            JSONObject response = makeApiRequest(apiUrl, jsonBody, token);
            JSONObject globalResult = response.getJSONObject("_global_result");
            int status = globalResult.getInt("status");
            
            boolean success = (status == 0);
            if (success) {
                logger.info("Successfully added MAC {} to blacklist on controller {}", macAddress, managementIp);
            } else {
                logger.error("Failed to add MAC {} to blacklist on controller {}: {}", 
                    macAddress, managementIp, globalResult.getString("status_str"));
            }
            
            return success;
        } catch (Exception e) {
            logger.error("Error adding MAC {} to blacklist on controller {}: {}", 
                macAddress, managementIp, e.getMessage(), e);
            return false;
        }
    }
    
    /**
     * Removes a MAC address from the blacklist on an Aruba controller
     * 
     * @param macAddress The MAC address to remove from the blacklist
     * @param managementIp The IP address of the Aruba controller
     * @return true if successful, false otherwise
     */
    public boolean removeMacFromBlacklist(String macAddress, String managementIp) {
        try {
            logger.info("Removing MAC {} from blacklist on controller {}", macAddress, managementIp);
            
            AuthToken token = getValidToken(managementIp);
            String apiUrl = String.format("https://%s:%d%s", managementIp, API_PORT, BLACKLIST_REMOVE_ENDPOINT);
            String jsonBody = String.format("{\"client-mac\":\"%s\"}", macAddress);
            
            JSONObject response = makeApiRequest(apiUrl, jsonBody, token);
            JSONObject globalResult = response.getJSONObject("_global_result");
            int status = globalResult.getInt("status");
            
            boolean success = (status == 0);
            if (success) {
                logger.info("Successfully removed MAC {} from blacklist on controller {}", macAddress, managementIp);
            } else {
                logger.error("Failed to remove MAC {} from blacklist on controller {}: {}", 
                    macAddress, managementIp, globalResult.getString("status_str"));
            }
            
            return success;
        } catch (Exception e) {
            logger.error("Error removing MAC {} from blacklist on controller {}: {}", 
                macAddress, managementIp, e.getMessage(), e);
            return false;
        }
    }
    
    /**
     * Purges all MAC addresses from the blacklist on an Aruba controller
     * 
     * @param managementIp The IP address of the Aruba controller
     * @return true if successful, false otherwise
     */
    public boolean purgeBlacklist(String managementIp) {
        try {
            logger.info("Purging entire blacklist on controller {}", managementIp);
            
            AuthToken token = getValidToken(managementIp);
            String apiUrl = String.format("https://%s:%d%s", managementIp, API_PORT, BLACKLIST_PURGE_ENDPOINT);
            String jsonBody = "{}"; // Empty JSON object for purge
            
            JSONObject response = makeApiRequest(apiUrl, jsonBody, token);
            JSONObject globalResult = response.getJSONObject("_global_result");
            int status = globalResult.getInt("status");
            
            boolean success = (status == 0);
            if (success) {
                logger.info("Successfully purged blacklist on controller {}", managementIp);
            } else {
                logger.error("Failed to purge blacklist on controller {}: {}", 
                    managementIp, globalResult.getString("status_str"));
            }
            
            return success;
        } catch (Exception e) {
            logger.error("Error purging blacklist on controller {}: {}", 
                managementIp, e.getMessage(), e);
            return false;
        }
    }
    
    /**
     * Makes an API request to the Aruba controller
     * 
     * @param apiUrl The URL to send the request to
     * @param jsonBody The JSON body to send
     * @param token The authentication token to use
     * @return The JSON response
     * @throws Exception If the request fails
     */
    private JSONObject makeApiRequest(String apiUrl, String jsonBody, AuthToken token) throws Exception {
        URL url = new URL(apiUrl);
        HttpsURLConnection connection = (HttpsURLConnection) url.openConnection();
        connection.setRequestMethod("POST");
        connection.setRequestProperty("Content-Type", "application/json");
        connection.setRequestProperty("Accept", "application/json");
        connection.setRequestProperty("Cookie", token.getCookie());
        connection.setRequestProperty("X-CSRF-Token", token.getCsrfToken());
        connection.setDoOutput(true);
        
        try (OutputStream os = connection.getOutputStream()) {
            byte[] input = jsonBody.getBytes("utf-8");
            os.write(input, 0, input.length);
        }
        
        int responseCode = connection.getResponseCode();
        if (responseCode != 200) {
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(connection.getErrorStream(), "utf-8"))) {
                StringBuilder response = new StringBuilder();
                String responseLine;
                while ((responseLine = br.readLine()) != null) {
                    response.append(responseLine.trim());
                }
                throw new Exception("API request failed with code " + responseCode + ": " + response.toString());
            }
        }
        
        try (BufferedReader br = new BufferedReader(
                new InputStreamReader(connection.getInputStream(), "utf-8"))) {
            StringBuilder response = new StringBuilder();
            String responseLine;
            while ((responseLine = br.readLine()) != null) {
                response.append(responseLine.trim());
            }
            
            return new JSONObject(response.toString());
        }
    }
}