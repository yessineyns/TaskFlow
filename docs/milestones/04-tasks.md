# Milestone 4: Tasks, filtering and pagination

## What was implemented

| Endpoint | Who | What it does |
| --- | --- | --- |
| `GET /api/v1/projects/{id}/tasks` | Members, Admin | Filtered, sorted, paged task list |
| `POST /api/v1/projects/{id}/tasks` | Members, Admin | Create a task; you become the reporter |
| `GET /api/v1/projects/{id}/board` | Members, Admin | Tasks grouped into To Do, In Progress, Done |
| `GET /api/v1/tasks/mine?status=` | Any signed-in user | Tasks assigned to me across all projects |
| `GET /api/v1/tasks/{id}` | Members, Admin | One task |
| `PUT /api/v1/tasks/{id}` | Reporter, owner, Admin | Edit title, description, priority, due date |
| `PATCH /api/v1/tasks/{id}/status` | Assignee, reporter, owner, Admin | Move between columns |
| `PATCH /api/v1/tasks/{id}/assignee` | Owner, Admin | Assign to a member, or `null` to unassign |
| `DELETE /api/v1/tasks/{id}` | Reporter, owner, Admin | Delete a task |

### Filters on the task list

All optional, combined with AND: `search` (title or description), `status`, `priority`, `assigneeId`, `dueFrom`, `dueTo` (`yyyy-MM-dd`), `overdue=true`. Sortable by `title`, `status`, `priority`, `dueDate`, `createdAt`, `updatedAt`, with `page` and `size` as before. The board takes `search`, `priority` and `assigneeId`.

### Database

`V4__create_tasks.sql` adds the `tasks` table with check constraints on status and priority, indexes for the board (`project_id, status`), "my tasks" (`assignee_id`) and due dates, and `ON DELETE CASCADE` from projects.

## Who can do what

| Action | Admin | Owner | Reporter | Assignee | Other member | Not a member |
| --- | --- | --- | --- | --- | --- | --- |
| View, create | Yes | Yes | Yes | Yes | Yes | No (404) |
| Edit, delete | Yes | Yes | Yes | No (403) | No (403) | No (404) |
| Move between columns | Yes | Yes | Yes | Yes | No (403) | No (404) |
| Assign | Yes | Yes | No (403) | No (403) | No (403) | No (404) |

## Why it was built this way

- **Optimistic locking with a version number.** Every task carries a `version`. Moves and edits must send the version the client last saw. If someone else changed the task in between, the request gets a **409** with "This task was changed by someone else", and nothing is overwritten. A quick check in the service gives the friendly message; JPA's `@Version` still catches the rare race between that check and the commit. This is what makes the Kanban board in Milestone 8 safe with two people dragging the same card.
- **Responses carry the new version.** After a change, the service flushes before building the response, so the client always has the version it needs for its next request.
- **Sorting by priority uses the real order.** Sorting the text column would give Critical, High, Low, Medium. A small generated column (`priority_rank`) holds 1 to 4, and `sort=priority` is mapped to it through an alias in `SortableFields`. The API stays simple and the database does the work.
- **One Specification per filter.** Seven optional filters would need 128 query methods. Each filter is a small `Specification`, and only the ones sent are combined. The same pieces build the task list, the board and "my tasks".
- **`completedAt` is kept by the entity itself.** `Task.moveTo` sets it on entering Done and clears it on leaving, so no caller can forget. The dashboard in Milestone 5 uses it.
- **Overdue is computed, not stored.** "Due date passed and not Done" changes every midnight, so storing it would go stale. It is a filter in SQL and a flag in each response, both based on an injected `Clock`.
- **A new task cannot have a past due date, but an edit can.** `@FutureOrPresent` on create stops typos. Editing an overdue task must still work, so the edit request allows past dates.
- **Task rules build on project rules.** `TaskAccessPolicy` first asks `ProjectAccessPolicy` whether the caller can see the project, then applies the task rules. Outsiders get "Task not found", so a task's existence is not revealed either.
- **Removing a member unassigns their unfinished tasks** in that project with one bulk update. Done tasks keep their assignee as a record of who did the work.
- **No N+1 queries.** Lists load assignee and reporter with the tasks through an entity graph. A single task loads its project, owner, assignee and reporter in one query for the permission check.

The board returns every matching task without paging. That is fine at portfolio scale; a per-column limit can be added if a project grows to thousands of tasks.

## Tests added

