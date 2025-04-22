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
        
        // Read the response body first to use as fallback for token extraction
        StringBuilder responseBody = new StringBuilder();
        try (BufferedReader br = new BufferedReader(
                new InputStreamReader(connection.getInputStream(), "utf-8"))) {
            String responseLine;
            while ((responseLine = br.readLine()) != null) {
                responseBody.append(responseLine.trim());
            }
        }
        
        logger.debug("Login response: {}", responseBody.toString());
        JSONObject jsonResponse = new JSONObject(responseBody.toString());
        
        // Extract cookie and CSRF token - prioritize _global_result values
        String cookie = null;
        String csrfToken = null;
        
        // Method 1 (Primary): Extract directly from _global_result JSON object
        try {
            if (jsonResponse.has("_global_result")) {
                JSONObject globalResult = jsonResponse.getJSONObject("_global_result");
                
                if (globalResult.has("UIDARUBA")) {
                    String uidarubaValue = globalResult.getString("UIDARUBA");
                    cookie = COOKIE_NAME + "=" + uidarubaValue;
                    logger.info("Extracted UIDARUBA from _global_result: {}", cookie);
                }
                
                if (globalResult.has("X-CSRF-Token")) {
                    csrfToken = globalResult.getString("X-CSRF-Token");
                    logger.info("Extracted X-CSRF-Token from _global_result: {}", csrfToken);
                }
            }
        } catch (Exception e) {
            logger.warn("Failed to extract tokens from _global_result: {}", e.getMessage());
        }
        
        // Method 2: Use the cookie header if Method 1 failed
        if (cookie == null || cookie.isEmpty()) {
            String cookieHeader = connection.getHeaderField("Set-Cookie");
            if (cookieHeader != null) {
                logger.debug("Cookie header: {}", cookieHeader);
                
                // Try to match specific UIDARUBA cookie first
                Pattern pattern = Pattern.compile(COOKIE_NAME + "=([^;]+)");
                Matcher matcher = pattern.matcher(cookieHeader);
                if (matcher.find()) {
                    cookie = COOKIE_NAME + "=" + matcher.group(1);
                    logger.info("Cookie extracted from header: {}", cookie);
                } else {
                    // Try SESSION cookie as fallback
                    pattern = Pattern.compile(FALLBACK_COOKIE_NAME + "=([^;]+)");
                    matcher = pattern.matcher(cookieHeader);
                    if (matcher.find()) {
                        cookie = FALLBACK_COOKIE_NAME + "=" + matcher.group(1);
                        logger.info("Fallback cookie extracted from header: {}", cookie);
                    } else {
                        // If we can't find the pattern, just use the entire cookie
                        logger.info("Couldn't find specific pattern in cookie, using entire cookie header");
                        cookie = cookieHeader.split(";")[0]; // Just use the first part before semicolon
                    }
                }
            }
        }
        
        // Method 1b: Parse the response content for Netscape HTTP Cookie File format
        // Only try this if method 1 failed to find a cookie
        if ((cookie == null || cookie.isEmpty()) && responseBody.toString().contains("Netscape HTTP Cookie File")) {
            logger.info("Response appears to be in Netscape HTTP Cookie File format, attempting to parse");
            try {
                String[] lines = responseBody.toString().split("\\n");
                for (String line : lines) {
                    // Skip comments and empty lines
                    if (line.startsWith("#") || line.trim().isEmpty()) {
                        continue;
                    }
                    
                    // Cookie line format: domain flag path secure expiration name value
                    String[] parts = line.split("\\s+");
                    if (parts.length >= 7 && parts[5].equals(COOKIE_NAME)) {
                        cookie = COOKIE_NAME + "=" + parts[6];
                        logger.info("Cookie extracted from Netscape HTTP Cookie File: {}", cookie);
                        break;
                    }
                }
            } catch (Exception e) {
                logger.warn("Failed to parse Netscape HTTP Cookie File format: {}", e.getMessage());
            }
        }
        
        // Method 2: Fall back to extracting from JSON response if method 1 failed
        if (cookie == null || cookie.isEmpty()) {
            logger.info("Attempting to extract cookie from JSON response");
            
            try {
                JSONObject globalResult = jsonResponse.getJSONObject("_global_result");
                // Try UIDARUBA first
                if (globalResult.has(COOKIE_NAME)) {
                    String cookieValue = globalResult.getString(COOKIE_NAME);
                    cookie = COOKIE_NAME + "=" + cookieValue;
                    logger.info("Cookie extracted from JSON response: {}", cookie);
                } 
                // Then try SESSION as fallback
                else if (globalResult.has(FALLBACK_COOKIE_NAME)) {
                    String cookieValue = globalResult.getString(FALLBACK_COOKIE_NAME);
                    cookie = FALLBACK_COOKIE_NAME + "=" + cookieValue;
                    logger.info("Fallback cookie extracted from JSON response: {}", cookie);
                }
            } catch (Exception e) {
                logger.warn("Failed to extract cookie from JSON response: {}", e.getMessage());
            }
        }
        
        // Method 3: Try to construct from SESSION in JSON response
        if (cookie == null || cookie.isEmpty()) {
            try {
                JSONObject globalResult = jsonResponse.getJSONObject("_global_result");
                if (globalResult.has("SESSION")) {
                    String cookieValue = globalResult.getString("SESSION");
                    cookie = COOKIE_NAME + "=" + cookieValue;
                    logger.info("Cookie constructed from SESSION in JSON response: {}", cookie);
                }
            } catch (Exception e) {
                logger.warn("Failed to construct cookie from SESSION in JSON response: {}", e.getMessage());
            }
        }
        
        // Method 4: Last resort - try to use curl directly if available
        if (cookie == null || cookie.isEmpty()) {
            logger.warn("All standard cookie extraction methods failed, attempting curl fallback");
            try {
                // Create a temporary file to store the cookie
                java.nio.file.Path cookieFile = java.nio.file.Files.createTempFile("aruba-cookie-", ".txt");
                
                // Build the curl command
                String[] cmd = {
                    "curl", "--insecure", "-c", cookieFile.toString(),
                    "-d", "username=" + API_USERNAME + "&password=" + API_PASSWORD,
                    "https://" + managementIp + ":" + API_PORT + LOGIN_ENDPOINT
                };
                
                // Log the command (sanitize password)
                logger.info("Executing curl command: {}", sanitizeCommand(cmd));
                
                // Execute the command
                ProcessBuilder pb = new ProcessBuilder(cmd);
                pb.redirectErrorStream(true);
                Process process = pb.start();
                
                // Read the output
                try (BufferedReader br = new BufferedReader(
                        new InputStreamReader(process.getInputStream()))) {
                    StringBuilder curlOutput = new StringBuilder();
                    String line;
                    while ((line = br.readLine()) != null) {
                        curlOutput.append(line).append("\n");
                    }
                    logger.debug("Curl output: {}", curlOutput.toString());
                }
                
                // Wait for the process to complete
                int exitCode = process.waitFor();
                logger.info("Curl process exited with code: {}", exitCode);
                
                if (exitCode == 0) {
                    // Read the cookie file
                    List<String> cookieLines = java.nio.file.Files.readAllLines(cookieFile);
                    
                    // Parse the cookie file
                    for (String line : cookieLines) {
                        // Skip comments and empty lines
                        if (line.startsWith("#") || line.trim().isEmpty()) {
                            continue;
                        }
                        
                        // Cookie line format: domain flag path secure expiration name value
                        String[] parts = line.split("\\s+");
                        if (parts.length >= 7 && parts[5].equals(COOKIE_NAME)) {
                            cookie = COOKIE_NAME + "=" + parts[6];
                            logger.info("Cookie extracted from curl: {}", cookie);
                            break;
                        }
                    }
                    
                    // Clean up
                    java.nio.file.Files.deleteIfExists(cookieFile);
                }
            } catch (Exception e) {
                logger.warn("Curl fallback failed: {}", e.getMessage());
            }
        }
        
        if (cookie == null || cookie.isEmpty()) {
            logger.error("Failed to extract cookie from login response. Headers: {}, Response: {}", 
                connection.getHeaderFields(), responseBody.toString());
            throw new Exception("Failed to extract cookie from login response");
        }
        
        if (csrfToken == null || csrfToken.isEmpty()) {
            // Extract CSRF token from response body if not already found
            try {
                JSONObject globalResult = jsonResponse.getJSONObject("_global_result");
                csrfToken = globalResult.getString("X-CSRF-Token");
                logger.info("CSRF Token extracted: {}", csrfToken);
            } catch (Exception e) {
                logger.error("Failed to extract CSRF token from response: {}", e.getMessage());
                throw new Exception("Failed to extract CSRF token from login response");
            }
        }
        
        AuthToken token = new AuthToken(cookie, csrfToken);
        authTokens.put(managementIp, token);
        
        logger.info("Successfully logged in to Aruba Controller at {}", managementIp);
        return token;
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
        } else {
            // Even if token isn't expired by time, validate it
            if (!validateToken(managementIp, token)) {
                logger.info("Token for {} is invalid despite not being expired, refreshing", managementIp);
                token = login(managementIp);
            }
        }
        return token;
    }
    
    /**
     * Validates a token by making a lightweight request to the API
     * 
     * @param managementIp The IP address of the Aruba controller
     * @param token The token to validate
     * @return True if the token is valid, false otherwise
     */
    private boolean validateToken(String managementIp, AuthToken token) {
        // This is a simple validation that just checks if the token seems well-formed
        // A more robust solution would make a lightweight API call to validate the token
        
        if (token == null) return false;
        
        String cookie = token.getCookie();
        String csrfToken = token.getCsrfToken();
        
        if (cookie == null || cookie.isEmpty() || csrfToken == null || csrfToken.isEmpty()) {
            logger.warn("Token for {} is malformed (cookie: {}, CSRF: {})",
                    managementIp, 
                    (cookie != null ? "present" : "null"),
                    (csrfToken != null ? "present" : "null"));
            return false;
        }
        
        // Simple check that the cookie starts with expected cookie name
        if (!cookie.startsWith(COOKIE_NAME + "=") && !cookie.startsWith(FALLBACK_COOKIE_NAME + "=")) {
            logger.warn("Cookie doesn't start with expected '{}=' or '{}=': {}", 
                COOKIE_NAME, FALLBACK_COOKIE_NAME, cookie);
            return false;
        }
        
        // For now, consider it valid if it has the expected format
        // A future improvement could make a test API call to fully validate
        return true;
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
        
        // Extract controller IP from URL for potential re-login
        String controllerIp = url.getHost();
        
        // Flag to track if we've already attempted a retry with a fresh token
        boolean retried = false;
        
        while (true) {
            HttpsURLConnection connection = (HttpsURLConnection) url.openConnection();
            connection.setRequestMethod("POST");
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("Cookie", token.getCookie());
            connection.setRequestProperty("X-CSRF-Token", token.getCsrfToken());
            connection.setDoOutput(true);
            connection.setConnectTimeout(30000); // 30 seconds timeout
            connection.setReadTimeout(30000);    // 30 seconds timeout
            
            try (OutputStream os = connection.getOutputStream()) {
                byte[] input = jsonBody.getBytes("utf-8");
                os.write(input, 0, input.length);
            }
            
            int responseCode = connection.getResponseCode();
            
            // If successful, process the response
            if (responseCode == 200) {
                try (BufferedReader br = new BufferedReader(
                        new InputStreamReader(connection.getInputStream(), "utf-8"))) {
                    StringBuilder response = new StringBuilder();
                    String responseLine;
                    while ((responseLine = br.readLine()) != null) {
                        response.append(responseLine.trim());
                    }
                    
                    logger.info("Aruba API response: {}", response.toString());
                    return new JSONObject(response.toString());
                }
            }
            
            // If unauthorized and we haven't retried yet, attempt to get a fresh token and retry
            if ((responseCode == 401 || responseCode == 403) && !retried) {
                logger.warn("Authentication failed (status code: {}), attempting to get a fresh token", responseCode);
                // Remove the old token and force a new login
                authTokens.remove(controllerIp);
                token = login(controllerIp);
                retried = true;
                // Continue to retry with the new token
                continue;
            }
            
            // If we get here, the request failed even after retrying, or failed with a non-auth error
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