package com.mycom.jobs;

import com.mycom.process.DataHandler;
import com.mycom.process.CsvModel;
import java.util.List;
import com.mycom.controllers.WlanController;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
    private transient AtomicBoolean isServiceRunning = new AtomicBoolean(false);
    private transient AtomicBoolean isJobExecuting = new AtomicBoolean(false); // Tracks if a job is currently executing
    private static final long UPDATE_INTERVAL_HOURS = 1; // Run every hour
    private static transient AutoUpdateJob instance;

    /**
     * Private constructor for singleton pattern
     */
    private AutoUpdateJob() {
        initializeTransientFields();

        try {
            this.wlanController = new WlanController();
            logger.info("AutoUpdateJob initialized successfully");
        } catch (Exception e) {
            logger.error("Failed to initialize WlanController in AutoUpdateJob: {}", e.getMessage(), e);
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
            // Step 1: Fetch the latest data
            logger.info("STEP 1: Fetching latest data | Job ID: {}", jobId);
            long step1Start = System.currentTimeMillis();
            
            DataHandler dataHandler = new DataHandler();
            List<CsvModel> csvData = dataHandler.getCsvData();
            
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
            
            long totalTime = System.currentTimeMillis() - startTime;
            logger.info("=== AUTO UPDATE JOB COMPLETED === Job ID: {} | Success: {} | Total time: {}ms", 
                jobId, updateSuccess, totalTime);
                
        } catch (Exception e) {
            long totalTime = System.currentTimeMillis() - startTime;
            logger.error("=== AUTO UPDATE JOB FAILED === Job ID: {} | Exception: '{}' | Total time: {}ms", 
                jobId, e.getMessage(), totalTime, e);
        }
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

        // Reinitialize the WlanController
        try {
            this.wlanController = new WlanController();
            logger.info("AutoUpdateJob deserialized and reinitialized successfully with running state: {}", wasRunning);

            // If the service was running before serialization, restart it
            if (wasRunning) {
                logger.info("Restarting AutoUpdateJob service after deserialization");
                startService();
            }
        } catch (Exception e) {
            logger.error("Failed to reinitialize WlanController after deserialization: {}", e.getMessage(), e);
        }
    }
}
