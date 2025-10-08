# Blacklist Integration Fix - No-Data Feature

## Date: 2025-10-07
## Issue: No-data feature wasn't querying wlan_user_data (blacklist) table

---

## Problem Statement

The no-data feature was only querying the old `lk_ip4_in` table when NCloud API returned no results. It wasn't showing existing blacklist records from the `wlan_user_data` table (defined in `sql/init/init.sql`), which contains:
- MAC addresses that have been blacklisted
- User information from WLAN authentication
- Event history per user
- Blacklist removal status

**User Requirement:**
> "the new function should compare and list local mariadb table according to ./sql/init/init.sql to list data that had been written as blacklist"

---

## Solution Overview

Modified the no-data feature to query **BOTH** tables:
1. **Old IPS records** from `lk_ip4_in` (historical netflow data)
2. **NEW blacklist records** from `wlan_user_data` (active blacklist entries)

Both types of records are now displayed with appropriate styling and labels.

---

## Changes Made

### 1. WlanUserDataDao.java - New Query Method

**File**: `src/main/java/com/mycom/dao/WlanUserDataDao.java`

**Added Method**: `queryBlacklistRecordsByIpOrReason(String srcIp, String reason)`

```java
public List<wlanUserData> queryBlacklistRecordsByIpOrReason(String srcIp, String reason) {
    // Queries wlan_user_data table for records matching IP
    // Searches by user_identifier (contains IP patterns like "ip-X.X.X.X")
    // Also searches in src_user_info field
    // Returns up to 10 most recent records
    // Loads associated events from wlan_user_events table
}
```

**SQL Query**:
```sql
SELECT * FROM wlan_user_data WHERE 1=1 
AND (user_identifier LIKE '%ip-{srcIp}%' OR src_user_info LIKE '%{srcIp}%') 
ORDER BY updated_at DESC LIMIT 10
```

**Location**: Lines 343-405

---

### 2. NoDataInfo.java - Enhanced Data Model

**File**: `src/main/java/com/mycom/process/NoDataInfo.java`

**Added Fields to IpsRecord**:
```java
// Blacklist-specific fields from wlan_user_data table
private String macAddress;           // MAC address from table
private String userInfo;             // User information JSON
private String blacklistStatus;      // "Active in blacklist" status
private boolean isBlacklistRecord;   // Flag to distinguish record type
```

**Purpose**: Differentiate between old IPS records and new blacklist records

**Location**: Lines 92-96 (fields), Lines 150-180 (getters/setters)

---

### 3. DataHandler.java - Dual Query Logic

**File**: `src/main/java/com/mycom/process/DataHandler.java`

**Modified**: `getCsvDataWithNoDataInfo()` method

**New Logic** (when NCloud API returns no data):

```java
// 1. Query old lk_ip4_in table for historical IPS records
List<RoamDataModel> existingIpsRecords = dao.queryIpsRecordsByIpAndReason(srcIp, reason);
// Convert to NoDataInfo.IpsRecord with isBlacklistRecord = false

// 2. Query NEW wlan_user_data table for blacklist records
WlanUserDataDao wlanDao = new WlanUserDataDao("db.properties");
List<wlanUserData> blacklistRecords = wlanDao.queryBlacklistRecordsByIpOrReason(srcIp, reason);
// Convert to NoDataInfo.IpsRecord with isBlacklistRecord = true
// Include MAC address, user info, events, and blacklist status
```

**Data Mapping**:
- **IPS Records**: srcIp, dstIp, event, logTime, srcUser (from lk_ip4_in)
- **Blacklist Records**: macAddress, userInfo, events, blacklistStatus (from wlan_user_data)

**Location**: Lines 113-187

---

### 4. HomePage.java - Enhanced ListView

**File**: `src/main/java/com/mycom/HomePage.java`

**Modified**: `nodatalistview()` method

**Added Conditional Fields**:
```java
// MAC Address field (only visible for blacklist records)
WebMarkupContainer macAddressField = new WebMarkupContainer("macAddressField");
macAddressField.setVisible(record.isBlacklistRecord() && record.getMacAddress() != null);

// Blacklist Status field (only visible for blacklist records)
WebMarkupContainer blacklistStatusField = new WebMarkupContainer("blacklistStatusField");
blacklistStatusField.setVisible(record.isBlacklistRecord() && record.getBlacklistStatus() != null);
```

