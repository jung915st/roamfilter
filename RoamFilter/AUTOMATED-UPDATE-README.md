# RoamFilter Automated Update Feature

## Overview

The RoamFilter application now includes an automated update service that runs in the background to periodically fetch the latest netflow blocking data and update the local MySQL database while renewing blacklists on Aruba management controllers.

## Features

### Automated Background Service
- **Frequency**: Runs every hour automatically
- **Background Operation**: Executes without requiring manual web interface interaction
- **Auto-Start**: Starts automatically when the application is deployed to Wildfly
- **Graceful Shutdown**: Properly stops when the application is undeployed

### Web Interface Controls
The HomePage now includes an AutoUpdate Service control panel with:
- **Service Status Display**: Shows whether the service is running and update frequency
- **Manual Execution**: "Execute AutoUpdate Now" button for immediate execution
- **Service Restart**: "Restart AutoUpdate Service" button to restart the background service

## Technical Implementation

### Core Components

1. **AutoUpdateJob.java** (`com.mycom.jobs.AutoUpdateJob`)
   - Singleton service class that manages the automated updates
   - Uses `ScheduledExecutorService` for reliable scheduling
   - Includes comprehensive logging for monitoring and debugging
   - Thread-safe implementation with proper lifecycle management

2. **WicketApplication.java** (Modified)
   - Automatically initializes and starts the AutoUpdateJob during application startup
   - Properly stops the service during application shutdown
   - Provides access to the service instance for manual operations

3. **HomePage.java** (Enhanced)
   - Added web interface controls for monitoring and manual operation
   - Real-time status display of the automated service
   - Integration with existing feedback system for user notifications

### What the Automated Service Does

Each execution cycle performs the following steps:

1. **Data Fetching**: 
   - Calls `DataHandler.getCsvData()` to fetch the latest netflow data
   - Updates the local MySQL database with new blocking data

2. **Blacklist Updates**:
   - Calls `WlanController.updateArubaBlacklists()` 
   - Updates blacklists on all configured Aruba controllers
   - Handles multiple controller IPs: 120.109.255.241, 120.109.255.242

3. **Logging and Monitoring**:
   - Comprehensive logging of all operations with timing information
   - Unique job IDs for tracking individual execution cycles
   - Error handling and recovery mechanisms

### Deployment Model

- **WAR File Deployment**: Designed to work with Wildfly application server
- **HTTP + SSH Only**: No additional ports or protocols required
- **Background Processing**: Runs entirely within the web application context
- **Resource Efficient**: Uses daemon threads that don't prevent JVM shutdown

## Configuration

### Update Frequency
The update interval is currently set to 1 hour and can be modified in `AutoUpdateJob.java`:
```java
private static final long UPDATE_INTERVAL_HOURS = 1; // Change this value
```

### Aruba Controllers
Controller IPs are configured in `WlanController.java`:
```java
private static final String[] ARUBA_CONTROLLER_IPS = {
    "120.109.255.241",
    "120.109.255.242"
};
```

## Monitoring and Logging

### Log Messages
Look for these log patterns to monitor the automated service:

- `=== AUTO UPDATE JOB START ===` - Job execution begins
- `=== AUTO UPDATE JOB COMPLETED ===` - Job finished successfully  
- `=== AUTO UPDATE JOB FAILED ===` - Job encountered errors
- `AutoUpdateJob service started successfully` - Service initialization
- `AutoUpdateJob service stopped successfully` - Service shutdown

### Web Interface Monitoring
- Visit the HomePage to see real-time service status
- Use "Execute AutoUpdate Now" for immediate testing
- Monitor feedback messages for operation results

## Troubleshooting

### Service Not Starting
1. Check Wildfly logs during application deployment
2. Verify database connectivity (db.properties)
3. Ensure Aruba controller accessibility

### Execution Failures
1. Check application logs for detailed error messages
2. Verify network connectivity to Aruba controllers
3. Test manual execution via web interface
4. Restart the service using the web interface

### Performance Considerations
- Each execution processes all MAC addresses individually
- 100ms delay between API calls to avoid overwhelming controllers
- Background execution doesn't interfere with web interface operations

## Security Considerations

- Service runs within the secure web application context
- Uses existing database and API credentials
- No additional external dependencies or exposed ports
- All operations logged for audit trail

## Future Enhancements

Potential improvements for future versions:
- Configurable update intervals via web interface
- Email notifications for execution status
- Detailed execution history and statistics
- Integration with monitoring systems
- Batch processing optimizations 