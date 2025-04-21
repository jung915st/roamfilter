# Aruba API Service Test Procedure

This document outlines the procedure for testing the ArubaApiService's scheduled blacklist update functionality.

## Prerequisites

1. Make sure the application is properly built and all dependencies are available
2. Ensure the database is properly configured and accessible
3. Verify that the Aruba controllers are reachable from the test environment

## Running the Test

### Option 1: Automated Test

The automated test will start the scheduler and observe a specified number of scheduled runs.

```bash
# Navigate to the project directory
cd /path/to/project

# Compile the test class if needed
javac -cp .:./target/classes:./target/test-classes com/mycom/test/ArubaApiServiceTest.java

# Run the test with default 1 run to observe
java -cp .:./target/classes:./target/test-classes com/mycom/test/ArubaApiServiceTest

# Or run with a specific number of runs to observe (e.g., 3)
java -cp .:./target/classes:./target/test-classes com/mycom/test/ArubaApiServiceTest 3
```

By default, the automated test uses a shorter interval (1 minute) instead of the actual 60 minutes to make testing more practical.

### Option 2: Interactive Test

The interactive test allows you to manually control the scheduler and trigger updates.

```bash
# Navigate to the project directory
cd /path/to/project

# Run the test in interactive mode
java -cp .:./target/classes:./target/test-classes com/mycom/test/ArubaApiServiceTest --interactive
```

In interactive mode, you can use the following commands:
- `start`: Start the hourly blacklist update scheduler
- `stop`: Stop the scheduler
- `update`: Manually trigger a blacklist update
- `status`: Check if the scheduler is running
- `exit`: Stop the scheduler (if running) and exit the test

## Test Verification

### What to Check in the Logs

1. **Initialization**: Look for "Initializing ArubaApiService test components" and "Successfully initialized WlanController"
2. **Scheduler Start**: Verify "Starting hourly blacklist update scheduler" and "Scheduler started successfully"
3. **Blacklist Updates**: Check for log entries related to:
   - Retrieving MAC addresses from the database
   - Login to Aruba controllers
   - Purging existing blacklists
   - Adding MAC addresses to blacklists
4. **Successful Completion**: Confirm "Test completed successfully after X scheduled runs"

### Expected Results

1. The `WlanController` should initialize without errors
2. The scheduler should start successfully
3. Each scheduled run should retrieve MAC addresses from the database
4. For each controller IP (120.109.255.241 and 120.109.255.242):
   - Login should succeed
   - Blacklist purge should succeed
   - Adding MAC addresses should succeed
5. The scheduler should be properly shut down at the end of the test

### Error Scenarios

Watch for the following error scenarios in the logs:

1. **Database Connection Issues**: Error messages about failing to connect to the database or retrieve MAC addresses
2. **Controller Connection Issues**: Errors related to connecting to the Aruba controllers
3. **API Authentication Issues**: Login failures to the Aruba API
4. **API Operation Failures**: Errors when purging blacklists or adding MAC addresses

## Troubleshooting

If the test fails, check the following:

1. **Database Connectivity**: Verify the database is running and accessible with the configured credentials
2. **Network Connectivity**: Ensure the Aruba controllers are reachable from the test environment
3. **Credentials**: Confirm the API credentials for the Aruba controllers are correct
4. **MAC Addresses**: Check if the database contains valid MAC addresses to blacklist

## Special Notes

- The test is designed to log all operations thoroughly for analysis
- In the automated test, the wait time between runs is reduced for testing purposes
- For production deployment, ensure the actual scheduler uses the correct hourly interval
- The same WlanController used in production is used in the test, so all functionality is tested in a real environment 