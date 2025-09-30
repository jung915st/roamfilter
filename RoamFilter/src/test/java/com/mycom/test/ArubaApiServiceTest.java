package com.mycom.test;

import java.util.Scanner;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.mycom.controllers.WlanController;

/**
 * Test class for ArubaApiService's scheduled blacklist updates.
 * This class provides methods to test the blacklist update functionality
 * and monitor the scheduler execution.
 */
public class ArubaApiServiceTest {
    private static final Logger logger = LoggerFactory.getLogger(ArubaApiServiceTest.class);
    private WlanController wlanController;

    /**
     * Initialize test components
     */
    public void initialize() {
        logger.info("Initializing ArubaApiService test components");
        try {
            wlanController = new WlanController();
            logger.info("Successfully initialized WlanController");
        } catch (Exception e) {
            logger.error("Failed to initialize test components: {}", e.getMessage(), e);
            throw new RuntimeException("Test initialization failed", e);
        }
    }



    /**
     * Manually trigger a blacklist update
     * 
     * @return true if update was successful, false otherwise
     */
    public boolean triggerManualUpdate() {
        if (wlanController == null) {
            initialize();
        }
        
        logger.info("Manually triggering Aruba blacklist update");
        try {
            boolean result = wlanController.updateArubaBlacklists();
            if (result) {
                logger.info("Manual blacklist update completed successfully");
            } else {
                logger.warn("Manual blacklist update completed with errors");
            }
            return result;
        } catch (Exception e) {
            logger.error("Error during manual blacklist update: {}", e.getMessage(), e);
            return false;
        }
    }

    /**
     * Interactive test that allows manual triggering
     */
    public void interactiveTest() {
        initialize();
        
        Scanner scanner = new Scanner(System.in);
        boolean exit = false;
        
        logger.info("Starting interactive test mode");
        logger.info("Commands: update, exit");
        
        while (!exit) {
            System.out.print("Command> ");
            String command = scanner.nextLine().trim().toLowerCase();
            
            switch (command) {
                case "update":
                    triggerManualUpdate();
                    break;
                case "exit":
                    exit = true;
                    break;
                default:
                    logger.info("Unknown command. Available commands: update, exit");
                    break;
            }
        }
        
        scanner.close();
        logger.info("Interactive test completed");
    }

    /**
     * Main method to run the test
     * 
     * @param args command line arguments
     * @throws Exception if an error occurs
     */
    public static void main(String[] args) throws Exception {
        ArubaApiServiceTest test = new ArubaApiServiceTest();
        test.interactiveTest();
    }
} 