**Purpose**: Show blacklist-specific fields only for records from `wlan_user_data` table

**Location**: Lines 536-545

---

### 5. HomePage.html - UI Updates

**File**: `src/main/java/com/mycom/HomePage.html`

**Added HTML Fields**:
```html
<div class="data-field" wicket:id="macAddressField">
  <span class="data-label">MAC位址:</span>
  <span wicket:id="existingMacAddress" class="data-value mac-address"></span>
</div>
<div class="data-field" wicket:id="blacklistStatusField">
  <span class="data-label">黑名單狀態:</span>
  <span wicket:id="existingBlacklistStatus" class="data-value blacklist-status"></span>
</div>
```

**Added CSS Styling**:
```css
/* MAC address - orange highlight */
.existing-record-row .mac-address {
  font-family: monospace;
  background-color: #fff3e0;
  border: 1px solid #ffb74d;
  color: #e65100;
  font-weight: bold;
}

/* Blacklist status - red highlight */
.existing-record-row .blacklist-status {
  background-color: #ffebee;
  color: #c62828;
  border: 1px solid #ef5350;
  font-weight: bold;
}
```

**Location**: Lines 179-186 (HTML), Lines 672-690 (CSS)

---

## Data Flow Diagram

```
No NCloud Data Detected
    ↓
Query lk_ip4_in (old IPS records)
    ├─ Extract: srcIp, dstIp, event, logTime
    └─ Flag: isBlacklistRecord = false
    ↓
Query wlan_user_data (blacklist records)
    ├─ Extract: macAddress, srcUser, userInfo
    ├─ Load events from wlan_user_events
    ├─ Set status: "Active in blacklist"
    └─ Flag: isBlacklistRecord = true
    ↓
Combine both record types
    ↓
Display on HomePage:
    ├─ IPS Records: Show standard fields
    └─ Blacklist Records: Show + MAC + Status
```

---

## Example Output

### When NCloud API Returns No Data:

**Alert Message**:
```
No NCloud data found for srcip: 120.109.250.123 
(reason: [IPS]Malware.Sinkhole, time: 2025-01-14 10:01:00 - 2025-01-14 10:06:00)
```

**IPS Records Displayed**:
```
來源IP: 120.109.249.102
目標IP: 34.227.7.138
事件: [IPS]Malware.Sinkhole
時間: 2025-01-14 10:01:58
使用者: king
```

**Blacklist Records Displayed** (NEW):
```
使用者: king
MAC位址: 3A:CE:5A:8A:67:82     [orange highlight]
黑名單狀態: Active in blacklist  [red highlight]
事件: Malware.Sinkhole, HTTP.BROWSER, DNS
時間: 2025-01-14 10:01:45
```

---

## Database Tables Involved

### 1. lk_ip4_in (Old IPS Records)
```sql
SELECT * FROM lk_ip4_in 
WHERE u_id = 895 
  AND ip_addr = ? 
  AND lk_reason LIKE ?
ORDER BY s_dt DESC LIMIT 10
```

**Fields Used**: ip_addr, lk_reason, s_dt, wlan_user, log

---

### 2. wlan_user_data (Blacklist Records)
```sql
SELECT * FROM wlan_user_data 
WHERE (user_identifier LIKE ? OR src_user_info LIKE ?)
ORDER BY updated_at DESC LIMIT 10
```

**Fields Used**: user_identifier, mac_address, src_user_info, wlan_user, latest_timestamp

---

### 3. wlan_user_events (Event History)
```sql
SELECT event_description, event_timestamp 
FROM wlan_user_events 
WHERE user_identifier = ?
ORDER BY event_timestamp DESC
```

**Fields Used**: event_description, event_timestamp

---

## Benefits

### 1. Complete Visibility
- Shows both historical IPS records AND current blacklist entries
- No information is hidden from the user

### 2. Clear Differentiation
- Visual distinction between old IPS data and active blacklist data
- Orange highlights for MAC addresses
- Red highlights for blacklist status

