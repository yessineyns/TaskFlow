# Milestone 1: Authentication

## What was implemented

| Area | Result |
| --- | --- |
| Database | Migration `V2__create_users.sql`: `users` table with a unique, lower-case email, a role check constraint and audit timestamps |
| Domain | `User` entity, `Role` enum (ADMIN, MANAGER, EMPLOYEE), `UserRepository`, shared `BaseEntity` with automatic `created_at` / `updated_at` |
| Endpoints | `POST /api/v1/auth/register`, `POST /api/v1/auth/login`, `GET /api/v1/auth/me` |
| Tokens | `JwtService` issues HS256 tokens with `sub` (user id), `email`, `role`, `iss`, `iat`, `exp` (60 minutes) |
| Security | Stateless `SecurityFilterChain`: register, login, health and API docs are public, everything else needs a Bearer token. The `role` claim becomes a `ROLE_*` authority, and method security (`@PreAuthorize`) is enabled for the next milestones |
| Errors | `GlobalExceptionHandler` returns RFC 7807 Problem Details for every error, including 401 and 403 from the security layer and Spring's own errors such as malformed JSON |
| First Admin | `AdminSeeder` creates an Admin from `ADMIN_EMAIL` / `ADMIN_PASSWORD` at startup if it does not exist |
| API docs | Swagger UI now has an **Authorize** button for pasting a token |

## Why it was built this way

- **Spring Security's resource server instead of a hand-written JWT filter.** Signature, expiry and issuer checks are done by Spring's Nimbus integration. Most JWT bugs live in custom parsing code, so the project has none. `JwtConfig` wires one secret key into both the encoder and the decoder.
- **Login goes through `AuthenticationManager`.** It reuses Spring's BCrypt comparison and disabled-account check instead of re-implementing them. `UserAccountDetailsService` is only used at login. Every later request is authenticated from the token alone, with no database call.
- **Registration never accepts a role.** `RegisterRequest` has no role field, so a client sending `"role": "ADMIN"` still gets an Employee. That is why the first Admin is seeded from configuration.
- **One message for every login failure.** A wrong password and an unknown email both return "Invalid email or password", so nobody can probe which emails have accounts.
- **Emails are normalized** (trimmed, lower case) in one place, `User.normalizeEmail`, and the database enforces it with a check constraint.
- **BCrypt cost 12, passwords 8 to 72 characters with a letter and a digit.** 72 bytes is BCrypt's input limit, so longer passwords are rejected instead of silently cut.
- **Security errors use the same format as the rest of the API.** The entry point and access-denied handler hand the exception to Spring MVC's resolver, so `GlobalExceptionHandler` formats 401 and 403 too.
- **The JWT secret is checked at startup.** The app refuses to start if it is missing or shorter than 32 bytes. Only the `dev` profile ships a local value. `prod` must get `JWT_SECRET` from the environment.
- **An injectable `Clock`** makes token expiry testable without waiting an hour.

## Tests added

| Test | Kind | What it proves |
| --- | --- | --- |
| `AuthServiceTest` | Unit (Mockito) | Register stores a hashed password, a normalized email and the Employee role. Duplicate emails are refused. Failed logins issue no token |
| `JwtServiceTest` | Unit (real encoder and decoder) | Tokens carry the right claims, tokens signed with another key are rejected, expired tokens are rejected, short secrets fail at startup |
| `AdminSeederTest` | Unit (Mockito) | Admin created when missing, skipped when present or not configured |
| `AuthControllerWebTest` | Web slice (`@WebMvcTest`) | Validation errors list every bad field, malformed JSON returns 400, wrong credentials return 401, `/me` needs a token and never exposes the password hash |
| `AuthFlowIT` | Integration (Testcontainers PostgreSQL) | Full register, login, `/me` flow; BCrypt hash in the database; case-insensitive email; client-sent role ignored; seeded Admin can log in; tampered token rejected |

Totals: 17 unit and web tests, 10 integration tests, all passing.

## How to test it (Windows PowerShell)

Stop the running backend with **Ctrl+C**, pull the branch, and start it again. The frontend can stay running.

```powershell
git fetch
git checkout milestone/1-authentication

docker compose up -d db

cd backend
.\mvnw.cmd verify          # expect: Tests run: 17 ... Tests run: 10 ... BUILD SUCCESS
.\mvnw.cmd spring-boot:run
```

If port 8080 is taken on your machine, start it on another port with `$env:SERVER_PORT=8081` before `spring-boot:run`, and use that port below.

### Option A: Swagger UI

1. Open http://localhost:8080/swagger-ui.html.
2. **Auth → POST /register → Try it out**, send:
   `{"email": "ana@example.com", "password": "Secret123", "firstName": "Ana", "lastName": "Silva"}`
   Expect **201** with an `accessToken` and `"role": "EMPLOYEE"`.
3. Send the same body again. Expect **409** "An account with this email already exists".
4. **POST /login** with `{"email": "admin@taskflow.local", "password": "Admin12345"}`. Expect **200** and `"role": "ADMIN"`. Copy the `accessToken`.
5. Click **Authorize**, paste the token, then run **GET /me**. Expect the Admin profile.
6. Click **Authorize → Logout** and run **GET /me** again. Expect **401**.
7. **POST /register** with `{"email": "bad", "password": "short", "firstName": "", "lastName": "X"}`. Expect **400** with an `errors` list naming `email`, `password` and `firstName`.

### Option B: PowerShell

```powershell
$api = "http://localhost:8080/api/v1/auth"

# Register
Invoke-RestMethod -Method Post -Uri "$api/register" -ContentType "application/json" `
  -Body '{"email":"ana@example.com","password":"Secret123","firstName":"Ana","lastName":"Silva"}'

# Log in as the seeded Admin and keep the token
$login = Invoke-RestMethod -Method Post -Uri "$api/login" -ContentType "application/json" `
  -Body '{"email":"admin@taskflow.local","password":"Admin12345"}'
$login.user.role                      # ADMIN

# Call a protected endpoint
Invoke-RestMethod -Uri "$api/me" -Headers @{ Authorization = "Bearer $($login.accessToken)" }

# Without a token: 401
Invoke-RestMethod -Uri "$api/me"
```

You can paste a token into https://jwt.io to see its claims (`sub`, `email`, `role`, `exp`). Only paste tokens from your local dev setup there.

### Check the database

```powershell
docker exec taskflow-db psql -U taskflow -c "select id, email, role, left(password_hash, 7) as hash from users"
```

Expect `$2a$12$` hashes, never plain passwords.
