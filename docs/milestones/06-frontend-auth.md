# Milestone 6: Frontend foundation and auth

## What was implemented

The Angular app now has a real structure, an Angular Material theme, and working sign-in.

| Route | Who | What it shows |
| --- | --- | --- |
| `/login` | Signed out | Sign-in form. Wrong credentials show the server's message. |
| `/register` | Signed out | Sign-up form with the same password rule as the backend |
| `/dashboard` | Signed in | Welcome page with your name and role (the real dashboard comes in Milestone 9) |
| `/projects` | Signed in | Placeholder until Milestone 7 |
| `/admin` | Admins only | Placeholder until Milestone 9 |
| anything else | Signed in | "Page not found" |

Signed-in pages share a top bar with navigation and an account menu (name, email, role, Sign out). The **Users** link only appears for Admins.

### Code layout

```
src/app/
├── core/                    Used everywhere, loaded once
│   ├── api.ts               API_BASE = /api/v1
│   ├── auth/                AuthService, models, guards
│   └── http/                Interceptors, ProblemDetail helpers
├── layout/shell/            Top bar + <router-outlet> for signed-in pages
└── features/                One folder per screen, each lazy-loaded
    ├── auth/login, auth/register
    ├── home, placeholder, not-found
```

## How sign-in works

1. **Login or register** calls the backend, which returns a token, how long it is valid for, and the user's profile.
2. **`AuthService`** keeps that session in a signal (so the screen updates by itself) and in `localStorage` (so a page reload keeps you signed in). It stores the expiry time, so a stale session is dropped when the app starts or a guard runs.
3. **`authInterceptor`** adds `Authorization: Bearer <token>` to every `/api/v1/...` call, and never to any other site.
4. **`unauthorizedInterceptor`** catches any **401** from the API (other than a failed login), drops the session and sends you to `/login?returnUrl=...&expired=true`, where a banner explains what happened.
5. **On startup**, the app calls `GET /auth/me` with the saved token before the first page appears. A role an Admin changed shows up straight away, and a token the server no longer accepts sends you to login.
6. **Guards:** `authGuard` protects signed-in pages and remembers where you were going. `guestGuard` keeps signed-in users away from login and register. `roleGuard('ADMIN')` protects `/admin`.

## Why it was built this way

- **Signals for state, not a state library.** One service with a few signals is all an auth session needs. NgRx would add a lot of code for no gain at this size.
- **Functional interceptors and guards.** This is the current Angular style. They are small, plain functions, and they are easy to test with `TestBed.runInInjectionContext`.
- **Two interceptors, one job each.** One attaches the token and the other reacts to 401. Each is a few lines and can be tested on its own.
- **`canMatch` for `/admin`.** Other users never even download the admin page's code. The backend still checks every request, so hiding things on screen is only for convenience, never for security.
- **No open redirect.** After login, `returnUrl` is only followed when it is a path inside the app, so a link like `/login?returnUrl=https://evil.example` cannot send people elsewhere.
- **Server errors land where they belong.** The backend's RFC 7807 errors are turned into a message in one helper. Field errors from a 400 are shown under the matching field, and "email already registered" (409) appears under the email field.
- **Validation matches the backend.** The registration form uses the same rules (required fields, email format, 8 to 72 characters with a letter and a digit), so most mistakes are caught before the request is sent. The backend stays the final judge.
- **Every page is lazy-loaded.** The first download is about 80 kB compressed. Each screen loads when it is first opened.
- **Token in `localStorage`, as the design chose.** It is simple and survives a reload. The risk of script injection is kept low by Angular's automatic escaping, never binding raw HTML, and the 60-minute token lifetime. The design notes an httpOnly cookie as a future upgrade.

## Tests added

All frontend tests use Vitest through `ng test`.

| Test | Tests | What it proves |
| --- | --- | --- |
| `auth.service.spec.ts` | 10 | Login and register store the session, a failed login stores nothing, reload restores the session, an expired or corrupt session is ignored, logout clears it, a session that expires while the app is open is dropped, role checks, `/auth/me` refresh picks up a new role |
| `auth.guards.spec.ts` | 5 | Redirect to login with `returnUrl`, signed-in users skip login, only the listed roles pass `roleGuard` |
| `auth.interceptor.spec.ts` | 6 | Token added to API calls only, not to other sites, not when signed out, a 401 ends the session, a 401 on login does not, a 403 does not |
| `problem.spec.ts` | 5 | Error messages from `detail`/`title`, the "server unreachable" message, field errors placed on the right controls |
| `return-url.spec.ts` | 8 | Internal paths kept, external or tricky URLs replaced by `/dashboard` |
| `login.spec.ts` | 4 | No request while invalid, success goes to `returnUrl`, wrong password shows the server message, "session ended" banner |
| `register.spec.ts` | 5 | Password rule matches the backend, mismatched passwords stopped, confirmation not sent, 409 under the email field, 400 field errors under their fields |
| `app.spec.ts` | 4 | With the real routes: signed-out visitors go to login, signed-in users see the shell, non-admins are kept out of `/admin` and do not see the Users link, admins get in |

Total: 47 frontend tests, all passing. The backend is unchanged (84 unit and 44 integration tests).

I also ran the real app (backend + `ng serve`) in a headless browser and checked each flow: redirect with `returnUrl`, wrong password, sign-in, reload, sign out, registration with mismatched and then matching passwords, a non-admin opening `/admin`, a bad token on reload, and a duplicate email.

## How to test it (Windows PowerShell)

Stop any running backend or frontend with **Ctrl+C**, then:

```powershell
git fetch
git checkout milestone/6-frontend-auth

docker compose up -d db

# Terminal 1: backend
cd backend
.\mvnw.cmd spring-boot:run

# Terminal 2: frontend (npm install picks up Angular Material)
cd frontend
npm install
npm run test:ci        # expect: Tests 47 passed
npm start
```

If port 8080 is still taken by Oracle, start the backend with `$env:SERVER_PORT=8081` and change `8080` to `8081` in `frontend/proxy.conf.json`.

Then open http://localhost:4200:

1. You land on **/login** because you are not signed in. Open http://localhost:4200/projects instead: the address keeps `?returnUrl=%2Fprojects`.
2. Sign in with a wrong password. The red banner shows "Invalid email or password".
3. Sign in as the Admin (`admin@taskflow.local` / `Admin12345`). You go to **Projects**, the page you asked for. The top bar shows **Users** because you are an Admin.
4. Press **F5**. You stay signed in.
5. Open the account menu (top right) and choose **Sign out**.
6. Choose **Create one**, fill in the form with two different passwords, and see "The passwords do not match". Fix it and create the account. You land on the dashboard as an Employee, with no **Users** link.
7. Type http://localhost:4200/admin in the address bar. You are sent back to the dashboard.
8. Sign out and try to register again with the same email. "An account with this email already exists" appears under the email field.
9. To see an expired session: sign in, then in DevTools (F12) > Application > Local Storage, change the `token` inside `taskflow.session` to anything else and reload. The startup check is refused, so you go to the login page. (When a token runs out while you are using the app, you also see a "session has ended" banner.)
