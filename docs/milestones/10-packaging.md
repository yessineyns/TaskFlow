# Milestone 10: Docker packaging and polish

## What was implemented

| File | What it does |
| --- | --- |
| `backend/Dockerfile` | Two stages. Maven builds the jar on a JDK image (dependencies cached in their own layer). Then the jar is split into Spring Boot layers and run on a small JRE Alpine image as a non-root user, with a health check on `/actuator/health/readiness`. |
| `frontend/Dockerfile` | Two stages. Node builds the production bundle, then nginx serves it. |
| `frontend/nginx.conf` | Serves the Angular app with a fallback to `index.html` for app routes. Forwards `/api`, `/actuator/health`, Swagger UI and API docs to the backend. Caches hashed files for a year and never caches `index.html`. Turns on gzip and adds basic security headers. |
| `docker-compose.yml` | The whole stack: `db`, `backend`, `frontend`. Each service waits for the previous one to be healthy. `docker compose up -d db` still starts only the database for local development. |
| `.env.example` | Every setting in one place, with working demo values: port, profiles, JWT secret, first Admin. |
| `DemoDataSeeder` (`demo` profile) | On first start, creates a Manager, three Employees, two projects and 16 tasks covering every status and priority, with some overdue and some done this week. Due dates are relative to today, so the demo always looks current. It does nothing if the data already exists. |
| `application-demo.yml` | Keeps Swagger UI on in the demo, even together with `prod`. |
| CI `docker` job | Builds both images, starts the full stack, waits for it to be healthy, then through nginx: checks health, opens an app route, signs in as the demo Manager and lists projects. |
| `README.md` | Rewritten: one-command start, demo accounts, features, screenshots, architecture, decisions, tests, configuration. |
| `docs/screenshots/` | Screenshots taken from the running Compose stack. |

The `AdminSeeder` now runs first (`@Order(1)`) and the demo seeder second.

## Why it was built this way

- **Multi-stage builds** keep compilers and `node_modules` out of the final images. Only a JRE plus the app, or nginx plus static files, ships.
- **Dependencies are cached in their own layer.** Changing Java code does not download Maven dependencies again, and changing Angular code does not run `npm ci` again.
- **Spring Boot layered jar.** Libraries, the loader and the application are separate image layers, so a code change only replaces the small application layer.
- **Non-root user and health checks.** Running as root inside a container is a needless risk. The health checks let Compose start the frontend only once the API is really ready, which avoids errors in the first seconds.
- **nginx in front, one origin.** The browser only sees `localhost:8088`. There is no CORS to configure, the backend is not exposed to the host, and nginx handles caching and compression better than the app server would.
- **Demo data in code, behind a profile, not in a migration.** Flyway migrations run in every environment, and sample users must never reach a real installation. A Spring profile makes the demo opt-in, and running it twice is safe.
- **No secrets in the repository.** `.env` is git-ignored, and the backend refuses to start without a JWT secret of at least 32 bytes. `.env.example` has demo values clearly marked for replacement.
- **`prod,demo` by default in Compose** gives a portfolio visitor a working app with data in one command. `prod` alone gives a clean install.

## Tests added

| Test | Kind | What it proves |
| --- | --- | --- |
| `DemoDataSeederIT` | Integration, 2 tests | With the `demo` profile on a real PostgreSQL: the Manager and Employees exist with the documented password, 2 projects and 16 tasks are created, all three statuses appear, Done tasks have a completion time, and running the seeder again changes nothing |
| CI `docker` job | End to end | Images build from a clean checkout, the stack becomes healthy, and login plus an API call work through nginx |

Totals: backend 84 unit and web tests plus 46 integration tests; frontend 107 tests. All passing.

**Fresh-clone check.** I cloned the branch into an empty folder, copied `.env.example` to `.env`, and started the stack with Docker Compose. All three containers became healthy. Then, in a headless browser on http://localhost:8088, I signed in as Olivia (dashboard with numbers, two projects, a board with 5/2/3 cards), reloaded a deep link (`/projects/1`, served by the nginx fallback), signed in as the Admin (user table with 5 users), and opened Swagger UI through nginx. No console errors. The README screenshots come from that run.

One note on that check: the sandbox I work in only reaches the internet through a proxy, so for this local run I built the images with the proxy settings injected (the Dockerfiles themselves are unchanged). The CI `docker` job builds them exactly as committed.

## How to test it (Windows PowerShell)

Stop anything running from earlier milestones (**Ctrl+C** in the backend and frontend windows), then:

```powershell
git fetch
git checkout milestone/10-packaging

docker compose down              # stops the old database container; your data volume is kept
Copy-Item .env.example .env      # or add the new lines from .env.example to your existing .env
docker compose up --build
```

The first build downloads Maven and npm dependencies and takes a few minutes. When the log shows the frontend as started:

1. Open http://localhost:8088. (Port 8088, so Oracle on 8080 does not matter. To use another port, change `APP_PORT` in `.env`.)
2. Sign in as `olivia@demo.taskflow` / `Demo12345`. The dashboard shows her numbers and project statistics.
3. Open **Projects > Website relaunch** and drag a card on the board.
4. Press **F5** on that project page. It reloads fine, because nginx sends app routes to Angular.
5. Sign out, then sign in as `eve@demo.taskflow` / `Demo12345` and check that cards she does not own are locked.
6. Sign in as `admin@taskflow.local` / `Admin12345` and open **Users**.
7. Open http://localhost:8088/swagger-ui.html: the API docs, served through nginx.
8. In another PowerShell window, run `docker compose ps`. All three containers show `healthy`.
9. When done: **Ctrl+C**, then `docker compose down` (add `-v` to delete the demo data as well).

Your earlier local data lives in the same `pgdata` volume. If it already contains users from earlier milestones, the demo users are still added, because the seeder only checks for `olivia@demo.taskflow`. For a completely fresh start, run `docker compose down -v` first.