| Test | Kind | What it proves |
| --- | --- | --- |
| `TaskTest` | Unit, 3 tests | `completedAt` set and cleared correctly, overdue rule, trimming and default priority |
| `TaskAccessPolicyTest` | Unit, 5 tests | Each cell of the task permission matrix, outsiders see "Task not found" |
| `TaskServiceTest` | Unit, 7 tests | Reporter and defaults on create, assignee must be a member, stale versions refused before any change, unassign with `null` |
| `TaskControllerWebTest` | Web slice, 5 tests | Blank title and past due date rejected, unknown enum in body is 400, version required, every filter reaches the service, bad date is 400 |
| `TaskIT` | Integration, 12 tests | Full permission matrix, 409 on a stale move, filters combined, paging, priority sort order, overdue, board columns and order, my tasks across projects, member removal, cascade delete |
| `ProjectServiceTest` | +1 test | Removing a member unassigns their open tasks |

Totals: 77 unit and web tests, 38 integration tests, all passing.

## How to test it (Windows PowerShell)

Stop the backend with **Ctrl+C**, then:

```powershell
git fetch
git checkout milestone/4-tasks

docker compose up -d db

cd backend
.\mvnw.cmd verify          # expect: Tests run: 77 ... Tests run: 38 ... BUILD SUCCESS
.\mvnw.cmd spring-boot:run
```

### Swagger UI walkthrough

Reuse the accounts from Milestone 3 (Olivia the Manager, Eve the Employee) or create them again, then as Olivia create a project and add Eve.

1. As Olivia, **POST /projects/{id}/tasks** three times:
   - `{"title": "Login form", "priority": "HIGH", "dueDate": "<a date next week>"}`
   - `{"title": "Logout button", "priority": "LOW"}`
   - `{"title": "Reports page", "priority": "CRITICAL"}`
2. **PATCH /tasks/{id}/assignee** on "Login form" with `{"assigneeId": <Eve's id>}`.
3. **GET /projects/{id}/tasks** with `sort=priority,desc`. Expect Reports page, Login form, Logout button.
4. Try `search=log`, `priority=HIGH`, `assigneeId=<Eve's id>`, `size=1`. Check `totalElements`.
5. **GET /projects/{id}/board**. Expect three columns with Reports page first in To Do.
6. Log in as Eve and **Authorize**. **GET /tasks/mine** shows Login form.
7. As Eve, **PATCH /tasks/{id}/status** on Login form with `{"status": "IN_PROGRESS", "version": 1}`. Expect **200** and `"version": 2`.
8. Send the same request again with `"version": 1`. Expect **409**: the version is stale.
9. As Eve, **PUT /tasks/{id}** on Login form. Expect **403**: the assignee can move but not edit.
10. As Eve, **PATCH /tasks/{id}/status** on Logout button (not assigned to her). Expect **403**.
11. As Olivia, **PUT /tasks/{id}** on Logout button with a due date of yesterday and `"version": 0`, then **GET /projects/{id}/tasks?overdue=true**. Expect only Logout button, with `"overdue": true`.
12. As Olivia, **DELETE /projects/{id}/members/{Eve's id}**, then **GET /tasks/{id}** for Login form. Expect no assignee.

### PowerShell shortcut

```powershell
$api = "http://localhost:8080/api/v1"
$olivia = (Invoke-RestMethod -Method Post -Uri "$api/auth/login" -ContentType "application/json" `
  -Body '{"email":"olivia@example.com","password":"Secret123"}').accessToken
$h = @{ Authorization = "Bearer $olivia" }
$p = (Invoke-RestMethod -Method Post -Uri "$api/projects" -Headers $h -ContentType "application/json" `
  -Body '{"name":"Tasks demo"}').id

$t = Invoke-RestMethod -Method Post -Uri "$api/projects/$p/tasks" -Headers $h -ContentType "application/json" `
  -Body '{"title":"Ship it","priority":"CRITICAL"}'

# Move it, then try again with the old version to see the 409
Invoke-RestMethod -Method Patch -Uri "$api/tasks/$($t.id)/status" -Headers $h -ContentType "application/json" `
  -Body "{`"status`":`"IN_PROGRESS`",`"version`":$($t.version)}"
Invoke-RestMethod -Method Patch -Uri "$api/tasks/$($t.id)/status" -Headers $h -ContentType "application/json" `
  -Body "{`"status`":`"DONE`",`"version`":$($t.version)}"

(Invoke-RestMethod -Uri "$api/projects/$p/board" -Headers $h).columns
```
