---
name: update-docs-since
description: Analyze all commits since the last saved watermark date, update the repo's narrative docs (docs/*.md, CLAUDE.md files) for anything architectural/decision/workflow-worthy, then advance the watermark to today. Use when the user asks to "sync docs since last time", "catch up docs", or run this skill by name — it self-tracks what's already been covered so nothing is re-analyzed twice.
last_analyzed: 2026-11-24 23:01:00
---

State lives in this file's frontmatter: `last_analyzed` (format `YYYY-MM-DD HH:MM:SS`, local time). Every run analyzes commits strictly after that timestamp, then — only after successful doc updates (or a confirmed no-op) — rewrites `last_analyzed` to the current local date+time. Never edit `last_analyzed` for any other reason.

## Phase 1 — Research & Plan (read-only, no edits)

1. Read `last_analyzed` from this file's own frontmatter (top of this file).
2. List commits since that timestamp, touching backend/frontend code:
   ```
   git log --since="<last_analyzed>" --format="%H %ad %s" --date=iso-strict -- Api/ Client/
   ```
   If empty, skip to step 6 and report "no commits since <last_analyzed>".
3. For the full commit range, get the diff:
   ```
   git diff <oldest_commit>^ HEAD --name-only -- Api/ Client/
   ```
   (If `<oldest_commit>^` fails because it's the repo's first commit, diff from the empty tree instead.)
4. Read each changed file's diff and the current content of the doc set: `docs/ARCHITECTURE.md`, `docs/CODING_STANDARDS.md`, `docs/DECISIONS.md`, `docs/WORKFLOWS.md`, `README.md`, `Api/CLAUDE.md`, `Client/android-native/CLAUDE.md` (doesn't exist yet as of 2026-08-25 — frontend was just rewritten from Flutter to native Kotlin/Compose).
5. Decide, per changed file, whether it warrants a doc update. These docs are **narrative and high-level**, not a per-file/per-class reference — skip bug fixes, minor refactors, and one-off tweaks. Only flag changes that affect a cross-cutting pattern, a feature's data flow, a naming/error-handling convention, a "why" worth recording, or a release/deploy process.
6. Present a plan:

```
## Docs Update Plan (commits since <last_analyzed>)

| # | Doc                        | Section                | Reason                        | Commit    |
|---|-----------------------------|-------------------------|--------------------------------|-----------|
| 1 | docs/ARCHITECTURE.md        | Conversation feature    | new SignalR event added        | abc1234   |

Files reviewed but not requiring a doc update: <list, one-line reason each>

Total: X doc sections to update. Commits covered: N (<oldest_date> to <newest_date>).
```

If zero commits or zero qualifying changes, still print this (empty table is fine) and say "Nothing to update."

7. **Stop and wait** for the user to confirm: "Does this plan look correct? Type `yes` to proceed or tell me what to change."

## Phase 2 — Execute (only after user confirms)

8. Apply each planned doc edit in place — concise, narrative prose with inline `code` references to real file/class names, matching each doc's existing tone. No per-symbol wiki notes.
9. If a change reflects a genuine architecture/process decision (would a future reader need this explained, or is it obvious from the diff alone?), add a dated entry to `docs/DECISIONS.md` in its existing format (newest first, **Decision**/**Why**/**Commit** fields). Never edit or delete an old entry to reverse it — add a new entry with a **Superseded** marker on the old one instead.
10. Edit this file's frontmatter: set `last_analyzed` to the current local date+time (`YYYY-MM-DD HH:MM:SS`, e.g. from `date "+%Y-%m-%d %H:%M:%S"`). Do this even on a confirmed no-op run — it means "already checked up to here," not just "found something."
11. Stage and commit everything as one commit (doc edits + this SKILL.md's watermark bump): `docs: sync docs with commits through <new last_analyzed>` — this repo commits automatically without asking.
12. Print a summary: which doc sections changed, and the new `last_analyzed` value.

## Rules

- Keep updates high-level — narrative architecture and rationale, not a reference manual.
- Cross-link between docs with relative markdown links (`[DECISIONS.md](DECISIONS.md)`), not wiki-links.
- When code and docs disagree, trust the code and fix the doc.
- Never delete a `DECISIONS.md` entry — supersede it with a new dated entry.
- Never move `last_analyzed` backward, and never bump it without at least attempting Phase 1's analysis first.
- Paths are repo-root-relative; run from the repo root.
