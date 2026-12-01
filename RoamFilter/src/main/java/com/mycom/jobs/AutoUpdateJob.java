package com.mycom.jobs;

import com.mycom.process.DataHandler;
import com.mycom.process.CsvModel;
import com.mycom.process.wlanUserData;
import com.mycom.process.RoamDataModel;
import com.mycom.services.wlanUserDataHandler;
import com.mycom.dao.WlanUserDataDao;
import com.mycom.services.EmailService;
import com.mycom.services.EmailResult;
import com.mycom.services.MongoCacheService;
import com.mycom.services.HomePageCacheData;
import com.mycom.process.NoDataInfo;
import com.mycom.process.CsvDataResult;
import java.util.Collections;
import java.util.List;
import com.mycom.controllers.WlanController;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.bson.Document;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.io.Serializable;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.IOException;

/**
 * Automated update service that runs periodically to fetch latest data 
 * and update Aruba blacklists in the background.
 * 
 * This service is designed to run within a web application context
 * and can be started/stopped with the application lifecycle.
 * 
 * Implements Serializable to support Wicket page serialization, with proper
 * handling of transient fields that cannot be serialized.
 */
public class AutoUpdateJob implements Serializable {

    private static final long serialVersionUID = 1L;
    private static final Logger logger = LoggerFactory.getLogger(AutoUpdateJob.class);
    
    private transient ScheduledExecutorService scheduler;
    private transient ExecutorService workerExecutor; // Separate executor for the actual job
    private transient WlanController wlanController;
    private transient WlanUserDataDao wlanUserDataDao;
    private transient EmailService emailService;
    private transient AtomicBoolean isServiceRunning = new AtomicBoolean(false);
    private transient AtomicBoolean isJobExecuting = new AtomicBoolean(false); // Tracks if a job is currently executing
    private static final long UPDATE_INTERVAL_HOURS = 1; // Run every hour
    private static transient AutoUpdateJob instance;
    private static final int MAX_EMAIL_RETRY_ATTEMPTS = 3;

    /**
     * Private constructor for singleton pattern
     */
    private AutoUpdateJob() {
        initializeTransientFields();

        try {
            this.wlanController = new WlanController();
            this.wlanUserDataDao = new WlanUserDataDao("db.properties");
            this.emailService = new EmailService("email.properties");
            logger.info("AutoUpdateJob initialized successfully with email automation");
        } catch (Exception e) {
            logger.error("Failed to initialize AutoUpdateJob components: {}", e.getMessage(), e);
        }
    }

