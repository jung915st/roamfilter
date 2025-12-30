# Agent Instructions (Java + Apache Wicket)

## Goal
Make minimal, reviewable changes. Prefer small commits that keep behavior stable unless explicitly asked.

## Project Overview
- UI framework: Apache Wicket
- Build tool: Maven
- App server: Embedded Jetty via Maven plugin (or container deployment)
- Tests: JUnit 5 + Mockito
- Code style: Google Java Format (or checkstyle plugin)

## Local Setup
1. Ensure Java 17 is installed.
2. Run:
   - `mvn -q -DskipTests=false test`

## Run the App
## - Dev run (embedded):
##  - `mvn jetty:run`
## - Default URL:
##  - `http://localhost:8080/`

## If `jetty:run` is not configured, search `pom.xml` for `jetty-maven-plugin` and use the configured goal.

## Testing
## - Unit tests:
##  - `mvn test`
## - Integration tests (if present):
##  - `mvn verify`

When adding UI behavior, prefer **WicketTester** for component/page tests.

## Wicket Conventions
- Components must have stable `wicket:id` matching markup.
- Keep markup changes in `.html` paired with corresponding `.java`.
- Avoid heavyweight logic in Pages/Panels:
  - Prefer service layer (Spring or plain Java) and inject into components.
- Use Models properly:
  - Avoid reading mutable state directly; use `IModel<T>` and detach when needed.
- Ensure components added in Java exist in markup; missing IDs should fail fast.

## Logging & Errors
- Use SLF4J; do not use `System.out`.
- Prefer `error(...)` / feedback panels for user-facing errors.

## Code Quality Rules
- No new unchecked warnings.
- No reflection hacks.
- No broad exception swallowing.

## Deliverables
For any change, provide:
1. Summary of edits
2. Commands to verify (tests/run)
3. Notes on backward compatibility / migration (if any)

## Scope Guardrails
- Do not upgrade Wicket/Maven/Java versions unless asked.
- Do not reorganize packages or rename many classes unless requested.
