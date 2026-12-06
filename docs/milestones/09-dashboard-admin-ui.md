# Milestone 9: Dashboard and admin UI

## What was implemented

### Dashboard (`/dashboard`, the page after sign-in)

- **My numbers** as tiles: open tasks, in progress, overdue (outlined in red when above zero), due this week, my projects.
- **Platform totals** (users, projects, tasks), only for Admins. The server only sends them to Admins.
- **My next tasks:** up to 8 of my unfinished tasks, soonest due first (no due date last). Overdue ones are marked, and each links to its project.
- **Project statistics** with a project picker (defaults to the first of my projects):
  - tiles: total tasks, completion rate with a meter, overdue, unassigned open tasks, done in the last 7 days
  - **Tasks by status:** one split bar with a legend that shows every count
  - **Tasks by priority:** a bar per priority, scaled to the largest
  - **Open work per member:** a table with a stacked To Do / In Progress bar per member, the counts, and overdue

The same statistics panel is also on each project page, in a new **Stats** tab.

### Users (`/admin`, Admins only)

- Table of all users: name, email, role, account status, joined date.
- Search by name or email. Filter by role and by active or disabled. Sort by name, email, role or joined date. Paging.
- **Change a role** from the dropdown in the row.
- **Enable or disable** an account with the switch. Disabling asks for confirmation and explains that a session already open ends when its token expires (at most 60 minutes).
- Your own row is marked "you" and its controls are locked. The backend also refuses this, so an Admin cannot lock themselves out.

## Why it was built this way

- **Plain HTML and CSS bars instead of a chart library.** The design mentioned ng2-charts. In the end the data is only a few counts, so simple bars do the job: no new dependency (Chart.js would add about 200 kB), they render instantly, and they scale with the page. Every value is also written as text next to its bar, so nothing relies on color or hovering, and screen readers get labels (`role="meter"`, `aria-label`). Hovering a segment still shows a tooltip.
- **Headline numbers are tiles, not charts.** A single number like "3 overdue" reads faster than any chart.
- **Colors follow meaning.** To Do, In Progress and Done keep the same colors everywhere (blue, orange, aqua; the first three slots of a palette validated for color blindness). Priority is one quantity across ordered categories, so it uses a single color, with the bar length carrying the value. Overdue uses the error color plus a warning icon, never color alone.
- **Reuse.** The statistics panel is one component used on both the dashboard and the project page. Tiles are a small `StatTile` component.
- **The admin table updates rows in place** with the server's answer. If the server refuses a change, the table reloads so it shows the real values again.
- **Each data block loads on its own** (`rxResource`), so a slow statistics call never holds back your own numbers.

## Tests added

| Test | Tests | What it proves |
| --- | --- | --- |
| `project-stats.spec.ts` | 5 | Numbers are written as text (completion %, meter value, legend counts, accessible label), priority bars scale to the largest, every member appears with bars relative to the busiest, an empty project, no division by zero |
| `dashboard.spec.ts` | 6 | My tiles, red outline only when something is overdue, platform totals only when sent (Admin), my next tasks link to their project and mark overdue, the first project's statistics load by default, the empty state without projects |
| `dashboard.service.spec.ts` | 1 | In Progress and To Do tasks are merged, soonest due first, no date last |
| `user-admin.spec.ts` | 7 | Newest users first, own row locked, a role change saves and confirms, disabling asks first (cancel does nothing), enabling needs no confirmation, a refused change reloads, role and status filters after a pause |
| `app.spec.ts` | updated | Routes now point to the real dashboard and Users page |

Total: 107 frontend tests (88 before), all passing. The backend is unchanged.

I also checked it in a headless browser against the real backend. I built a project with 6 tasks: 3 To Do, 2 In Progress, 1 Done, 1 overdue, 1 unassigned. The dashboard and the Stats tab showed exactly the numbers `GET /projects/{id}/stats` returned (17% completion, 1 overdue, workload per member). Eve saw her own tiles and no platform block. The Admin saw the platform block, searched users, made Bob a Manager, and disabled Bob's account. After that, Bob's login was refused (401). The Admin's own row was locked. No console errors.

## How to test it (Windows PowerShell)

```powershell
git fetch
git checkout milestone/9-dashboard-admin-ui

docker compose up -d db

# Terminal 1
cd backend
.\mvnw.cmd spring-boot:run

# Terminal 2
cd frontend
npm install
npm run test:ci        # expect: Tests 107 passed
npm start
```

1. Sign in as a user who has tasks (for example Eve from earlier milestones). The dashboard shows her tiles and her next tasks. There is no Platform section.
2. Under **Project statistics**, pick a project. Compare the numbers with **GET /projects/{id}/stats** in Swagger (http://localhost:8080/swagger-ui.html): they match.
3. Open a project and choose the **Stats** tab: the same panel. Move a card to Done on the Board tab, then go back to Stats. The completion rate goes up.
4. Sign in as the Admin (`admin@taskflow.local` / `Admin12345`). The dashboard now has a **Platform** section.
5. Click **Users** in the top bar. Search for a name, filter by **Role: Manager**, sort by **Joined**.
6. Change someone's role with the dropdown. A message confirms it.
7. Turn off someone's **Account** switch and confirm. Then try to sign in as that person: "This account is disabled". Turn the switch back on.
8. Find your own row (marked "you"). Its role and switch cannot be changed.
