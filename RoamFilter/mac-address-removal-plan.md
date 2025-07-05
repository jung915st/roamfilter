# MAC Address Removal Functionality - Work Plan

## Overview
This document outlines the implementation plan for adding MAC address removal functionality to the RoamFilter application. The feature allows users to input a specific MAC address for removal from the Aruba controller blacklist, with database tracking of removal status.

## Requirements Summary
- **Step 1**: Add "Clean MAC" input field on HomePage.html after reload button
- **Step 2**: Add "Remove" button next to input field for execution
- **Step 3**: Implement removal logic including:
  - **Step 3-1**: Add new column in MariaDB for MAC status flags
  - **Step 3-2**: Use column for MAC status on data reload
  - **Step 3-3**: Check database and set status flags when MAC is input
  - **Step 3-4**: If MAC status is false, purge blacklist and add MACs with true flag

## Implementation Phases

### **Phase 1: Database Schema Updates**

#### Step 1.1: Add MAC removal status tracking columns
**File**: `RoamFilter/sql/init/init.sql`

**Changes Required**:
```sql
-- Add new columns to existing wlan_user_data table
ALTER TABLE wlan_user_data 
ADD COLUMN blacklist_removal_status VARCHAR(20) DEFAULT NULL COMMENT 'Status of removal request: pending, success, failure',
ADD COLUMN is_removal_requested BOOLEAN DEFAULT FALSE COMMENT 'Flag indicating if removal was requested for this MAC',
ADD COLUMN removal_requested_at TIMESTAMP NULL DEFAULT NULL COMMENT 'When removal was requested';

-- Add index for efficient removal status queries
CREATE INDEX idx_removal_requested ON wlan_user_data(is_removal_requested, blacklist_removal_status);
```

**Database Connection**: Uses existing MariaDB configuration
- Host: `mariadb` (from docker-compose.yml)
- Database: `wlanUserData`
- User: `wildfly_user`
- Password: `wildfly_password`

#### Step 1.2: Update database access methods
**File**: `RoamFilter/src/main/java/com/mycom/dao/WlanUserDataDao.java`

**New Methods Required**:
```java
// Update removal status for a specific MAC address
public boolean updateMacRemovalStatus(String macAddress, boolean isRequested, String status)

// Get all MAC addresses that should remain in blacklist (not marked for removal)
public List<String> getMacAddressesToKeepInBlacklist()

// Mark MAC for removal in database
public boolean markMacForRemoval(String macAddress)

// Get removal status for a specific MAC
public String getMacRemovalStatus(String macAddress)
```

### **Phase 2: Data Model Updates**

#### Step 2.1: Update wlanUserData class
**File**: `RoamFilter/src/main/java/com/mycom/process/wlanUserData.java`

**New Fields**:
```java
private String blacklistRemovalStatus; // "pending", "success", "failure", null
private boolean isRemovalRequested;    // Flag for removal request
private LocalDateTime removalRequestedAt; // Timestamp of removal request

// Corresponding getters and setters
```

**Integration**: These fields will work alongside existing `blacklistStatus` field to track both addition and removal statuses separately.

### **Phase 3: Service Layer Updates**

#### Step 3.1: Update WlanController for removal operations
**File**: `RoamFilter/src/main/java/com/mycom/controllers/WlanController.java`

**New Methods**:
```java
// Main method for removing specific MAC from blacklist
public Map<String, String> removeSpecificMacFromBlacklist(String targetMac)

// Helper method to purge and selectively add MACs
public boolean purgeAndAddMacsExcept(String excludeMac)

// Check if MAC exists in database and update status
public boolean processMacRemovalRequest(String macAddress)
```

**Logic Flow**:
1. Validate MAC address format
2. Check if MAC exists in database
3. Update removal status flags in database
4. If MAC exists with `is_removal_requested = false`, set to `true`
5. Purge blacklist on all Aruba controllers
6. Add all MACs from database except those marked for removal
7. Update status based on API results

#### Step 3.2: Leverage existing ArubaApiService
**File**: `RoamFilter/src/main/java/com/mycom/services/ArubaApiService.java`

**Status**: ✅ **Already implemented** - No changes needed
- `removeMacFromBlacklist(String macAddress, String managementIp)` exists
- `purgeBlacklist(String managementIp)` exists
- `addMacToBlacklist(String macAddress, String managementIp)` exists

**Controllers**: 
- Primary: `120.109.255.241:4343`
- Secondary: `120.109.255.242:4343` (as per README.md)

### **Phase 4: UI Updates**

#### Step 4.1: Add Clean MAC input and button to HomePage.html
**File**: `RoamFilter/src/main/java/com/mycom/HomePage.html`

