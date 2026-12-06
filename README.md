# TaskFlow

A full-stack task management platform, like a simplified Jira. People work in projects, projects hold tasks with priorities and deadlines, tasks move across a Kanban board, and a dashboard shows how things are going. Three roles (Admin, Manager, Employee) decide who may do what.

![Kanban board](docs/screenshots/board.png)

## Try it in one command

You need Docker. Then:

```bash
git clone https://github.com/yessineyns/TaskFlow.git
cd TaskFlow
cp .env.example .env          # Windows PowerShell: Copy-Item .env.example .env
docker compose up --build
```

Open **http://localhost:8088** (change `APP_PORT` in `.env` if that port is taken). The first build takes a few minutes. After that, startup takes about 30 seconds.

The `demo` profile (on by default in `.env.example`) fills the database with two projects and 16 tasks:

| Account | Password | Role | What to try |
| --- | --- | --- | --- |
| `olivia@demo.taskflow` | `Demo12345` | Manager | Owns both projects: create tasks, assign, manage members, drag cards |
| `eve@demo.taskflow` | `Demo12345` | Employee | Can move her own tasks; others are read-only for her |
| `bob@demo.taskflow`, `sara@demo.taskflow` | `Demo12345` | Employee | More team members with assigned work |
| `admin@taskflow.local` | `Admin12345` | Admin | Sees everything, manages users and roles |

Swagger UI is at http://localhost:8088/swagger-ui.html while the demo profile is on. Stop with `Ctrl+C`, and run `docker compose down -v` to also delete the data.

## Features

- **Accounts:** registration and login with JWT. New users start as Employee, and an Admin can promote them.
- **Roles:** Admins manage users and see every project. Managers create projects. Employees work on tasks.
- **Projects:** create, edit and delete. Invite registered users by email and remove members. Outsiders cannot even see that a project exists.
- **Tasks:** title, description, priority (Low to Critical), due date, assignee, status. Search, filter (status, priority, assignee, due range, overdue), sort and paginate.
- **Kanban board:** To Do, In Progress and Done columns with drag and drop. A card moves instantly and goes back if the server refuses. Optimistic locking stops two people from overwriting each other's moves.
- **Dashboard:** my open, overdue and due-this-week tasks, platform totals for Admins, and per-project statistics: status split, priorities, completion rate and member workload.
- **Admin:** a user table with search and filters, role changes, and enabling or disabling accounts.

| Dashboard | Task list and filters |
| --- | --- |
| ![Dashboard](docs/screenshots/dashboard.png) | ![Task list](docs/screenshots/task-list.png) |
| **Task form** | **User management** |
| ![Task form](docs/screenshots/task-form.png) | ![Users](docs/screenshots/admin-users.png) |

## Tech stack

| Layer | Technology |
| --- | --- |
| Backend | Java 21, Spring Boot 4, Spring Data JPA, Spring Security (OAuth2 resource server, HS256 JWT), Bean Validation, springdoc OpenAPI |
| Database | PostgreSQL 17, Flyway migrations |
| Frontend | Angular 22 (standalone components, signals, `rxResource`), TypeScript, Angular Material and CDK |
| Tests | JUnit 5, Mockito, Spring MockMvc, Testcontainers, Vitest |
| Packaging | Multi-stage Dockerfiles, nginx, Docker Compose, GitHub Actions |

## Architecture

```
Browser ──► nginx (frontend container, port 8088)
              ├── /            Angular app (static files, SPA fallback)
              └── /api/...  ──► Spring Boot (backend container) ──► PostgreSQL (db container)
```

nginx serves the app and forwards API calls, so the browser talks to a single origin and no CORS setup is needed. The backend is one layered Spring Boot application organized by feature (`auth`, `user`, `project`, `task`, `dashboard`). Each feature has its controller, service, repository, entities and DTOs, and only DTOs cross the controller boundary.

Some design decisions:

