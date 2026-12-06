# TaskFlow

A full-stack task management platform, similar to a simplified Jira: projects, members, tasks with priorities and deadlines, a Kanban board, a dashboard, and role-based access (Admin, Manager, Employee).

| Layer | Technology |
| --- | --- |
| Backend | Java 21, Spring Boot 4, Spring Data JPA, Spring Security + JWT |
| Database | PostgreSQL 17, Flyway migrations |
| Frontend | Angular 22, TypeScript, Angular Material |
| Tests | JUnit 5, Mockito, Testcontainers, Vitest |
| Packaging | Docker, Docker Compose, GitHub Actions |

## Repository layout

```
taskflow/
├── backend/              Spring Boot REST API (Maven)
├── frontend/             Angular single-page app
├── docker-compose.yml    PostgreSQL (backend and frontend containers come later)
└── .github/workflows/    CI: build and test both apps
```

## Prerequisites

- Java 21
- Node.js 22 or newer
- Docker (for PostgreSQL and for the integration tests)

## Run locally

```bash
# 1. Start PostgreSQL
cp .env.example .env
docker compose up -d db

# 2. Start the backend on http://localhost:8080
cd backend
./mvnw spring-boot:run

# 3. Start the frontend on http://localhost:4200 (proxies /api and /actuator to the backend)
cd frontend
npm install
npm start
```

Useful URLs once running:

- App: http://localhost:4200
- Health: http://localhost:8080/actuator/health
- Swagger UI: http://localhost:8080/swagger-ui.html

## Tests

```bash
cd backend && ./mvnw verify          # unit tests (*Test) + integration tests (*IT) on a real PostgreSQL via Testcontainers
cd frontend && npm run test:ci       # Angular unit tests (Vitest)
```

## Configuration

The backend reads its settings from environment variables, with local defaults for development:

| Variable | Default | Purpose |
| --- | --- | --- |
| `DB_URL` | `jdbc:postgresql://localhost:5432/taskflow` | JDBC URL |
| `DB_USERNAME` | `taskflow` | Database user |
| `DB_PASSWORD` | `taskflow` | Database password |
| `SERVER_PORT` | `8080` | HTTP port |
| `SPRING_PROFILES_ACTIVE` | `dev` | `dev`, `test` or `prod` |
| `JWT_SECRET` | dev-only value in `dev` | HS256 signing key, at least 32 bytes. Required outside `dev` |
| `JWT_EXPIRATION` | `60m` | Access token lifetime |
| `ADMIN_EMAIL` / `ADMIN_PASSWORD` | `admin@taskflow.local` / `Admin12345` in `dev` | First Admin, created at startup if missing |

## Roadmap

- [x] Milestone 0: project setup
- [x] Milestone 1: authentication (register, login, JWT)
- [x] Milestone 2: user management
- [x] Milestone 3: projects and members
- [x] Milestone 4: tasks, filtering and pagination
- [x] Milestone 5: dashboard API
- [x] Milestone 6: frontend foundation and auth
- [ ] Milestone 7: projects and tasks UI
- [ ] Milestone 8: Kanban board
- [ ] Milestone 9: dashboard and admin UI
- [ ] Milestone 10: Docker packaging and polish
