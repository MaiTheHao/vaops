# VAOPS Frontend

Angular 22 standalone application (Angular CLI 22.1.7, Angular core 22.1.5) with signals, Tailwind CSS 4 and @ngx-translate 18.

## Prerequisites

- Node.js `^24.15.0`
- pnpm `11.1.3` (enforced via `packageManager` in `package.json`)

Install dependencies:

```bash
pnpm install --frozen-lockfile
```

## Development server

To start a local development server, run:

```bash
pnpm start
```

Once the server is running, open your browser and navigate to `http://localhost:4200/`. The application will automatically reload whenever you modify any of the source files.

## Code scaffolding

Angular CLI includes powerful code scaffolding tools. To generate a new component, run:

```bash
pnpm exec ng generate component component-name
```

For a complete list of available schematics (such as `components`, `directives`, or `pipes`), run:

```bash
pnpm exec ng generate --help
```

## Building

To build the project run:

```bash
pnpm run build
```

This will compile the project and store the build artifacts in the `dist/frontend/` directory. By default, the production build optimizes the application for performance and speed.

## Running unit tests

Unit tests run with the [Vitest](https://vitest.dev/) test runner:

```bash
pnpm test
```

Currently the project has no `*.spec.ts` / `*.test.ts` files yet; `pnpm test` will report "No tests found" until the first spec is added.

## Docker

A production image is built with `frontend/Dockerfile` (multi-stage: pnpm build → nginx-unprivileged serving `nginx.conf` on port 4200):

```bash
docker build -t frontend:angular22 .
```

## Additional Resources

For more information on using the Angular CLI, including detailed command references, visit the [Angular CLI Overview and Command Reference](https://angular.dev/tools/cli) page.
