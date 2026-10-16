---
name: fe-code-convention
description: VAOPS frontend code style and convention (Angular 22 standalone + signals, TypeScript, Tailwind v4) for the `frontend/` app. Use whenever writing, refactoring, reviewing, or formatting FRONTEND code — components, services, interceptors, models, templates, styles, routing. Triggers: "FE convention", "Angular style", "review component", "refactor component này", "signals", "interceptor", "Tailwind". Frontend only — for backend Java use the `be-code-convention` skill instead.
---

# Frontend Code Convention (VAOPS)

Goal: keep `frontend/` coherent with the patterns the app already uses. Rules are grounded in real files; gaps are labelled as gaps, not conventions.

## Workflow

1. Locate the change in `frontend/src/app/`: `core/` (api, mappers, services, context, constants, error), `pages/` (routed features, today only `auth/`), `shared/` (models, components).
2. Match the surrounding code; the rules below describe the repo's real shape, not generic Angular advice.
3. Backend Java question? Stop and use the `be-code-convention` skill instead.

## Structure & naming

- `core/` = singletons; `pages/<feature>/` = routed features; `shared/` = reusable UI + models. Pages do not import each other; `shared/` never imports a page.
- Files `kebab-case.type.ts`; classes `PascalCase`; interfaces have no `I` prefix.
- API models are plain `interface`s named `*Dto` / `*Req` / domain name — not `*Response`: `shared/models/auth.model.ts` → `LoginRequestDto`, `RegisterRequestDto`, `RegisterResponseDto`; `shared/models/profile.model.ts` → `UserProfile`, `UpdateProfileReq`, `ChangePasswordReq`.
- Component styles are essentially unused (`app.css` is empty); use inline Tailwind classes.

## Components & reactivity

- Standalone components; `signal`/`computed` for state, `input()`/`model()` for signal inputs.
- Every component sets `changeDetection: ChangeDetectionStrategy.Eager` explicitly (`app.ts`, `shared/components/input/input.component.ts`) — the repo opts out of Angular 22's default into CheckAlways.
- Prefer `inject()` (≈36 uses). Four constructor injections remain under `core/error/` plus one manual `Injector.get`; treat `inject()` as the direction, not an absolute.
- Global state lives in root singleton services holding signals (`core/services/app-config.service.ts`, `core/context/identity-context.service.ts`); cross-cutting events go over RxJS `Subject` buses (`event-bus.service.ts`, `domain-error-bus.service.ts`). `linkedSignal`, `resource`, `httpResource` are unused.
- Teardown is uneven: manual `Subscription` + `OnDestroy` in listeners, and several root-singleton `subscribe()` calls are never torn down (`core/context/identity-context.service.ts`, `pages/auth/auth.service.ts`). `takeUntilDestroyed` and the `async` pipe are currently unused — prefer signal-based or `takeUntilDestroyed` teardown for new code (a direction, not yet applied).

## Templates & forms

- Use `@if` / `@for` / `@switch`; `@for` must carry `track` (`toast.service.ts`). No business rules in templates.
- Forms are template-driven only: `FormsModule` + `[(ngModel)]` / `ngModelChange`. Reactive forms, `FormBuilder` and signal forms are not used.

## HTTP & errors

- All HTTP lives in `core/api/*.api.service.ts` via `inject(HttpClient)`; components never inject `HttpClient`. Base URL comes from `AppConfigService.apiUrl()`.
- Auth is HttpOnly cookies: calls set `withCredentials: true` (`core/api/auth.api.service.ts`, `core/api/profile.api.service.ts`). There is no auth/token interceptor; refresh happens inside the error interceptor.
- One functional interceptor, `httpErrorInterceptor` (`core/api/interceptors/http-error.interceptor.ts`, registered in `app.config.ts`), maps `ApiError` → `DomainError` (`core/mappers/api-error.mapper.ts`) and emits on `DomainErrorBusService`; it retries once after `AuthSessionService.refreshToken()`. Three listeners keyed by `actionType` (`core/error/listeners/`) are wired via `provideAppInitializer`. Client-side failures go to `GlobalErrorHandler`. Per-request opt-out uses an `HttpContextToken` (`core/api/request-error.policy.ts`).

## TypeScript, styles & routing

- `strict: true` + `strictTemplates` (`frontend/tsconfig.json`); prefer `unknown` + narrowing. `any` is still used in 5 files (e.g. `core/constants/app-event.const.ts`, `shared/components/dialogs/...`) — curbing it is a direction, not done.
- Tailwind v4 via PostCSS (`frontend/.postcssrc.json`); theme tokens in `frontend/src/styles.css`.
- Routing is centralised, static and eager in `frontend/src/app/app.routes.ts` (`provideRouter`); no lazy children.

## Tests & tooling

- Vitest + jsdom is configured (`angular.json` builder `@angular/build:unit-test`, `tsconfig.spec.json`), but there are zero `*.spec.ts` files — testing is a gap, not a convention.
- `.prettierrc` (`printWidth: 100`, `singleQuote`, Angular HTML parser) and `.editorconfig` exist, but there is no ESLint and Prettier is not wired into any script — formatting is a soft convention and existing code is not fully clean.
- Accessibility is low-coverage: only `toast.service.ts` uses `role="status"`, `aria-live`, `aria-label`; images use `[alt]`. Add ARIA for new interactive UI.

## Shape example

```ts
// pages/example/example.component.ts
@Component({
  selector: 'app-example',
  imports: [],
  templateUrl: './example.component.html',
  changeDetection: ChangeDetectionStrategy.Eager,
})
export class ExampleComponent {
  private readonly api = inject(ExampleApiService);
  protected readonly items = signal<ItemDto[]>([]);
}
```

## Self-check

- [ ] Lives in the right folder (`core/` vs `pages/` vs `shared/`), no cross-page import.
- [ ] Standalone + signals; `ChangeDetectionStrategy.Eager`; `inject()`; teardown considered.
- [ ] HTTP in a `*.api.service.ts` with `withCredentials`; errors flow through `httpErrorInterceptor`.
- [ ] Models named per repo (`*Dto` / `*Req` / domain), kebab-case files, no `I` prefix.
- [ ] Template-driven forms; `@if` / `@for` with `track`; inline Tailwind.

## Output rules

- Say which folder/file an edit belongs in, then the change; cite repo-relative paths when referencing existing code.
- Flag gaps honestly (`any`, no tests, no ESLint wiring) instead of presenting them as rules.
- Reply in the user's language.
