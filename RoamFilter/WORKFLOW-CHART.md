# RoamFilter System Workflow Chart

**Generated Date:** October 11, 2025  
**Project:** RoamFilter - IPS-Triggered Network Access Control System  
**Version:** 0.5.3

---

## Table of Contents

1. [System Overview](#system-overview)
2. [Core Workflow Diagram](#core-workflow-diagram)
3. [Detailed Component Breakdown](#detailed-component-breakdown)
4. [Data Flow Architecture](#data-flow-architecture)
5. [Integration Points](#integration-points)
6. [Automated Processes](#automated-processes)
7. [Manual Operations](#manual-operations)
8. [Error Handling & Fallback](#error-handling--fallback)

---

## System Overview

### Purpose
RoamFilter is an automated network security system that:
- Monitors IPS (Intrusion Prevention System) violations from Cisco router netflow logs
- Identifies violating users and devices through multi-API correlation
- Automatically blocks offending devices via Aruba wireless controller blacklists
- Sends email notifications to users or system administrators
- Provides a web interface for manual review and intervention

### Technology Stack
- **Frontend**: Apache Wicket 9 Web Framework
- **Backend**: Java 11+, Maven
- **Database**: MariaDB/MySQL (Containerized)
- **APIs**: NCloud Logging System, 臺中市教育服務網 Account Service, Aruba Wireless Controllers
- **Deployment**: WildFly Application Server (WAR deployment)
- **Automation**: Scheduled Background Jobs (Hourly)

---

## Core Workflow Diagram

```mermaid
graph TB
    A[Cisco Router Netflow Logs] --> B[MariaDB: tcweb_net/lk_ip4_in]
    B --> C{Automated Job<br/>Hourly Trigger}
    C --> D[DaoManager:<br/>Query IPS Records<br/>Last 8 Months]
    
    D --> E{Has IPS Records?}
    E -->|No| F[Wait for Next Cycle]
    E -->|Yes| G[Extract IP & Event]
    
    G --> H[ApiRequestHandler:<br/>Step 1 - IPS Device Query]
    H --> I[NCloud API:<br/>devip=163.17.40.32<br/>srcip + keyword]
    
    I --> J{API Response?}
    J -->|Empty| K[Retry without keyword]
    K --> J
    J -->|Success| L[Parse CSV:<br/>Extract dst_ip]
    
    L --> M[ApiRequestHandler:<br/>Step 2 - VDOM Query]
    M --> N[NCloud API:<br/>devip=163.17.38.222<br/>dstip only]
    
    N --> O{API Response?}
    O -->|Empty| P[Query Local DB:<br/>Show Historical Data]
    O -->|Success| Q[Parse CSV:<br/>Extract src_user + MAC]
    
    Q --> R[Account Service API:<br/>Get User Details]
    R --> S{User Found?}
    S -->|Yes| T[Extract truename<br/>& Unit Info]
    S -->|No| U[Use Identifier Only]
    
    T --> V[WlanUserDataDao:<br/>Store to wlan_user_data]
    U --> V
    
    V --> W[WlanController:<br/>Add MAC to Blacklist]
    W --> X[Aruba API Login:<br/>120.109.255.241<br/>120.109.255.242]
    
    X --> Y[Add MAC to Blacklist:<br/>Both Controllers]
    Y --> Z{Blacklist Success?}
    
    Z -->|Success| AA[EmailService:<br/>Determine Recipient]
    Z -->|Failure| AB[Log Error & Retry]
    
    AA --> AC{Has truename?}
    AC -->|Yes| AD[Send Email:<br/>user@tc.edu.tw]
    AC -->|No| AE[Send Email:<br/>nc.net@tc.edu.tw]
    
    AD --> AF[HomePage Display:<br/>Show All Data]
    AE --> AF
    
    AF --> AG[Manual Interface:<br/>Review & Actions]
    AG --> AH[Remove MAC Option]
    AG --> AI[Resend Email Option]
    AG --> AJ[Manual Reload Option]
    
    style A fill:#e1f5ff
    style B fill:#fff3e0
    style C fill:#c8e6c9
    style I fill:#ffe0b2
    style N fill:#ffe0b2
    style R fill:#ffe0b2
    style V fill:#fff3e0
    style W fill:#ffccbc
    style AA fill:#e1bee7
    style AF fill:#bbdefb
```

---

## Detailed Component Breakdown

### 1. Data Collection Layer

#### 1.1 Netflow Data Source
```mermaid
graph LR
    A[Cisco Router] -->|Daily Netflow Logs| B[tcweb_net Database]
    B -->|Table: lk_ip4_in| C[IPS Records]
    
    C -->|Fields| D[ip_addr<br/>lk_reason<br/>s_dt/e_dt<br/>flow<br/>wlan_user]
```

**Database Table: `lk_ip4_in`**
```sql
-- Core fields used in workflow
lk_p_id        INT           -- Primary key
ip_addr        VARCHAR(15)   -- Source IP address
lk_reason      VARCHAR(250)  -- IPS event (e.g., "[IPS]Malware.Sinkhole")
s_dt           TIMESTAMP     -- Start timestamp
e_dt           TIMESTAMP     -- End timestamp
wlan_user      VARCHAR(255)  -- WLAN username
log            VARCHAR(2048) -- Full log data
lk_state       INT           -- Status flag
```

**Query Logic: 8-Month Filter**
```java
// DaoManager.java - CheckData()
SELECT * FROM lk_ip4_in 
WHERE u_id = 895 
  AND lk_reason LIKE '%[IPS]%'
  AND s_dt >= DATE_SUB(CURRENT_DATE(), INTERVAL 8 MONTH)
ORDER BY s_dt DESC
```

---

### 2. API Integration Layer

#### 2.1 NCloud Logging System API

**Two-Step Query Process:**

```mermaid
sequenceDiagram
    participant RF as RoamFilter
    participant IPS as NCloud IPS Device<br/>(163.17.40.32)
    participant VDOM as NCloud VDOM Device<br/>(163.17.38.222)
    
    Note over RF: Extract IP: 120.109.250.123<br/>Event: Malware.Sinkhole
    
    RF->>IPS: Step 1: Query IPS Device
    Note over RF,IPS: POST /api/events/search<br/>srcip=120.109.250.123<br/>keyword=Malware.Sinkhole<br/>devip=163.17.40.32
    
    IPS-->>RF: Response: dst_ip=34.227.7.138
    
    RF->>VDOM: Step 2: Query VDOM Device
    Note over RF,VDOM: POST /api/events/search<br/>dstip=34.227.7.138<br/>devip=163.17.38.222<br/>(NO keyword)
    
    VDOM-->>RF: Response: src_user=king<br/>src_mac=3A:CE:5A:8A:67:82
```

**Step 1: IPS Device Query**
```json
{
  "stime": "2025-01-14 10:01:00",
  "etime": "2025-01-14 10:06:00",
  "type": 1,
  "devip": "163.17.40.32",
  "srcip": "120.109.250.123",
  "keyword": "Malware.Sinkhole",
  "group_id": 0
}
```

**Step 2: VDOM Device Query**
```json
{
  "stime": "2025-01-14 10:01:00",
  "etime": "2025-01-14 10:06:00",
  "type": 1,
  "devip": "163.17.38.222",
  "dstip": "34.227.7.138",
  "group_id": 0
}
```

**Response Format: CSV Data**
```csv
time,device,src_ip,dst_ip,src_user,src_mac,event,...
"2025-01-14 10:01:45","FortiGate3700D-VDOM","10.255.152.207","34.227.7.138","king","3A:CE:5A:8A:67:82","app-ctrl",...
```

---

#### 2.2 Account Service API (臺中市教育服務網)

```mermaid
graph TB
    A[src_user: king] --> B[Account API Query]
    B --> C{User Found?}
    C -->|Yes| D[Return JSON:<br/>truename<br/>unit<br/>email]
    C -->|No| E[Return Empty]
    
    D --> F[Parse User Info:<br/>truename: 王小明<br/>unit: 某某國中]
    E --> G[Use Identifier Only]
```

**Request Format:**
```
User identifier extracted from NCloud CSV src_user field
Query against 臺中市教育服務網 account database
```

**Response Format:**
```json
{
  "truename": "王小明",
  "unit": "某某國中",
  "email": "king@tc.edu.tw"
}
```

---

#### 2.3 Aruba Wireless Controllers API

**Multi-Controller Architecture:**

```mermaid
graph TB
    A[WlanController] --> B[Controller 1:<br/>120.109.255.241]
    A --> C[Controller 2:<br/>120.109.255.242]
    
    B --> D[Login & Get Token]
    C --> E[Login & Get Token]
    
    D --> F[Add MAC to Blacklist]
    C --> G[Add MAC to Blacklist]
    
    F --> H[Verify Success]
    G --> I[Verify Success]
```

**Authentication Flow:**
```bash
# Step 1: Login (get cookie + tokens)
curl --insecure -c "aruba-cookie" \
  -d "username=forapi&password=ApIG1Ts@025)40*" \
  https://120.109.255.241:4343/v1/api/login

# Response:
{
  "_global_result": {
    "status": "0",
    "UIDARUBA": "MzlmYTJhNDctODNiMy00Mjk1LWEzMGYtZGRj",
    "X-CSRF-Token": "NjllMjJlODUtZWQxNS00YWE2LTgyNWEtYjVi"
  }
}

# Step 2: Add MAC to blacklist
curl -s -k -X POST \
  -b "aruba-cookie" \
  -H "Content-Type: application/json" \
  -H "X-CSRF-Token: NjllMjJlODUtZWQxNS00YWE2LTgyNWEtYjVi" \
  -d '{"client-mac":"3A:CE:5A:8A:67:82"}' \
  "https://120.109.255.241:4343/v1/configuration/object/blmgr_blacklist_client_add?config_path=%2Fmd"
```

**Token Management:**
- Tokens expire every 15 minutes
- Automatic refresh mechanism in `ArubaApiService.java`
- Cookie-based session management

---

### 3. Data Processing Layer

#### 3.1 Data Handler Pipeline

```mermaid
graph TB
    A[DataHandler.getCsvDataWithNoDataInfo] --> B{NCloud API Success?}
    
    B -->|Yes| C[Parse CSV Response]
    C --> D[CsvModel Objects]
    D --> E[wlanUserDataHandler]
    
    B -->|No - 60s window| F[Retry: 5-minute window]
    F --> B
    
    B -->|No - After Retry| G[Query Local Database]
    G --> H[lk_ip4_in Records]
    G --> I[wlan_user_data Records]
    
    H --> J[NoDataInfo Object]
    I --> J
    
    E --> K[Enrich with Account Data]
    K --> L[wlanUserData Objects]
    
    L --> M[Store to Database]
    J --> N[Display as Historical]
```

#### 3.2 Database Merge Strategy

```mermaid
graph TB
    A[New Data from API] --> C[HashMap Merge<br/>Key: user_identifier]
    B[Existing DB Data<br/>Last 8 Months] --> C
    
    C --> D{Duplicate Key?}
    D -->|Yes| E[Use New Data<br/>Overwrite Old]
    D -->|No| F[Add Both Records]
    
    E --> G[Merged wlanUserData List]
    F --> G
    
    G --> H[Sort by Timestamp<br/>Latest First]
    H --> I[Display on HomePage]
```

**Deduplication Logic:**
```java
// HomePage.java - Database Merge
Map<String, wlanUserData> mergedMap = new HashMap<>();

// Priority 1: Newly generated data (most current)
for (wlanUserData user : newlyGeneratedData) {
    String key = user.getSrcUser() != null ? user.getSrcUser() : "";
    if (!key.isEmpty()) {
        mergedMap.put(key, user);
    }
}

// Priority 2: Existing database records (only if not present)
for (wlanUserData user : existingDbRecords) {
    String key = user.getSrcUser() != null ? user.getSrcUser() : "";
    if (!key.isEmpty() && !mergedMap.containsKey(key)) {
        mergedMap.put(key, user);
    }
}

wlanUserDataList = new ArrayList<>(mergedMap.values());
```

---

### 4. Database Storage Layer

#### 4.1 Primary Tables

```mermaid
erDiagram
    lk_ip4_in ||--o{ wlan_user_data : "source_of"
    wlan_user_data ||--o{ wlan_user_events : "has_many"
    
    lk_ip4_in {
        int lk_p_id PK
        varchar ip_addr
        varchar lk_reason
        timestamp s_dt
        timestamp e_dt
        varchar wlan_user
        text log
    }
    
    wlan_user_data {
        varchar user_identifier PK
        varchar mac_address
        varchar src_user
        text src_user_info
        varchar blacklist_status
        varchar blacklist_removal_status
        boolean is_removal_requested
        timestamp latest_timestamp
        timestamp updated_at
    }
    
    wlan_user_events {
        int event_id PK
        varchar user_identifier FK
        varchar event_description
        timestamp event_timestamp
    }
```

**Table: `wlan_user_data`**
```sql
CREATE TABLE wlan_user_data (
    user_identifier VARCHAR(255) PRIMARY KEY,
    mac_address VARCHAR(17),
    src_user VARCHAR(100),
    src_user_info TEXT,                      -- JSON: {truename, unit}
    blacklist_status VARCHAR(20),            -- success/failure/pending
    blacklist_removal_status VARCHAR(20),    -- success/failure/pending
    is_removal_requested BOOLEAN DEFAULT FALSE,
    latest_timestamp TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_timestamp (latest_timestamp),
    INDEX idx_removal (is_removal_requested, blacklist_removal_status)
);
```

---

### 5. Email Notification Layer

```mermaid
graph TB
    A[EmailService.sendEmail] --> B{Parse src_user_info}
    
    B -->|Has truename| C[Extract Username]
    C --> D[Build Email:<br/>user@tc.edu.tw]
    
    B -->|No truename| E[Use Default:<br/>nc.net@tc.edu.tw]
    
    D --> F[SMTP Send]
    E --> F
    
    F --> G{Send Success?}
    
    G -->|Yes + User Email| H[Return:<br/>sentToUser=true]
    G -->|Yes + Admin Email| I[Return:<br/>sentToUser=false]
    G -->|No| J[Return:<br/>success=false]
    
    H --> K[HomePage Display:<br/>✅ Email sent to user]
    I --> L[HomePage Display:<br/>⚠️ Email sent to admin]
    J --> M[HomePage Display:<br/>❌ Email failed]
```

**Email Decision Logic:**

| Condition | Recipient | Email Address | sentToUser |
|-----------|-----------|---------------|------------|
| Has truename in srcUserInfo | User Account | `{username}@tc.edu.tw` | `true` |
| No truename or empty | System Admin | `nc.net@tc.edu.tw` | `false` |

**Email Template:**
```
Subject: [RoamFilter] Network Access Violation Notification

Dear User,

Your device has been detected violating network security policies:
- MAC Address: 3A:CE:5A:8A:67:82
- Username: king
- Event: Malware.Sinkhole
- Time: 2025-01-14 10:01:45
- Action: Device blocked from network

Please contact IT support for assistance.
```

---

## Data Flow Architecture

### Complete System Data Flow

```mermaid
flowchart TB
    subgraph Input["📥 Data Input"]
        A1[Cisco Router<br/>Netflow Logs]
        A2[MariaDB<br/>lk_ip4_in Table]
    end
    
    subgraph Processing["⚙️ Data Processing"]
        B1[DaoManager<br/>Query IPS Records]
        B2[ApiRequestHandler<br/>Two-Step API Query]
        B3[DataHandler<br/>Parse & Merge]
        B4[wlanUserDataHandler<br/>Enrich User Data]
    end
    
    subgraph External["🌐 External APIs"]
        C1[NCloud API<br/>IPS Device]
        C2[NCloud API<br/>VDOM Device]
        C3[Account Service<br/>臺中市教育服務網]
    end
    
    subgraph Actions["🎯 Actions"]
        D1[WlanController<br/>Blacklist Management]
        D2[Aruba Controller 1<br/>120.109.255.241]
        D3[Aruba Controller 2<br/>120.109.255.242]
        D4[EmailService<br/>Send Notifications]
    end
    
    subgraph Storage["💾 Data Storage"]
        E1[wlan_user_data<br/>Table]
        E2[wlan_user_events<br/>Table]
    end
    
    subgraph UI["🖥️ User Interface"]
        F1[HomePage<br/>Web Display]
        F2[Manual Actions<br/>Remove MAC<br/>Resend Email<br/>Reload Data]
    end
    
    A1 --> A2
    A2 --> B1
    B1 --> B2
    
    B2 --> C1
    C1 --> B2
    B2 --> C2
    C2 --> B2
    
    B2 --> B3
    B3 --> B4
    
    B4 --> C3
    C3 --> B4
    
    B4 --> E1
    E1 --> E2
    
    E1 --> D1
    D1 --> D2
    D1 --> D3
    
    D1 --> D4
    
    E1 --> F1
    F1 --> F2
    
    F2 --> D1
    F2 --> D4
    F2 --> B1
    
    style Input fill:#e1f5ff
    style Processing fill:#fff3e0
    style External fill:#ffe0b2
    style Actions fill:#ffccbc
    style Storage fill:#c8e6c9
    style UI fill:#bbdefb
```

---

## Integration Points

### API Endpoints Summary

| Service | Endpoint | Method | Purpose | Authentication |
|---------|----------|--------|---------|----------------|
| **NCloud IPS** | `https://ncloud.tc.edu.tw/api/events/search` | POST | Query IPS device logs | None (Internal) |
| **NCloud VDOM** | `https://ncloud.tc.edu.tw/api/events/search` | POST | Query VDOM device logs | None (Internal) |
| **Account Service** | 臺中市教育服務網 API | Query | Get user details | API Key |
| **Aruba Login** | `https://120.109.255.241:4343/v1/api/login` | POST | Authenticate & get token | Username/Password |
| **Aruba Blacklist Add** | `https://120.109.255.241:4343/v1/configuration/object/blmgr_blacklist_client_add` | POST | Add MAC to blacklist | Token + Cookie |
| **Aruba Blacklist Purge** | `https://120.109.255.241:4343/v1/configuration/object/blmgr_blacklist_clients_purge` | POST | Clear all blacklist entries | Token + Cookie |

---

## Automated Processes

### Hourly AutoUpdate Job

```mermaid
gantt
    title Hourly AutoUpdate Job Execution Cycle
    dateFormat HH:mm
    axisFormat %H:%M
    
    section Job Execution
    Initialize Job         :a1, 00:00, 1m
    Query Netflow Data     :a2, after a1, 2m
    NCloud API Requests    :a3, after a2, 5m
    Process User Data      :a4, after a3, 3m
    Update Database        :a5, after a4, 2m
    Update Aruba Blacklists:a6, after a5, 4m
    Send Email Notifications:a7, after a6, 2m
    Log & Cleanup          :a8, after a7, 1m
    
    section Idle Time
    Wait for Next Hour     :b1, after a8, 40m
```

**AutoUpdateJob.java Workflow:**

```java
// Every hour, automatically:
1. Fetch latest netflow data (last 8 months with [IPS] filter)
2. Process through NCloud API (two-step query)
3. Enrich with account service data
4. Store to wlan_user_data database
5. Update Aruba controller blacklists (both controllers)
6. Send email notifications
7. Log execution summary

// Execution Parameters
UPDATE_INTERVAL_HOURS = 1
MAX_RETRY_ATTEMPTS = 3
DELAY_BETWEEN_MACS = 100ms
```

---

## Manual Operations

### Web Interface Control Panel

```mermaid
graph TB
    A[HomePage - Control Panel] --> B[Reload Data Button]
    A --> C[Add MACs to Blacklist]
    A --> D[Purge Blacklist]
    A --> E[Clean MAC Input]
    A --> F[AutoUpdate Controls]
    A --> G[Per-User Actions]
    
    B --> B1[Re-query all data sources]
    B --> B2[Refresh displays]
    
    C --> C1[Add all current MACs<br/>to both controllers]
    
    D --> D1[Clear all blacklist entries<br/>from both controllers]
    
    E --> E1[Input MAC address]
    E --> E2[Remove from blacklist]
    E2 --> E3[Purge & re-add others]
    
    F --> F1[View Service Status]
    F --> F2[Execute Update Now]
    F --> F3[Restart Service]
    
    G --> G1[Send Email per User]
    G --> G2[View User Details]
```

### Manual Action Details

#### 1. Reload Data
- **Purpose**: Refresh all data from sources
- **Triggers**: Manual button click
- **Process**:
  1. Query lk_ip4_in (last 8 months)
  2. Execute NCloud API requests
  3. Query wlan_user_data (existing records)
  4. Merge and display results

#### 2. Add MACs to Blacklist
- **Purpose**: Bulk add all collected MACs
- **Process**:
  1. Collect all MACs from wlanUserDataList
  2. Login to both Aruba controllers
  3. Add each MAC individually (100ms delay)
  4. Update database with status
  5. Display feedback

#### 3. Purge Blacklist
- **Purpose**: Clear all blacklist entries
- **Warning**: Removes ALL MACs from blacklist
- **Process**:
  1. Login to both controllers
  2. Execute purge command
  3. Verify success
  4. Display feedback

#### 4. Remove Specific MAC
- **Purpose**: Remove one MAC address from blacklist
- **Input**: MAC address in format XX:XX:XX:XX:XX:XX
- **Process**:
  1. Validate MAC format
  2. Check if MAC exists in database
  3. Mark MAC for removal in database
  4. Purge entire blacklist
  5. Re-add all MACs except removed one
  6. Update removal status

#### 5. Send Email Notification
- **Purpose**: Manually notify user or admin
- **Triggers**: Per-user button click
- **Process**:
  1. Check if user has truename
  2. Determine recipient (user or admin)
  3. Send email via SMTP
  4. Display result with appropriate feedback

---

## Error Handling & Fallback

### No-Data Scenario Handling

```mermaid
graph TB
    A[NCloud API Request] --> B{Response has data?}
    
    B -->|Yes| C[Parse CSV & Continue]
    
    B -->|No - 60s window| D[Retry with 5-minute window]
    D --> E{Response has data?}
    
    E -->|Yes| C
    E -->|No| F[Query Local Database]
    
    F --> G[Query lk_ip4_in<br/>Historical IPS Records]
    F --> H[Query wlan_user_data<br/>Existing Blacklist Records]
    
    G --> I[Display NoDataInfo]
    H --> I
    
    I --> J[Show Warning:<br/>No NCloud data found]
    I --> K{Has Local Records?}
    
    K -->|Yes| L[Display Historical Data:<br/>- IPS Records<br/>- Blacklist Records]
    K -->|No| M[Display:<br/>No related data found]
    
    style J fill:#fff9e6
    style L fill:#e6f3ff
    style M fill:#ffe6e6
```

### API Failure Handling

| Failure Type | Detection | Retry Strategy | Fallback Action |
|--------------|-----------|----------------|-----------------|
| **NCloud API Timeout** | No response within 30s | Retry with 5-min window | Show existing records |
| **NCloud API Error** | HTTP error status | Log error, skip record | Continue with next IP |
| **Account Service Failure** | No user data returned | Use identifier only | Email to admin |
| **Aruba Login Failure** | Authentication error | Retry 3 times | Log error, continue |
| **Aruba Blacklist Failure** | API error response | Mark as failed | Allow manual retry |
| **Email Send Failure** | SMTP error | Log error | Display error in UI |
| **Database Connection** | Connection timeout | Retry connection | Display error message |

### Error Logging Examples

```java
// NCloud API Failure
logger.warn("Empty response from NCloud API for IP: {}, retrying with 5-minute window", srcip);

// Account Service Failure
logger.info("No truename found for user {}. Sending email to default admin", username);

// Aruba API Failure
logger.error("Failed to add MAC {} to controller {}: {}", macAddress, controllerIp, errorMsg);

// Email Failure
logger.error("Failed to send email for user {}: {}", username, exception.getMessage());
```

---

## Monitoring & Logging

### Log Levels and Categories

```mermaid
graph TB
    A[Application Logs] --> B[INFO: Normal Operations]
    A --> C[WARN: Degraded Service]
    A --> D[ERROR: Failures]
    A --> E[DEBUG: Development Info]
    
    B --> B1[Job Start/End]
    B --> B2[Data Counts]
    B --> B3[API Success]
    
    C --> C1[Empty API Responses]
    C --> C2[Email to Admin]
    C --> C3[Retry Attempts]
    
    D --> D1[API Failures]
    D --> D2[Database Errors]
    D --> D3[Authentication Failures]
    
    E --> E1[Request/Response Details]
    E --> E2[Data Parsing Steps]
```

### Key Log Messages

```
# Automated Job Execution
=== AUTO UPDATE JOB START === [Job ID: 1736850000123]
Generated 15 new wlan user records from netflow/API
Retrieved 42 existing wlan user records from database
Merged wlan data: 15 new + 27 from DB = 42 total unique records
Added 15 MACs to Aruba blacklists
Sent 12 email notifications (8 to users, 4 to admin)
=== AUTO UPDATE JOB COMPLETED === [Duration: 180s]

# API Workflow
Step 1 request for IP 120.109.250.123: {...}
Found 3 destination IPs in step 1 results
Step 2 request for dstIP 34.227.7.138: {...}
Extracted user 'king' with MAC 3A:CE:5A:8A:67:82

# Database Operations
Querying netflow records (last 8 months): found 156 IPS violations
Storing wlan user data for identifier: ip-120.109.250.123-king
Database merge complete: 42 unique records

# Email Notifications
Email sent to user account: king@tc.edu.tw (sentToUser=true)
Email sent to admin nc.net@tc.edu.tw for user without email (sentToUser=false)
```

---

## Performance Metrics

### Typical Execution Times

| Operation | Average Time | Notes |
|-----------|-------------|-------|
| **Database Query** (lk_ip4_in) | 2-5 seconds | ~150-200 records |
| **NCloud API Request** (Step 1) | 1-3 seconds | Per IP address |
| **NCloud API Request** (Step 2) | 1-3 seconds | Per destination IP |
| **Account Service Query** | 0.5-1 second | Per user |
| **Aruba Login** | 2-4 seconds | Per controller |
| **Aruba Add MAC** | 0.3-0.5 seconds | Per MAC address |
| **Email Send** | 1-2 seconds | Per recipient |
| **Full Job Cycle** | 2-5 minutes | Depends on record count |

### Resource Optimization

- **100ms delay** between MAC additions (avoid API rate limits)
- **60-second window** for initial NCloud queries (reduce data volume)
- **5-minute window** retry for no-data scenarios (catch delayed logs)
- **8-month filter** on all queries (limit dataset size)
- **HashMap merge** for deduplication (O(n) time complexity)
- **Connection pooling** for database (reuse connections)

---

## Security Considerations

### Authentication & Authorization

```mermaid
graph TB
    A[Security Layers] --> B[Database Access]
    A --> C[API Authentication]
    A --> D[Application Security]
    
    B --> B1[JNDI or Direct Connection]
    B --> B2[Encrypted Credentials]
    B --> B3[Connection Pooling]
    
    C --> C1[Aruba: Token-based<br/>15-minute expiry]
    C --> C2[NCloud: Internal Network]
    C --> C3[Account Service: API Key]
    
    D --> D1[WildFly Security Realm]
    D --> D2[HTTPS Enforcement]
    D --> D3[Session Management]
```

### Data Privacy

- **Email Addresses**: Only send to verified @tc.edu.tw domain
- **User Information**: Store minimal required data
- **MAC Addresses**: Hashed in logs (if required)
- **API Credentials**: Stored in properties files, not in code
- **Database Passwords**: Encrypted in configuration

---

## Deployment Architecture

```mermaid
graph TB
    subgraph Production["🏢 Production Environment"]
        A[WildFly Server<br/>Port: 8080/8443]
        B[MariaDB Container<br/>Port: 3306]
    end
    
    subgraph External["🌐 External Services"]
        C[Cisco Router<br/>Netflow Export]
        D[NCloud API<br/>ncloud.tc.edu.tw]
        E[Account Service<br/>臺中市教育服務網]
        F[Aruba Controllers<br/>120.109.255.241/242]
    end
    
    subgraph Access["👥 User Access"]
        G[Web Browser<br/>HTTP/HTTPS]
        H[Automated Job<br/>Hourly Trigger]
    end
    
    C --> B
    B --> A
    
    A --> D
    A --> E
    A --> F
    
    G --> A
    H --> A
    
    style Production fill:#c8e6c9
    style External fill:#ffe0b2
    style Access fill:#bbdefb
```

### Deployment Checklist

- [ ] WildFly application server running
- [ ] MariaDB container started (docker-compose)
- [ ] Database schema initialized (sql/init/init.sql)
- [ ] Properties files configured:
  - [ ] db.properties (database connection)
  - [ ] email.properties (SMTP settings)
  - [ ] data.properties (application settings)
- [ ] Network connectivity to external APIs:
  - [ ] NCloud API (ncloud.tc.edu.tw)
  - [ ] Account Service (臺中市教育服務網)
  - [ ] Aruba Controllers (120.109.255.241/242)
- [ ] WAR file deployed to WildFly
- [ ] AutoUpdateJob started automatically
- [ ] Logs monitored for errors

---

## Troubleshooting Guide

### Common Issues & Solutions

| Issue | Symptoms | Solution |
|-------|----------|----------|
| **No data displayed** | HomePage shows empty lists | 1. Check database connection<br/>2. Verify netflow data exists<br/>3. Check date filters (8-month) |
| **NCloud API failures** | "Empty response" warnings | 1. Verify network connectivity<br/>2. Check API endpoint URLs<br/>3. Review time window (60s vs 5min) |
| **Aruba login failures** | "Authentication failed" errors | 1. Verify credentials<br/>2. Check token expiry<br/>3. Confirm controller IPs reachable |
| **Emails not sent** | No email received | 1. Check SMTP configuration<br/>2. Verify recipient address<br/>3. Check email service logs |
| **AutoUpdate not running** | No periodic updates | 1. Check WildFly deployment<br/>2. Verify service started in logs<br/>3. Restart via web interface |
| **MAC not blacklisted** | Device still has access | 1. Verify both controllers updated<br/>2. Check blacklist status in DB<br/>3. Manually retry add operation |

---

## Future Enhancements

### Planned Features

1. **Advanced Analytics Dashboard**
   - Real-time statistics
   - Trend analysis
   - Violation patterns

2. **Multi-Tenant Support**
   - School/department isolation
   - Role-based access control
   - Custom notification rules

3. **Machine Learning Integration**
   - Anomaly detection
   - False positive reduction
   - Predictive blocking

4. **Enhanced Reporting**
   - Scheduled PDF reports
   - Excel export functionality
   - Custom date range queries

5. **Mobile App**
   - iOS/Android clients
   - Push notifications
   - Remote management

---


**Document Version:** 1.0  
**Last Updated:** October 11, 2025  
**Maintained By:** RoamFilter Development Team

---

## Quick Reference

### Emergency Procedures

**Stop Automated Updates:**
1. Access HomePage
2. Click "Restart AutoUpdate Service" (will stop)
3. Do not manually execute

**Clear All Blacklists:**
1. Access HomePage
2. Click "Purge Blacklist" button
3. Confirm action

**Manually Add Specific MAC:**
1. Access HomePage
2. Scroll to WLAN User Data section
3. Click "Add MACs to Blacklist"

**Remove Specific MAC:**
1. Access HomePage
2. Find "Clean MAC" input field
3. Enter MAC address (XX:XX:XX:XX:XX:XX)
4. Click "Remove" button

---

*End of Workflow Chart Document*

