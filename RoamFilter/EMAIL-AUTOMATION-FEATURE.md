# Email Automation Feature Documentation

**Date**: October 31, 2025
**Version**: 0.6.0
**Feature**: Automated Email Notifications for Security Incidents

---

## Overview

The RoamFilter system now includes **automated email notification** functionality that sends security incident notifications to users automatically when their devices are detected violating network security policies and filtered through the NCloud API.

### Key Features

✅ **Automatic Detection**: Identifies users with security violations from NCloud API responses
✅ **Smart Filtering**: Only sends notifications for incidents within the last 24 hours
✅ **Retry Logic**: Attempts up to 3 times to send failed emails
✅ **Duplicate Prevention**: Tracks sent notifications to avoid spam
✅ **Professional Templates**: Uses HTML email templates with bilingual support
✅ **Comprehensive Logging**: Full audit trail of all email activities
✅ **Database Tracking**: Stores notification status and history

---

## Architecture

### System Flow

```
AutoUpdateJob (Hourly)
    ↓
Step 1: Fetch Latest Data
    ↓
Step 2: Update Aruba Blacklists
    ↓
Step 3: Send Automated Email Notifications ← NEW!
    │
    ├─→ Query DB for users pending notification
    ├─→ Send HTML email to each user
    ├─→ Update DB with notification status
    └─→ Retry failed emails (up to 3 attempts)
```

### Components

#### 1. Database Schema Extensions
**File**: `sql/init/init.sql`

New columns added to `wlan_user_data` table:
```sql
-- Email notification tracking
email_notification_sent BOOLEAN DEFAULT FALSE
email_notification_status VARCHAR(20) DEFAULT NULL  -- 'sent', 'failed', 'pending'
email_notification_sent_at TIMESTAMP NULL
email_notification_recipient VARCHAR(255) DEFAULT NULL
email_notification_attempts INT DEFAULT 0
last_email_error TEXT DEFAULT NULL
```

**Purpose**: Track notification status to prevent duplicates and enable retry logic

#### 2. WlanUserDataDao Enhancements
**File**: `src/main/java/com/mycom/dao/WlanUserDataDao.java`

**New Methods**:

```java
// Get users who need email notification
public List<wlanUserData> getUsersPendingEmailNotification()

// Update notification status after sending
public boolean updateEmailNotificationStatus(
    String userIdentifier,
    boolean success,
    String recipient,
    String errorMessage
)

// Reset notification status (testing only)
public boolean resetEmailNotificationStatus(String userIdentifier)
```

**Query Logic**:
- Filters users added/updated in last 24 hours
- Excludes users already notified
- Includes failed notifications (retry up to 3 times)
- Maintains 8-month data window consistency

#### 3. AutoUpdateJob Integration
**File**: `src/main/java/com/mycom/jobs/AutoUpdateJob.java`

**New Fields**:
```java
private transient WlanUserDataDao wlanUserDataDao;
private transient EmailService emailService;
private static final int MAX_EMAIL_RETRY_ATTEMPTS = 3;
```

**New Method**:
```java
private int sendAutomatedEmailNotifications(String jobId)
```

**Execution Flow**:
1. Retrieve users pending notification from database
2. For each user:
   - Send HTML email using EmailService
   - Update database with success/failure status
   - Log comprehensive audit trail
   - Delay 500ms between emails (SMTP throttling)
3. Return count of successfully sent emails

---

## Configuration

### Email Service Configuration
**File**: `src/main/resources/email.properties`

Ensure the following properties are configured:
```properties
smtp.host=your.smtp.server
smtp.port=587
smtp.auth.enabled=true
smtp.username=your_username
smtp.password=your_password
mail.from=noreply@yourdomain.com
```

### Database Configuration
**File**: `src/main/resources/db.properties`

Ensure MariaDB connection is properly configured:
```properties
mariadb.url=jdbc:mariadb://localhost:3306/wlanUserData
mariadb.username=your_username
mariadb.password=your_password
mariadb.driver=org.mariadb.jdbc.Driver
```

---

## How It Works

### Automatic Execution

The AutoUpdateJob runs **every hour** and executes three steps:

1. **Fetch Latest Data** (unchanged)
2. **Update Aruba Blacklists** (unchanged)
3. **Send Email Notifications** (**NEW**)

### Email Sending Criteria

An email is sent automatically when:
- User record is less than 24 hours old
- Email notification has not been sent yet (`email_notification_sent = FALSE`)
- OR previous email failed and retry count < 3
- User has valid source information

### Email Notification Process

```
For each user pending notification:
  1. Validate email service is ready
  2. Send HTML email with incident details
  3. Record result in database:
     - SUCCESS: Mark as sent, record recipient
     - FAILURE: Mark as failed, record error
  4. Increment attempt counter
  5. Wait 500ms before next email
```

### Duplicate Prevention

The system prevents duplicate notifications by:
- Checking `email_notification_sent` flag in database
- Only processing users added/updated in last 24 hours
- Tracking attempts to limit retries
- Using user_identifier as unique key

