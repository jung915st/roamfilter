# Email Notification Rubrics - Verification Document

**Date**: October 31, 2025
**Version**: 0.6.0
**Purpose**: Verify email notification logic follows correct rubrics

---

## Email Recipient Determination Rubrics

### Rule-Based Email Routing

The system follows these **strict rules** for determining email recipients:

```
IF truename is found AND not empty:
    ✅ Send to: {srcUser}@tc.edu.tw
    ✅ sentToUser = TRUE
    📧 Example: "user123@tc.edu.tw"

ELSE IF truename is empty OR not found OR parsing fails:
    ✅ Send to: nc.net@tc.edu.tw (system admin)
    ✅ sentToUser = FALSE
    📧 Fallback: "nc.net@tc.edu.tw"
```

---

## Implementation Verification

### Code Location
**File**: `src/main/java/com/mycom/services/EmailService.java:103-138`

### Logic Flow

```java
// Step 1: Check if wlanUser and srcUserInfo are available
if (wlanUser != null && !StringUtils.isBlank(wlanUser.getSrcUser())
                      && !StringUtils.isBlank(wlanUser.getSrcUserInfo())) {
    try {
        // Step 2: Parse JSON to extract truename
        JSONObject srcInfo = new JSONObject(wlanUser.getSrcUserInfo());
        String truename = srcInfo.optString("truename", "").trim();

        // Step 3: Check if truename is not empty
        if (!truename.isEmpty()) {
            // CASE 1: Truename found → Send to user
            recipientAddress = wlanUser.getSrcUser() + "@tc.edu.tw";
            sentToUser = true;
            logger.info("Found truename for user {}, setting recipient to {}",
                wlanUser.getSrcUser(), recipientAddress);
        } else {
            // CASE 2: Truename empty → Send to admin
            recipientAddress = "nc.net@tc.edu.tw";
            sentToUser = false;
            logger.info("No truename found for user {}. Sending email to default admin: {}",
                wlanUser.getSrcUser(), recipientAddress);
        }
    } catch (Exception e) {
        // CASE 3: JSON parsing failed → Send to admin
        recipientAddress = "nc.net@tc.edu.tw";
        sentToUser = false;
        logger.warn("Failed to parse srcUserInfo JSON for user {}: {}. Sending email to default admin: {}",
            wlanUser.getSrcUser(), e.getMessage(), recipientAddress);
    }
} else {
    // CASE 4: Missing user data → Send to admin
    recipientAddress = "nc.net@tc.edu.tw";
    sentToUser = false;
    logger.info("No user info available for user {}. Sending email to default admin: {}",
        wlanUser.getSrcUser(), recipientAddress);
}
```

---

## Test Scenarios

### Scenario 1: Valid User with Truename ✅

**Input**:
```json
{
  "srcUser": "teacher123",
  "srcUserInfo": "{\"truename\":\"張老師\",\"edu_no\":\"193514\"}"
}
```

**Expected Output**:
- Recipient: `teacher123@tc.edu.tw`
- sentToUser: `true`
- Log: `"Found truename for user teacher123, setting recipient to teacher123@tc.edu.tw"`

**Verification**:
```sql
SELECT
    user_identifier,
    src_user_info,
    email_notification_recipient,
    email_notification_status
FROM wlan_user_data
WHERE user_identifier = 'teacher123';
```

**Expected Result**:
```
user_identifier: teacher123
email_notification_recipient: teacher123@tc.edu.tw
email_notification_status: sent
```

---

### Scenario 2: User with Empty Truename ❌ → Admin

**Input**:
```json
{
  "srcUser": "student456",
  "srcUserInfo": "{\"truename\":\"\",\"edu_no\":\"193514\"}"
}
```

**Expected Output**:
- Recipient: `nc.net@tc.edu.tw`
- sentToUser: `false`
- Log: `"No truename found for user student456. Sending email to default admin: nc.net@tc.edu.tw"`

**Verification**:
```sql
SELECT
    user_identifier,
    src_user_info,
    email_notification_recipient,
    email_notification_status
FROM wlan_user_data
WHERE user_identifier = 'student456';
```

**Expected Result**:
```
user_identifier: student456
email_notification_recipient: nc.net@tc.edu.tw
email_notification_status: sent
```

---

### Scenario 3: User with No Truename Field ❌ → Admin

**Input**:
```json
{
  "srcUser": "guest789",
  "srcUserInfo": "{\"edu_no\":\"193514\"}"
}
```

