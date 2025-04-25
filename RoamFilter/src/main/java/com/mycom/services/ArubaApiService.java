package com.mycom.services;

import java.io.BufferedReader;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.Serializable;
import java.net.HttpCookie;
import java.net.URL;
import java.security.KeyManagementException;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.text.SimpleDateFormat;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Date;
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

public class ArubaApiService implements Serializable {
    private static final long serialVersionUID = 1L;
    private static final Logger logger = LoggerFactory.getLogger(ArubaApiService.class);
    private static final int API_PORT = 4343;
    private static final String API_USERNAME = "forapi";
    private static final String API_PASSWORD = "ApIG1Ts@025)40*";
    
    private static final String LOGIN_ENDPOINT = "/v1/api/login";
    private static final String BLACKLIST_ADD_ENDPOINT = "/v1/configuration/object/blmgr_blacklist_client_add?config_path=%2Fmd";
    private static final String BLACKLIST_REMOVE_ENDPOINT = "/v1/configuration/object/blmgr_blacklist_client_remove?config_path=%2Fmd";
    private static final String BLACKLIST_PURGE_ENDPOINT = "/v1/configuration/object/blmgr_blacklist_clients_purge?config_path=%2Fmd";
    
    private static final String COOKIE_NAME = "UIDARUBA";
    private static final String FALLBACK_COOKIE_NAME = "SESSION";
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
    private static class AuthToken implements Serializable {
        private static final long serialVersionUID = 1L;
        private final String rawSetCookieHeaderValue; // Renamed to reflect it holds the raw header value
        private final String csrfTokenValue;     // Value from JSON response
        private final String jsonUidArubaValue;  // UIDARUBA value from JSON response
        private final LocalDateTime expiresAt;
        
        public AuthToken(String rawSetCookieHeaderValue, String csrfTokenValue, String jsonUidArubaValue) {
            this.rawSetCookieHeaderValue = rawSetCookieHeaderValue; // Stores the full Set-Cookie header string
            this.csrfTokenValue = csrfTokenValue;
            this.jsonUidArubaValue = jsonUidArubaValue; // Store the UIDARUBA from JSON
            this.expiresAt = LocalDateTime.now().plusMinutes(TOKEN_EXPIRY_MINUTES);
        }
        
        public boolean isExpired() {
            return LocalDateTime.now().isAfter(expiresAt);
        }
        
        // Getter now returns the full raw Set-Cookie header string
        public String getRawSetCookieHeaderValue() { 
            return rawSetCookieHeaderValue;
        }
        
        public String getCsrfTokenValue() { 
            return csrfTokenValue;
        }
        
        public String getJsonUidArubaValue() { 
            return jsonUidArubaValue;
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
        
        // Initialize variables outside the conditional block
        String rawSetCookieHeaderValue = null; // Changed variable name
        String csrfTokenValue = null;
        String jsonUidArubaValue = null;
        JSONObject jsonResponse = null;
        
        // >>> Step 1: Get the raw Set-Cookie header value
        rawSetCookieHeaderValue = connection.getHeaderField("Set-Cookie");
        if (rawSetCookieHeaderValue != null && !rawSetCookieHeaderValue.isEmpty()) {
            logger.info("Received Set-Cookie header: {}", rawSetCookieHeaderValue);
        } else {
            logger.error("No Set-Cookie header found in login response.");
            // We will still check the response code and body below, but likely fail later if cookie is required.
        }
        
        // >>> Step 3: Only extract tokens from JSON on SUCCESSFUL response (HTTP 200)
        if (responseCode == 200) {
            // Read the response body ONLY on success
            StringBuilder responseBody = new StringBuilder();
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(connection.getInputStream(), "utf-8"))) {
                String responseLine;
                while ((responseLine = br.readLine()) != null) {
                    responseBody.append(responseLine.trim());
                }
            }
            logger.debug("Login response body (Success): {}", responseBody.toString());
            
