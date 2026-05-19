# Enhancing Efficiency and UI Experience for RoamFilter

This plan addresses the goals from your requests:
1. Running the core data collection and update routine in a stable, scheduled manner (keeping both internal Java scheduler and providing a Wicket API endpoint for `crontab`).
2. Enhancing the web application's efficiency and providing a modern, sleek dark/light mode UI with vibrant accents (glassmorphism style).
3. Utilizing a local MongoDB Docker container to cache the last query data, ensuring `HomePage` renders instantly statically without page and data reloads.

## User Review Required

> [!IMPORTANT]
> **Data Decoupling & MongoDB Cache:** To achieve the instant static page load, we will introduce a local MongoDB container. `HomePage.java` will be modified to *only* read the last query data from MongoDB upon rendering. The heavy lifting (NCloud API calls, Aruba blacklist updates, MySQL insertions) will be handled exclusively by the background scheduler (internal or external).
> Please confirm if adding the MongoDB dependency (`mongodb-driver-sync`) and updating `docker-compose.yml` is acceptable.

## Open Questions

1. Are there any specific MongoDB versions or authentication settings you prefer for the Docker container, or should we proceed with a standard `mongo:latest` setup without auth for local development?

## Proposed Changes

---

### Backend: Schedulers and MongoDB Caching

We will keep the internal Java scheduler as a fallback while adding the crontab-triggered API endpoint. We will also introduce MongoDB to cache the last query data.

#### [MODIFY] `pom.xml`
- Add MongoDB Java driver dependency (`org.mongodb:mongodb-driver-sync`).

#### [MODIFY] `docker-compose.yml`
- Add a new `mongodb` service block to run the local MongoDB container on a standard port (27017).

#### [NEW] `src/main/java/com/mycom/api/CronUpdateResource.java`
- Create a Wicket `AbstractResource` mounted at `/api/cron/update`.
- When accessed via `curl http://localhost:8080/api/cron/update`, it will call the update logic and return a JSON status.

#### [MODIFY] `src/main/java/com/mycom/WicketApplication.java`
- Mount the new `CronUpdateResource` to `/api/cron/update`.
- Ensure the internal Java scheduler remains active as a fallback.

#### [NEW] `src/main/java/com/mycom/service/MongoCacheService.java`
- Create a service to handle connecting to the local MongoDB container and managing a collection (e.g., `last_query_data`).
- Provide methods to save and retrieve the latest collected data for instant UI rendering.

#### [MODIFY] `src/main/java/com/mycom/job/AutoUpdateJob.java`
- Update the background job to not only write to MySQL and Aruba but also serialize the latest collected data and save it to the MongoDB cache via `MongoCacheService`.

#### [MODIFY] `src/main/java/com/mycom/HomePage.java`
- **Efficiency Fix:** Remove the synchronous API calls and data processing from the constructor.
- Instead, read the cached data directly from `MongoCacheService` to render the initial static home page instantly without reloading data.

---

### Frontend: Premium Glassmorphism UI Revamp

Applying modern web design principles (rich aesthetics, sleek dark/light mode with vibrant accents, glassmorphism) to `HomePage.html` and `main.css`.

#### [MODIFY] `src/main/webapp/css/main.css`
- Implement a sleek Dark/Light mode utilizing CSS variables.
- Add vibrant accent colors (e.g., neon purples/blues or vibrant greens for statuses).
- Apply **glassmorphism** effects (backdrop-filter blur, semi-transparent backgrounds, subtle borders) to panels and data tables.
- Add smooth transitions, hover effects, and micro-animations for a highly interactive and premium feel.
- Improve typography using Google Fonts (Inter or Outfit).

#### [MODIFY] `src/main/java/com/mycom/HomePage.html`
- Restructure the HTML to utilize the new CSS classes and layout.
- Enhance the tab navigation with animated underlines and active states.
- Reformat the data lists into visually appealing, responsive glass cards.
- Add vibrant status badges for "Success/Failure" messages.

#### [MODIFY] `src/main/java/com/mycom/BasePage.html`
- Update the `<head>` section to include the new Google Fonts and ensure mobile viewport responsiveness is optimized.

## Verification Plan

### Automated Tests
- Run `mvn clean test` to ensure existing JUnit tests pass.
- Verify `HomePage` component hierarchy remains stable despite markup changes.

### Manual Verification
- Run `docker-compose up -d` to start the local MySQL and MongoDB containers.
- Start the server using `mvn jetty:run`.
- Open `http://localhost:8080/` to verify the new glassmorphism UI loads instantly from MongoDB (or gracefully shows empty state if no data yet).
- Execute `curl -X POST http://localhost:8080/api/cron/update` to trigger the backend job and ensure both MySQL and MongoDB are updated correctly without requiring a page reload to start the task.
