# Milestone 5: Dashboard API

## What was implemented

| Endpoint | Who | What it returns |
| --- | --- | --- |
| `GET /api/v1/dashboard` | Any signed-in user | My open, in-progress, overdue and due-this-week tasks, and how many projects I am in. Admins also get platform totals. |
| `GET /api/v1/projects/{id}/stats` | Members, Admin | One project's health: counts by status and priority, overdue, unassigned, completion rate, completed in the last 7 days, and each member's workload |

### Example: project stats

```json
{
  "projectId": 7,
  "totalTasks": 4,
  "byStatus":   { "TODO": 2, "IN_PROGRESS": 1, "DONE": 1 },
  "byPriority": { "LOW": 1, "MEDIUM": 1, "HIGH": 1, "CRITICAL": 1 },
  "overdue": 1,
  "unassignedOpen": 1,
  "completionRate": 25,
  "completedLast7Days": 1,
  "workload": [
    { "user": { "id": 3, "firstName": "Alice", ... }, "todo": 1, "inProgress": 1, "open": 2, "overdue": 1 },
    { "user": { "id": 4, "firstName": "Bob", ... },   "todo": 0, "inProgress": 0, "open": 0, "overdue": 0 }
  ]
}
```

### Example: my dashboard

```json
{ "myOpenTasks": 2, "myInProgress": 1, "myOverdue": 1, "dueThisWeek": 1, "myProjects": 1,
  "platform": null }
```

For an Admin, `platform` is `{ "users": 12, "projects": 3, "tasks": 40 }`.

No migration this time: every number comes from tables that already exist.

## Why it was built this way

- **The database does the counting.** Every number is a `COUNT` or `SUM` query (grouped by status, by priority, or by assignee). Tasks are never loaded into memory to be counted, so the cost stays the same with 10 tasks or 100,000. The existing indexes on `(project_id, status)`, `assignee_id` and `due_date` serve these queries.
- **Simple counts use Spring Data method names** such as `countByAssigneeIdAndDueDateBeforeAndStatusNot`. They are readable and checked at startup. Only the grouped queries are written in JPQL, with small projection interfaces for the results.
- **Workload is one grouped query.** A `CASE` inside `SUM` counts To Do, In Progress and overdue per assignee in a single pass, then the service joins it with the member list so members with nothing assigned still appear. That is what a manager needs to see who has capacity.
- **Every status and priority is always present.** The database only returns groups that exist; the service fills the rest with 0 in a fixed order. The frontend can draw charts without checking for missing keys.
- **Same rules as the rest of the project.** Project stats go through `ProjectAccessPolicy`, so outsiders get 404 like everywhere else, and Admins can see any project. Platform totals are only computed for Admins; for everyone else `platform` is `null`.
- **Time comes from the injected `Clock`.** "Overdue", "due this week" (today plus the next 6 days) and "last 7 days" are all relative to it, which makes the unit tests exact.
- **Completion rate is a whole percentage** (Done ÷ all tasks, rounded), and 0 for a project with no tasks rather than a division by zero.
- **No caching.** The queries take milliseconds and the numbers stay current the moment a card moves. A cache would add invalidation problems for no real gain at this scale.
- **A separate `dashboard` package** reads from tasks, projects and users but changes nothing, so it does not clutter the task or project services.

## Tests added

| Test | Kind | What it proves |
| --- | --- | --- |
| `DashboardServiceTest` | Unit, 7 tests | Missing statuses and priorities become 0, completion rate and rounding, the right dates are used for overdue and the last 7 days, workload includes every member busiest first, outsiders are refused before any query, platform totals only for Admins |
| `DashboardIT` | Integration, 6 tests | A project built by hand (table in the test) gives exactly the expected numbers on real PostgreSQL, an empty project gives zeroes, outsiders get 404, Admin sees any project, personal dashboard counts only my tasks, Admin gets platform totals, 401 without a token |

Totals: 84 unit and web tests, 44 integration tests, all passing.

## How to test it (Windows PowerShell)

Stop the backend with **Ctrl+C**, then:

```powershell
git fetch
git checkout milestone/5-dashboard-api

docker compose up -d db

cd backend
.\mvnw.cmd verify          # expect: Tests run: 84 ... Tests run: 44 ... BUILD SUCCESS
.\mvnw.cmd spring-boot:run
```

If port 8080 is still taken by Oracle, run `$env:SERVER_PORT=8081` first and use 8081 below.

### Swagger UI walkthrough

Open http://localhost:8080/swagger-ui.html. Reuse the project from Milestone 4 (Olivia the owner, Eve a member), or create one with a few tasks.

1. As Olivia, **GET /projects/{id}/stats**. Check that `byStatus` adds up to `totalTasks`, and that every member is listed under `workload`.
2. Assign a task to Eve and move one task to Done, then call stats again. `completionRate`, `completedLast7Days` and Eve's `open` count change.
3. Edit a task's due date to yesterday (**PUT /tasks/{id}**). `overdue` goes up by one.
4. Log in as Eve. **GET /dashboard** shows her own numbers and `"platform": null`.
5. Log in as someone who is not in the project and call **GET /projects/{id}/stats**. Expect **404**.
6. Log in as the Admin (`admin@taskflow.local` / `Admin12345`). **GET /dashboard** now includes `platform` with users, projects and tasks.

### PowerShell shortcut

```powershell
$api = "http://localhost:8080/api/v1"
$olivia = (Invoke-RestMethod -Method Post -Uri "$api/auth/login" -ContentType "application/json" `
  -Body '{"email":"olivia@example.com","password":"Secret123"}').accessToken
$h = @{ Authorization = "Bearer $olivia" }

$p = (Invoke-RestMethod -Method Post -Uri "$api/projects" -Headers $h -ContentType "application/json" `
  -Body '{"name":"Stats demo"}').id
"HIGH","LOW","CRITICAL" | ForEach-Object {
  Invoke-RestMethod -Method Post -Uri "$api/projects/$p/tasks" -Headers $h -ContentType "application/json" `
    -Body "{`"title`":`"$_ task`",`"priority`":`"$_`"}" | Out-Null
}

Invoke-RestMethod -Uri "$api/projects/$p/stats" -Headers $h | ConvertTo-Json -Depth 5
Invoke-RestMethod -Uri "$api/dashboard" -Headers $h
```
