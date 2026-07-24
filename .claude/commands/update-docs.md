# Update Docs

Scan for changed files in `Api/` and `Client/` (relative to the last commit), then update the relevant high-level doc(s) in `docs/` — `ARCHITECTURE.md`, `CODING_STANDARDS.md`, `DECISIONS.md`, `WORKFLOWS.md`.

These docs are **narrative and high-level**, not a per-file/per-class reference — don't create a note per changed source file. Only touch a doc when the change affects something actually documented there: a cross-cutting pattern, a feature's data flow, a naming/error-handling convention, a "why" worth recording, or a release/deploy process.

## IMPORTANT: Plan First, Then Wait for Approval

You MUST follow this two-phase approach:

### Phase 1 — Research & Plan (read-only, no edits)

1. Run `git diff HEAD --name-only` to get the list of changed files.
2. Filter to only files under `Api/` or `Client/`.
3. Read each changed file and the current content of `docs/ARCHITECTURE.md`, `docs/CODING_STANDARDS.md`, `docs/DECISIONS.md`, `docs/WORKFLOWS.md`.
4. Decide, per changed file, whether it actually warrants a doc update — most small changes (bug fixes, minor refactors, one-off tweaks) don't. Skip anything that doesn't change an architectural pattern, a convention, a rationale, or a release process.
5. Present a plan to the user in this exact format:

```
## Docs Update Plan

| # | Doc                        | Section                | Reason                        |
|---|-----------------------------|-------------------------|--------------------------------|
| 1 | docs/ARCHITECTURE.md        | Conversation feature    | new SignalR event added        |
...

Files reviewed but not requiring a doc update: <list, with a one-line reason each>

Total: X doc sections to update.
```

6. **Stop and wait.** Do NOT make any changes yet. Ask the user: "Does this plan look correct? Type `yes` to proceed or tell me what to change."

### Phase 2 — Execute (only after user confirms)

Only after the user explicitly approves:

7. For each planned update, edit the relevant `docs/*.md` section in place — keep entries concise (a few sentences per feature/pattern, not exhaustive class-by-class detail). Match the existing tone: narrative prose with inline `code` references to real file/class names, not a wiki-style note per symbol.
8. If the change reflects a genuine architecture/process decision (not just an implementation detail), add a dated entry to `docs/DECISIONS.md` following its existing format (newest first, **Decision**/**Why**/**Commit** fields).
9. Finally, print a summary of which doc sections were created or updated.

## Rules

- Keep updates high-level — narrative architecture and rationale, not a reference manual. If you're about to write a per-file/per-class breakdown, stop; that level of detail belongs in the code itself, not `docs/`.
- Cross-link between the four docs with relative markdown links (`[DECISIONS.md](DECISIONS.md)`), not Obsidian wiki-links.
- When code and docs disagree, trust the code and fix the doc — don't leave stale content.
- Never delete a `DECISIONS.md` entry — supersede it with a new dated entry instead.
