# Update Knowledge Graph

Scan for changed files in `Api/` and `Client/` (relative to the last commit), then create or update the corresponding Obsidian note in `KnowledgeGraph/`.

## IMPORTANT: Plan First, Then Wait for Approval

You MUST follow this two-phase approach:

### Phase 1 — Research & Plan (read-only, no edits)

1. Run `git diff HEAD --name-only` to get the list of changed files.
2. Filter to only files under `Api/` or `Client/`.
3. Read each changed file.
4. Present a plan to the user in this exact format:

```
## Knowledge Graph Update Plan

| # | Action       | KnowledgeGraph Note Path                          | Reason         |
|---|--------------|---------------------------------------------------|----------------|
| 1 | CREATE / UPDATE | KnowledgeGraph/.../<note>.md                   | file added/modified |
...

Parent index files to update:
- KnowledgeGraph/.../\_index.md  (reason)

Total: X notes to create, Y notes to update.
```

5. **Stop and wait.** Do NOT make any changes yet. Ask the user: "Does this plan look correct? Type `yes` to proceed or tell me what to change."

### Phase 2 — Execute (only after user confirms)

Only after the user explicitly approves, proceed to update the notes:

6. For each changed file:
   a. Read the file content.
   b. Determine the correct KnowledgeGraph note path:
      - `Client/trackmate/lib/**` → `KnowledgeGraph/Front End/<relative-path-without-lib>.md`
      - `Api/TrackMate.Api/**` → `KnowledgeGraph/Backend/TrackMate.Api/<filename>.md`
      - `Api/TrackMate.Application/**` → `KnowledgeGraph/Backend/TrackMate.Application/<filename>.md`
      - `Api/TrackMate.Domain/**` → `KnowledgeGraph/Backend/TrackMate.Domain/<filename>.md`
      - `Api/TrackMate.Infrastructure/**` → `KnowledgeGraph/Backend/TrackMate.Infrastructure/<filename>.md`
   c. If the note already exists, read it first to understand its current content.
   d. Write or update the note using this exact frontmatter + structure:

### Note format for a source FILE:

```markdown
---
title: <filename with extension>
type: file
<dart_path | cs_path>: <path relative to lib/ or project root>
---

# <filename with extension>

## Purpose
<1–3 sentences: what this file does and why it exists>

## Key Classes / Functions
<bullet list of the most important classes, methods, or widgets with a one-line description each>

## Data Flow / Sequence (if applicable)
<ASCII diagram or numbered steps showing how data moves through this file>

## Dependencies
<Obsidian wiki-links to related notes: [[NoteTitle]]>

## Notes
<Any non-obvious implementation details, gotchas, or design decisions>
```

### Note format for a DIRECTORY index (`_index.md`):

```markdown
---
title: <FolderName>/
type: index
---

# <FolderName>/

<Brief description of what this folder/layer contains>

## Files / Sub-folders

| Name | Purpose |
|------|---------|
| [[file\|DisplayName]] | one-line purpose |
```

7. After updating all notes, also check if the parent `_index.md` for any modified folder needs updating (e.g., a new file was added that isn't listed in the index yet). Update it if needed.

8. Finally, print a summary of which notes were created or updated.

## Rules

- Never delete an existing note — only update it.
- Keep Obsidian wiki-link syntax: `[[NoteTitle]]` or `[[path/NoteTitle|Display]]`.
- Mirror the exact frontmatter keys used in existing notes (`dart_path` for Dart files, `cs_path` for C# files).
- If a file has no meaningful logic (e.g., a generated `.g.dart`, `AssemblyInfo.cs`), write a brief note saying so and skip the sections that don't apply.
- Use the existing notes in `KnowledgeGraph/` as style references — match their tone and depth.