**HTML Changes** (Add after line 67, in the refresh-button-container):
```html
<div class="refresh-button-container">
  <button wicket:id="reloadButton" class="btn btn-primary">Reload Data</button>
  <button wicket:id="addToBlacklistButton" class="btn btn-warning">Add MACs to Blacklist</button>
  <button wicket:id="purgeBlacklistButton" class="btn btn-danger">Purge Blacklist</button>
  <a href="/ncloud-api-test" class="btn btn-info">NCloud API Data Type Test</a>
  
  <!-- NEW: Clean MAC functionality -->
  <div class="clean-mac-container">
    <label for="cleanMacInput" class="clean-mac-label">Clean MAC:</label>
    <input wicket:id="cleanMacInput" type="text" class="form-control mac-input" 
           placeholder="Enter MAC address (e.g., 28:C2:DD:84:A4:AD)" 
           maxlength="17" />
    <button wicket:id="removeMacButton" class="btn btn-secondary">Remove</button>
  </div>
</div>
```

#### Step 4.2: Add CSS styling for new UI elements
**Location**: Same file, in the `<style>` section (around line 398)

**CSS Changes**:
```css
/* Clean MAC container styling */
.clean-mac-container {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 10px;
  padding: 10px;
  background-color: #f8f9fa;
  border-radius: 4px;
  border: 1px dashed #dee2e6;
}

.clean-mac-label {
  font-weight: bold;
  color: #495057;
  margin: 0;
  white-space: nowrap;
}

.mac-input {
  flex: 1;
  min-width: 200px;
  padding: 6px 12px;
  border: 1px solid #ced4da;
  border-radius: 4px;
  font-family: monospace;
  font-size: 14px;
}

.mac-input:focus {
  border-color: #80bdff;
  outline: 0;
  box-shadow: 0 0 0 0.2rem rgba(0, 123, 255, 0.25);
}

.btn-secondary {
  background-color: #6c757d;
  border-color: #6c757d;
  color: #fff;
  padding: 6px 16px;
}

.btn-secondary:hover {
  background-color: #5a6268;
  border-color: #545b62;
  color: #fff;
}

/* Update MAC status display for removal status */
.mac-status.removed {
  background-color: #e6f3ff;
  color: #0066cc;
  border: 1px solid #b3d9ff;
}

.mac-status.removal-pending {
  background-color: #fff9e6;
  color: #ff9900;
  border: 1px solid #ffcc99;
}

.mac-status.removal-failed {
  background-color: #ffe6e6;
  color: #cc0000;
  border: 1px solid #ff9999;
}

/* Responsive design */
@media (max-width: 768px) {
  .clean-mac-container {
    flex-direction: column;
    align-items: stretch;
    gap: 8px;
  }
  
  .mac-input {
    min-width: auto;
  }
}
```

### **Phase 5: Backend Logic Implementation**

#### Step 5.1: Add UI components to HomePage.java
**File**: `RoamFilter/src/main/java/com/mycom/HomePage.java`

**New Components** (Add after line 29):
```java
private TextField<String> cleanMacInput;
private AjaxLink<Void> removeMacButton;
```

**Component Initialization** (Add in constructor around line 300):
```java
// Add Clean MAC input field
cleanMacInput = new TextField<String>("cleanMacInput", Model.of(""));
cleanMacInput.setOutputMarkupId(true);
dataForm.add(cleanMacInput);
```

#### Step 5.2: Implement Remove MAC button logic
**Location**: Same file, add after the purgeBlacklistButton (around line 310)

**Button Implementation**:
```java
// Add "Remove MAC" button
AjaxLink<Void> removeMacButton = new AjaxLink<Void>("removeMacButton") {
    private static final long serialVersionUID = 1L;

    @Override
    public void onClick(AjaxRequestTarget target) {
        String macAddress = cleanMacInput.getModelObject();
        logger.info("Remove MAC button clicked with input: {}", macAddress);
        
        // Validate input
        if (StringUtils.isBlank(macAddress)) {
            error("Please enter a MAC address to remove");
            target.add(feedbackPanel);
            return;
        }
        
        // Validate MAC address format
        if (!isValidMacAddress(macAddress)) {
            error("Invalid MAC address format. Please use format: XX:XX:XX:XX:XX:XX");
            target.add(feedbackPanel);
            return;
        }
        
        try {
            // Process MAC removal request
            Map<String, String> result = getWlanController().removeSpecificMacFromBlacklist(macAddress.toUpperCase());
            
            if (result.containsKey("success")) {
                info("Successfully processed removal request for MAC: " + macAddress);
                cleanMacInput.setModelObject(""); // Clear input
            } else if (result.containsKey("not_found")) {
                warn("MAC address " + macAddress + " not found in database");
            } else if (result.containsKey("error")) {
                error("Failed to process removal request: " + result.get("error"));
            }
            
            // Refresh data to show updated statuses
            // Trigger data reload logic here...
            
        } catch (Exception e) {
            error("Error processing MAC removal: " + e.getMessage());
            logger.error("Error processing MAC removal for {}: {}", macAddress, e.getMessage(), e);
        }
        
        target.add(feedbackPanel);
        target.add(cleanMacInput);
    }
};
dataForm.add(removeMacButton);
```

