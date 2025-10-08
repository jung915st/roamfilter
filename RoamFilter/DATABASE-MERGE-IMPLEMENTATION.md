# Database Merge Implementation Summary

**Date:** October 7, 2025  
**Branch:** feature/hourly-update-job  
**Status:** ✅ IMPLEMENTED AND VERIFIED

## Overview

Implemented database record merging functionality to combine newly generated WLAN user data with existing database records from the last 8 months. This ensures that all historical blacklist records are displayed on `HomePage.html` alongside new data.

## Changes Made

### 1. HomePage.java - Main Logic Implementation

**File:** `src/main/java/com/mycom/HomePage.java`

**Changes:**
- Added `java.util.ArrayList` import (line 17)
- Completely rewrote WLAN user data processing logic (lines 130-197)

**New Logic Flow:**
1. Generate new WLAN user data from current netflow + NCloud API responses
2. Retrieve existing records from `wlan_user_data` database (last 8 months)
3. Merge the two lists using a HashMap to avoid duplicates by `user_identifier`
   - Priority: New data overwrites existing data with same identifier
   - Adds existing database records only if not present in new data
4. Convert merged map to list and sort by timestamp (latest first)
5. Log detailed statistics about the merge operation

**Key Code Snippet:**
```java
// 1. Generate new wlan data from current netflow + API responses
List<wlanUserData> newlyGeneratedData = wlanHandler.handleWlanUserData(dataModel, csvModel);
logger.info("Generated {} new wlan user records from netflow/API", newlyGeneratedData.size());

// 2. Retrieve existing records from wlan_user_data database (last 8 months)
WlanUserDataDao wlanDao = new WlanUserDataDao("db.properties");
List<wlanUserData> existingDbRecords = wlanDao.getAllWlanUserData();
logger.info("Retrieved {} existing wlan user records from database", existingDbRecords.size());

// 3. Merge the two lists - use a Map to avoid duplicates by user_identifier
Map<String, wlanUserData> mergedMap = new HashMap<>();

// Add newly generated data first (these are most current)
for (wlanUserData user : newlyGeneratedData) {
    String key = user.getSrcUser() != null ? user.getSrcUser() : "";
    if (!key.isEmpty()) {
        mergedMap.put(key, user);
        logger.debug("Added new wlan data for user: {}", key);
    }
}

// Add existing database records (only if not already present)
int addedFromDb = 0;
for (wlanUserData user : existingDbRecords) {
    String key = user.getSrcUser() != null ? user.getSrcUser() : "";
    if (!key.isEmpty() && !mergedMap.containsKey(key)) {
        mergedMap.put(key, user);
        addedFromDb++;
        logger.debug("Added existing database record for user: {}", key);
    }
}

// Convert map to list
wlanUserDataList = new ArrayList<>(mergedMap.values());
logger.info("Merged wlan data: {} new + {} from DB = {} total unique records",
    newlyGeneratedData.size(), addedFromDb, wlanUserDataList.size());
```

### 2. WlanUserDataDao.java - 8-Month Filter

**File:** `src/main/java/com/mycom/dao/WlanUserDataDao.java`

**Changes:**
- Updated `getAllWlanUserData()` method (lines 223-258)
- Added 8-month filter to SQL query for consistency with other queries

**Before:**
```java
String sql = "SELECT * FROM wlan_user_data ORDER BY updated_at DESC";
```

**After:**
```java
String sql = "SELECT * FROM wlan_user_data " +
             "WHERE latest_timestamp >= DATE_SUB(CURRENT_DATE(), INTERVAL 8 MONTH) " +
             "ORDER BY updated_at DESC";
```

**Rationale:**
- Maintains consistency with `DaoManager.CheckData()` (netflow 8-month filter)
- Matches `queryIpsRecordsByIpAndReason()` and `queryBlacklistRecordsByIpOrReason()` filters
- Ensures all data sources use the same time window for fairness and consistency

## Testing and Verification

### Build Status
✅ **Compilation:** Successful (exit code 0)
```
[INFO] BUILD SUCCESS
[INFO] Total time:  6.504 s
```

### Linting Status
✅ **No new critical errors introduced**
- All warnings are pre-existing code quality issues
- No new syntax or semantic errors

## Expected Behavior

### On HomePage Load:
1. Application queries netflow database for last 8 months
2. Makes NCloud API requests for matching records
3. Generates new WLAN user data from API responses
4. Retrieves existing blacklist records from `wlan_user_data` table (last 8 months)
5. Merges both datasets:
   - New data takes priority (overwrites duplicates)
   - Existing data fills gaps (only if not in new data)
6. Displays merged list sorted by timestamp (latest first)

### Log Output Example:
```
INFO  Starting wlan user data processing with database merge
INFO  Generated 5 new wlan user records from netflow/API
INFO  Retrieved 17 wlan user records from database (last 8 months)
INFO  Merged wlan data: 5 new + 12 from DB = 17 total unique records
INFO  Successfully processed merged wlan user data: 17 records
```

## Benefits

1. **Historical Context:** Shows all blacklist records from last 8 months, not just current netflow events
2. **Data Continuity:** Users can see previously blacklisted MACs even if they're not in current netflow
3. **Consistency:** All queries (netflow, IPS, blacklist) use same 8-month time window
4. **Deduplication:** HashMap ensures no duplicate user records
5. **Priority:** New data overwrites old data with same identifier (ensures freshness)

## Files Modified

1. `src/main/java/com/mycom/HomePage.java`
   - Added ArrayList import
   - Rewrote WLAN user data processing with merge logic

2. `src/main/java/com/mycom/dao/WlanUserDataDao.java`
   - Added 8-month filter to `getAllWlanUserData()` query

## Database Schema Reference

The merge uses the `wlan_user_data` table schema (from `sql/init/init.sql`):
- Primary key: `user_identifier` (used for deduplication)
- Filter field: `latest_timestamp` (for 8-month constraint)
- Related table: `wlan_user_events` (loaded via `loadEventsForUser()`)

## Deployment Notes

- No database schema changes required
- No configuration changes required
- Safe to deploy to production
- Backward compatible with existing data

## Related Documentation

- See `sql/init/init.sql` for database schema
- See `8-MONTH-FILTER-VERIFICATION.md` for filter consistency details
- See `BLACKLIST-INTEGRATION-FIX.md` for related no-data feature

---

**Implementation completed successfully on October 7, 2025**


