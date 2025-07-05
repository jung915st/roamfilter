package com.mycom.controllers; // Assuming a controllers package

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.Serializable;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.mycom.dao.WlanUserDataDao;
import com.mycom.process.wlanUserData;
import com.mycom.services.ArubaApiService;

/**
 * Controller class responsible for interacting with WLAN user data stored in the database
 * and managing HP Aruba controller blacklists.
 */
public class WlanController implements Serializable {

    private static final long serialVersionUID = 1L;
    private static final Logger logger = LoggerFactory.getLogger(WlanController.class);
    private final WlanUserDataDao wlanUserDataDao;
    private final ArubaApiService arubaApiService;
    
    // HP Aruba Controller management IPs
    private static final String[] ARUBA_CONTROLLER_IPS = {
        "120.109.255.241",
        "120.109.255.242"
    };
    
    private transient ScheduledExecutorService scheduler;

    public WlanController() {
        // Initialize the DAO using the standard properties file
        this.wlanUserDataDao = new WlanUserDataDao("db.properties");
        this.arubaApiService = new ArubaApiService();
        this.scheduler = Executors.newScheduledThreadPool(1);
        
        logger.info("WlanController initialized.");
    }

    private void readObject(ObjectInputStream in) throws IOException, ClassNotFoundException {
        in.defaultReadObject();
        // Reinitialize the transient scheduler when the object is deserialized
        this.scheduler = Executors.newScheduledThreadPool(1);
        logger.info("WlanController scheduler reinitialized after deserialization");
    }

    /**
     * Retrieves all WLAN user data records from the database.
     *
     * @return A list of wlanUserData objects.
     */
    public List<wlanUserData> getAllUsersFromDatabase() {
        logger.info("Fetching all WLAN user data from the database.");
        List<wlanUserData> users = wlanUserDataDao.getAllWlanUserData();
        // Optional: Load events for each user if needed by the caller
        // for (wlanUserData user : users) {
        //     wlanUserDataDao.loadEventsForUser(user);
        // }
        logger.info("Retrieved {} user records.", users.size());
        return users;
    }

    /**
     * Updates the blacklists on all Aruba controllers with the latest set of MAC addresses to block.
     * This method will:
     * 1. Login to each controller
     * 2. Add each MAC address to the blacklist one at a time
     * Note: This does NOT purge the blacklist first
     * 
     * @return true if the update was successful on all controllers, false otherwise
     */
    public boolean updateArubaBlacklists() {
        logger.info("Starting update of Aruba controller blacklists");
        
        try {
            // Get MAC addresses to block
            List<String> macAddresses = wlanUserDataDao.getMacAddressesToBlock();
            
            if (macAddresses.isEmpty()) {
                logger.info("No MAC addresses to block, skipping blacklist update");
                return true;
            }
            
            logger.info("Found {} MAC addresses to add to blacklist", macAddresses.size());
            
            boolean allSuccessful = true;
            
            // Update each controller
            for (String controllerIp : ARUBA_CONTROLLER_IPS) {
                logger.info("Adding MACs to blacklist on controller {}", controllerIp);
                
                try {
                    // Login to controller
                    arubaApiService.login(controllerIp);
                    
                    // No longer purging the blacklist automatically
                    // Only add each MAC address to the blacklist
                    int successCount = 0;
                    int attemptCount = 0;
                    
                    for (String macAddress : macAddresses) {
                        attemptCount++;
                        boolean addSuccess = arubaApiService.addMacToBlacklist(macAddress, controllerIp);
                        if (addSuccess) {
                            successCount++;
                        } else {
                            logger.error("Failed to add MAC {} to blacklist on controller {} (attempt {}/{})", 
                                macAddress, controllerIp, attemptCount, macAddresses.size());
                            allSuccessful = false;
                        }
                        
                        // Add a small delay between API calls to avoid overwhelming the controller
                        try {
                            Thread.sleep(100);
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                        }
                    }
                    
                    logger.info("Successfully added {}/{} MAC addresses to blacklist on controller {}", 
                        successCount, macAddresses.size(), controllerIp);
                    
                } catch (Exception e) {
                    logger.error("Error updating blacklist on controller {}: {}", controllerIp, e.getMessage(), e);
                    allSuccessful = false;
                }
            }
            
            logger.info("Finished updating Aruba controller blacklists, overall success: {}", allSuccessful);
            return allSuccessful;
            
        } catch (Exception e) {
            logger.error("Error updating Aruba blacklists: {}", e.getMessage(), e);
            return false;
        }
    }
    
