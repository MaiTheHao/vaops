# VAOPS Frontend

Angular 22 standalone application (Angular CLI 22.1.7, Angular core 22.1.5) with signals, Tailwind CSS 4, @ngx-translate 18 and @lucide/angular.

## Prerequisites

- Node.js `^24.15.0`
- pnpm `11.1.3` (enforced via `packageManager` in `package.json`)

Install dependencies:

```bash
pnpm install --frozen-lockfile
```

## Development server (live backend on :9001)

The production-like local setup proxies `/api` to the backend on `http://localhost:9001` and serves on `0.0.0.0:9002`:

```bash
# backend: http://localhost:9001
cd ../backend && ./scripts/run_mock.py

# frontend: http://localhost:9002  (proxy /api -> http://localhost:9001)
cd ../frontend && pnpm start:local
# equivalent: pnpm start (angular.json serve options: host 0.0.0.0, port 9002, proxyConfig proxy.conf.json)
```

- `frontend/proxy.conf.json` maps `/api` -> `http://localhost:9001` (HttpOnly auth cookies stay same-origin).
- `frontend/public/config.override.json` keeps `apiUrl: "/api"`.
- Demo accounts: `admin/Admin@123` (SUPER_ADMIN), `manager/Manager@123` (ADMIN), `operator/Operator@123` (OPERATIONS), `user/User@123` (USER).

### Routes

| Route | Access | Description |
| --- | --- | --- |
| `/auth` | guest guard (signed-in users go to `/home`) | Login / register |
| `/home` | authenticated | Dashboard: greeting, KPIs, role distribution, recent users/logins, quick actions |
| `/profile` | authenticated | Profile summary, edit display name/avatar (live preview), change password, delete account |
| `/users` | `USER:READ` | Users list (debounced search, filters, sort, paging), create/edit/view/toggle/delete, role assignment |
| `/roles` | `ROLE:READ` | Roles list/CRUD + grouped permission assignment matrix |
| `/permissions` | `PERMISSION:READ` | Permissions list (search, resource/action filters), CRUD |

Route guards: `authGuard` (session restore via `/v1/iam/profile`), `guestGuard` (`/auth` -> `/home` when signed in), `permissionGuard(code)` (redirects to `/home` with toast when denied). Session expiry is handled by `httpErrorInterceptor` (refresh on `TOKEN_EXPIRED`, redirect to `/auth?returnUrl=...` with notice when refresh fails).

## Building

```bash
pnpm build
```

Production build output goes to `dist/frontend/`. Initial bundle budget is 500 kB warning / 1 MB error; feature pages and the shell are lazy-loaded.

## Unit tests

Vitest via `@angular/build:unit-test`:

```bash
pnpm test:run   # ng test --watch=false (CI mode)
pnpm test       # watch mode
```

Specs cover IAM API services, identity/permission context, guards, pipes/utilities, form validators and diff helpers.

## End-to-end tests

Playwright suite in `../e2e` runs against the live app:

```bash
cd ../e2e
E2E_BASE_URL=http://localhost:9002 pnpm exec playwright test --reporter=line
```

## Docker

A production image is built with `frontend/Dockerfile` (multi-stage: pnpm build → nginx-unprivileged serving `nginx.conf` on port 4200):

```bash
docker build -t frontend:angular22 .
```

## Additional Resources

For more information on using the Angular CLI, including detailed command references, visit the [Angular CLI Overview and Command Reference](https://angular.dev/tools/cli) page.
