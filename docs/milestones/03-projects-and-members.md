# Milestone 3: Projects and members

## What was implemented

| Endpoint | Who | What it does |
| --- | --- | --- |
| `GET /api/v1/projects?search=&page=&size=&sort=` | Any signed-in user | Projects I belong to; Admins see all. Sortable by `name`, `createdAt`, `updatedAt` |
| `POST /api/v1/projects` | Admin, Manager | Create a project; the creator becomes owner and first member |
| `GET /api/v1/projects/{id}` | Members, Admin | Details with owner and member count |
| `PUT /api/v1/projects/{id}` | Owner, Admin | Edit name and description |
| `DELETE /api/v1/projects/{id}` | Owner, Admin | Delete the project and its memberships |
| `GET /api/v1/projects/{id}/members` | Members, Admin | List members, oldest first, with the owner flagged |
| `POST /api/v1/projects/{id}/members` | Owner, Admin | Add a registered user by email |
| `DELETE /api/v1/projects/{id}/members/{userId}` | Owner, Admin | Remove a member (never the owner) |

Behind the endpoints:

| Piece | Purpose |
| --- | --- |
| `V3__create_projects.sql` | `projects` and `project_members` tables, unique (project, user), `ON DELETE CASCADE` from project to members, index on `project_members(user_id)` |
| `Project`, `ProjectMember` | Entities. Membership is its own entity, not a hidden many-to-many table |
| `ProjectAccessPolicy` | The one place that decides who can view or manage a project |
| `Actor` | The caller's id and role, read from the JWT, passed to services |
| `ProjectSpecifications` | "Projects I'm a member of" as an `EXISTS` subquery, plus text search |

## Who can do what

| Action | Admin | Owner | Member | Not a member |
| --- | --- | --- | --- | --- |
| Create a project | Yes | Yes (Managers) | Employees: no (403) | Employees: no (403) |
| View project and members | Yes | Yes | Yes | No (404) |
| Edit or delete the project | Yes | Yes | No (403) | No (404) |
| Add or remove members | Yes | Yes | No (403) | No (404) |

## Why it was built this way

- **Two layers of authorization.** The global role is checked on the endpoint (`@PreAuthorize("hasAnyRole('ADMIN','MANAGER')")` on create). Project rules are checked in the service through `ProjectAccessPolicy`, because they depend on data (who owns the project, who is a member) that an annotation cannot see.
- **Explicit policy calls instead of security expressions.** Each service method starts with `accessPolicy.requireViewable(...)` or `requireManageable(...)`. The rules read like the table above, and `ProjectAccessPolicyTest` covers every cell without a database.
- **404 for outsiders, 403 for members.** Someone outside a project cannot tell whether it exists. A member who tries to edit gets a clear "not allowed".
- **The owner is also stored as a member.** "Can this user see the project?" is then always one indexed lookup, with no special case for owners.
- **The owner cannot be removed.** Ownership transfer is out of scope, so removing the owner would leave a project nobody can manage except an Admin.
- **Membership is its own entity.** It carries `joined_at`, the database guarantees one row per user and project, and there is no JPA cascade magic: the database deletes memberships when a project is deleted.
- **No N+1 queries in the list.** The owner is loaded with an entity graph, and member counts for a whole page come from one grouped query instead of one query per project.
- **The role comes from the token.** `Actor` is built from the JWT, so permission checks need no extra database call for the caller.

Removing a member will also unassign their open tasks once tasks exist in Milestone 4.

## Tests added

| Test | Kind | What it proves |
| --- | --- | --- |
| `ProjectAccessPolicyTest` | Unit, 8 tests | Every cell of the permission matrix, including Admin bypass and 404 vs 403 |
| `ProjectServiceTest` | Unit, 8 tests | Creator becomes owner and member, email normalized on invite, unknown email 404, duplicates 409, disabled accounts refused, owner cannot be removed |
| `ProjectControllerWebTest` | Web slice, 5 tests | Employees cannot create, Location header on create, validation errors, caller passed as an `Actor` |
| `ProjectIT` | Integration, 8 tests | Owner, member, outsider and Admin against real PostgreSQL; search and paging; delete removes memberships |

`ApiClient` gained `userWithRole`, `createProject` and `addMember`, so each integration test sets up its own owner, member and outsider in a few lines.

Totals: 56 unit and web tests, 26 integration tests, all passing.

## How to test it (Windows PowerShell)

Stop the backend with **Ctrl+C**, then:

```powershell
git fetch
git checkout milestone/3-projects-and-members

docker compose up -d db

cd backend
.\mvnw.cmd verify          # expect: Tests run: 56 ... Tests run: 26 ... BUILD SUCCESS
.\mvnw.cmd spring-boot:run
```

### Swagger UI walkthrough

You need three accounts: a Manager (owner), an Employee (member) and another user (outsider).

1. Open http://localhost:8080/swagger-ui.html.
2. **Auth → POST /register** three users: `olivia@example.com`, `eve@example.com`, `otto@example.com` (password `Secret123`).
3. Log in as the Admin (`admin@taskflow.local` / `Admin12345`), **Authorize**, and **PATCH /users/{id}/role** Olivia to `MANAGER`.
4. Log in as Eve and **Authorize** with her token. **POST /projects** with `{"name": "Apollo"}`. Expect **403**: Employees cannot create projects.
5. Log in as Olivia and **Authorize**. **POST /projects** with `{"name": "Apollo", "description": "Moon mission"}`. Expect **201**, `memberCount: 1`. Note the project `id`.
6. **POST /projects/{id}/members** with `{"email": "eve@example.com"}`. Expect **201**. Send it again: **409**.
7. **POST /projects/{id}/members** with `{"email": "nobody@example.com"}`. Expect **404**.
8. **DELETE /projects/{id}/members/{Olivia's id}**. Expect **409**: the owner cannot be removed.
9. Log in as Eve and **Authorize**. **GET /projects** lists Apollo. **GET /projects/{id}/members** shows Olivia with `owner: true`. **PUT /projects/{id}** returns **403**.
10. Log in as Otto and **Authorize**. **GET /projects/{id}** returns **404**, and **GET /projects** does not list Apollo.
11. As the Admin, **GET /projects** shows every project, and **PUT /projects/{id}** works without being a member.
12. As Olivia, **DELETE /projects/{id}**. Expect **204**, then **GET /projects/{id}** returns **404**.

### PowerShell shortcut

```powershell
$api = "http://localhost:8080/api/v1"
$olivia = (Invoke-RestMethod -Method Post -Uri "$api/auth/login" -ContentType "application/json" `
  -Body '{"email":"olivia@example.com","password":"Secret123"}').accessToken
$h = @{ Authorization = "Bearer $olivia" }

$project = Invoke-RestMethod -Method Post -Uri "$api/projects" -Headers $h `
  -ContentType "application/json" -Body '{"name":"Apollo","description":"Moon mission"}'

Invoke-RestMethod -Method Post -Uri "$api/projects/$($project.id)/members" -Headers $h `
  -ContentType "application/json" -Body '{"email":"eve@example.com"}'

Invoke-RestMethod -Uri "$api/projects/$($project.id)/members" -Headers $h
```
