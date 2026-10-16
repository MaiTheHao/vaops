---
name: gen-swagger-doc
description: OPTIONAL, opt-in only. Generate clean Spring OpenAPI 3 (springdoc) annotations for VAOPS BE web controllers and Request/Response DTOs. Use ONLY when the user explicitly asks for Swagger / OpenAPI docs, e.g. "gen swagger", "thêm swagger doc", "document API này", "thêm @Operation/@Schema", "update swagger cho controller X". Do NOT use when merely writing, refactoring, reviewing, or renaming controllers/DTOs; do NOT add Swagger annotations unprompted. Backend only (Spring under backend/); there is no frontend API-documentation concern.
---

# Swagger Doc Generation (VAOPS)

Opt-in skill. No explicit request = no Swagger annotations. Scope = HTTP adapter only (`backend/src/main/java/.../infrastructure/web/controller`, `.../infrastructure/web/dto`). Never touch `api/`, `internal/`, or entities. Backend only — the frontend has no API-documentation concern. Annotate only what the user named; if unnamed, ask which controller(s).

## Workflow

1. **Scope:** list target controller(s); trace each endpoint's `*Request` / `*Response` records.
2. **Controller:** add annotations per rules below.
3. **DTOs:** annotate record components per rules below.
4. **Verify:** `mvn test-compile`. No logic, signature, or import-order changes beyond what the annotations need.

## Rules (P0, mandatory)

1. `@Operation(summary = "...")` only. Never `description`. Summary: short imperative phrase, ≤ 8 words ("Get user by ID").
2. `@Schema(description = ...)` = semantic purpose only. No validation wording ("required", "at least 8 chars", "max 256", "must not be empty"). springdoc derives these from `@NotBlank`, `@NotNull`, `@NotEmpty`, `@Size`, `@Min`, `@Max`.
3. Every `@RestController` has `@Tag(name = "...", description = "...")`.
4. Public endpoints (`/login`, `/register`, `/refresh`, `/hello`) get `@SecurityRequirements({})`. Never add per-endpoint `@SecurityRequirement` when a global scheme exists.
5. Annotate DTO record components with `@Schema(description = "...", example = "...")`.
6. **Never hand-write `@ApiResponse` content.** Declare only `responseCode` + `description`. Bodies are filled automatically by `errorResponseOpenApiCustomizer()` in `backend/src/main/java/c4f/vannang/vaops/core/config/OpenApiConfig.java`: it registers the `ErrorResponse` schema and injects content + dynamic examples into responses coded `{400, 401, 403, 404, 500}` that have no content yet. The real error body is `shared/exception/ErrorResponse` (record of `timestamp, status, code, message, path, requestId, details`).

## Clean-ness rules

- **Descriptions:** one short English phrase, no trailing period, no restating the field name ("User email address" ok; "email" / "The email field" not).
- **Keep the controller thin:** no more than `@Operation` + `@ApiResponses` (+ `@SecurityRequirements({})` if public) per method.
- **Explicit imports only:** no wildcard, no fully-qualified names inline.

## Known drift

Current repo reality — **not** enforced conventions. Do not present these as rules, and do not "fix" existing code to match the preferred direction unless asked.

- *Preferred:* skip `@Parameter` for self-evident params; use it only when it adds meaning. *Current:* path variables and query filters are annotated with `@Parameter` nearly everywhere (every UUID path variable, all filter/page params). Not yet applied.
- *Preferred:* `example` only when the format is not obvious (emails, IDs, codes, dates); omit for booleans, enums, nested objects. *Current:* booleans carry `example = "true"` and nested-object examples are written as JSON strings. Not yet applied.
- *Preferred:* document the success code plus business-specific errors; do not repeat generic 400/401/403/500 per method. *Current:* 401/403 are repeated on most methods even though the global customizer already covers them. Not yet applied.

## Shape example

```java
@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
@Tag(name = "Users", description = "User registration and profile management")
public class UserController {

    @PostMapping
    @Operation(summary = "Register a new user")
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "User created"),
        @ApiResponse(responseCode = "409", description = "Email already used")
    })
    public ResponseEntity<RegisterWebResponseDto> register(
            @Valid @RequestBody RegisterWebRequestDto req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.register(req));
    }
}
```

## Self-check

- [ ] Triggered by an explicit user request
- [ ] Only `summary` on `@Operation`; every controller has `@Tag`
- [ ] No validation wording in any `@Schema(description)`
- [ ] Public endpoints have `@SecurityRequirements({})`; protected ones have no redundant security annotation
- [ ] No hand-written `@ApiResponse` content; error schema comes from `OpenApiConfig`
- [ ] No logic/signature change; minimal diff; `mvn test-compile` passes

## Output rules

- Return complete, copy-ready code for each changed file. No `// ...rest unchanged`.
- State assumptions in one line (e.g. "generic error bodies are already handled by the customizer"). Ask only if the target controller/DTO set is unclear.
- Reply in the user's language.
