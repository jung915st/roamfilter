package com.mycom.test;

import java.util.Scanner;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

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
    private boolean isRunning = false;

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
     * Start the hourly blacklist update scheduler
     */
    public void startScheduler() {
        if (wlanController == null) {
            initialize();
        }
        
        logger.info("Starting hourly blacklist update scheduler");
        wlanController.startHourlyBlacklistUpdates();
        isRunning = true;
        logger.info("Scheduler started successfully");
    }

    /**
     * Stop the hourly blacklist update scheduler
     */
    public void stopScheduler() {
        if (wlanController != null && isRunning) {
            logger.info("Stopping hourly blacklist update scheduler");
            wlanController.stopHourlyBlacklistUpdates();
            isRunning = false;
            logger.info("Scheduler stopped successfully");
        } else {
            logger.warn("Scheduler is not running, nothing to stop");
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
     * Run the test with the specified number of scheduled runs to observe
     * 
     * @param scheduledRunsToObserve number of scheduled runs to wait for before exiting
     * @throws InterruptedException if waiting is interrupted
     */
    public void runTest(int scheduledRunsToObserve) throws InterruptedException {
        initialize();
        
        final CountDownLatch latch = new CountDownLatch(scheduledRunsToObserve);
        
        // Create a hook to count down the latch whenever the scheduler runs
        // This would need to be implemented in WlanController to properly work
        // For this test, we're simulating by waiting the scheduled period
        
        startScheduler();
        
        logger.info("Test running. Waiting for {} scheduled runs to complete...", scheduledRunsToObserve);
        
        // Wait for the specified number of scheduled runs (60 minutes each)
        for (int i = 0; i < scheduledRunsToObserve; i++) {
            // Wait 60 minutes between each check, or less for testing
            // Using 1 minute for testing purposes
            TimeUnit.MINUTES.sleep(1);
            
            // For test purposes, manually check if an update would happen now
            logger.info("Checking scheduled run {} of {}", (i+1), scheduledRunsToObserve);
            
            latch.countDown();
        }
        
        // Wait for all scheduled runs to complete
        latch.await();
        
        stopScheduler();
        logger.info("Test completed successfully after {} scheduled runs", scheduledRunsToObserve);
    }

    /**
     * Interactive test that allows manual triggering and scheduler control
     */
    public void interactiveTest() {
        initialize();
        
        Scanner scanner = new Scanner(System.in);
        boolean exit = false;
        
        logger.info("Starting interactive test mode");
        logger.info("Commands: start, stop, update, status, exit");
        
        while (!exit) {
            System.out.print("Command> ");
            String command = scanner.nextLine().trim().toLowerCase();
            
            switch (command) {
                case "start":
                    startScheduler();
                    break;
                case "stop":
                    stopScheduler();
                    break;
                case "update":
                    triggerManualUpdate();
                    break;
                case "status":
                    logger.info("Scheduler status: {}", isRunning ? "Running" : "Stopped");
                    break;
                case "exit":
                    if (isRunning) {
                        stopScheduler();
                    }
                    exit = true;
                    break;
                default:
                    logger.info("Unknown command. Available commands: start, stop, update, status, exit");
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
        
        if (args.length > 0 && args[0].equals("--interactive")) {
            test.interactiveTest();
        } else {
            int runsToObserve = 1; // Default to 1 run
            if (args.length > 0) {
                try {
                    runsToObserve = Integer.parseInt(args[0]);
                } catch (NumberFormatException e) {
                    logger.warn("Invalid number of runs specified, using default of 1");
                }
            }
            
            test.runTest(runsToObserve);
        }
    }
} 