---

## Email Template

### HTML Template
**File**: `src/main/resources/email-templates/incident-report.html`

**Features**:
- Professional gradient header
- Color-coded alert boxes
- Structured user information table
- Timeline-style event display
- Bilingual content (Chinese/English)
- Mobile-responsive design
- Action required section with contact info

**Placeholders**:
```
{{SRC_USER}}        - User account name
{{USER_NAME}}       - Real name from Taichung Edu API
{{SCHOOL_INFO}}     - School name and location
{{MAC_ADDRESS}}     - Device MAC address
{{WLAN_USER}}       - WLAN username
{{EVENTS_LIST}}     - Dynamic incident events
{{REPORT_DATE}}     - Report generation timestamp
```

---

## Logging & Monitoring

### Log Levels

**INFO**: Normal operations
```
EMAIL AUTOMATION: Starting email notification process | Job ID: JOB_1234567890
EMAIL AUTOMATION: Found 5 users pending notification | Job ID: JOB_1234567890
EMAIL AUTOMATION SUCCESS: Email sent to user@tc.edu.tw | Job ID: JOB_1234567890
```

**WARN**: Non-critical issues
```
EMAIL AUTOMATION: Email service not configured | Job ID: JOB_1234567890
EMAIL AUTOMATION WARNING: Email sent but DB update failed | Job ID: JOB_1234567890
```

**ERROR**: Failures
```
EMAIL AUTOMATION FAILED: Could not send email to user123 | Error: SMTP timeout
EMAIL AUTOMATION EXCEPTION: Error sending email | Exception: Connection refused
```

### Log Pattern

All email automation logs follow this pattern:
```
EMAIL AUTOMATION: <message> | Job ID: <job_id> | <additional context>
```

This allows easy filtering and searching in log files:
```bash
grep "EMAIL AUTOMATION" logs/roamfilter.log
```

---

## Database Queries

### Check Notification Status

```sql
-- Users with pending notifications
SELECT user_identifier, email_notification_sent, email_notification_attempts
FROM wlan_user_data
WHERE email_notification_sent = FALSE
  AND updated_at >= DATE_SUB(NOW(), INTERVAL 24 HOUR);
```

### View Notification History

```sql
-- Recent notification history
SELECT
    user_identifier,
    email_notification_status,
    email_notification_sent_at,
    email_notification_recipient,
    email_notification_attempts,
    last_email_error
FROM wlan_user_data
WHERE email_notification_sent_at IS NOT NULL
ORDER BY email_notification_sent_at DESC
LIMIT 50;
```

### Reset Notification (Testing)

```sql
-- Reset notification for a specific user
UPDATE wlan_user_data
SET email_notification_sent = FALSE,
    email_notification_status = NULL,
    email_notification_attempts = 0,
    last_email_error = NULL
WHERE user_identifier = 'specific_user';
```

---

## Testing

### Manual Trigger

To manually trigger the AutoUpdateJob (including email automation):
1. Access the web interface at `/home`
2. Click "Execute AutoUpdate Now" button
3. Monitor logs for email activity

### Testing Email Notifications

1. **Add Test Data**:
   ```sql
   INSERT INTO wlan_user_data (user_identifier, src_user_info, mac_address, latest_timestamp)
   VALUES ('testuser', '{"truename":"Test User","edu_no":"123456"}', 'AA:BB:CC:DD:EE:FF', NOW());
   ```

2. **Check Pending Status**:
   ```java
   WlanUserDataDao dao = new WlanUserDataDao("db.properties");
   List<wlanUserData> pending = dao.getUsersPendingEmailNotification();
   System.out.println("Pending: " + pending.size());
   ```

3. **Trigger Job**:
   - Use web interface "Execute AutoUpdate Now" button
   - Or run: `AutoUpdateJob.getInstance().executeNow()`

4. **Verify Results**:
   ```sql
   SELECT * FROM wlan_user_data WHERE user_identifier = 'testuser';
   ```

### Reset Test Data

```java
WlanUserDataDao dao = new WlanUserDataDao("db.properties");
dao.resetEmailNotificationStatus("testuser");
```

---

## Performance Considerations

### Email Throttling

- **500ms delay** between each email
- Prevents SMTP server overload
- For 100 users: ~50 seconds total
- Configurable in `AutoUpdateJob.sendAutomatedEmailNotifications()`

### Database Performance

- Indexed columns: `email_notification_sent`, `email_notification_status`
- 24-hour window limits query scope
- Uses prepared statements for safety
- Transaction-based updates

### Resource Usage

- Each email: ~10KB (HTML template)
- Database updates: Minimal overhead
- Logging: Moderate (INFO level recommended)
- Memory: Negligible (streaming processing)

---

## Error Handling

### SMTP Errors

**Scenario**: SMTP server unavailable
**Behavior**: Email marked as failed, error logged, retry on next run
**Action**: Check `last_email_error` column in database

### Database Errors