- **Two-layer authorization.** The global role decides which endpoints a user may call (`@PreAuthorize`). Small policy classes (`ProjectAccessPolicy`, `TaskAccessPolicy`) decide which projects and tasks they may touch. Outsiders get 404, not 403, so existence is not revealed.
- **Errors are RFC 7807 `ProblemDetail`** everywhere, including validation (with a field list), 401, 403, 404 and 409.
- **Optimistic locking.** Tasks carry a `version`, and a stale update gets a 409 instead of silently overwriting someone else's change.
- **Filtering with JPA Specifications.** Each optional filter is one small `Specification`, combined only when present. Sort fields are whitelisted.
- **Statistics are computed in SQL** (grouped `COUNT`/`SUM` queries), never by loading tasks into memory.
- **No N+1 queries:** entity graphs on lists, and grouped member counts.

Each milestone has a write-up of what was built, why, and how to test it in [`docs/milestones`](docs/milestones).

## Repository layout

```
taskflow/
├── backend/              Spring Boot REST API (Maven), Dockerfile
├── frontend/             Angular app, Dockerfile, nginx.conf
├── docs/milestones/      What / why / how to test, per milestone
├── docker-compose.yml    db + backend + frontend
└── .github/workflows/    CI: backend tests, frontend tests, Docker stack smoke test
```

## Local development

Run the apps outside Docker for fast reloads. You need Java 21, Node.js 22+ and Docker (for PostgreSQL and the integration tests).

```bash
cp .env.example .env
docker compose up -d db            # only the database

cd backend
./mvnw spring-boot:run             # http://localhost:8080, dev profile (Windows: .\mvnw.cmd spring-boot:run)

cd frontend
npm install
npm start                          # http://localhost:4200, proxies /api to the backend
```

The `dev` profile signs tokens with a local key and creates `admin@taskflow.local` / `Admin12345`. Swagger UI: http://localhost:8080/swagger-ui.html.

## Tests

```bash
cd backend && ./mvnw verify         # 84 unit and web tests + 46 integration tests on real PostgreSQL (Testcontainers)
cd frontend && npm run test:ci      # 107 Vitest tests
```

CI runs both suites on every push and pull request. It also builds both Docker images, starts the full Compose stack, and signs in through nginx.

## Configuration

All settings come from environment variables (see `.env.example`):

| Variable | Default | Purpose |
| --- | --- | --- |
| `APP_PORT` | `8088` | Host port of the app (Compose) |
| `SPRING_PROFILES_ACTIVE` | `prod,demo` in Compose, `dev` otherwise | `prod`: Swagger off, nothing defaulted. `demo`: sample data, Swagger on |
| `DB_NAME` / `DB_USERNAME` / `DB_PASSWORD` | `taskflow` | PostgreSQL database and credentials |
| `DB_URL` | built by Compose | JDBC URL (when running the jar yourself) |
| `JWT_SECRET` | none, required | HS256 signing key, at least 32 bytes. Generate one: `openssl rand -base64 48` |
| `JWT_EXPIRATION` | `60m` | Access token lifetime |
| `ADMIN_EMAIL` / `ADMIN_PASSWORD` | from `.env` | First Admin, created at startup if missing |

For a real deployment, set your own `JWT_SECRET` and `ADMIN_PASSWORD`, use `SPRING_PROFILES_ACTIVE=prod`, and put HTTPS in front of the frontend container.

## Roadmap

All planned milestones are done:

- [x] Milestone 0: project setup
- [x] Milestone 1: authentication (register, login, JWT)
- [x] Milestone 2: user management
- [x] Milestone 3: projects and members
- [x] Milestone 4: tasks, filtering and pagination
- [x] Milestone 5: dashboard API
- [x] Milestone 6: frontend foundation and auth
- [x] Milestone 7: projects and tasks UI
- [x] Milestone 8: Kanban board
- [x] Milestone 9: dashboard and admin UI
- [x] Milestone 10: Docker packaging and polish

Possible next steps: refresh tokens, comments and attachments on tasks, email notifications, and real-time board updates over WebSockets.
