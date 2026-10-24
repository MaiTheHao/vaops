---
name: fe-code-convention
description: VAOPS frontend skill (Angular 22 standalone + signals, TypeScript strict, Tailwind v4) for `frontend/`. Use whenever creating, writing, refactoring, reviewing or formatting FRONTEND code - projects, components, services, HTTP, interceptors, forms, DI, routing, SSR, ARIA, animations, styling, testing, CLI.
---

# Frontend Code Convention (VAOPS, Angular 22)

Rules are grounded in real files of `frontend/`. Gaps are labelled as gaps, not conventions. Deep API details live in `references/` (load on demand, not upfront).

## Workflow

1. Check Angular version (`ng version` / `package.json`) before advising; features differ per version.
2. Locate the change in `frontend/src/app/`: `core/` (api, mappers, services, context, constants, error), `pages/` (routed features, today only `auth/`), `shared/` (models, components).
3. Match surrounding code first; read the matching reference below only if the task needs it.
4. Scaffold with Angular CLI (`ng generate ...`) for consistency.
5. After generating code, run `ng build`; fix every error before finishing. Never skip.
6. Backend Java question? Stop and use `be-code-convention`.

## Structure & naming

- `core/` = singletons; `pages/<feature>/` = routed features; `shared/` = reusable UI + models. Pages never import each other; `shared/` never imports a page.
- Files `kebab-case.type.ts`; classes `PascalCase`; interfaces have no `I` prefix.
- API models are plain `interface`s: `*Dto` / `*Req` / domain name, not `*Response` (`shared/models/auth.model.ts` -> `LoginRequestDto`, `RegisterResponseDto`; `profile.model.ts` -> `UserProfile`, `UpdateProfileReq`).
- Angular v20+ "intent over role" naming is the direction for new files, but follow the surrounding files' suffixes first - see [naming-conventions.md](references/naming-conventions.md).
- Styles: inline Tailwind classes; `app.css` is empty; component CSS is essentially unused.

## Components & reactivity

- Standalone only. `signal`/`computed` for state; `input()` / `output()` / `model()` for I/O; `inject()` for DI (constructor injection remains only in `core/error/`; treat `inject()` as the direction).
- **Omit `changeDetection`**: Angular 22 default is OnPush. Never add `ChangeDetectionStrategy.Eager` (it opts into CheckAlways). Set a strategy only if a component must be checked on every CD pass.
- Global state = root singleton services holding signals (`core/services/app-config.service.ts`, `core/context/identity-context.service.ts`). Cross-cutting events = RxJS `Subject` buses (`event-bus.service.ts`, `domain-error-bus.service.ts`).
- `linkedSignal`, `resource`, `httpResource` are unused today; allowed for new code when they fit (derived writable state / async data into signals).
- Teardown is uneven: some root singletons `subscribe()` without teardown (`identity-context.service.ts`, `pages/auth/auth.service.ts`). New code: signals or `takeUntilDestroyed`; avoid manual `Subscription` + `OnDestroy`.
- Effects only for logging / third-party DOM work (`afterRenderEffect`); never to sync state that `computed`/`linkedSignal` can derive.

| Topic | Reference |
|---|---|
| Anatomy, metadata, control flow | [components.md](references/components.md) |
| Signal inputs, transforms, `model()` | [inputs.md](references/inputs.md) |
| Signal outputs, custom events | [outputs.md](references/outputs.md) |
| Host bindings, attribute injection | [host-elements.md](references/host-elements.md) |
| `signal`, `computed`, `untracked` | [signals-overview.md](references/signals-overview.md) |
| `linkedSignal` | [linked-signal.md](references/linked-signal.md) |
| `resource` | [resource.md](references/resource.md) |
| `effect`, `afterRenderEffect` | [effects.md](references/effects.md) |

## Templates & forms

- `@if` / `@for` / `@switch` only; `@for` must have `track`. No business rules in templates.
- Format values with pipes in templates ([pipes.md](references/pipes.md)); outside templates use plain functions, not injected pipe classes.
- **Existing forms**: template-driven (`FormsModule`, `[(ngModel)]`/`ngModelChange`) - keep that strategy, do not mix.
- **New forms**: prefer Signal Forms (stable in v22) - [signal-forms.md](references/signal-forms.md). Reactive forms only for complex legacy cases ([reactive-forms.md](references/reactive-forms.md)); template-driven reference: [template-driven-forms.md](references/template-driven-forms.md).

## HTTP & errors

