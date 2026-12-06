# Milestone 0: Project setup

## What was implemented

| Area | Result |
| --- | --- |
| Backend skeleton | Spring Boot 4.2 on Java 21, Maven wrapper, starters for Web MVC, Data JPA, Validation, Actuator, Flyway and springdoc |
| Configuration | `application.yml` plus `dev`, `test` and `prod` profiles. Every connection setting comes from an environment variable with a local default |
| Database | PostgreSQL 17 in Docker Compose with a health check and a named volume. Flyway baseline migration `V1__baseline.sql` |
| API docs | Swagger UI at `/swagger-ui.html` and the OpenAPI document at `/v3/api-docs`, both disabled in `prod` |
| Backend tests | `ApplicationSmokeIT` starts the whole app against a real PostgreSQL (Testcontainers) and checks health, Flyway and API docs |
| Frontend skeleton | Angular 22 with standalone components, routing, SCSS, HttpClient, and a dev proxy for `/api` and `/actuator` |
| Frontend proof of wiring | The home page calls the backend health endpoint and shows UP or DOWN. `HealthService` and `App` have unit tests (Vitest) |
| CI | GitHub Actions runs `./mvnw verify` for the backend and tests plus a production build for the frontend on every push to `main` and every pull request |

## Why it was built this way

- **Flyway from day one, `ddl-auto=validate`.** The schema is code-reviewed SQL with a history table, not whatever Hibernate guesses. Hibernate only checks that entities match.
- **`open-in-view: false`.** Spring Boot keeps a database session open during view rendering by default, which hides lazy-loading bugs. Turning it off forces services to load what controllers need.
- **Testcontainers instead of H2.** Tests run on the same PostgreSQL version as production, so SQL, constraints and migrations are tested for real. `@ServiceConnection` wires the container with no manual URLs.
- **Unit and integration tests split by name.** `*Test` runs with `mvn test` (fast, no Docker). `*IT` runs with `mvn verify` (Failsafe plugin). Mockito is loaded as a Java agent so newer JDKs do not warn.
- **Relative URLs plus a proxy on the frontend.** The Angular app calls `/api/...` with no hard-coded host. In development the dev server forwards to `localhost:8080`; in Docker (Milestone 10) nginx will do the same, so no CORS setup is needed in production.
- **Compose holds only PostgreSQL for now.** Developers run the backend and frontend from their IDE for fast reloads. Full containers come in Milestone 10 as planned.

## Defaults chosen (change any of them)

- **Java 21 (LTS)**, because it is what most CI images and JDK installs ship today. Moving to Java 25 is a one-line change in `pom.xml` and `ci.yml`.
- **Any project member can create tasks.**
- **Inviting a member means adding a registered user by email**, with no email sent.

## How to test it

```bash
# Start PostgreSQL
cp .env.example .env
docker compose up -d db

# Backend: all tests, then run it
cd backend
./mvnw verify                 # expect: Tests run: 3, Failures: 0 and BUILD SUCCESS
./mvnw spring-boot:run
```

With the backend running:

1. Open http://localhost:8080/actuator/health and expect `{"status":"UP",...}`.
2. Open http://localhost:8080/swagger-ui.html and expect the empty "TaskFlow API" page.
3. Check the migration: `docker exec taskflow-db psql -U taskflow -c "select version, description, success from flyway_schema_history"` shows version 1, baseline, `t`.

Frontend, in a second terminal:

```bash
cd frontend
npm install
npm run test:ci               # expect: 2 test files, 4 tests passed
npm start
```

4. Open http://localhost:4200 and expect "Backend: UP" in green.
5. Stop the backend and reload: expect "Backend: DOWN" in red.