    /**
     * Initializes transient fields that can't be serialized.
     * This is where we set up our executors.
     */
    private void initializeTransientFields() {
        if (this.isServiceRunning == null) {
            this.isServiceRunning = new AtomicBoolean(false);
        }
        if (this.isJobExecuting == null) {
            this.isJobExecuting = new AtomicBoolean(false);
        }

        // Scheduler's only job is to trigger the task at the right time
        if (this.scheduler == null) {
            this.scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "AutoUpdateJob-SchedulerThread");
                t.setDaemon(true);
                return t;
            });
        }

        // Worker's job is to run the long-running task
        if (this.workerExecutor == null) {
            this.workerExecutor = Executors.newSingleThreadExecutor(r -> {
                Thread t = new Thread(r, "AutoUpdateJob-WorkerThread");
                t.setDaemon(true);
                return t;
            });
        }
    }
    
    /**
     * Gets the singleton instance of AutoUpdateJob
     * @return AutoUpdateJob instance
     */
    public static synchronized AutoUpdateJob getInstance() {
        if (instance == null) {
            instance = new AutoUpdateJob();
        }
        return instance;
    }
    
    /**
     * Starts the automated update service to run every hour
     */
        public synchronized void startService() {
        // Ensure transient fields are initialized
        initializeTransientFields();

        if (isServiceRunning != null && isServiceRunning.get()) {
            logger.warn("AutoUpdateJob service is already running");
            return;
        }

        if (wlanController == null) {
            logger.error("Cannot start AutoUpdateJob service - WlanController not initialized");
            return;
        }

        logger.info("Starting AutoUpdateJob service - will run every {} hour(s)", UPDATE_INTERVAL_HOURS);

        try {
            // Schedule the trigger to run. It submits the actual job to the worker executor.
            scheduler.scheduleAtFixedRate(
                this::triggerUpdateJob, // This method will handle the execution logic
                0, // Initial delay (start immediately)
                UPDATE_INTERVAL_HOURS,
                TimeUnit.HOURS
            );

            if (isServiceRunning != null) {
                isServiceRunning.set(true);
            }
            logger.info("AutoUpdateJob service started successfully");

        } catch (Exception e) {
            logger.error("Failed to start AutoUpdateJob service: {}", e.getMessage(), e);
            if (isServiceRunning != null) {
                isServiceRunning.set(false);
            }
        }
    }
    
    /**
     * Stops the automated update service
     */
        public synchronized void stopService() {
        if (isServiceRunning == null || !isServiceRunning.get()) {
            logger.info("AutoUpdateJob service is not running");
            return;
        }

        logger.info("Stopping AutoUpdateJob service...");

        try {
            // Shutdown both executors
            if (scheduler != null) {
                scheduler.shutdown();
                if (!scheduler.awaitTermination(30, TimeUnit.SECONDS)) {
                    logger.warn("Scheduler did not terminate gracefully, forcing shutdown");
                    scheduler.shutdownNow();
                }
            }
            if (workerExecutor != null) {
                workerExecutor.shutdown();
                if (!workerExecutor.awaitTermination(30, TimeUnit.SECONDS)) {
                    logger.warn("Worker executor did not terminate gracefully, forcing shutdown");
                    workerExecutor.shutdownNow();
                }
            }

            if (isServiceRunning != null) {
                isServiceRunning.set(false);
            }
            logger.info("AutoUpdateJob service stopped successfully");

        } catch (InterruptedException e) {
            logger.error("Interrupted while stopping AutoUpdateJob service", e);
            if (scheduler != null) scheduler.shutdownNow();
            if (workerExecutor != null) workerExecutor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
    
        /**
     * Triggers the update job, ensuring only one instance runs at a time.
     * This method is called by the scheduler and the manual `executeNow` method.
     */
    private void triggerUpdateJob() {
        if (isJobExecuting.compareAndSet(false, true)) {
            logger.info("Submitting update job to the worker executor.");
            workerExecutor.submit(() -> {
                try {
                    executeUpdateJob();
                } finally {
                    isJobExecuting.set(false); // Ensure the lock is always released
                }
            });
        } else {
            logger.warn("Update job trigger skipped: another job is already executing.");
        }
    }

    /**
     * Executes the actual update job logic
     */
    private void executeUpdateJob() {
        String jobId = "JOB_" + System.currentTimeMillis();
        long startTime = System.currentTimeMillis();
        
        logger.info("=== AUTO UPDATE JOB START === Job ID: {} | Scheduled execution", jobId);
        
        try {
            // Perform monthly cleanup check before regular update
            try {
                checkAndPerformMonthlyCleanup();
            } catch (Exception e) {
                logger.error("Error during monthly blacklist cleanup: {}", e.getMessage(), e);
            }

            // Step 1: Fetch the latest data
            logger.info("STEP 1: Fetching latest data | Job ID: {}", jobId);
            long step1Start = System.currentTimeMillis();
            
            DataHandler dataHandler = new DataHandler();
            CsvDataResult csvResult = dataHandler.getCsvDataWithNoDataInfo();
            List<CsvModel> csvData = csvResult.getCsvData();
            List<NoDataInfo> noDataList = csvResult.getNoDataList();
            List<RoamDataModel> roamData = csvResult.hasDbError()
                ? Collections.emptyList()
                : DataHandler.getDataList();
            List<wlanUserData> updatedUsers = Collections.emptyList();

            if (roamData != null && !roamData.isEmpty()) {
                try {
                    wlanUserDataHandler wlanHandler = new wlanUserDataHandler("email.properties", false);
                    List<CsvModel> safeCsvData = csvData != null ? csvData : Collections.emptyList();
                    updatedUsers = wlanHandler.handleWlanUserData(roamData, safeCsvData);
                    logger.info("STEP 1A COMPLETED: Processed {} WLAN user records | Job ID: {}",
                        updatedUsers != null ? updatedUsers.size() : 0, jobId);
                } catch (Exception e) {
                    logger.error("STEP 1A FAILED: Error processing WLAN user data | Job ID: {} | Error: '{}'",
                        jobId, e.getMessage(), e);
                }
            } else {
                logger.warn("STEP 1A SKIPPED: No roam data available for WLAN user processing | Job ID: {}", jobId);
            }
            
            // CACHE UPDATE
            try {
                logger.info("STEP 1B: Updating MongoDB Cache | Job ID: {}", jobId);
                HomePageCacheData cacheData;
                if (csvResult.hasDbError()) {
                    HomePageCacheData previous = MongoCacheService.getInstance().getLatestData();
                    cacheData = new HomePageCacheData(
                        previous != null ? previous.getRoamData() : roamData,
                        previous != null ? previous.getCsvData() : csvData,
                        previous != null ? previous.getNoDataList() : noDataList,
                        previous != null ? previous.getWlanUserDataList() : updatedUsers,
                        previous != null ? previous.getApiStatusMessage() : csvResult.getApiStatusMessage(),
                        csvResult.getDbStatusMessage()
                    );
                } else {
                    cacheData = new HomePageCacheData(
                        roamData,
                        csvData,
                        noDataList,
                        updatedUsers,
                        csvResult.getApiStatusMessage(),
                        null
                    );
                }
                MongoCacheService.getInstance().saveLatestData(cacheData);
                logger.info("STEP 1B COMPLETED: Cache updated successfully.");
            } catch (Exception e) {
                logger.error("STEP 1B FAILED: Error updating cache | Job ID: {} | Error: '{}'", jobId, e.getMessage(), e);
            }
            
            long step1Time = System.currentTimeMillis() - step1Start;
            if (csvData != null) {
                logger.info("STEP 1 COMPLETED: Fetched {} records | Job ID: {} | Time: {}ms", csvData.size(), jobId, step1Time);
            } else {
                logger.warn("STEP 1 COMPLETED: Fetched null data | Job ID: {} | Time: {}ms", jobId, step1Time);
            }
            
            // Step 2: Update the Aruba blacklists
            logger.info("STEP 2: Updating Aruba blacklists | Job ID: {}", jobId);
            long step2Start = System.currentTimeMillis();

            boolean updateSuccess = wlanController.updateArubaBlacklists();

            long step2Time = System.currentTimeMillis() - step2Start;

            if (updateSuccess) {
                logger.info("STEP 2 SUCCESS: Aruba blacklists updated | Job ID: {} | Time: {}ms", jobId, step2Time);
            } else {
                logger.error("STEP 2 FAILED: Some errors occurred during blacklist update | Job ID: {} | Time: {}ms", jobId, step2Time);
            }

            // Step 3: Send automated email notifications
            logger.info("STEP 3: Sending automated email notifications | Job ID: {}", jobId);
            long step3Start = System.currentTimeMillis();

            int emailsSent = 0;
            int emailsFailed = 0;

            try {
                emailsSent = sendAutomatedEmailNotifications(jobId);
                long step3Time = System.currentTimeMillis() - step3Start;
                logger.info("STEP 3 COMPLETED: Email notifications processed | Job ID: {} | Sent: {} | Time: {}ms",
                    jobId, emailsSent, step3Time);
            } catch (Exception e) {
                long step3Time = System.currentTimeMillis() - step3Start;
                logger.error("STEP 3 FAILED: Error during email notification | Job ID: {} | Error: '{}' | Time: {}ms",
                    jobId, e.getMessage(), step3Time, e);
            }

            long totalTime = System.currentTimeMillis() - startTime;
            logger.info("=== AUTO UPDATE JOB COMPLETED === Job ID: {} | Blacklist Success: {} | Emails Sent: {} | Total time: {}ms",
                jobId, updateSuccess, emailsSent, totalTime);
                
        } catch (Exception e) {
            long totalTime = System.currentTimeMillis() - startTime;
            logger.error("=== AUTO UPDATE JOB FAILED === Job ID: {} | Exception: '{}' | Total time: {}ms", 
                jobId, e.getMessage(), totalTime, e);
        }
    }
    
    /**
     * Send automated email notifications to users pending notification
     *
     * @param jobId Job identifier for logging
     * @return Number of emails successfully sent
     */
    private int sendAutomatedEmailNotifications(String jobId) {
        if (wlanUserDataDao == null || emailService == null) {
            logger.warn("EMAIL AUTOMATION: Cannot send emails - services not initialized | Job ID: {}", jobId);
            return 0;
        }

        if (!emailService.isReady()) {
            logger.warn("EMAIL AUTOMATION: Email service not configured | Job ID: {}", jobId);
            return 0;
        }

        logger.info("EMAIL AUTOMATION: Starting email notification process | Job ID: {}", jobId);

        // Get users pending email notification
        List<wlanUserData> pendingUsers = wlanUserDataDao.getUsersPendingEmailNotification();

        if (pendingUsers == null || pendingUsers.isEmpty()) {
            logger.info("EMAIL AUTOMATION: No users pending email notification | Job ID: {}", jobId);
            return 0;
        }

        logger.info("EMAIL AUTOMATION: Found {} users pending notification | Job ID: {}", pendingUsers.size(), jobId);

        int emailsSent = 0;
        int emailsFailed = 0;

        for (wlanUserData user : pendingUsers) {
            String userIdentifier = user.getSrcUser();

            try {
                logger.info("EMAIL AUTOMATION: Sending notification to user: {} | Job ID: {}", userIdentifier, jobId);

                // Send email
                EmailResult result = emailService.sendEmail(user);

                if (result.isSuccess()) {
                    // Update database with success status
                    boolean updated = wlanUserDataDao.updateEmailNotificationStatus(
                        userIdentifier,
                        true,
                        result.getRecipientAddress(),
                        null
                    );

                    if (updated) {
                        emailsSent++;
                        logger.info("EMAIL AUTOMATION SUCCESS: Email sent to {} | Recipient: {} | Job ID: {}",
                            userIdentifier, result.getRecipientAddress(), jobId);
                    } else {
                        logger.warn("EMAIL AUTOMATION WARNING: Email sent but DB update failed | User: {} | Job ID: {}",
                            userIdentifier, jobId);
                    }
                } else {
                    // Update database with failure status
                    String errorMsg = result.getErrorMessage() != null ? result.getErrorMessage() : "Unknown error";
                    wlanUserDataDao.updateEmailNotificationStatus(
                        userIdentifier,
                        false,
                        null,
                        errorMsg
                    );

                    emailsFailed++;
                    logger.error("EMAIL AUTOMATION FAILED: Could not send email to {} | Error: {} | Job ID: {}",
                        userIdentifier, errorMsg, jobId);
                }

            } catch (Exception e) {
                emailsFailed++;
                logger.error("EMAIL AUTOMATION EXCEPTION: Error sending email to {} | Error: {} | Job ID: {}",
                    userIdentifier, e.getMessage(), jobId, e);

                // Update database with exception
                try {
                    wlanUserDataDao.updateEmailNotificationStatus(
                        userIdentifier,
                        false,
                        null,
                        "Exception: " + e.getMessage()
                    );
                } catch (Exception dbEx) {
                    logger.error("EMAIL AUTOMATION: Failed to update DB after exception | User: {} | Job ID: {}",
                        userIdentifier, jobId, dbEx);
                }
            }

            // Small delay between emails to avoid overwhelming the SMTP server
            try {
                Thread.sleep(500); // 500ms delay between emails
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                logger.warn("EMAIL AUTOMATION: Sleep interrupted | Job ID: {}", jobId);
                break;
            }
        }

        logger.info("EMAIL AUTOMATION COMPLETED: Sent: {} | Failed: {} | Total: {} | Job ID: {}",
            emailsSent, emailsFailed, pendingUsers.size(), jobId);

        return emailsSent;
    }

    /**
     * Manual execution of the update job for testing purposes
     */
        public void executeNow() {
        logger.info("Manual execution of auto-update job requested");
        triggerUpdateJob(); // Use the new trigger method
    }
    
        /**
     * Checks if the service is currently scheduled to run.
     * Note: This does not indicate if a job is currently executing.
     * @return true if the service is running, false otherwise
     */
        public boolean isRunning() {
        return isServiceRunning != null && isServiceRunning.get();
    }

    /**
     * Checks if a job is currently executing.
     * @return true if a job is executing, false otherwise
     */
    public boolean isExecuting() {
        return isJobExecuting != null && isJobExecuting.get();
    }
    
    /**
     * Gets the current update interval in hours
     * @return update interval in hours
     */
    public long getUpdateIntervalHours() {
        return UPDATE_INTERVAL_HOURS;
    }
    
    /**
     * Legacy main method for backwards compatibility (not used in web app context)
     */
    public static void main(String[] args) {
        logger.info("Starting auto-update job in standalone mode...");
        
        AutoUpdateJob job = getInstance();
        job.executeNow();
        
        // In standalone mode, exit after execution
        System.exit(0);
    }
    
    /**
     * Custom serialization method to handle transient fields properly
     */
        private void writeObject(ObjectOutputStream out) throws IOException {
        out.defaultWriteObject();
        // Store the running state as a boolean since AtomicBoolean is not serializable
        out.writeBoolean(isServiceRunning != null ? isServiceRunning.get() : false);
        logger.debug("AutoUpdateJob serialized with running state: {}", isServiceRunning != null ? isServiceRunning.get() : false);
    }
    
    /**
     * Custom deserialization method to reconstruct transient fields
     */
        private void readObject(ObjectInputStream in) throws IOException, ClassNotFoundException {
        in.defaultReadObject();

        // Restore the running state
        boolean wasRunning = in.readBoolean();

        // Initialize transient fields first
        initializeTransientFields();

        // Set the running state
        if (this.isServiceRunning != null) {
            this.isServiceRunning.set(wasRunning);
        }

        // Reinitialize the WlanController, DAO, and EmailService
        try {
            this.wlanController = new WlanController();
            this.wlanUserDataDao = new WlanUserDataDao("db.properties");
            this.emailService = new EmailService("email.properties");
            logger.info("AutoUpdateJob deserialized and reinitialized successfully with running state: {} and email automation", wasRunning);

            // If the service was running before serialization, restart it
            if (wasRunning) {
                logger.info("Restarting AutoUpdateJob service after deserialization");
                startService();
            }
        } catch (Exception e) {
            logger.error("Failed to reinitialize AutoUpdateJob components after deserialization: {}", e.getMessage(), e);
        }
    }

    /**
     * Checks if it's time for the monthly blacklist cleanup, and runs it if so.
     */
    private void checkAndPerformMonthlyCleanup() {
        logger.info("Checking if monthly blacklist cleanup is required...");
        
        MongoCacheService mongoService = MongoCacheService.getInstance();
        Document latestRecord = mongoService.getLatestMonthlyRemovalRecord();
        
        boolean runCleanup = false;
        if (latestRecord == null) {
            logger.info("No previous cleanup record found in MongoDB. Triggering initial cleanup.");
            runCleanup = true;
        } else {
            java.util.Date lastCleanupDate = latestRecord.getDate("timestamp");
            if (lastCleanupDate == null) {
                logger.warn("Latest cleanup record timestamp is null. Triggering cleanup.");
                runCleanup = true;
            } else {
                // Check if 30 days have passed, or if the calendar month has changed
                java.util.Calendar lastCal = java.util.Calendar.getInstance();
                lastCal.setTime(lastCleanupDate);
                
                java.util.Calendar currentCal = java.util.Calendar.getInstance();
                
                int lastYear = lastCal.get(java.util.Calendar.YEAR);
                int lastMonth = lastCal.get(java.util.Calendar.MONTH);
                int currentYear = currentCal.get(java.util.Calendar.YEAR);
                int currentMonth = currentCal.get(java.util.Calendar.MONTH);
                
                if (currentYear != lastYear || currentMonth != lastMonth) {
                    logger.info("New month detected (Last cleanup: {}-{}), running monthly cleanup.", lastYear, lastMonth + 1);
                    runCleanup = true;
                } else {
                    logger.info("Cleanup already performed this month ({}-{}). Skipping.", lastYear, lastMonth + 1);
                }
            }
        }
        
        if (runCleanup) {
            long startTime = System.currentTimeMillis();
            logger.info("=== STARTING MONTHLY BLACKLIST CLEANUP ===");
            
            // 1. Mark expired records in MySQL as removed and fetch them (using 30 days threshold)
            List<wlanUserData> expiredUsers = wlanUserDataDao.performMonthlyCleanupAndGetExpired(30);
            
            // 2. Save cleanup record to MongoDB
            mongoService.saveMonthlyRemovalRecord(expiredUsers);
            
            if (!expiredUsers.isEmpty()) {
                logger.info("Monthly cleanup: Found {} expired MAC addresses to remove", expiredUsers.size());
                
                // 3. Purge all controllers
                boolean purgeSuccess = wlanController.purgeAllControllerBlacklists();
                if (purgeSuccess) {
                    logger.info("Successfully purged blacklists on all controllers during monthly cleanup");
                    
                    // 4. Re-add active MAC addresses (this will only add the <= 30 days old ones, up to 16!)
                    boolean updateSuccess = wlanController.updateArubaBlacklists();
                    if (updateSuccess) {
                        logger.info("Successfully updated Aruba blacklists after monthly cleanup");
                    } else {
                        logger.error("Failed to update Aruba blacklists after monthly cleanup");
                    }
                } else {
                    logger.error("Failed to purge blacklists on controllers during monthly cleanup. Re-addition skipped.");
                }
            } else {
                logger.info("No expired MAC addresses were found to clean up.");
            }
            
            long duration = System.currentTimeMillis() - startTime;
            logger.info("=== MONTHLY BLACKLIST CLEANUP COMPLETED (Duration: {}ms) ===", duration);
        }
    }
}
