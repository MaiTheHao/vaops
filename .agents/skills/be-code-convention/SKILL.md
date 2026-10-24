---
name: be-code-convention
description: VAOPS backend code convention (Java 25 / Spring Boot, hexagonal + modular monolith). Use when writing, refactoring, reviewing, renaming or formatting BACKEND Java code — controllers, services, entities, DTOs, mappers, repositories, exceptions, config, tests. Triggers: "code style", "convention", "clean code", "naming", "review code", "refactor cho sạch", "code có đúng rule không". Swagger/OpenAPI and placement questions ("nên đặt ở đâu", "thuộc module nào") are opt-in, see References. Backend only — for Angular/TypeScript under `frontend/` use `fe-code-convention`.
---

# Backend Code Convention (VAOPS)

Match surrounding code first. Apply rules only to code you touch. Keep diffs minimal, no unrelated reformatting.

## Workflow

1. Identify the layer: `port` / `internal` / `infrastructure` / test, inside a module or in `core` / `shared`.
2. Read one neighbouring file in the same package and mimic it, unless it breaks `## Architecture`.
3. Write or edit following the rules below.
4. Review mode: output `file:line — rule — fix`, most severe first. No praise.
5. Opt-in topic (Swagger, placement)? Load it per the References table. Never load unprompted.

## Priorities

1. Security and correctness.
2. Architecture contract (below).
3. Surrounding code.
4. This skill's general rules.

## Architecture

Hexagonal + modular monolith. Modules: `authentication`, `identity`, `authorization`. Shared kernel: `core`, `shared`.

```
other modules ──► port ───────────┐
                                  ├──► internal   (domain + use cases)
HTTP / external ► infrastructure ─┘
```

- `internal/` = the hexagon core (`service`, `domain`, `dto`, `mapper`, `repository`). Private to the module. Imports neither `port` nor `infrastructure`, except the mapper exception below.
- `port/` = inbound API for **other modules** (`service`, `dto`, `mapper`, `event`, `util`; impls in `port/service/impl/`). It may use any `internal` code: map port DTO → internal command, call internal service, map back. Present only if the module exposes something.
- `infrastructure/` = adapters for many purposes. Main one: public web API in `infrastructure/web/` (`controller`, `dto`, `mapper`); other purposes get their own subpackage. It may use any `internal` code.
- `port` and `infrastructure` are peers: they never import each other.
- **Mapper exception (monolith trade-off):** `internal/mapper` may import its own module's outer DTO types (`port/dto`, `infrastructure/**/dto`) to convert them to internal types and map results back. Mappers only, DTO types only. Never outer services, impls or controllers. Mapping may live in `internal/mapper` or in the outer layer's `mapper`; follow the neighbouring code.
- Other modules call a module through its `*.port.*` only. Never touch foreign `internal` or `infrastructure`.
- Module deps: `authentication → identity.port, authorization.port`; `core → identity.port`. `identity`, `authorization`, `shared` import no module. No cycles. `authentication` has no `port/`.
- Not enforced by tests: review it. Check with `rg -n '^import c4f\.vannang\.vaops\.modules'` and `rg -n 'modules\.<m>\.(port|infrastructure)' <m>/internal --glob '!**/mapper/**'` (must be empty).
- Legacy drift, never copy, fix when touched: `ProfileController → port.service` (call `internal.service` instead).

## Rules

- **Controller thin:** validate → one service call → map → return. No business logic, no repositories.
- **Injection:** constructor only (`@RequiredArgsConstructor`), never field `@Autowired`.
- **Service impls are package-private;** interfaces are `public`. Tests sit in the same package.
- **Never return entities from the API.** Map to DTOs (MapStruct `componentModel = "spring"` or hand-written `@Component`).
- **DTO naming (new code only, never rename old code):**
  - `port/dto` → `*Request` / `*Query` / `*Dto`
  - `internal/dto` → `*Command` / `*CommandResult` / `*Criteria`
  - `infrastructure/web/dto` → `*WebRequest` / `*WebResponse`
  - Prefer records.
- **Validation:** `@Valid` on `@RequestBody`. Bean-validation annotations only on web DTO components. Business validation goes in value objects and entities.
- **Entities:** `@Entity @Table @Getter @NoArgsConstructor(access = PROTECTED)`; no `@Setter`, no `@Data`. Behaviour lives on the entity. Extend the `shared/base/` hierarchy. Value objects are records validated in the compact constructor, persisted via `AttributeConverter`.
- **Transactions:** `@Transactional` on `*ServiceImpl` only, never controllers. Write services: class-level. Read-only API services: class-level `readOnly = true`. Exception: `UserServiceImpl.verifyCredentials` uses `REQUIRES_NEW` + `noRollbackFor` so the failed-login counter survives. Do not "fix" it.
- **Exceptions:** typed exceptions in `shared/exception/` extend `AbstractPlatformException` and carry an `ErrorCode` (status derives from the enum). Only `core/web/advice/GlobalExceptionHandler` maps them to `ErrorResponse`. Never swallow exceptions.
- **Config:** `@ConfigurationProperties` classes live in `core/env/` with `@Validated`. Mask secrets (`@ToString.Exclude`). No hard-coded secrets. Never log passwords, tokens or PII.

## Style

- Names express intent. Small methods, early return over nesting.
- Prefer records, pattern `switch`, `List.of`. `var` only when the type is obvious.
- Return empty collections, never `null`. `Optional` only as a return type.
- Comments explain _why_. No commented-out code, wildcard or unused imports.

## Tests

- JUnit 5 + Mockito + AssertJ. Controller slices: `@WebMvcTest` + `@AutoConfigureMockMvc(addFilters = false)` + `@MockitoBean`.
- Test in the same package as the class under test. Use `@DisplayName`. Add or update a test with every behaviour change.

## Output

- Return complete, copy-ready code for changed files. No `// ...rest unchanged`.
- State assumptions in one line. Ask only if a wrong guess would break the architecture or a security rule.
- Cite a rule only when you reject or change something.

## References

Load a reference only when its trigger matches. Never load by default.

| File                                                  | Load when                                                                                                                     |
| ----------------------------------------------------- | ----------------------------------------------------------------------------------------------------------------------------- |
| [swagger-doc.md](references/swagger-doc.md)           | User explicitly asks to gen/add/update Swagger/OpenAPI docs (`@Operation`, `@Tag`, `@Schema`)                                 |
| [domain-reasoning.md](references/domain-reasoning.md) | User asks where something belongs: "nên đặt ở đâu", "thuộc module nào", "tách/gom service", "ai gọi ai", dependency direction |
