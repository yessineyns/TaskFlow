# Milestone 7: Projects and tasks UI

## What was implemented

| Screen | What you can do |
| --- | --- |
| **Projects** (`/projects`) | See the projects you belong to (Admins see all). Search by name, sort (newest, A to Z, recently updated), page through results. Managers and Admins get **New project**. |
| **Project page** (`/projects/:id`) | Name, owner, member count and description. The owner or an Admin can **Edit** and **Delete** (with a confirmation). Two tabs: Tasks and Members. |
| **Tasks tab** | Filter by text, status, priority, assignee, due date range and "overdue only". Sort by clicking column headers. Page through results. Change a task's status straight from the table. Click a title to open the task form. **New task** for any member. |
| **Task form** | Create or edit a task: title, description, priority, due date (date picker), status, assignee. Delete with a confirmation. |
| **Members tab** | Everyone in the project with their role, the owner marked. The owner or an Admin can add people by email and remove them (with a confirmation that their open tasks become unassigned). |

People who are not members, or a project ID that does not exist, get a "Project not found" page.

### Code layout

```
src/app/
├── core/api/page.ts                  Page<T>, PageRequest, toParams() (skips empty values)
├── shared/
│   ├── confirm-dialog/               Reusable "are you sure?" dialog
│   ├── notify.service.ts             Snackbar messages (success and errors)
│   └── dates.ts                      Date <-> yyyy-MM-dd without time zone shifts
└── features/
    ├── projects/
    │   ├── project.service.ts        Typed calls to /projects and /members
    │   ├── permissions.ts            Same rules as the backend, for showing buttons
    │   ├── project-list/  project-detail/  project-form-dialog/  members-panel/
    └── tasks/
        ├── task.service.ts           Typed calls to the task endpoints
        ├── task-list/  task-filters/  task-form-dialog/
```

## Why it was built this way

- **`rxResource` for loading data.** Each list declares what it depends on (project, filters, page, sort). When any of those signals change, it reloads by itself and cancels the old request, and the template gets `isLoading()`, `error()` and `value()` for free. This is the current Angular way and removes most hand-written subscription code.
- **One filter component with a clean output.** `TaskFilters` owns the form and emits only the filters that are set, after a 300 ms pause, without repeating the same filters, and never while the date range is backwards. The task list just puts that into a signal. This keeps the form logic in one place and easy to test.
- **Changing filters or sort goes back to page 1,** so you never land on an empty page 5 of a smaller result.
- **Buttons follow the backend rules.** `permissions.ts` copies the backend's rules: the owner and Admins manage projects; the reporter, owner and Admin edit tasks; the assignee can also change status; only the owner and Admin assign. Fields you cannot change are disabled, and a member with no rights on a task sees it read-only. The server still checks every request, so this is only about a clear screen.
- **The task form sends only what changed.** Details, status and assignee are separate endpoints with separate permissions. The form calls only the ones you changed, one after another, and passes along the version number each call returns. That way optimistic locking works across all three, and an assignee who only changed the status never hits an endpoint they are not allowed to use.
- **Conflicts are explained, not hidden.** If someone else changed a task first, the backend's 409 is shown ("This task was changed by someone else") and the table reloads to show their version.
- **Dates without time zone bugs.** Due dates are plain dates on the backend. `dates.ts` converts using local year, month and day, so a task due on the 5th never turns into the 4th in a different time zone.
- **A new task cannot be due in the past** (the date picker blocks it, matching the backend). An existing overdue task can still be edited.
- **Dialogs for forms, pages for places.** Creating and editing happen in dialogs so you never lose your place in a filtered list. Projects have their own URL, so they can be bookmarked and shared.

## Tests added

| Test | Tests | What it proves |
| --- | --- | --- |
| `task-filters.spec.ts` | 6 | Waits for a pause in typing, emits only filters that are set with dates as yyyy-MM-dd, no duplicate emissions, backwards date range held back with a message, Clear filters, `toFilter` |
| `task-form-dialog.spec.ts` | 6 | Create sends trimmed values and assignee, no submit without a title, edit sends only what changed and chains versions (3 then 4), status-only change skips the other calls, the assignee can change only the status, read-only for members without rights |
| `members-panel.spec.ts` | 6 | Owner marked, add and remove hidden from regular members, the owner can never be removed, add by email (trimmed) reloads the page, error shown when the email is unknown, remove only after confirmation |
| `project-list.spec.ts` | 3 | First page newest first, project links, New project only for Managers and Admins, search after a pause |
| `permissions.spec.ts` | 4 | Every rule against the backend's permission table |
| `task.service.spec.ts` | 4 | Only the set filters are sent, overdue only when true, version sent with a status change, explicit `null` to unassign |
| `dates.spec.ts` | 2 | No day shifts either way |

Total: 78 frontend tests (47 before), all passing. The backend is unchanged.

I also ran the whole flow in a headless browser against the real backend: a Manager creates a project, tries an unknown email, adds a member, creates four tasks with priorities and assignees, sorts by priority, searches, filters by assignee, changes a status in the table, edits a task and marks it Done, hits a deliberate 409 (task changed through the API first), searches the project list; then the member sees no Edit button, a read-only task they did not report, and a status-only form for a task assigned to them; a missing project shows "Project not found"; and the owner deletes the project. No errors in the console.

## How to test it (Windows PowerShell)

Stop any running backend or frontend with **Ctrl+C**, then:

```powershell
git fetch
git checkout milestone/7-projects-tasks-ui

docker compose up -d db

# Terminal 1: backend
cd backend
.\mvnw.cmd spring-boot:run

# Terminal 2: frontend
cd frontend
npm install
npm run test:ci        # expect: Tests 78 passed
npm start
```

If port 8080 is taken by Oracle, start the backend with `$env:SERVER_PORT=8081` and change `8080` to `8081` in `frontend/proxy.conf.json`.

You need a Manager and an Employee. Register two accounts at http://localhost:4200/register (for example Olivia and Eve), then sign in as the Admin (`admin@taskflow.local` / `Admin12345`) and make Olivia a Manager in Swagger (**PATCH /users/{id}/role**) or with the PowerShell shortcut from Milestone 2. The Admin user screen comes in Milestone 9.

1. Sign in as **Olivia**. Open **Projects** and click **New project**. You land on the new project page.
2. Open **Members**, type an email that does not exist, then **Add**: "User with email ... was not found". Add Eve's email: she appears in the list.
3. Open **Tasks** and create a few tasks with different priorities. Assign one or two to Eve. Note that past dates are greyed out in the date picker.
4. Click the **Priority** header twice: Critical comes first. Type in the search box, pick an assignee, tick **Overdue only**, then **Clear filters**.
5. Change a task's status from the dropdown in the table.
6. Click a task title, change the title and set the status to Done, then **Save**. The row is crossed out.
7. Edit the project (**Edit**), then look at the project list: search for it by name.
8. Sign out and sign in as **Eve**. Open the project: no Edit or Delete buttons. Open a task she did not create and is not assigned to: everything is read-only. Open one assigned to her: only Status can be changed.
9. Optional, to see a conflict: open the same project as Olivia in a second browser (or a private window), change a task's status there, then change the same task's status in the first window. You get "This task was changed by someone else" and the row updates.
10. Sign in as Olivia again and delete the project. You are back on the project list.