            try {
                jsonResponse = new JSONObject(responseBody.toString());
                
                // Extract CSRF Token and UIDARUBA Value from JSON response body
                if (jsonResponse.has("_global_result")) {
                     JSONObject globalResult = jsonResponse.getJSONObject("_global_result");
                     
                     // Extract CSRF Token
                     if (globalResult.has("X-CSRF-Token")) {
                        csrfTokenValue = globalResult.getString("X-CSRF-Token");
                        logger.info("Extracted X-CSRF-Token from _global_result JSON: {}", csrfTokenValue);
                     } else {
                        logger.error("X-CSRF-Token not found in _global_result JSON");
                     }
                     
                     // Extract UIDARUBA value from JSON
                     if (globalResult.has("UIDARUBA")) {
                         jsonUidArubaValue = globalResult.getString("UIDARUBA");
                         logger.info("Extracted UIDARUBA value from _global_result JSON: {}", jsonUidArubaValue);
                     } else {
                         logger.warn("UIDARUBA key not found in _global_result JSON.");
                     }
                     
                } else {
                    logger.error("_global_result not found in JSON response");
                }
            } catch (Exception e) {
                logger.error("Failed to parse JSON or extract tokens from successful response: {}", e.getMessage(), e);
                // Throw exception because we expected a valid JSON response on success
                throw new Exception("Failed to parse successful login response JSON", e);
            }
            
        } else { // Handle non-200 responses
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(connection.getErrorStream(), "utf-8"))) {
                StringBuilder response = new StringBuilder();
                String responseLine;
                while ((responseLine = br.readLine()) != null) {
                    response.append(responseLine.trim());
                }
                logger.error("Login failed with code {}. Response: {}", responseCode, response.toString());
                throw new Exception("Login failed with code " + responseCode + ": " + response.toString());
            }
        }
        
        // Final check for required values before creating AuthToken
        // >>> Step 2: Removed cookie parsing logic. Now just check if header was received.
        if (rawSetCookieHeaderValue == null || rawSetCookieHeaderValue.isEmpty()) {
            logger.error("Failed to receive Set-Cookie header. Cannot proceed.");
            throw new Exception("Failed to receive Set-Cookie header in login response");
        }
        
        if (csrfTokenValue == null || csrfTokenValue.isEmpty()) {
            logger.error("Failed to extract CSRF token from successful login response JSON. Response: {}", 
                         (jsonResponse != null ? jsonResponse.toString() : "<No JSON Body>"));
            throw new Exception("Failed to extract CSRF token from login response JSON");
        }
        
        // jsonUidArubaValue might be null, which is acceptable.
        
        // >>> Use the raw header value in the constructor
        AuthToken token = new AuthToken(rawSetCookieHeaderValue, csrfTokenValue, jsonUidArubaValue);
        authTokens.put(managementIp, token);
        
        logger.info("Successfully logged in to Aruba Controller at {}", managementIp);
        return token;
    }
    
    /**
     * Gets a valid token for the given controller IP
     * 
     * @param managementIp The IP address of the Aruba controller
     * @return A valid authentication token
     * @throws Exception If login fails
     */
    private AuthToken getValidToken(String managementIp) throws Exception {
        AuthToken token = authTokens.get(managementIp);
        
        // Log existing token details before checking validity
        if (token != null) {
            logger.debug("Found existing token for {}. Cookie: {}, CSRF: {}, Expires: {}, Expired: {}",
                         managementIp, token.getRawSetCookieHeaderValue(), token.getCsrfTokenValue(), 
                         token.expiresAt, token.isExpired());
        } else {
            logger.debug("No existing token found for {}", managementIp);
        }
        
        if (token == null || token.isExpired()) {
            logger.info("Token for {} is missing or expired. Need to login.", managementIp); // Changed from DEBUG to INFO
            token = login(managementIp);
        } else {
            logger.debug("Using existing valid token for {}", managementIp);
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
            
            // Ensure we have a valid token
            AuthToken token = getValidToken(managementIp);
            String apiUrl = String.format("https://%s:%d%s", managementIp, API_PORT, BLACKLIST_ADD_ENDPOINT);
            String jsonBody = String.format("{\"client-mac\":\"%s\"}", macAddress);
            
            // Log the API request for debugging
            logger.info("Sending API request to URL: {}", apiUrl);
            logger.info("Request body: {}", jsonBody);
            
            try {
                JSONObject response = makeApiRequest(apiUrl, jsonBody, token);
                logger.info("Aruba API response received for addMacToBlacklist");
                
                // Extract status from global result
                JSONObject globalResult = response.getJSONObject("_global_result");
                int status = globalResult.getInt("status");
                
                boolean success = (status == 0);
                if (success) {
                    logger.info("Successfully added MAC {} to blacklist on controller {}", macAddress, managementIp);
                } else {
                    String statusStr = globalResult.optString("status_str", "Unknown error");
                    logger.info("Failed to add MAC {} to blacklist on controller {}: {}", 
                        macAddress, managementIp, statusStr);
                }
                
                return success;
            } catch (Exception e) {
                // If the request failed, try again with a fresh token
                if (e.getMessage().contains("401") || e.getMessage().contains("403")) {
                    logger.warn("Authentication failed for addMacToBlacklist ({}), attempting to get a fresh token", e.getMessage());
                    authTokens.remove(managementIp); // Remove potentially invalid token
                    token = login(managementIp); // Get a new token
                    
                    // Log the new token details before retrying
                    logger.info("Retrying addMacToBlacklist for {} with new token - Cookie: {}, CSRF: {}", 
                        macAddress, token.getRawSetCookieHeaderValue(), token.getCsrfTokenValue());
                        
                    // Try one more time with the fresh token
                    JSONObject response = makeApiRequest(apiUrl, jsonBody, token);
                    JSONObject globalResult = response.getJSONObject("_global_result");
                    int status = globalResult.getInt("status");
                    
                    boolean success = (status == 0);
                    if (success) {
                        logger.info("Successfully added MAC {} to blacklist on controller {} after token refresh", 
                            macAddress, managementIp);
                    } else {
                        String statusStr = globalResult.optString("status_str", "Unknown error");
                        logger.info("Failed to add MAC {} to blacklist on controller {} after token refresh: {}", 
                            macAddress, managementIp, statusStr);
                    }
                    
                    return success;
                }
                // If not an auth error, just throw it up
                throw e;
            }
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
            
            logger.debug("Sending API request to URL: {}", apiUrl);
            logger.debug("Request body: {}", jsonBody);
            
            try {
                JSONObject response = makeApiRequest(apiUrl, jsonBody, token);
                logger.info("Aruba API response received for removeMacFromBlacklist");
                
                JSONObject globalResult = response.getJSONObject("_global_result");
                int status = globalResult.getInt("status");
                
                boolean success = (status == 0);
                if (success) {
                    logger.info("Successfully removed MAC {} from blacklist on controller {}", macAddress, managementIp);
                } else {
                    String statusStr = globalResult.optString("status_str", "Unknown error");
                    logger.error("Failed to remove MAC {} from blacklist on controller {}: {}", 
                        macAddress, managementIp, statusStr);
                }
                
                return success;
            } catch (Exception e) {
                // If the request failed, try again with a fresh token (Added retry logic)
                if (e.getMessage().contains("401") || e.getMessage().contains("403")) {
                    logger.warn("Authentication failed for removeMacFromBlacklist ({}), attempting to get a fresh token", e.getMessage());
                    authTokens.remove(managementIp); // Remove potentially invalid token
                    token = login(managementIp); // Get a new token
                    
                    // Log the new token details before retrying
                    logger.info("Retrying removeMacFromBlacklist for {} with new token - Cookie: {}, CSRF: {}", 
                        macAddress, token.getRawSetCookieHeaderValue(), token.getCsrfTokenValue());

                    // Try one more time with the fresh token
                    JSONObject response = makeApiRequest(apiUrl, jsonBody, token);
                    JSONObject globalResult = response.getJSONObject("_global_result");
                    int status = globalResult.getInt("status");
                    
                    boolean success = (status == 0);
                    if (success) {
                        logger.info("Successfully removed MAC {} from blacklist on controller {} after token refresh", 
                            macAddress, managementIp);
                    } else {
                        String statusStr = globalResult.optString("status_str", "Unknown error");
                        logger.error("Failed to remove MAC {} from blacklist on controller {} after token refresh: {}", 
                            macAddress, managementIp, statusStr);
                    }
                    
                    return success;
                }
                // If not an auth error, just throw it up
                throw e;
            }
        } catch (Exception e) {
            logger.error("Error removing MAC {} from blacklist on controller {}: {}", 
                macAddress, managementIp, e.getMessage(), e);
            return false;
        }
    }
    
    /**
     * Purges all MAC addresses from the blacklist on an Aruba controller
     * This method should only be called explicitly when requested by the user
     * 
     * @param managementIp The IP address of the Aruba controller
     * @return true if successful, false otherwise
     */
    public boolean purgeBlacklist(String managementIp) {
        try {
            logger.info("Purging entire blacklist on controller {}", managementIp);
            
            // Get a valid token
            AuthToken token = getValidToken(managementIp);
            String apiUrl = String.format("https://%s:%d%s", managementIp, API_PORT, BLACKLIST_PURGE_ENDPOINT);
            String jsonBody = "{}"; // Empty JSON object for purge
            
            logger.debug("Sending purge request to URL: {}", apiUrl);
            logger.debug("Using token: {}", token.getCsrfTokenValue());
            
            try {
                JSONObject response = makeApiRequest(apiUrl, jsonBody, token);
                logger.info("Aruba API response received for purgeBlacklist");
                
                JSONObject globalResult = response.getJSONObject("_global_result");
                int status = globalResult.getInt("status");
                
                boolean success = (status == 0);
                if (success) {
                    logger.info("Successfully purged blacklist on controller {}", managementIp);
                } else {
                    String statusStr = globalResult.optString("status_str", "Unknown error");
                    logger.error("Failed to purge blacklist on controller {}: {}", 
                        managementIp, statusStr);
                }
                
                return success;
            } catch (Exception e) {
                // If the request failed, try again with a fresh token
                if (e.getMessage().contains("401") || e.getMessage().contains("403")) {
                    logger.warn("Authentication failed for purgeBlacklist ({}), attempting to get a fresh token", e.getMessage());
                    authTokens.remove(managementIp); // Remove potentially invalid token
                    token = login(managementIp); // Get a new token
                    
                    // Log the new token details before retrying
                    logger.info("Retrying purgeBlacklist for {} with new token - Cookie: {}, CSRF: {}", 
                        managementIp, token.getRawSetCookieHeaderValue(), token.getCsrfTokenValue());

                    // Try one more time with the fresh token
                    JSONObject response = makeApiRequest(apiUrl, jsonBody, token);
                    JSONObject globalResult = response.getJSONObject("_global_result");
                    int status = globalResult.getInt("status");
                    
                    boolean success = (status == 0);
                    if (success) {
                        logger.info("Successfully purged blacklist on controller {} after token refresh", managementIp);
                    } else {
                        String statusStr = globalResult.optString("status_str", "Unknown error");
                        logger.error("Failed to purge blacklist on controller {} after token refresh: {}", 
                            managementIp, statusStr);
                    }
                    
                    return success;
                }
                // If not an auth error, just throw it up
                throw e;
            }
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
        connection.setRequestProperty("Cookie", token.getRawSetCookieHeaderValue());
        connection.setRequestProperty("X-CSRF-Token", token.getCsrfTokenValue());
        connection.setDoOutput(true);
        connection.setConnectTimeout(30000); // 30 seconds timeout
        connection.setReadTimeout(30000);    // 30 seconds timeout
        
        // Log the headers for debugging
        logger.info("API request headers - Cookie: {}, X-CSRF-Token: {}", 
                     token.getRawSetCookieHeaderValue(), token.getCsrfTokenValue());
        
        try (OutputStream os = connection.getOutputStream()) {
            byte[] input = jsonBody.getBytes("utf-8");
            os.write(input, 0, input.length);
        }
        
        int responseCode = connection.getResponseCode();
        logger.info("API response code: {}", responseCode);
        
        // If successful, process the response
        if (responseCode == 200) {
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(connection.getInputStream(), "utf-8"))) {
                StringBuilder response = new StringBuilder();
                String responseLine;
                while ((responseLine = br.readLine()) != null) {
                    response.append(responseLine.trim());
                }
                
                logger.info("API response body: {}", response.toString());
                return new JSONObject(response.toString());
            }
        }
        
        // If we get here, the request failed
        try (BufferedReader br = new BufferedReader(
                new InputStreamReader(connection.getErrorStream(), "utf-8"))) {
            StringBuilder response = new StringBuilder();
            String responseLine;
            while ((responseLine = br.readLine()) != null) {
                response.append(responseLine.trim());
            }
            
            // Truncate extremely large error responses
            String errorResponse = response.toString();
            if (errorResponse.length() > 500) {
                errorResponse = errorResponse.substring(0, 500) + "... [truncated]";
            }
            
            throw new Exception("API request failed with code " + responseCode + ": " + errorResponse);
        }
    }

    private String sanitizeCommand(String[] cmd) {
        // Create a copy of the command for logging, with password masked
        StringBuilder sanitizedCmd = new StringBuilder();
        for (String part : cmd) {
            if (part.contains(API_PASSWORD)) {
                sanitizedCmd.append(part.replace(API_PASSWORD, "********")).append(" ");
            } else {
                sanitizedCmd.append(part).append(" ");
            }
        }
        return sanitizedCmd.toString().trim();
    }
}