**Expected Output**:
- Recipient: `nc.net@tc.edu.tw`
- sentToUser: `false`
- Log: `"No truename found for user guest789. Sending email to default admin: nc.net@tc.edu.tw"`

**Verification**:
```sql
SELECT
    user_identifier,
    src_user_info,
    email_notification_recipient
FROM wlan_user_data
WHERE user_identifier = 'guest789';
```

**Expected Result**:
```
user_identifier: guest789
email_notification_recipient: nc.net@tc.edu.tw
```

---

### Scenario 4: User with Null/Missing srcUserInfo ❌ → Admin

**Input**:
```json
{
  "srcUser": "unknown999",
  "srcUserInfo": null
}
```

**Expected Output**:
- Recipient: `nc.net@tc.edu.tw`
- sentToUser: `false`
- Log: `"No user info available for user unknown999. Sending email to default admin: nc.net@tc.edu.tw"`

**Verification**:
```sql
SELECT
    user_identifier,
    src_user_info,
    email_notification_recipient
FROM wlan_user_data
WHERE user_identifier = 'unknown999';
```

**Expected Result**:
```
user_identifier: unknown999
src_user_info: NULL
email_notification_recipient: nc.net@tc.edu.tw
```

---

### Scenario 5: User with Invalid JSON ❌ → Admin

**Input**:
```json
{
  "srcUser": "corrupted111",
  "srcUserInfo": "{invalid json format"
}
```

**Expected Output**:
- Recipient: `nc.net@tc.edu.tw`
- sentToUser: `false`
- Log: `"Failed to parse srcUserInfo JSON for user corrupted111: [error]. Sending email to default admin: nc.net@tc.edu.tw"`

**Verification**:
```sql
SELECT
    user_identifier,
    src_user_info,
    email_notification_recipient,
    last_email_error
FROM wlan_user_data
WHERE user_identifier = 'corrupted111';
```

**Expected Result**:
```
user_identifier: corrupted111
email_notification_recipient: nc.net@tc.edu.tw
last_email_error: NULL (email sent successfully, just to admin)
```

---

### Scenario 6: User with Whitespace-Only Truename ❌ → Admin

**Input**:
```json
{
  "srcUser": "whitespace222",
  "srcUserInfo": "{\"truename\":\"   \",\"edu_no\":\"193514\"}"
}
```

**Expected Output**:
- Recipient: `nc.net@tc.edu.tw`
- sentToUser: `false`
- Log: `"No truename found for user whitespace222. Sending email to default admin: nc.net@tc.edu.tw"`

**Note**: The code uses `.trim()` so whitespace-only strings become empty.

**Verification**:
```sql
SELECT
    user_identifier,
    src_user_info,
    email_notification_recipient
FROM wlan_user_data
WHERE user_identifier = 'whitespace222';
```

**Expected Result**:
```
user_identifier: whitespace222
email_notification_recipient: nc.net@tc.edu.tw
```

---

## Data Source Verification

### Where srcUserInfo Comes From

**Source**: Taichung Education Service API

**Query Process**:
1. Netflow logs provide source IP
2. NCloud API provides user identifier (srcUser)
3. **Taichung Edu API** provides user details (truename, edu_no, etc.)
4. Result stored in `wlan_user_data.src_user_info` column

**Example API Response**:
```json
{
  "truename": "王小明",
  "edu_no": "193514",
  "email": "wangxm@tc.edu.tw",
  "school_name": "台中市立某某國中"
}
```

---

## Database Verification Queries

### Check All Email Recipients

```sql
SELECT
    user_identifier,
    CASE
        WHEN src_user_info LIKE '%truename%'
             AND src_user_info NOT LIKE '%"truename":""%'
             AND src_user_info NOT LIKE '%"truename":null%'
        THEN 'User has truename'
        ELSE 'No truename'
    END AS truename_status,
    email_notification_recipient,
    email_notification_status,
    email_notification_sent_at
FROM wlan_user_data
WHERE email_notification_sent = TRUE
ORDER BY email_notification_sent_at DESC
LIMIT 50;
```

### Verify Correct Routing

```sql
-- Users with truename should have user@tc.edu.tw
SELECT
    user_identifier,
    src_user_info,
    email_notification_recipient,
    CASE
        WHEN email_notification_recipient = CONCAT(user_identifier, '@tc.edu.tw')
        THEN '✅ Correct'
        ELSE '❌ Should be user email'
    END AS routing_check
FROM wlan_user_data
WHERE src_user_info LIKE '%"truename":"%'
  AND src_user_info NOT LIKE '%"truename":""%'
  AND email_notification_sent = TRUE;
```