- All HTTP lives in `core/api/*.api.service.ts` via `inject(HttpClient)`; components never inject `HttpClient`. Base URL from `AppConfigService.apiUrl()`.
- Auth = HttpOnly cookies: set `withCredentials: true` (`auth.api.service.ts`, `profile.api.service.ts`). No auth/token interceptor; refresh happens inside the error interceptor.
- One functional interceptor `httpErrorInterceptor` (`core/api/interceptors/http-error.interceptor.ts`, registered in `app.config.ts`): maps `ApiError` -> `DomainError` (`core/mappers/api-error.mapper.ts`), emits on `DomainErrorBusService`, retries once after `AuthSessionService.refreshToken()`.
- Three listeners keyed by `actionType` (`core/error/listeners/`) wired via `provideAppInitializer`. Client-side failures -> `GlobalErrorHandler`. Per-request opt-out via `HttpContextToken` (`core/api/request-error.policy.ts`).
- Reference: [http-client.md](references/http-client.md).

## Dependency injection

Default `providedIn: 'root'`; use `InjectionToken` for non-class deps; call `inject()` only in injection context.

- [di-fundamentals.md](references/di-fundamentals.md) | [creating-services.md](references/creating-services.md) | [defining-providers.md](references/defining-providers.md) | [injection-context.md](references/injection-context.md) | [hierarchical-injectors.md](references/hierarchical-injectors.md)

## Routing

- Centralised, static, eager in `frontend/src/app/app.routes.ts` (`provideRouter`); no lazy children today. New large features may use lazy `loadComponent` / `loadChildren`.
- [define-routes.md](references/define-routes.md) | [loading-strategies.md](references/loading-strategies.md) | [show-routes-with-outlets.md](references/show-routes-with-outlets.md) | [navigate-to-routes.md](references/navigate-to-routes.md) | [route-guards.md](references/route-guards.md) | [data-resolvers.md](references/data-resolvers.md) | [router-lifecycle.md](references/router-lifecycle.md) | [rendering-strategies.md](references/rendering-strategies.md) | [route-animations.md](references/route-animations.md)

## TypeScript & styling

- `strict: true` + `strictTemplates`; prefer `unknown` + narrowing. `any` still in 5 files (e.g. `core/constants/app-event.const.ts`, `shared/components/dialogs/...`) - curbing it is a direction, not done.
- Tailwind v4 via PostCSS (`frontend/.postcssrc.json`); theme tokens in `frontend/src/styles.css`.
- Animations: native CSS first, legacy DSL only if required.
- [tailwind-css.md](references/tailwind-css.md) | [component-styling.md](references/component-styling.md) | [angular-animations.md](references/angular-animations.md)

## Accessibility

Low coverage today: only `toast.service.ts` uses `role="status"`, `aria-live`, `aria-label`; images use `[alt]`. Add ARIA to all new interactive UI; for custom Accordion/Listbox/Combobox/Menu/Tabs/Toolbar/Tree/Grid use [angular-aria.md](references/angular-aria.md).

## Tests & tooling

- Vitest + jsdom configured (`angular.json` `@angular/build:unit-test`, `tsconfig.spec.json`) but zero `*.spec.ts` - testing is a gap, not a convention. New code should ship with specs.
- `.prettierrc` (`printWidth: 100`, `singleQuote`, Angular HTML parser) + `.editorconfig` exist; no ESLint, Prettier not wired into scripts - formatting is soft.
- [testing-fundamentals.md](references/testing-fundamentals.md) | [component-harnesses.md](references/component-harnesses.md) | [router-testing.md](references/router-testing.md) | [e2e-testing.md](references/e2e-testing.md)
- [cli.md](references/cli.md) | [migrations.md](references/migrations.md) | [mcp.md](references/mcp.md) | [environment-configuration.md](references/environment-configuration.md)
- New project (rare): user-specified version -> `npx @angular/cli@<v> new <name>`; else `ng version` ok -> `ng new <name>`; else `npx @angular/cli@latest new <name>`.
- Missing detail: https://angular.dev/guide/components

## Shape example

```ts
// pages/example/example.component.ts
@Component({
  selector: 'app-example',
  imports: [],
  templateUrl: './example.component.html',
})
export class ExampleComponent {
  private readonly api = inject(ExampleApiService);
  protected readonly items = signal<ItemDto[]>([]);
}
```

## Self-check

- [ ] Right folder (`core/` vs `pages/` vs `shared/`), no cross-page import.
- [ ] Standalone + signals + `inject()`; no `changeDetection`; teardown considered.
- [ ] HTTP in `*.api.service.ts` with `withCredentials`; errors via `httpErrorInterceptor`.
- [ ] Models `*Dto` / `*Req` / domain, kebab-case files, no `I` prefix.
- [ ] `@if` / `@for` with `track`; inline Tailwind; forms match strategy (new = Signal Forms).
- [ ] ARIA on new interactive UI; `ng build` passes.

## Output rules

- State the folder/file first, then the change; cite repo-relative paths.
- Flag gaps honestly (`any`, no tests, no ESLint) instead of presenting them as rules.
- Reply in the user's language.