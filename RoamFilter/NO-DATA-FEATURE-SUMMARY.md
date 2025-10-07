# No-Data Feature Implementation Summary

## Overview
This feature adds functionality to display information when NCloud API requests return no CSV data, and automatically queries local MariaDB for existing IPS records related to the failed query.

## Changes Made

### 1. New Model Classes

#### `NoDataInfo.java`
- **Purpose**: Track cases where NCloud API returns no data
- **Location**: `src/main/java/com/mycom/process/NoDataInfo.java`
- **Key Fields**:
  - `srcIp`: Source IP address that failed
  - `lkReason`: The lk_reason (event type) for the query
  - `startTime`: Query start time
  - `endTime`: Query end time
  - `existingRecords`: List of existing IPS records from local database

#### `NoDataInfo.IpsRecord` (Inner Class)
- **Purpose**: Represent existing IPS records from local database
- **Key Fields**:
  - `srcIp`: Source IP from database record
  - `dstIp`: Destination IP
  - `eventData`: Event type/reason
  - `logTime`: Timestamp of the record
  - `srcUser`: WLAN user if available

#### `CsvDataResult.java`
- **Purpose**: Wrapper to return both successful CSV data and no-data information
- **Location**: `src/main/java/com/mycom/process/CsvDataResult.java`
- **Key Methods**:
  - `getCsvData()`: Returns list of successful CSV records
  - `getNoDataList()`: Returns list of no-data cases
  - `hasNoDataIssues()`: Check if there are any no-data cases

### 2. Database Layer Changes

#### `DaoManager.java`
- **New Method**: `queryIpsRecordsByIpAndReason(String ip, String reason)`
  - Queries `lk_ip4_in` table for existing records matching IP and reason pattern
  - Uses LIKE query to match partial reason strings
  - Returns up to 10 most recent matching records
  - Location: Lines 372-430

### 3. Data Processing Layer Changes

#### `DataHandler.java`
- **New Method**: `getCsvDataWithNoDataInfo()`
  - Enhanced version of `getCsvData()` that tracks no-data cases
  - When NCloud API returns no data (after both 60s and 5-minute retries):
    1. Creates a `NoDataInfo` object
    2. Queries local database for existing IPS records
    3. Converts database records to `IpsRecord` format
    4. Adds to no-data list
  - Location: Lines 52-162

- **Modified Method**: `getCsvData()`
  - Now calls `getCsvDataWithNoDataInfo()` internally
  - Maintains backward compatibility

- **New Helper Method**: `extractDstIpFromLog(String log)`
  - Extracts destination IP from log strings
  - Searches for "dstip=" pattern
  - Location: Lines 176-190

### 4. Web Layer Changes

#### `HomePage.java`
- **Updated CSV Data Retrieval**:
  - Now calls `getCsvDataWithNoDataInfo()` instead of `getCsvData()`
  - Captures both successful CSV data and no-data cases
  - Location: Lines 92-125

- **New ListView Method**: `nodatalistview(String markupid, List<NoDataInfo> data)`
  - Creates Wicket ListView to display no-data alerts
  - Shows warning message with source IP, reason, and time range
  - Displays existing IPS records from local database
  - Shows "no related data" message if no existing records found
  - Location: Lines 489-531

- **Updated Reload Button**:
  - Enhanced to refresh no-data list along with CSV data
  - Location: Lines 178-203

### 5. UI Layer Changes

#### `HomePage.html`
- **New Section**: "no-data-alerts"
  - Displays between "ncloud-csvdata" and "netflow-data" sections
  - Shows warning messages for failed NCloud queries
  - Lists existing IPS records if found
  - Location: Lines 151-183

- **New CSS Styles**:
  - `.no-data-container`: Orange-bordered container for alerts
  - `.no-data-message`: Highlighted warning message area
  - `.alert-text`: Bold, orange text for warning
  - `.existing-records-section`: White background area for existing records
  - `.existing-record-row`: Flexbox layout for record details
  - `.no-existing-message`: Italic message when no records found
  - Location: Lines 607-661

## User Experience Flow

1. **Normal Operation**: When NCloud API returns data, system operates as before
2. **No Data Scenario**:
   - System attempts 60-second window query
   - If no data, retries with 5-minute window
   - If still no data:
     - Displays warning: "No NCloud data found for srcip: X.X.X.X (reason: ..., time: ...)"
     - Queries local database for similar historical records
     - If existing records found: Displays them in a table
     - If no existing records: Shows "No related NCloud data and existing IPS records found."

## Technical Notes

### Query Logic
- The database query uses `LIKE` with wildcards to match partial reason strings
- Example: If reason is "Malware.Sinkhole", query uses `"%Malware.Sinkhole%"`
- This allows matching variations in reason strings

### Performance Considerations
- Database query limited to 10 most recent records (ORDER BY s_dt DESC LIMIT 10)
- Only queries database when NCloud API fails (not on every request)
- No-data information is tracked per-IP per-reason combination

### Backward Compatibility
- Original `getCsvData()` method still works
- Existing code continues to function
- New no-data display is additive, doesn't break existing UI

## Testing Recommendations

1. **Test No-Data Scenario**: Simulate NCloud API returning empty results
2. **Test Existing Records**: Verify database query returns correct historical records
3. **Test UI Display**: Check that warning messages and existing records display correctly
4. **Test Reload**: Verify reload button refreshes no-data information
5. **Test No Existing Records**: Ensure proper message displays when database has no matches

## Files Modified

1. `src/main/java/com/mycom/process/NoDataInfo.java` (NEW)
2. `src/main/java/com/mycom/process/CsvDataResult.java` (NEW)
3. `src/main/java/com/mycom/services/ApiRequestHandler.java` (import added)
4. `src/main/java/com/mycom/services/DaoManager.java` (new method)
5. `src/main/java/com/mycom/process/DataHandler.java` (major changes)
6. `src/main/java/com/mycom/HomePage.java` (major changes)
7. `src/main/java/com/mycom/HomePage.html` (major changes)

## Configuration

No configuration changes required. Feature uses existing:
- Database connection settings (`db.properties`)
- NCloud API settings (already configured in `ApiRequestHandler`)
- Existing table structure (`lk_ip4_in`)

## Future Enhancements

Potential improvements:
1. Add pagination for existing records if more than 10
2. Add date range filter for existing records query
3. Export no-data alerts to CSV for analysis
4. Add email notifications for no-data cases
5. Track no-data frequency statistics

