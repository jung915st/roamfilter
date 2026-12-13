# RoamFilter

RoamFilter is a Java / Apache Wicket web application for tracking campus Eduroam / WLAN IPS security alerts, correlating source users and MAC addresses across Netflow and NCloud logs, synchronizing MAC blacklists to HP Aruba wireless controllers, and sending incident notifications.

## Architecture Overview

```mermaid
flowchart LR
    NetflowDB["Upstream Netflow MySQL\n(lk_ip4_in)"] --> AutoUpdateJob["AutoUpdateJob\n(Hourly / Cron API)"]
    AutoUpdateJob --> NCloudAPI["NCloud Events API\n(2-Step IPS -> VDOM Lookup)"]
    NCloudAPI --> UserLookup["User Directory API"]
    AutoUpdateJob --> MariaDB["Local MariaDB\n(wlanUserData)"]
    AutoUpdateJob --> MongoCache["MongoDB Cache\n(roamfilter_cache)"]
    AutoUpdateJob --> Aruba["HP Aruba Controllers\n(MAC Blacklist API)"]
    AutoUpdateJob --> SMTP["SMTP Email Notifications"]
    MongoCache --> HomePage["Wicket HomePage\n(/home)"]
    MariaDB --> HomePage
```

### Key Features
- **Automated Hourly Pipeline (`AutoUpdateJob`)**: Queries recent `[IPS]` records from the upstream Netflow MySQL database (`lk_ip4_in`), runs two-step NCloud lookups (IPS source IP -> destination IP -> VDOM WLAN user & MAC address), stores merged user incidents in local MariaDB (`wlanUserData`), syncs active MAC addresses to Aruba wireless controllers, and sends automated email alerts.
- **External Cron Trigger API**: Mounted at `GET /api/cron/update` (`CronUpdateResource`) so `crontab` + `curl` can trigger background refreshes safely alongside the internal hourly scheduler.
- **MongoDB Page Caching**: Serializes the latest processed snapshot (`HomePageCacheData`) into MongoDB (`roamfilter_cache.last_query_data`) so `HomePage` renders immediately without blocking on live NCloud API calls.
- **Monthly Blacklist Cleanup**: Automatically purges expired (>30 days) blacklist records once per month, records cleanup history in MongoDB (`monthly_removals`), and re-syncs active entries to Aruba controllers.
- **Resilient Status Banners**: Surfaces server-side NCloud API unavailability (e.g., expired License MA) and brief MySQL/MariaDB connection diagnostics directly on `HomePage` without wiping cached data.
- **Modern Wicket UI**: AJAX tab views (*WLAN User Data*, *NCloud CSV Data*, *No-Data Alerts*, *Netflow Data*), manual MAC add/remove/purge controls, and glassmorphism light/dark theme styling.

## Tech Stack

| Layer | Technology |
| --- | --- |
| Language / Build | Java 11+ (tested on JDK 11/17), Apache Maven (WAR packaging) |
| Web Framework | Apache Wicket 9 (`wicket-core`, `wicket-extensions`, `wicketstuff-annotation`) |
| App Servers | WildFly (Docker deployment) / Embedded Jetty (`mvn jetty:run` for local dev) |
| Databases | Upstream MySQL (`lk_ip4_in`), Local MariaDB 10.6 (`wlanUserData`), MongoDB (`roamfilter_cache`) |
| Testing | JUnit 5 (`junit-jupiter`) |

## Project Structure

