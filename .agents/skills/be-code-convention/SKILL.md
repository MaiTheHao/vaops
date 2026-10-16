---
name: be-code-convention
description: VAOPS backend code style and convention (Java 21 / Spring Boot DDD modular monolith). Use whenever writing, refactoring, reviewing, renaming, or formatting BACKEND Java code — controllers, services, entities, DTOs, mappers, repositories, exceptions, config, tests. Triggers: "code style", "convention", "clean code", "naming", "review code", "refactor cho sạch", "code có đúng rule không". Backend only — for Angular/TypeScript under `frontend/` use the `fe-code-convention` skill instead.
---

# Backend Code Style Convention (VAOPS)

Self-contained backend convention for this repo. Match surrounding code first; apply rules only to code you touch.

## Workflow

1. Identify the layer: `api` / `internal` / `infrastructure` / test, inside a module (`authentication`, `identity`, `authorization`) or in `core` / `shared`.
2. Write or edit following the sections below.
3. Self-review with the checklist.
4. Review mode: output `file:line — rule — fix`, most severe first. No praise padding.

## Priorities

1. Security and correctness.
2. The ArchUnit rules under `backend/src/test/java/c4f/vannang/vaops/architecture/` — hard, test-enforced boundaries.
3. Surrounding code in the file you are touching.
4. This skill's general rules.

## Layers

- `api/` = public facade to other modules (`service`, `dto`, `mapper`), present only when a module exposes something. `internal/` = private (`service`, `domain`, `dto`, `mapper`, `repository`). `infrastructure/web/` = HTTP adapter (`controller`, `dto`, `mapper`).
- `authentication` has **no** `api/` (only `internal/` + `infrastructure/web/`); `identity` and `authorization` have all three.
- Cross-module calls go through `*.api.*` only; never touch another module's `*.internal.*` or `*.infrastructure.*`.
- Real arrows: `authentication → identity.api`, `authentication → authorization.api`, `core → identity.api`. `identity`, `authorization` and `shared` import **no** module; no cycles.
- Enforced by ArchUnit (`ModuleBoundaryTest`, `ModuleEncapsulationTest`, `ModuleCycleTest`, `SharedBoundaryTest`, `CoreBoundaryTest`): `identity`/`authorization` are leaves, `shared` depends on no module, `core` on neither `authentication` nor `authorization`.

## Core rules

- **Controller thin:** validate → call one service method → map → return. No business logic, no repositories (`AuthenticationController.login/register`).
- **Constructor injection** (`@RequiredArgsConstructor`), no field `@Autowired`.
- **Service impls are package-private.** Interfaces are `public`; impls are declared without `public` (`class AuthenticationServiceImpl implements AuthenticationService`, `class UserServiceImpl implements UserService`) under `internal/service/impl/`. Tests live in the same package, which keeps them reachable.
- **Never return entities from the API.** Map to DTOs. MapStruct (`@Mapper(componentModel = "spring")`) is used for module-boundary mapping (`AuthorizationWebMapper`, `AuthorizationApiMapper`, `IdentityWebMapper`, `IdentityMapper`); hand-written mapping is also legitimate (`UserDtoMapper` is a `@Component`; controllers build web responses with `new` and build `*Command` records inline).
- **DTO naming is per-layer and inconsistent** — there is no single suffix rule:
  - `api/dto` → `*Request` / `*Query` / `*Dto` (`RegisterRequest`, `FindByIdQuery`, `UserDto`).
  - `internal/dto` → `*Command` / `*CommandResult` / `*Criteria` (`RegisterCommand`, `LoginCommandResult`, `UserSearchCriteria`).
  - `infrastructure/web/dto` → `*WebRequestDto` / `*WebResponseDto` (`RegisterWebRequestDto`), but names drift: `AssignPermissionsRequestDto` lacks the `Web` infix, and `identity` mixes `*WebResponseDto`, `*WebResponse`, `*WebRequestDto`, `*WebRequest`. Not every DTO is a record (`internal/dto/UserSearchCriteria` is a class).