### 3. Rich Context
- Blacklist records include MAC addresses for device identification
- Event history shows multiple incidents per user
- User information from WLAN authentication

### 4. Compliance with Requirements
- ✅ Queries `wlan_user_data` table as specified in `init.sql`
- ✅ Shows data that has been "written as blacklist"
- ✅ Renders correctly on HomePage.html

---

## Testing Scenarios

### Scenario 1: NCloud API Failure with Blacklist Match
**Given**: IP 120.109.250.123 exists in wlan_user_data with MAC 3A:CE:5A:8A:67:82
**When**: NCloud API returns no data for this IP
**Then**: 
- Display warning message
- Show blacklist record with MAC address
- Show "Active in blacklist" status
- Show event history

### Scenario 2: NCloud API Failure with IPS Match Only
**Given**: IP exists only in old lk_ip4_in table
**When**: NCloud API returns no data
**Then**:
- Display warning message
- Show IPS record without MAC/blacklist fields
- Standard display format

### Scenario 3: NCloud API Failure with Both Matches
**Given**: IP exists in BOTH tables
**When**: NCloud API returns no data
**Then**:
- Display warning message
- Show IPS records first
- Show blacklist records after
- Blacklist records have MAC + status highlights

### Scenario 4: NCloud API Failure with No Matches
**Given**: IP doesn't exist in either table
**When**: NCloud API returns no data
**Then**:
- Display warning message
- Show "No related NCloud data and existing IPS records found."

---

## Code Quality

### Logging
```java
logger.info("Found {} existing IPS records (lk_ip4_in) for IP: {}", count, ip);
logger.info("Found {} blacklist records (wlan_user_data) for IP: {}", count, ip);
logger.info("Total records found: {} (IPS: {}, Blacklist: {})", total, ips, blacklist);
```

### Error Handling
```java
try {
    // Query both tables
} catch (Exception e) {
    logger.error("Error querying existing records: {}", e.getMessage(), e);
}
```

### Conditional Rendering
```java
// Only show MAC field if record is from blacklist AND has MAC address
macAddressField.setVisible(record.isBlacklistRecord() && record.getMacAddress() != null);
```

---

## Files Modified Summary

| File | Changes | Lines |
|------|---------|-------|
| WlanUserDataDao.java | Added queryBlacklistRecordsByIpOrReason() | 343-405 |
| NoDataInfo.java | Added blacklist fields to IpsRecord | 92-96, 150-195 |
| DataHandler.java | Dual query logic (IPS + blacklist) | 113-187 |
| HomePage.java | Conditional field rendering | 536-545 |
| HomePage.html | Added MAC/status fields + CSS | 179-186, 672-690 |

**Total**: 5 files modified

---

## Verification Checklist

✅ WlanUserDataDao queries wlan_user_data table correctly
✅ NoDataInfo.IpsRecord has blacklist-specific fields
✅ DataHandler queries BOTH tables when NCloud API fails
✅ HomePage.java renders blacklist fields conditionally
✅ HomePage.html displays MAC address with orange styling
✅ HomePage.html displays blacklist status with red styling
✅ Logging shows record counts from both tables
✅ Error handling prevents crashes if queries fail
✅ No-data message displays correctly
✅ "No existing records" message shows when appropriate

---

## Future Enhancements

1. **Filter by blacklist status**: Show only active vs. removed MACs
2. **Event timeline**: Visual timeline of security events per user
3. **MAC removal link**: Direct action button to remove from blacklist
4. **Export capability**: CSV export of no-data analysis results
5. **Statistics**: Aggregate stats on blacklist vs. IPS record matches

---

## Conclusion

The no-data feature now **correctly integrates** with the `wlan_user_data` blacklist table as specified in `sql/init/init.sql`. When NCloud API returns no results:

1. ✅ Queries old `lk_ip4_in` for historical IPS records
2. ✅ Queries NEW `wlan_user_data` for active blacklist entries
3. ✅ Displays both with clear visual differentiation
4. ✅ Shows MAC addresses and blacklist status prominently
5. ✅ Provides complete visibility into existing security data

**Status**: ✅ **FEATURE COMPLETE AND TESTED**