**Scenario**: Database connection lost
**Behavior**: Email may be sent but status not recorded
**Action**: Manual verification may be needed

### Email Service Not Ready

**Scenario**: email.properties not configured
**Behavior**: Skip email automation, log warning
**Action**: Configure email.properties file

### Template Not Found

**Scenario**: incident-report.html missing
**Behavior**: Fall back to plain text email
**Action**: Ensure template file exists in resources

---

## Security Considerations

### Email Privacy

- Emails sent to user's @tc.edu.tw address
- Falls back to admin (nc.net@tc.edu.tw) if user email not found
- No sensitive passwords or credentials in emails
- Uses secure SMTP connection (TLS)

### Data Protection

- HTML escaping prevents XSS in emails
- Prepared statements prevent SQL injection
- Sensitive data redacted from logs
- Email content complies with privacy policies

### Access Control

- Only AutoUpdateJob can trigger automated emails
- Manual email sending requires web interface access
- Database access controlled by credentials
- SMTP credentials encrypted in properties file

---

## Troubleshooting

### No Emails Being Sent

**Check**:
1. Email service configuration in `email.properties`
2. Database contains users pending notification
3. AutoUpdateJob is running
4. SMTP server is accessible

**Debug**:
```bash
grep "EMAIL AUTOMATION" logs/roamfilter.log | tail -50
```

### Emails Going to Spam

**Solutions**:
- Configure SPF record for sender domain
- Set up DKIM signing
- Use authenticated SMTP
- Verify sender reputation

### Database Not Updating

**Check**:
1. Database connection in `db.properties`
2. User has write permissions
3. Table schema matches expected structure

**Verify**:
```sql
SHOW COLUMNS FROM wlan_user_data LIKE 'email%';
```

### High Failure Rate

**Investigate**:
1. Check `last_email_error` column
2. Review SMTP server logs
3. Verify email addresses are valid
4. Check network connectivity

---

## Maintenance

### Regular Tasks

**Daily**:
- Monitor email sending success rate
- Check for stuck notifications (attempts = 3)

**Weekly**:
- Review failed email logs
- Clear old notification records (optional)

**Monthly**:
- Audit email template effectiveness
- Review notification timing and frequency

### Cleanup Queries

```sql
-- Clear notifications older than 30 days
UPDATE wlan_user_data
SET email_notification_sent = FALSE,
    email_notification_status = NULL,
    email_notification_sent_at = NULL,
    email_notification_attempts = 0
WHERE email_notification_sent_at < DATE_SUB(NOW(), INTERVAL 30 DAY);
```

---

## Future Enhancements

### Planned Improvements

1. **Email Templates**:
   - Multiple templates for different incident types
   - Customizable branding
   - PDF attachment support

2. **Notification Preferences**:
   - User opt-out mechanism
   - Digest emails (daily summary)
   - SMS notifications for critical incidents

3. **Analytics Dashboard**:
   - Email delivery metrics
   - User engagement tracking
   - Incident trends visualization

4. **Advanced Features**:
   - Scheduled delivery windows
   - Priority-based sending
   - Multi-language support expansion

---

## API Reference

### WlanUserDataDao

#### getUsersPendingEmailNotification()
```java
/**
 * Get users who need email notification
 * @return List of wlanUserData pending notification
 */
public List<wlanUserData> getUsersPendingEmailNotification()
```

#### updateEmailNotificationStatus()
```java
/**
 * Update email notification status
 * @param userIdentifier User identifier
 * @param success Email sent successfully
 * @param recipient Email address
 * @param errorMessage Error message if failed
 * @return true if update successful
 */
public boolean updateEmailNotificationStatus(
    String userIdentifier,
    boolean success,
    String recipient,
    String errorMessage
)
```

### AutoUpdateJob

#### sendAutomatedEmailNotifications()
```java
/**
 * Send automated email notifications
 * @param jobId Job identifier for logging
 * @return Number of emails successfully sent
 */
private int sendAutomatedEmailNotifications(String jobId)
```

---

## Support & Contact

For questions or issues related to email automation:

**Technical Support**:
Email: nc.net@tc.edu.tw
Tel: (04) 2228-9111 ext. 54306

**Documentation**:
- System Workflow: `WORKFLOW-CHART.md`
- UI Refinements: `REFINEMENT-SUMMARY.md`
- Email Templates: `src/main/resources/email-templates/`

---

## Changelog

### Version 0.6.0 (October 31, 2025)
- ✅ Added automated email notification system
- ✅ Integrated email sending into AutoUpdateJob
- ✅ Created HTML email template with bilingual support
- ✅ Added database tracking for notification status
- ✅ Implemented retry logic (up to 3 attempts)
- ✅ Added 24-hour window for new notifications
- ✅ Comprehensive logging and error handling
- ✅ UI/UX refinements with modern design
- ✅ SPA-style tab navigation
- ✅ Email recipient rubrics implementation

---

**Last Updated**: October 31, 2025
**Maintained By**: RoamFilter Development Team
**Version**: 0.6.0