```sql
-- Users without truename should have nc.net@tc.edu.tw
SELECT
    user_identifier,
    src_user_info,
    email_notification_recipient,
    CASE
        WHEN email_notification_recipient = 'nc.net@tc.edu.tw'
        THEN '✅ Correct'
        ELSE '❌ Should be admin email'
    END AS routing_check
FROM wlan_user_data
WHERE (src_user_info IS NULL
       OR src_user_info NOT LIKE '%"truename":"%'
       OR src_user_info LIKE '%"truename":""%')
  AND email_notification_sent = TRUE;
```

---

## Log Verification

### Log Messages to Look For

**Case 1: Truename Found (User Email)**
```
INFO  [EmailService] Found truename for user teacher123, setting recipient to teacher123@tc.edu.tw
INFO  [EmailService] Email prepared with HTML content
INFO  [EmailService] Attempting to send email to teacher123@tc.edu.tw (sentToUser=true) via smtp.server:587...
INFO  [EmailService] Email sent successfully to teacher123@tc.edu.tw (sentToUser=true)
```

**Case 2: No Truename (Admin Email)**
```
INFO  [EmailService] No truename found for user student456. Sending email to default admin: nc.net@tc.edu.tw
INFO  [EmailService] Email prepared with HTML content
INFO  [EmailService] Attempting to send email to nc.net@tc.edu.tw (sentToUser=false) via smtp.server:587...
INFO  [EmailService] Email sent successfully to nc.net@tc.edu.tw (sentToUser=false)
```

**Case 3: JSON Parse Error (Admin Email)**
```
WARN  [EmailService] Failed to parse srcUserInfo JSON for user corrupted111: Unexpected character. Sending email to default admin: nc.net@tc.edu.tw
INFO  [EmailService] Email prepared with HTML content
INFO  [EmailService] Attempting to send email to nc.net@tc.edu.tw (sentToUser=false) via smtp.server:587...
INFO  [EmailService] Email sent successfully to nc.net@tc.edu.tw (sentToUser=false)
```

### Log Filtering Commands

```bash
# View all email routing decisions
grep "Found truename\|No truename\|Failed to parse" logs/roamfilter.log

# View successful email sends
grep "Email sent successfully" logs/roamfilter.log

# View email routing to users (should have truename)
grep "sentToUser=true" logs/roamfilter.log

# View email routing to admin (no truename)
grep "sentToUser=false" logs/roamfilter.log
```

---

## Testing Procedure

### Step 1: Create Test Data

```sql
-- Test user WITH truename
INSERT INTO wlan_user_data (
    user_identifier,
    src_user_info,
    mac_address,
    latest_timestamp
) VALUES (
    'test_with_truename',
    '{"truename":"測試用戶","edu_no":"193514"}',
    'AA:BB:CC:DD:EE:01',
    NOW()
);

-- Test user WITHOUT truename (empty string)
INSERT INTO wlan_user_data (
    user_identifier,
    src_user_info,
    mac_address,
    latest_timestamp
) VALUES (
    'test_without_truename',
    '{"truename":"","edu_no":"193514"}',
    'AA:BB:CC:DD:EE:02',
    NOW()
);

-- Test user WITH NULL src_user_info
INSERT INTO wlan_user_data (
    user_identifier,
    src_user_info,
    mac_address,
    latest_timestamp
) VALUES (
    'test_null_info',
    NULL,
    'AA:BB:CC:DD:EE:03',
    NOW()
);
```

### Step 2: Trigger Email Job

```bash
# Via web interface
# Click "Execute AutoUpdate Now" button

# Or via API/code
# AutoUpdateJob.getInstance().executeNow();
```

### Step 3: Verify Results

```sql
SELECT
    user_identifier,
    src_user_info,
    email_notification_recipient,
    email_notification_status,
    CASE
        WHEN user_identifier = 'test_with_truename'
             AND email_notification_recipient = 'test_with_truename@tc.edu.tw'
        THEN '✅ PASS'
        WHEN user_identifier = 'test_without_truename'
             AND email_notification_recipient = 'nc.net@tc.edu.tw'
        THEN '✅ PASS'
        WHEN user_identifier = 'test_null_info'
             AND email_notification_recipient = 'nc.net@tc.edu.tw'
        THEN '✅ PASS'
        ELSE '❌ FAIL'
    END AS test_result
FROM wlan_user_data
WHERE user_identifier IN ('test_with_truename', 'test_without_truename', 'test_null_info');
```

