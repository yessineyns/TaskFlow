# Milestone 8: Kanban board

## What was implemented

The project page now opens on a **Board** tab, next to **List** (the table from Milestone 7) and **Members**.

- Three columns: **To Do**, **In Progress** and **Done**, each with a card count.
- Each card shows the title, priority, due date (red when overdue) and the assignee's initials.
- **Drag a card to another column** to change its status. The card moves straight away and the server is asked in the background.
- If the server refuses (no permission, network error), the card **goes back** where it was and a message explains why.
- If someone else changed the task first (**409**), the card goes back and the board **reloads**, so you see their change.
- Cards you are not allowed to move are locked: no drag handle and no menu. The rules match the backend: the assignee, reporter, project owner or an Admin can move a task.
- Each movable card has a **⋮ menu** with "Move to …". This lets you move cards with the keyboard or on a touch screen, where dragging is awkward.
- Filters on the board: text, priority, assignee. The status filter and the date filters stay on the List tab, because the columns already are the statuses.
- Click a card's title to open the task form from Milestone 7. **New task** works here too.

## Why it was built this way

- **Optimistic update with rollback.** Waiting for the server before moving a card makes dragging feel slow. The card moves at once, the state from before the move is kept, and if the request fails only that one card is put back. Other moves that succeeded in the meantime are not undone.
- **The version number protects against two people moving the same card.** Each move sends the version the board last saw. The server answers with the new version, which the board keeps, so the next move of that card is accepted. A stale board gets a 409 instead of silently overwriting someone else's move.
- **Cards are always sorted like the backend sorts them:** highest priority first, then earliest due date (no date last), then oldest. A moved card goes straight into its sorted place, so reloading never reshuffles the board. Dragging to reorder inside a column is turned off, because that order is not stored anywhere and would be lost on reload.
- **The board logic is pure functions** (`board-state.ts`: sort, move, replace). They are easy to test without any Angular setup, and the component stays small.
- **Angular CDK drag and drop.** It is part of Angular Material, already a dependency, and handles mouse and touch, previews and drop zones. The "Move to" menu covers keyboard users, since CDK drag and drop has no keyboard support of its own.
- **Tabs load lazily.** The Board and List tabs only fetch their tasks when opened, and a member change refreshes whichever one is open.

## Tests added

| Test | Tests | What it proves |
| --- | --- | --- |
| `board-state.spec.ts` | 4 | Sort order matches the backend (priority, due date with none last, age), a move puts the card in its sorted place and leaves the old state intact for rollback, moves to the same column or of unknown cards are ignored, the server version replaces the card |
| `board.spec.ts` | 6 | Three columns with counts; a move is shown at once, sends the current version (3), and keeps the server answer (version 4); a refused move is rolled back without reloading; a 409 rolls back and reloads; a member without rights cannot move a card (locked, no menu); the owner can move any card |

Total: 88 frontend tests (78 before), all passing. The backend is unchanged.

I also tested it in two headless browsers against the real backend. Olivia (the owner) dragged cards between columns, and the server confirmed each new status. Eve saw the three cards she has no rights on as locked. Olivia then moved one of Eve's cards through the API, and Eve dragged the same card on her stale board: she got the "changed by someone else" message, the card went back, and her board reloaded with Olivia's change. Eve also moved a card with the ⋮ menu. The priority filter on the board worked too. No console errors.

## How to test it (Windows PowerShell)

```powershell
git fetch
git checkout milestone/8-kanban-board

docker compose up -d db

# Terminal 1
cd backend
.\mvnw.cmd spring-boot:run

# Terminal 2
cd frontend
npm install
npm run test:ci        # expect: Tests 88 passed
npm start
```

1. Sign in as a Manager (for example Olivia from Milestone 7) and open a project with a few tasks. The **Board** tab opens first.
2. Drag a card from To Do to In Progress. It moves at once. Press **F5**: it is still there, so the server saved it.
3. Drag a Low card and a Critical card into the same column. Critical always lands on top.
4. Use a card's **⋮** menu and choose **Move to Done**.
5. **Two browsers:** open the same project as Olivia in a normal window and as Eve in a private window (Eve must be a member and the task must be assigned to her). In Olivia's window, move one of Eve's cards. In Eve's window, *without reloading*, drag that same card somewhere. Eve sees "This task was changed by someone else", the card snaps back, and the board shows Olivia's change.
6. As Eve, look at a card she neither reported nor is assigned to. It has no ⋮ menu and cannot be dragged.
7. Pick **High** in the Priority filter. Only High cards remain in each column.
