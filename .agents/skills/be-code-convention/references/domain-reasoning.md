# Domain Placement Reasoning

Decide *where* a capability, use case, domain concept, service or class belongs. Give options, not a verdict. Every claim needs evidence. Reply in the user's language.

## Workflow

1. **Restate** the capability in one line: what it does, who triggers it, what data it touches.
2. **Gather evidence** before opining. Read the repo, never guess:
   - Related packages/classes (`rg` / `find`).
   - Real dependency direction: `rg -n '^import c4f\.vannang\.vaops\.modules'`.
   - Layer and module contract: `SKILL.md` → `## Layers`.
   - Data ownership (entity/table read or written) and transaction scope (what must commit together).
   - No code available? Say so and label conclusions as assumptions.
3. **Score** against the criteria.
4. **Propose 2-3 options** that differ in substance (module / layer / boundary). Include "keep as is" when viable.
5. **Recommend one** and state what would flip it.

## Criteria

| Criterion | Question |
|---|---|
| Cohesion | Does it change for the same reason as the code around it? |
| Data ownership | Does the owning module hold the data it needs? |
| Dependency direction | Does it keep arrows toward leaves, no cycles, `identity` and `authorization` leaves? |
| Transaction boundary | Does one use case need one atomic commit across this? |
| Reuse | Is there a second real consumer today (not hypothetical)? |
| Cost | Files touched, new public API surface, test changes |

## Heuristics

- Rule about one aggregate/concept → `internal/domain` of the owning module.
- Orchestrates several modules or steps → `internal/service` of the module owning the user-facing flow.
- Pure technical detail (JPA, JWT, HTTP client) → `infrastructure`.
- Used by 2+ modules, no business meaning → `shared`. Anything with business meaning never goes to `shared`.
- Cross-cutting technical infrastructure (`config`, `env`, `web/advice`, `web/filter`) → `core`.
- Cross-module need → call the other module's `*.port.*`, never `*.internal.*` or `*.infrastructure.*`.
- Single caller → do not extract a new module/service. Duplicate once, abstract on the second real use.

## Output format

​```
**Capability:** <one line>

**Evidence**
- <fact> — `path/File.java:line` or command output

**Option A — <name>:** Where: <module/layer/class> | Pros: ... | Cons: ... | Fits when: <condition>
**Option B — <name>:** ...

**Recommendation:** Option X — <why, tied to evidence>
**Would flip to Option Y if:** <condition>
**Next step:** <smallest concrete action>
​```

- Each evidence line is checkable: file path, import, rule or observed behaviour. No "generally best practice".
- Separate **facts** (seen in code) from **assumptions** (inferred) and label assumptions.
- Bullets over prose. No lecture on DDD.

## Example (compact)

**Capability:** verify credentials on login.
**Evidence:** password hash lives in `identity`'s user entity; `authentication` already imports `identity.port`; `identity` imports nothing from `authentication`.
**Option A — in `identity`:** next to the data, keeps `identity` a leaf, reusable; adds one facade method.
**Option B — in `authentication`:** no new facade method; `identity` must expose the hash, leaking internals.
**Option C — in `authorization`:** wrong reason to change; adds a cross-module edge.
**Recommendation:** A. Token issuing and default-role orchestration stay in `authentication`.
**Would flip to B if:** `identity` must stay free of any password policy.