    /**
     * Updates the blacklists on all Aruba controllers and returns a map of MAC addresses with their statuses.
     * This allows for tracking the success/failure status of each MAC address.
     * Note: This does NOT purge the blacklist first
     * 
     * @return A map where key is MAC address and value is status ("success", "failure", or "pending")
     */
    public Map<String, String> updateArubaBlacklistsWithStatus() {
        logger.info("Starting update of Aruba controller blacklists with status tracking");
        
        Map<String, String> macStatusMap = new HashMap<>();
        
        try {
            // Get MAC addresses to block
            List<String> macAddresses = wlanUserDataDao.getMacAddressesToBlock();
            
            if (macAddresses.isEmpty()) {
                logger.info("No MAC addresses to block, skipping blacklist update");
                return macStatusMap;
            }
            
            logger.info("Found {} MAC addresses to add to blacklist", macAddresses.size());
            
            // Initialize all MAC statuses to "pending"
            for (String macAddress : macAddresses) {
                macStatusMap.put(macAddress, "pending");
            }
            
            // Update each controller - no longer purging blacklist automatically
            for (String controllerIp : ARUBA_CONTROLLER_IPS) {
                logger.info("Adding MACs to blacklist on controller {}", controllerIp);
                
                try {
                    // Login to controller
                    arubaApiService.login(controllerIp);
                    
                    // Add each MAC address to the blacklist
                    int successCount = 0;
                    int attemptCount = 0;
                    
                    for (String macAddress : macAddresses) {
                        attemptCount++;
                        boolean addSuccess = arubaApiService.addMacToBlacklist(macAddress, controllerIp);
                        
                        // Only mark as success if previously not marked as failure
                        // This ensures that if it fails on any controller, we mark it as failure
                        if (addSuccess) {
                            if (!"failure".equals(macStatusMap.get(macAddress))) {
                                macStatusMap.put(macAddress, "success");
                                successCount++;
                            }
                        } else {
                            logger.error("Failed to add MAC {} to blacklist on controller {} (attempt {}/{})", 
                                macAddress, controllerIp, attemptCount, macAddresses.size());
                            macStatusMap.put(macAddress, "failure");
                        }
                        
                        // Add a small delay between API calls to avoid overwhelming the controller
                        try {
                            Thread.sleep(100);
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                        }
                    }
                    
                    // Log success count
                    logger.info("Successfully added {}/{} MAC addresses to blacklist on controller {}", 
                                successCount, macAddresses.size(), controllerIp);
                    
                } catch (Exception e) {
                    logger.error("Error updating blacklist on controller {}: {}", controllerIp, e.getMessage(), e);
                    
                    // Mark all pending MACs as failure
                    for (Map.Entry<String, String> entry : macStatusMap.entrySet()) {
                        if ("pending".equals(entry.getValue())) {
                            macStatusMap.put(entry.getKey(), "failure");
                        }
                    }
                }
            }
            
            logger.info("Finished updating Aruba controller blacklists with status tracking");
            return macStatusMap;
            
        } catch (Exception e) {
            logger.error("Error updating Aruba blacklists: {}", e.getMessage(), e);
            
            // Set all to failure in case of exception
            for (String macAddress : macStatusMap.keySet()) {
                macStatusMap.put(macAddress, "failure");
            }
            
            return macStatusMap;
        }
    }
    
