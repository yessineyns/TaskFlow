# Milestone 2: User management

## What was implemented

| Endpoint | Who | What it does |
| --- | --- | --- |
| `GET /api/v1/users?search=&role=&enabled=&page=&size=&sort=` | Admin | Search, filter, sort and page through all users |
| `GET /api/v1/users/{id}` | Admin | One user |
| `PATCH /api/v1/users/{id}/role` | Admin | Change a user's global role |
| `PATCH /api/v1/users/{id}/status` | Admin | Enable or disable an account |
| `PUT /api/v1/users/me` | Any signed-in user | Change your own first and last name |
| `PUT /api/v1/users/me/password` | Any signed-in user | Change your own password (current password required) |

Shared building blocks that the next milestones reuse:

| Piece | Purpose |
| --- | --- |
| `PageResponse<T>` | One JSON shape for every list: `{ content, page, size, totalElements, totalPages }` |
| `SortableFields` | Whitelist of sortable properties per endpoint; anything else is a 400 |
| `UserSpecifications` | Optional filters combined with AND (JPA Specifications) |
| `@StrongPassword` | The password policy as one annotation, used by register and password change |
| `BadRequestException` | 400 for business-rule failures such as a wrong current password |

## Why it was built this way

- **Role checks with `@PreAuthorize("hasRole('ADMIN')")` on each admin method.** The rule sits next to the endpoint it protects, so a reviewer sees it at a glance. The `/me` endpoints carry no annotation and are open to every signed-in user.
- **Admins cannot change their own role or disable themselves.** Only Admins can change roles, so this one rule guarantees the platform never ends up with zero Admins.
- **Specifications instead of query methods.** Three optional filters would need 8 query methods (`findByRoleAndEnabledAndNameLike...`). One `Specification` per filter, combined only when present, covers every combination. Tasks in Milestone 4 use the same pattern with more filters.
- **Search is case-insensitive and treats `%` and `_` literally.** A search for `a_b` does not turn into a wildcard.
- **A sort whitelist.** Without it a client could sort by `passwordHash` or any internal column. Unknown fields return a clear 400 that lists the allowed ones.
- **Page size capped at 100, default 20**, set once in `application.yml` (`spring.data.web.pageable`). A larger request is capped rather than rejected.
- **`PageResponse` instead of Spring's `Page`.** Serializing `Page` directly exposes framework internals and changes between versions. The API contract stays stable.
- **Changing a password requires the current one**, and the new one must differ. This stops someone at an unlocked computer from taking over the account.
- **Wrong values in query parameters are now 400s.** `?role=SUPERUSER` or `/users/abc` used to fall through to the generic 500 handler. `GlobalExceptionHandler` now names the bad parameter.
- **Every endpoint documents its error responses** in Swagger (400, 401, 403, 404, 409), so nothing shows as "Undocumented".

Role and status changes take effect at the user's next login, because the current token keeps working until it expires (at most 60 minutes). This trade-off was accepted in the design to keep requests free of database lookups.

## Tests added

| Test | Kind | What it proves |
| --- | --- | --- |
| `UserServiceTest` | Unit (Mockito), 10 tests | Role and status changes, self-demotion and self-disable refused, unknown user is 404, names trimmed, password change needs the current password and a different new one, unlisted sort field refused |
| `UserControllerWebTest` | Web slice, 8 tests | Employees and Managers get 403, filters reach the service, unknown enum value is 400 not 500, caller id comes from the token, validation runs before the service |
| `UserManagementIT` | Integration, 8 tests | Search, role filter, sort and paging on real PostgreSQL; role change shows in the next login; disabled users cannot log in; Admin cannot demote themselves; profile and password change end to end |

`ApiClient` is a new test helper that registers users and logs in through the real API, so integration tests read like the steps a person would take.

Totals: 35 unit and web tests, 18 integration tests, all passing.

## How to test it (Windows PowerShell)

Stop the backend with **Ctrl+C**, then:

```powershell
git fetch
git checkout milestone/2-user-management

docker compose up -d db

cd backend
.\mvnw.cmd verify          # expect: Tests run: 35 ... Tests run: 18 ... BUILD SUCCESS
.\mvnw.cmd spring-boot:run
```

### Option A: Swagger UI

1. Open http://localhost:8080/swagger-ui.html.
2. **Auth → POST /register** two users, for example `bob@example.com` and `carla@example.com` (password `Secret123`).
3. **Auth → POST /login** as `admin@taskflow.local` / `Admin12345`, copy the token, click **Authorize** and paste it.
4. **Users → GET /users**: try `search=bob`, `role=EMPLOYEE`, `size=1`, `sort=email,asc`. Check `totalElements` and `totalPages`.
5. Try `sort=passwordHash`. Expect **400** listing the allowed fields.
6. **PATCH /users/{id}/role** on Bob with `{"role": "MANAGER"}`. Expect **200** and `"role": "MANAGER"`.
7. **PATCH /users/{id}/role** on the Admin's own id (1). Expect **409** "You cannot change your own role".
8. **PATCH /users/{id}/status** on Carla with `{"enabled": false}`, then try to log in as Carla. Expect **401** "This account is disabled".
9. Log in as Bob, **Authorize** with Bob's token, and call **GET /users**. Expect **403**.
10. As Bob, **PUT /users/me/password** with `{"currentPassword": "Secret123", "newPassword": "NewPass456"}`. Expect **204**, then log in with the new password.

### Option B: PowerShell

```powershell
$api = "http://localhost:8080/api/v1"
$admin = (Invoke-RestMethod -Method Post -Uri "$api/auth/login" -ContentType "application/json" `
  -Body '{"email":"admin@taskflow.local","password":"Admin12345"}').accessToken
$h = @{ Authorization = "Bearer $admin" }

# Search and page
Invoke-RestMethod -Uri "$api/users?search=example&sort=email,asc&size=5" -Headers $h

# Promote user 2 to Manager
Invoke-RestMethod -Method Patch -Uri "$api/users/2/role" -Headers $h `
  -ContentType "application/json" -Body '{"role":"MANAGER"}'

# Disable user 3
Invoke-RestMethod -Method Patch -Uri "$api/users/3/status" -Headers $h `
  -ContentType "application/json" -Body '{"enabled":false}'
```