- **Validation:** `@Valid` on `@RequestBody` parameters. Bean-validation constraints (`@NotBlank`, `@Size`, `@NotNull`, `@NotEmpty`) sit on **web DTO record components only** — `api/dto` and `internal/dto` carry none. Business validation lives in value objects (`AccountName` throws `ValidationException`) and entities (`User.validatePasswordStrength`).
- **Entities:** `@Entity @Table @Getter @NoArgsConstructor(access = AccessLevel.PROTECTED)`. `@Setter` appears **zero** times; `@Data` only on the four `@ConfigurationProperties` classes in `core/env/`. Behaviour lives on the entity (`User.recordFailedLogin`, `Role.assignPermission`, `RefreshToken.revoke`). Entities extend the `shared/base/` hierarchy (`BaseEntity`, `BaseAuditableEntity`, `BaseSoftDeletableEntity`, `BaseVersionedEntity`). Value objects are records that validate in a compact constructor and persist through JPA `AttributeConverter`s.
- **Transactions:** `@Transactional` on `*ServiceImpl` only, never controllers. Write services take class-level `@Transactional`; read-only API services take class-level `readOnly = true` with method-level `readOnly = true` overrides for queries. One deliberate exception: `UserServiceImpl.verifyCredentials` uses `REQUIRES_NEW, noRollbackFor = {…}` so a failed-login counter survives the thrown auth exception.
- **Exceptions:** typed exceptions in `shared/exception/` extend `AbstractPlatformException` and carry an `ErrorCode` (`shared/enumeration/ErrorCode.java` — status derives from the enum, e.g. `UNAUTHENTICATED→401`, `RESOURCE_NOT_FOUND→404`, `RESOURCE_ALREADY_EXISTS→409`). One `@RestControllerAdvice` — `core/web/advice/GlobalExceptionHandler` — reads `ex.getErrorCode().status()` and returns the shared `ErrorResponse` record (`timestamp, status, code, message, path, requestId, details`; `@JsonInclude(NON_NULL)`). Never swallow exceptions.
- **Config:** the four `@ConfigurationProperties` classes live in `core/env/` (`AuthProperties`, `CorsProperties`, `AppProperties`, `DatabaseProperties`) with `@Data @Component @Validated`, `@NotNull`/`@NotBlank` messages and `@Valid` for nested objects. Mask secrets with `@ToString.Exclude` and/or a hand-written `toString()`. No hard-coded secrets. Never log passwords, tokens, PII.

## Style

- Names express intent; classes `PascalCase`, members `camelCase`, constants `UPPER_SNAKE`.
- Prefer records, pattern `switch`, `List.of`. `var` only when the type is obvious.
- Small methods, early return over nesting. Return empty collections, never `null`; `Optional` only as return type.
- Comments explain *why*. No commented-out code. No wildcard or unused imports.

## Shape example

```java
@PostMapping("/register")
public ResponseEntity<RegisterWebResponseDto> register(@Valid @RequestBody RegisterWebRequestDto request) {
    RegisterCommandResult result = authenticationService.register(new RegisterCommand(
            request.accountName(), request.password(), request.displayName(), request.avatarUrl()));
    return ResponseEntity.status(HttpStatus.CREATED).body(new RegisterWebResponseDto(
            result.id(), result.accountName(), result.displayName(), result.avatarUrl()));
}

@Service
@RequiredArgsConstructor
class AuthenticationServiceImpl implements AuthenticationService {   // package-private
    private final IdentityUserAPIService identityUserAPIService;

    @Transactional
    public RegisterCommandResult register(RegisterCommand command) { /* … */ }
}
```

## Tests

- JUnit 5 + Mockito (`@ExtendWith(MockitoExtension.class)`, `@Mock`, `@InjectMocks`) + AssertJ. Controller slices use `@WebMvcTest` + `@AutoConfigureMockMvc(addFilters = false)` + `@MockitoBean`.
- ArchUnit rules live under `backend/src/test/java/c4f/vannang/vaops/architecture/`.
- There is **no** `@DataJpaTest` and **no** `@SpringBootTest` in the repo today.
- Naming is **mixed** — no single convention (`register_shouldCreateUserWithCorrectFields`, `register_ShouldSaveNewUser_WhenAccountNameIsAvailable`, `createRole_validBody_returnsCreated`). `@DisplayName` is used widely.
- Tests live in the same package as the class under test — this is how package-private impls stay testable.

## Review checklist

- [ ] Module/layer boundaries respected (`*.api.*` only; `core/` and `shared/` rules)
- [ ] No entity leaks; DTOs mapped at the right layer
- [ ] Constructor injection; `@Transactional` on `*ServiceImpl` only
- [ ] Typed exceptions → `ErrorResponse`; no secrets/PII in code or logs
- [ ] Clear names, small methods, no dead code
- [ ] Test added/updated
- [ ] Minimal diff, no unrelated reformatting

## Output rules

- Return complete, copy-ready code for changed files. No `// ...rest unchanged` in files meant to be pasted whole.
- State assumptions in one line. Ask only if a wrong guess would break a boundary or security rule.
- Cite a rule only when you reject or change something.
- Frontend (Angular/TypeScript under `frontend/`) is out of scope — use the `fe-code-convention` skill.
