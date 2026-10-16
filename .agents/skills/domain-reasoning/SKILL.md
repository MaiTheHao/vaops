---
name: domain-reasoning
description: Analyze where a business capability, use case, domain concept, service, or class should live in the VAOPS modular monolith (modules authentication / identity / authorization, core + shared, layers api / internal / infrastructure — authentication has no `api/` and only `internal/` + `infrastructure/web/`, while identity and authorization have all three). Offers 2-3 viable placement options with trade-offs and concrete evidence from the code, then a recommendation. Use whenever the user asks "nên đặt ở đâu", "thuộc module nào", "tách service chưa", "nên nằm ở layer nào", "có nên gom/tách", "ai gọi ai", dependency direction, module boundary, or is deciding between places for new logic, even if they don't say "architecture". Not for code style / formatting / naming questions (use `be-code-convention`) and not for OpenAPI annotation work (use `gen-swagger-doc`).
---

# Domain Placement Reasoning (VAOPS)

Goal: help the user decide *where* something belongs. Give options, not a verdict set in stone. Every claim is backed by evidence.

## Workflow

1. **Restate** the capability in one line: what it does, who triggers it, what data it touches.
2. **Gather evidence** before opining (read the repo; don't guess):
   - Related packages/classes (`rg`/`find`); who imports whom (`rg "import c4f.vannang.vaops.modules"`) for real dependency direction.
   - ArchUnit rules under `backend/src/test/java/c4f/vannang/vaops/architecture/` (8 rules, 5 files); design doc `local/dac_ta_modules.md`; walkthrough `local/agents/walkthroughs/2026-10-03-vaops-module-boundaries.md`.
   - Data ownership (which entity/table it reads or writes); transaction scope (what must commit together).
   If code is not available, say so and mark conclusions as assumptions.
3. **Score** against the criteria below.
4. **Propose 2-3 options** (include the "do nothing / keep as is" option when viable).
5. **Recommend one** and state what would change the recommendation.

## Criteria

| Criterion | Question |
|---|---|
| Cohesion | Does it change for the same reason as the code around it? |
| Data ownership | Does the owning module hold the data it needs? |
| Dependency direction | Does placement keep arrows inward / toward leaves (no cycles; `identity` and `authorization` stay leaves)? |
| Transaction boundary | Does one use case need one atomic commit across this? |
| Reuse | Is there a second real consumer today (not hypothetical)? |
| Cost | Files touched, new public API surface, test changes |

Real arrows today: `authentication → identity.api`, `authentication → authorization.api`, `core → identity.api`; `identity`, `authorization` and `shared` import no module; no cycles. Enforced by `ModuleBoundaryTest` (identity/authorization are leaves), `ModuleEncapsulationTest` (nothing outside a module may touch its `.internal..`), `ModuleCycleTest`, `SharedBoundaryTest`, `CoreBoundaryTest`.

Heuristics:
- Rule about one aggregate/concept → `internal/domain` of the owning module.
- Orchestrates several modules or steps → `internal/service` of the module that owns the user-facing flow.
- Pure technical detail (JPA, JWT, HTTP client) → `infrastructure`.
- Used by 2+ modules and no business meaning → `shared`, which must depend on no module (`base`, `dto`, `enumeration`, `exception`, `feature`, `repository`, `specification`, `util`); anything with business meaning does not go to `shared`.
- Cross-cutting technical infrastructure → `core/` (`config`, `constant`, `env`, `web/advice`, `web/filter`); `core/` may depend on a module's `api`.
- Cross-module need → call the other module's `*.api.*`; never reach into `*.internal.*` or `*.infrastructure.*`. Don't extract a new module/service for a single caller — duplicate once, abstract on the second real use.

## Output format

```
**Capability:** <one line>

**Evidence**
- <fact> — `path/File.java:line` or command output

**Option A — <name>:** Where: <module/layer/class> | Pros: ... | Cons: ... | Fits when: <condition>
**Option B — <name>:** ...

**Recommendation:** Option X — <why, tied to evidence>
**Would flip to Option Y if:** <condition>
**Next step:** <smallest concrete action>
```

Rules:
- Each evidence line is checkable: file path, import, rule, or observed behavior — no "generally best practice"; separate **facts** (seen in code) from **assumptions** (inferred) and label assumptions.
- Options must differ in substance (different module/layer/boundary), not wording. Keep it short: bullets over prose, no lecture on DDD. Reply in the user's language.

## Worked example (compact)

**Capability:** verify credentials on login.

**Evidence**
- Password hash lives in `identity`'s user entity (data owner).
- `authentication` already imports `identity.api`; `identity` imports nothing from `authentication` (direction OK).

**Option A — `verifyCredentials` in `identity`:** Pros: next to the data, keeps `identity` a leaf, reusable. Cons: adds a public facade method.
**Option B — in `authentication`:** Pros: no new facade method. Cons: needs `identity` to expose hash/entity, leaking internals. **Option C — in `authorization`:** Cons: wrong reason to change (permissions, not identity); adds a cross-module edge.

**Recommendation:** A — owns the data and preserves the leaf rule; token issuing and default-role orchestration stay in `authentication`.
**Would flip to B if:** identity must stay free of any password policy.