    /**
     * Starts the scheduler to update the Aruba blacklists hourly.
     */
    public void startHourlyBlacklistUpdates() {
        logger.info("Starting hourly Aruba blacklist update scheduler");
        
        // Ensure scheduler is initialized
        if (scheduler == null) {
            logger.info("Scheduler was null, initializing new scheduler");
            this.scheduler = Executors.newScheduledThreadPool(1);
        }
        
        scheduler.scheduleAtFixedRate(() -> {
            try {
                logger.info("Running scheduled Aruba blacklist update");
                updateArubaBlacklists();
            } catch (Exception e) {
                logger.error("Error in scheduled Aruba blacklist update: {}", e.getMessage(), e);
            }
        }, 0, 1, TimeUnit.HOURS);
    }
    
    /**
     * Stops the hourly blacklist update scheduler.
     */
    public void stopHourlyBlacklistUpdates() {
        logger.info("Stopping hourly Aruba blacklist update scheduler");
        
        if (scheduler != null) {
            scheduler.shutdown();
            try {
                if (!scheduler.awaitTermination(60, TimeUnit.SECONDS)) {
                    scheduler.shutdownNow();
                }
            } catch (InterruptedException e) {
                scheduler.shutdownNow();
                Thread.currentThread().interrupt();
            }
        } else {
            logger.warn("Cannot stop scheduler: scheduler is null");
        }
    }

    /**
     * Example method placeholder for future integration with HP Aruba API.
     * This method might take user data and perform an action on the controller.
     *
     * @param user The user data relevant for the API call.
     */
    public void interactWithArubaController(wlanUserData user) {
        if (user == null || user.getSrcUser() == null) {
            logger.warn("Cannot interact with Aruba controller for null or unidentified user.");
            return;
        }

        logger.info("Placeholder: Preparing to interact with HP Aruba controller for user: {}", user.getSrcUser());

        // 1. Extract necessary information (e.g., MAC address, username)
        String macAddress = user.getMacAddress();
        String username = user.getSrcUser();

        if (macAddress == null || macAddress.isEmpty()) {
            logger.warn("Cannot interact with Aruba for user {} without a MAC address.", username);
            // return; // Decide if MAC is strictly required
        }

        // 2. Construct the Aruba API request based on the desired action
        //    (e.g., query user session, disconnect user, apply policy)
        //    This will involve using an HTTP client and Aruba-specific API endpoints/payloads.
        logger.debug("Constructing Aruba API request for MAC: {}, User: {}", macAddress, username);
        // Example: String arubaApiUrl = "https://<aruba-controller-ip>/api/...";
        // Example: String payload = "{\"mac_address\": \"" + macAddress + "\", \"action\": \"disconnect\"}";

        // 3. Send the request to the Aruba controller API
        //    Handle authentication (e.g., API keys, tokens)
        //    httpClient.post(arubaApiUrl, payload, headers);
        logger.info("Placeholder: Sending API request to Aruba controller.");

        // 4. Process the API response
        //    Check for success or failure, log results.
        //    apiResponse = httpClient.getResponse();
        logger.info("Placeholder: Received response from Aruba controller.");

        logger.info("Placeholder: Finished interaction with HP Aruba controller for user: {}", username);
    }

    /**
     * Purges the blacklist on a specific Aruba controller.
     *
     * @param controllerIp The IP address of the Aruba controller to purge
     * @return True if the purge was successful, false otherwise
     */
    public boolean purgeControllerBlacklist(String controllerIp) {
        logger.info("Purging blacklist on controller {}", controllerIp);
        
        try {
            // Login to controller
            arubaApiService.login(controllerIp);
            
            // Purge existing blacklist - send empty JSON object ({})
            boolean purgeSuccess = arubaApiService.purgeBlacklist(controllerIp);
            if (!purgeSuccess) {
                logger.error("Failed to purge blacklist on controller {}", controllerIp);
                return false;
            }
            
            logger.info("Successfully purged blacklist on controller {}", controllerIp);
            return true;
        } catch (Exception e) {
            logger.error("Error purging blacklist on controller {}: {}", controllerIp, e.getMessage(), e);
            return false;
        }
    }