```text
roamfilter/
├── README.md
├── .gitignore
└── RoamFilter/
    ├── pom.xml
    ├── docker-compose.yml
    ├── .env.example
    ├── sql/init/init.sql                  # Local MariaDB schema initialization
    └── src/
        ├── main/
        │   ├── java/com/mycom/
        │   │   ├── WicketApplication.java # Wicket app config, CSP, scheduler, /api/cron/update
        │   │   ├── HomePage.java/.html    # Main dashboard & AJAX controls
        │   │   ├── DataPage.java/.html    # Secondary data view
        │   │   ├── NCloudApiTestPage.*    # NCloud API data type diagnostic page
        │   │   ├── api/                   # CronUpdateResource (/api/cron/update)
        │   │   ├── controllers/           # WlanController (Aruba blacklist orchestration)
        │   │   ├── dao/                   # WlanUserDataDao (local MariaDB)
        │   │   ├── jobs/                  # AutoUpdateJob (hourly sync & monthly cleanup)
        │   │   ├── process/               # DataHandler, CsvModel, RoamDataModel, wlanUserData
        │   │   ├── services/              # ApiRequestHandler, ArubaApiService, DaoManager,
        │   │   │                          # EmailService, MongoCacheService, wlanUserDataHandler
        │   │   └── utils/                 # csvParser, DbErrorSummary, EmailConfig, eduoid
        │   ├── resources/
        │   │   ├── db.properties          # Template using ${ENV_VAR:default} placeholders
        │   │   ├── email.properties       # SMTP configuration
        │   │   └── email-templates/       # HTML incident report template
        │   └── webapp/css/main.css        # Glassmorphism light/dark stylesheet
        └── test/java/com/mycom/           # JUnit 5 unit tests
```

## Configuration & Secrets

All credentials are externalized and must **not** be committed to Git.

### 1. Environment Variables
Copy `RoamFilter/.env.example` to `RoamFilter/.env` and fill in real values:

| Variable | Purpose |
| --- | --- |
| `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD` | Local MariaDB (`wlanUserData`) connection |
| `MARIADB_ROOT_PASSWORD` | MariaDB container root password |
| `NETFLOW_DB_URL`, `NETFLOW_DB_USER`, `NETFLOW_DB_PASSWORD` | Upstream Netflow MySQL connection (fills the placeholders in `db.properties`) |
| `MONGO_URL` | MongoDB connection URI (defaults to `mongodb://localhost:27017`; Docker uses `mongodb://mongodb:27017`) |
| `ARUBA_API_USERNAME`, `ARUBA_API_PASSWORD` | HP Aruba controller API credentials |
| `USER_API_URL`, `USER_API_USERNAME`, `USER_API_PASSWORD` | Campus user directory lookup API (Basic Auth) |

### 2. External Host Properties (`/opt/settings/`)
When deployed in WildFly/Docker (`docker-compose.yml` mounts `${PWD}/settings:/opt/settings`):
- `/opt/settings/db.properties`: Upstream Netflow MySQL connection (`usejndi`, `connectionstring`, `dbusername`, `dbpassword`) and local MariaDB settings.
- `/opt/settings/email.properties`: SMTP host, port, auth, TLS, and sender address.

## Build, Test & Run

### Run Unit Tests
```bash
mvn -f RoamFilter/pom.xml -Dtest=DbErrorSummaryTest test
```

### Build WAR Artifact
```bash
mvn -f RoamFilter/pom.xml clean package -DskipTests
```
The WAR is generated at `RoamFilter/target/RoamFilter-<version>.war`.

### Local Development (Embedded Jetty)
```bash
cd RoamFilter
docker-compose up -d mariadb mongodb
mvn jetty:run
```
Open `http://localhost:8080/` (or `http://localhost:8080/home`).

### Docker Deployment (WildFly + MariaDB + MongoDB)
```bash
cd RoamFilter
cp .env.example .env
# Edit .env and place db.properties / email.properties in ./settings/
# Copy the built WAR into ./war/
docker-compose up -d
```
WildFly serves the application on port `8081` (`http://<host>:8081/`).

### Triggering Updates via Crontab
To trigger background synchronization from an external cron job:
```bash
0 * * * * curl -fsS http://localhost:8081/RoamFilter-0.7.5/api/cron/update >/dev/null
```
(Adjust the context path to match your deployed WAR name.)