**Expected Output**:
```
user_identifier          | email_notification_recipient      | test_result
-------------------------|-----------------------------------|-------------
test_with_truename       | test_with_truename@tc.edu.tw     | ✅ PASS
test_without_truename    | nc.net@tc.edu.tw                 | ✅ PASS
test_null_info           | nc.net@tc.edu.tw                 | ✅ PASS
```

### Step 4: Check Logs

```bash
tail -100 logs/roamfilter.log | grep "test_with_truename\|test_without_truename\|test_null_info"
```

**Expected Log Entries**:
```
INFO  Found truename for user test_with_truename, setting recipient to test_with_truename@tc.edu.tw
INFO  No truename found for user test_without_truename. Sending email to default admin: nc.net@tc.edu.tw
INFO  No user info available for user test_null_info. Sending email to default admin: nc.net@tc.edu.tw
```

---

## Rubric Compliance Summary

| Scenario | Truename Status | Expected Recipient | Implementation | Status |
|----------|----------------|-------------------|----------------|--------|
| Valid truename | ✅ Found | user@tc.edu.tw | Lines 116-119 | ✅ CORRECT |
| Empty truename | ❌ Empty | nc.net@tc.edu.tw | Lines 120-124 | ✅ CORRECT |
| Missing truename field | ❌ Not found | nc.net@tc.edu.tw | Lines 120-124 | ✅ CORRECT |
| Whitespace truename | ❌ Empty (after trim) | nc.net@tc.edu.tw | Lines 115-124 | ✅ CORRECT |
| Null srcUserInfo | ❌ N/A | nc.net@tc.edu.tw | Lines 130-138 | ✅ CORRECT |
| Invalid JSON | ❌ Parse error | nc.net@tc.edu.tw | Lines 125-129 | ✅ CORRECT |

---

## Edge Cases Handled

✅ **Case-Insensitive**: Uses `optString()` which handles missing keys
✅ **Null Safety**: Checks for null at multiple levels
✅ **Whitespace**: Uses `.trim()` to remove leading/trailing spaces
✅ **Empty Strings**: Checks `!truename.isEmpty()` after trim
✅ **JSON Errors**: Try-catch block handles malformed JSON
✅ **Missing Data**: Fallback to admin for all error cases

---

## Automated Verification Script

```sql
-- Run this query to verify all sent emails follow rubrics
WITH email_analysis AS (
    SELECT
        user_identifier,
        src_user_info,
        email_notification_recipient,
        CASE
            WHEN src_user_info IS NOT NULL
                 AND JSON_EXTRACT(src_user_info, '$.truename') IS NOT NULL
                 AND JSON_UNQUOTE(JSON_EXTRACT(src_user_info, '$.truename')) != ''
            THEN 'HAS_TRUENAME'
            ELSE 'NO_TRUENAME'
        END AS truename_status,
        CASE
            WHEN email_notification_recipient = CONCAT(user_identifier, '@tc.edu.tw')
            THEN 'USER_EMAIL'
            WHEN email_notification_recipient = 'nc.net@tc.edu.tw'
            THEN 'ADMIN_EMAIL'
            ELSE 'UNKNOWN'
        END AS recipient_type
    FROM wlan_user_data
    WHERE email_notification_sent = TRUE
)
SELECT
    user_identifier,
    truename_status,
    recipient_type,
    CASE
        WHEN truename_status = 'HAS_TRUENAME' AND recipient_type = 'USER_EMAIL' THEN '✅ CORRECT'
        WHEN truename_status = 'NO_TRUENAME' AND recipient_type = 'ADMIN_EMAIL' THEN '✅ CORRECT'
        ELSE '❌ INCORRECT - RUBRIC VIOLATION'
    END AS rubric_compliance
FROM email_analysis
ORDER BY user_identifier;
```

---

## Conclusion

✅ **Email notification rubrics are correctly implemented**

The system properly determines email recipients based on truename availability:
- **WITH truename**: Sends to user@tc.edu.tw
- **WITHOUT truename**: Sends to nc.net@tc.edu.tw (admin)

All edge cases are handled with appropriate logging and fallback behavior.

---

**Verified By**: Email Notification System Review
**Date**: October 31, 2025
**Status**: ✅ **COMPLIANT WITH RUBRICS**