    /**
     * Purges the blacklist on all Aruba controllers.
     * This method should only be called when explicitly requested by the user.
     * 
     * @return True if successful on all controllers, false otherwise
     */
    public boolean purgeAllControllerBlacklists() {
        logger.info("Purging blacklists on all Aruba controllers");
        
        boolean allSuccessful = true;
        
        for (String controllerIp : ARUBA_CONTROLLER_IPS) {
            boolean success = purgeControllerBlacklist(controllerIp);
            if (!success) {
                allSuccessful = false;
            }
        }
        
        logger.info("Finished purging all Aruba controller blacklists, overall success: {}", allSuccessful);
        return allSuccessful;
    }

    /**
     * Gets the WlanUserDataDao instance used by this controller.
     * 
     * @return The WlanUserDataDao instance
     */
    public WlanUserDataDao getWlanUserDataDao() {
        return this.wlanUserDataDao;
    }

    /**
     * Removes a specific MAC address from the blacklist by purging and selectively re-adding
     * 
     * @param targetMac The MAC address to remove from blacklist
     * @return Map with result status and messages
     */
    public Map<String, String> removeSpecificMacFromBlacklist(String targetMac) {
        Map<String, String> result = new HashMap<>();
        logger.info("Processing removal request for MAC: {}", targetMac);
        
        try {
            // Step 1: Check if MAC exists in database and update status
            boolean macExists = wlanUserDataDao.markMacForRemoval(targetMac);
            
            if (!macExists) {
                result.put("not_found", "MAC address not found in database");
                return result;
            }
            
            // Step 2: Get list of MACs that should remain in blacklist
            List<String> macsToKeep = wlanUserDataDao.getMacAddressesToKeepInBlacklist();
            logger.info("Found {} MAC addresses to keep in blacklist after removal", macsToKeep.size());
            
            // Step 3: Purge blacklist on all controllers
            boolean purgeSuccess = purgeAllControllerBlacklists();
            if (!purgeSuccess) {
                result.put("error", "Failed to purge blacklists on some controllers");
                return result;
            }
            
            // Step 4: Re-add all MACs except the target one
            boolean addSuccess = true;
            for (String controllerIp : ARUBA_CONTROLLER_IPS) {
                for (String macToKeep : macsToKeep) {
                    boolean addResult = arubaApiService.addMacToBlacklist(macToKeep, controllerIp);
                    if (!addResult) {
                        addSuccess = false;
                        logger.error("Failed to re-add MAC {} to controller {}", macToKeep, controllerIp);
                    }
                }
            }
            
            // Step 5: Update database with final status
            String finalStatus = addSuccess ? "success" : "partial_failure";
            wlanUserDataDao.updateMacRemovalStatus(targetMac, true, finalStatus);
            
            result.put("success", "MAC removal processed successfully");
            return result;
            
        } catch (Exception e) {
            logger.error("Error removing MAC {} from blacklist: {}", targetMac, e.getMessage(), e);
            result.put("error", e.getMessage());
            return result;
        }
    }

    // Helper method to purge and selectively add MACs
    public boolean purgeAndAddMacsExcept(String excludeMac) {
        // This method is effectively implemented within removeSpecificMacFromBlacklist
        // and can be called from there if needed as a separate helper.
        return false;
    }

    // Check if MAC exists in database and update status
    public boolean processMacRemovalRequest(String macAddress) {
        // This logic is also part of removeSpecificMacFromBlacklist
        return wlanUserDataDao.markMacForRemoval(macAddress);
    }

} 