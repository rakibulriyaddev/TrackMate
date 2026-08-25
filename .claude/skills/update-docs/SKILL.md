---
name: update-docs
description: Scan recent Api/Client changes and propose, then apply, updates to the four narrative docs in docs/ and the CLAUDE.md files. Use after landing a feature/architecture-level change, when asked to sync/update docs, or when docs might have drifted from code.
---

Scan for changed files in `Api/` and `Client/` (relative to the last commit that touched the doc set, not just the working tree), then update the relevant high-level doc(s) — `docs/ARCHITECTURE.md`, `docs/CODING_STANDARDS.md`, `docs/DECISIONS.md`, `docs/WORKFLOWS.md`, `README.md`, `Api/CLAUDE.md`, `Client/android-native/CLAUDE.md` (doesn't exist yet as of 2026-08-25 — the frontend was just rewritten from Flutter to native Kotlin/Compose; create it once frontend conventions are documented).

These docs are **narrative and high-level**, not a per-file/per-class reference — don't create a note per changed source file. Only touch a doc when the change affects something actually documented there: a cross-cutting pattern, a feature's data flow, a naming/error-handling convention, a "why" worth recording, or a release/deploy process.

## IMPORTANT: Plan First, Then Wait for Approval

You MUST follow this two-phase approach:

### Phase 1 — Research & Plan (read-only, no edits)

1. Find the base ref to diff from — the last commit that touched the doc set, not `HEAD` (this repo commits automatically without asking, so `git diff HEAD --name-only` is almost always empty and would silently miss everything):
   ```
   git log -1 --format=%H -- docs/ CLAUDE.md Api/CLAUDE.md Client/android-native/CLAUDE.md README.md
   ```
   Diff from that hash to `HEAD`: `git diff <hash> HEAD --name-only`. If the doc set has never been touched, fall back to a reasonable recent range (e.g. last 20 commits) and say so in the plan.
2. Filter to only files under `Api/` or `Client/`.
3. Read each changed file and the current content of all seven docs listed above.
4. Decide, per changed file, whether it actually warrants a doc update — most small changes (bug fixes, minor refactors, one-off tweaks) don't. Skip anything that doesn't change an architectural pattern, a convention, a rationale, or a release process. A change to backend/frontend-specific conventions (DI wiring, ViewModel state shape, naming) belongs in `Api/CLAUDE.md`/`Client/android-native/CLAUDE.md`, not just `docs/`.
5. Present a plan to the user in this exact format:

```
## Docs Update Plan

| # | Doc                        | Section                | Reason                        |
|---|-----------------------------|-------------------------|--------------------------------|
| 1 | docs/ARCHITECTURE.md        | Conversation feature    | new SignalR event added        |
| 2 | Api/CLAUDE.md               | Conventions             | new DI registration pattern    |

Files reviewed but not requiring a doc update: <list, with a one-line reason each>

Total: X doc sections to update.
```

If zero files qualify, still print the plan table (empty) and the reviewed-but-skipped list, then state "Nothing to update" instead of silently exiting.

6. **Stop and wait.** Do NOT make any changes yet. Ask the user: "Does this plan look correct? Type `yes` to proceed or tell me what to change."

### Phase 2 — Execute (only after user confirms)

Only after the user explicitly approves:

7. For each planned update, edit the relevant doc section in place — keep entries concise (a few sentences per feature/pattern, not exhaustive class-by-class detail). Match the existing tone: narrative prose with inline `code` references to real file/class names, not a wiki-style note per symbol.
8. If the change reflects a genuine architecture/process decision (not just an implementation detail — ask "would a future reader need this explained, or is it obvious from the diff alone?"), add a dated entry to `docs/DECISIONS.md` following its existing format (newest first, **Decision**/**Why**/**Commit** fields). Never delete or edit an old entry to reverse it — add a new entry with a **Superseded** marker on the old one instead.
9. Since this repo commits automatically without asking, stage and commit the doc edits themselves as their own commit (e.g. `docs: sync docs with <short summary>`) rather than leaving them uncommitted.
10. Finally, print a summary of which doc sections were created or updated.

## Rules

- Keep updates high-level — narrative architecture and rationale, not a reference manual. If you're about to write a per-file/per-class breakdown, stop; that level of detail belongs in the code itself, not `docs/`.
- Cross-link between docs with relative markdown links (`[DECISIONS.md](DECISIONS.md)`), not Obsidian wiki-links.
- When code and docs disagree, trust the code and fix the doc — don't leave stale content.
- Never delete a `DECISIONS.md` entry — supersede it with a new dated entry instead.
- Paths in this file are repo-root-relative; run from the repo root.
