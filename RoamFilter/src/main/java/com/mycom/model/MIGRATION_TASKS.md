# RoamFilter Migration Tasks

This document outlines the tasks completed and remaining to migrate from the old `RoamDataModel` class to the new unified `NetflowData` class.

## Completed Tasks

1. ✅ Created unified `NetflowData` class in the `com.mycom.model` package
2. ✅ Updated `DaoManager` to use the new `NetflowData` class
3. ✅ Updated `DataHandler` to use the new `NetflowData` class
4. ✅ Updated `ApiRequestHandler` to use the new `NetflowData` class
5. ✅ Updated `NCloudCsvDataPage` to use the new `NetflowData` class
6. ✅ Updated `NetflowDataPage` to use the new `NetflowData` class
7. ✅ Removed the old `RoamDataModel` class

## Remaining Tasks

The following files may still reference the old `RoamDataModel` class and need to be updated:

1. [ ] `com.mycom.HomePage` - Should be updated to use `NetflowData` instead of `RoamDataModel`
2. [ ] `com.mycom.services.wlanUserDataHandler` - Check for `RoamDataModel` references
3. [ ] `com.mycom.DataPage` - Update to use `NetflowData`
4. [ ] `com.mycom.utils.ipFilter` - Update to use `NetflowData`
5. [ ] `com.mycom.test.TestMain` - Update test cases to use `NetflowData`

## Implementation Strategy

For each remaining file:

1. Update imports to replace `com.mycom.process.RoamDataModel` with `com.mycom.model.NetflowData`
2. Replace variable declarations from `RoamDataModel` to `NetflowData`
3. Update method references:
   - Replace `getIp_addr()` with `getIpAddress()`
   - Replace `getU_id()` with `getUnitId()`
   - Replace `getS_dt()` with `getStartTimeAsString()`
   - Replace `getE_dt()` with `getEndTimeAsString()`
   - Replace `getLk_reason()` with `getReason()`
   - Replace `getLk_state()` with `getState()`
   - Replace `getFlow()` with `getFlowCount()` or `getFlow()` compatibility method
   - Replace `getWlan_user()` with `getWlanUser()`
   - Replace `getL_dt()` with `getLockTime()`
   - Replace `getLog()` with `getLogEntries()` or `getLog()` compatibility method
4. Test thoroughly after each file update 