**Helper Method** (Add to HomePage.java):
```java
/**
 * Validates MAC address format (XX:XX:XX:XX:XX:XX)
 */
private boolean isValidMacAddress(String macAddress) {
    if (macAddress == null) return false;
    String pattern = "^([0-9A-Fa-f]{2}[:-]){5}([0-9A-Fa-f]{2})$";
    return macAddress.matches(pattern);
}
```

### **Phase 6: Core Business Logic**

#### Step 6.1: Implement WlanController removal methods
**File**: `RoamFilter/src/main/java/com/mycom/controllers/WlanController.java`

**Implementation**:
```java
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
```

#### Step 6.2: Update MAC status display logic
**File**: `RoamFilter/src/main/java/com/mycom/HomePage.java` (in wlanlistview method)

**Updates around line 460**:
```java
// Enhanced MAC status display including removal status
String addStatus = model.getBlacklistStatus();
String removalStatus = model.getBlacklistRemovalStatus();
boolean isRemovalRequested = model.isRemovalRequested();

String displayStatus = "";
String cssClass = "value mac-status";

if (isRemovalRequested) {
    if ("success".equals(removalStatus)) {
        displayStatus = "Removed";
        cssClass += " removed";
    } else if ("pending".equals(removalStatus)) {
        displayStatus = "Removal Pending";
        cssClass += " removal-pending";
    } else if ("failure".equals(removalStatus)) {
        displayStatus = "Removal Failed";
        cssClass += " removal-failed";
    }
} else if (addStatus != null) {
    displayStatus = addStatus;
    if ("success".equals(addStatus)) {
        cssClass += " success";
    } else if ("failure".equals(addStatus)) {
        cssClass += " failure";
    } else if ("pending".equals(addStatus)) {
        cssClass += " pending";
    }
}

Label macStatus = new Label("macStatus", displayStatus);
macStatus.add(AttributeModifier.replace("class", cssClass));
```

### **Phase 7: Error Handling & Validation**

#### Step 7.1: Input Validation
- **MAC Format**: Validate XX:XX:XX:XX:XX:XX format using regex
- **Empty Input**: Check for null/empty values
- **Case Normalization**: Convert to uppercase for consistency
- **Database Validation**: Verify MAC exists before processing

#### Step 7.2: Error Scenarios
- **Database Connection Errors**: Graceful handling with user feedback
- **Aruba API Errors**: Retry logic and detailed error messages
- **Partial Failures**: Handle cases where some controllers succeed/fail
- **Not Found**: Handle MAC addresses not in database

### **Phase 8: Testing Strategy**

#### Step 8.1: Database Testing
```sql
-- Test queries to verify new columns
SELECT mac_address, blacklist_removal_status, is_removal_requested 
FROM wlan_user_data 
WHERE mac_address IS NOT NULL;

-- Test removal marking
UPDATE wlan_user_data 
SET is_removal_requested = TRUE, blacklist_removal_status = 'pending' 
WHERE mac_address = 'TEST:MAC:ADDRESS';
```

#### Step 8.2: Integration Testing Checklist
- [ ] Database schema migration successful
- [ ] UI components render correctly
- [ ] Input validation works as expected
- [ ] MAC removal process completes successfully
- [ ] Status updates display correctly
- [ ] Error handling works for all scenarios
- [ ] Multiple controller support works
- [ ] Data reload shows updated statuses

## Implementation Priority

1. **Database Schema** (Phase 1) - Critical foundation
2. **Data Model Updates** (Phase 2) - Enable data flow
3. **UI Components** (Phase 4.1) - Visual interface for testing
4. **Basic Backend Wiring** (Phase 5.1) - Connect UI to backend
5. **Core Business Logic** (Phase 6) - Main functionality
6. **Enhanced UI Features** (Phase 4.2 & 5.2) - Polish and validation
7. **Error Handling** (Phase 7) - Robustness
8. **Testing & Refinement** (Phase 8) - Quality assurance

## Configuration Notes

### Database Configuration
- **Connection**: Already configured in `docker-compose.yml`
- **Schema**: Uses existing `wlanUserData` database
- **Migration**: Add new columns to existing `wlan_user_data` table

### Aruba Controllers
- **Primary**: `120.109.255.241:4343`
- **Secondary**: `120.109.255.242:4343`
- **Authentication**: Uses existing credentials in `ArubaApiService`

### Dependencies
- **No new dependencies required**
- **Leverages existing**: Apache Wicket, MariaDB, JSON processing
- **Existing API methods**: Ready for use in `ArubaApiService`

## Success Criteria

1. ✅ User can input MAC address in new "Clean MAC" field
2. ✅ "Remove" button processes the removal request
3. ✅ Database tracks removal status with new columns
4. ✅ MAC status display shows removal state on data reload
5. ✅ System checks database for MAC existence and updates flags
6. ✅ When MAC removal requested, system purges blacklist and re-adds only non-removed MACs
7. ✅ All operations provide user feedback through existing feedback panel
8. ✅ Process works with both Aruba controllers (241 and 242)

---

**Document Version**: 1.0  
**Created**: 2024  
**Last Updated**: 2024  
**Status**: Ready for Implementation 