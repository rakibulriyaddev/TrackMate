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
   b. Determine the correct KnowledgeGraph note path using the feature-based lookup table below.
      The vault is organized by **feature**, not by technology layer. Each feature folder has a
      `backend/` and `frontend/` sub-folder. Use `<filename>.md` (basename only, no sub-paths).
   c. If the note already exists, read it first to understand its current content.
   d. Write or update the note using this exact frontmatter + structure.

#### Path lookup table — Backend (`Api/`)

| Source path pattern | KnowledgeGraph note path |
|---|---|
| `Api/TrackMate.Api/Program.cs` | `KnowledgeGraph/01_Startup/backend/Program.md` |
| `Api/TrackMate.Api/Extensions/ServiceExtensions.cs` | `KnowledgeGraph/_Shared/backend/ServiceExtensions.md` |
| `Api/TrackMate.Api/Middleware/RequestContextMiddleware.cs` | `KnowledgeGraph/_Shared/backend/RequestContextMiddleware.md` |
| `Api/TrackMate.Api/Controllers/AuthController.cs` | `KnowledgeGraph/03_Entry/backend/AuthController.md` |
| `Api/TrackMate.Api/Controllers/SocialController.cs` | `KnowledgeGraph/04_Home/backend/SocialController.md` |
| `Api/TrackMate.Api/Controllers/ChatController.cs` | `KnowledgeGraph/05_Conversation/backend/ChatController.md` |
| `Api/TrackMate.Application/Interfaces/IAuthService.cs` | `KnowledgeGraph/03_Entry/backend/IAuthService.md` |
| `Api/TrackMate.Application/Interfaces/ITokenService.cs` | `KnowledgeGraph/03_Entry/backend/ITokenService.md` |
| `Api/TrackMate.Application/Interfaces/IDatabaseContext.cs` | `KnowledgeGraph/_Shared/backend/IDatabaseContext.md` |
| `Api/TrackMate.Domain/Context/RequestContext.cs` | `KnowledgeGraph/_Shared/backend/RequestContext.md` |
| `Api/TrackMate.Domain/Context/TellMe.cs` | `KnowledgeGraph/_Shared/backend/TellMe.md` |
| `Api/TrackMate.Domain/Extensions/ChecksumExtension.cs` | `KnowledgeGraph/_Shared/backend/ChecksumExtension.md` |
| `Api/TrackMate.Domain/Extensions/StringExtension.cs` | `KnowledgeGraph/_Shared/backend/StringExtension.md` |
| `Api/TrackMate.Domain/Helpers/AuthHelper.cs` | `KnowledgeGraph/03_Entry/backend/AuthHelper.md` |
| `Api/TrackMate.Domain/Models/AccountModel.cs` | `KnowledgeGraph/03_Entry/backend/AccountModel.md` |
| `Api/TrackMate.Domain/Models/Enums/AuthType.cs` | `KnowledgeGraph/03_Entry/backend/AuthType.md` |
| `Api/TrackMate.Domain/Models/AuthModel.cs` | `KnowledgeGraph/03_Entry/backend/AuthModel.md` |
| `Api/TrackMate.Domain/Models/RefreshTokenModel.cs` | `KnowledgeGraph/03_Entry/backend/RefreshTokenModel.md` |
| `Api/TrackMate.Domain/Models/RepositoryItem.cs` | `KnowledgeGraph/_Shared/backend/RepositoryItem.md` |
| `Api/TrackMate.Domain/Models/GroupModel.cs` | `KnowledgeGraph/04_Home/backend/GroupModel.md` |
| `Api/TrackMate.Domain/Models/GroupMember.cs` | `KnowledgeGraph/04_Home/backend/GroupMember.md` |
| `Api/TrackMate.Domain/Models/Enums/GroupMemberRole.cs` | `KnowledgeGraph/04_Home/backend/GroupMemberRole.md` |
| `Api/TrackMate.Domain/Models/MessageModel.cs` | `KnowledgeGraph/05_Conversation/backend/MessageModel.md` |
| `Api/TrackMate.Domain/Models/Enums/MessageType.cs` | `KnowledgeGraph/05_Conversation/backend/MessageType.md` |
| `Api/TrackMate.Domain/Models/Conversation.cs` | `KnowledgeGraph/05_Conversation/backend/Conversation.md` |
| `Api/TrackMate.Domain/Models/UserConversation.cs` | `KnowledgeGraph/05_Conversation/backend/UserConversation.md` |
| `Api/TrackMate.Domain/Models/UserLocation.cs` | `KnowledgeGraph/06_Map/backend/UserLocation.md` |
| `Api/TrackMate.Domain/DTOs/LoginModel.cs` | `KnowledgeGraph/03_Entry/backend/LoginModel.md` |
| `Api/TrackMate.Domain/DTOs/RegisterModel.cs` | `KnowledgeGraph/03_Entry/backend/RegisterModel.md` |
| `Api/TrackMate.Domain/DTOs/RefreshRequest.cs` | `KnowledgeGraph/03_Entry/backend/RefreshRequest.md` |
| `Api/TrackMate.Domain/DTOs/AuthResponse.cs` | `KnowledgeGraph/03_Entry/backend/AuthResponse.md` |
| `Api/TrackMate.Domain/DTOs/FriendDto.cs` | `KnowledgeGraph/04_Home/backend/FriendDto.md` |
| `Api/TrackMate.Domain/DTOs/FriendRequestDto.cs` | `KnowledgeGraph/04_Home/backend/FriendRequestDto.md` |
| `Api/TrackMate.Domain/DTOs/SendFriendRequestDto.cs` | `KnowledgeGraph/04_Home/backend/SendFriendRequestDto.md` |
| `Api/TrackMate.Domain/DTOs/StartDmRequest.cs` | `KnowledgeGraph/04_Home/backend/StartDmRequest.md` |
| `Api/TrackMate.Domain/DTOs/CreateGroupRequest.cs` | `KnowledgeGraph/04_Home/backend/CreateGroupRequest.md` |
| `Api/TrackMate.Domain/DTOs/BulkAddMembersRequest.cs` | `KnowledgeGraph/04_Home/backend/BulkAddMembersRequest.md` |
| `Api/TrackMate.Domain/DTOs/UpdateMemberRoleRequest.cs` | `KnowledgeGraph/04_Home/backend/UpdateMemberRoleRequest.md` |
| `Api/TrackMate.Domain/DTOs/GroupDto.cs` | `KnowledgeGraph/04_Home/backend/GroupDto.md` |
| `Api/TrackMate.Domain/DTOs/GroupMemberDto.cs` | `KnowledgeGraph/04_Home/backend/GroupMemberDto.md` |
| `Api/TrackMate.Domain/DTOs/UserConversationDto.cs` | `KnowledgeGraph/04_Home/backend/UserConversationDto.md` |
| `Api/TrackMate.Domain/DTOs/MessageDto.cs` | `KnowledgeGraph/05_Conversation/backend/MessageDto.md` |
| `Api/TrackMate.Domain/DTOs/SendMessageRequest.cs` | `KnowledgeGraph/05_Conversation/backend/SendMessageRequest.md` |
| `Api/TrackMate.Domain/DTOs/LocationDto.cs` | `KnowledgeGraph/06_Map/backend/LocationDto.md` |
| `Api/TrackMate.Domain/DTOs/UpdateLocationRequest.cs` | `KnowledgeGraph/06_Map/backend/UpdateLocationRequest.md` |
| `Api/TrackMate.Infrastructure/MongoDB/MongoClientFactory.cs` | `KnowledgeGraph/_Shared/backend/MongoClientFactory.md` |
| `Api/TrackMate.Infrastructure/MongoDB/MongoDbContext.cs` | `KnowledgeGraph/_Shared/backend/MongoDbContext.md` |
| `Api/TrackMate.Infrastructure/Services/AuthService.cs` | `KnowledgeGraph/03_Entry/backend/AuthService.md` |
| `Api/TrackMate.Infrastructure/Services/TokenService.cs` | `KnowledgeGraph/03_Entry/backend/TokenService.md` |

#### Path lookup table — Frontend (`Client/`)

| Source path pattern | KnowledgeGraph note path |
|---|---|
| `Client/trackmate/lib/main.dart` | `KnowledgeGraph/01_Startup/frontend/main.md` |
| `Client/trackmate/lib/splash_screen.dart` | `KnowledgeGraph/01_Startup/frontend/splash_screen.md` |
| `Client/trackmate/lib/location_gate.dart` | `KnowledgeGraph/02_LocationPermission/frontend/location_gate.md` |
| `Client/trackmate/lib/app.dart` | `KnowledgeGraph/_Shared/frontend/app.md` |
| `Client/trackmate/lib/core/router/**` | `KnowledgeGraph/_Shared/frontend/<filename>.md` |
| `Client/trackmate/lib/core/constants/**` | `KnowledgeGraph/_Shared/frontend/<filename>.md` |
| `Client/trackmate/lib/core/theme/**` | `KnowledgeGraph/_Shared/frontend/<filename>.md` |
| `Client/trackmate/lib/core/utils/**` | `KnowledgeGraph/_Shared/frontend/<filename>.md` |
| `Client/trackmate/lib/shared/**` | `KnowledgeGraph/_Shared/frontend/<filename>.md` |
| `Client/trackmate/lib/providers/**` | `KnowledgeGraph/_Shared/frontend/<filename>.md` |
| `Client/trackmate/lib/features/auth/**` | `KnowledgeGraph/03_Entry/frontend/<filename>.md` |
| `Client/trackmate/lib/features/home/**` | `KnowledgeGraph/04_Home/frontend/<filename>.md` |
| `Client/trackmate/lib/features/chat/data/**` | `KnowledgeGraph/05_Conversation/frontend/<filename>.md` |
| `Client/trackmate/lib/features/chat/domain/**` | `KnowledgeGraph/05_Conversation/frontend/<filename>.md` |
| `Client/trackmate/lib/features/chat/presentation/screens/conversation_screen.dart` | `KnowledgeGraph/05_Conversation/frontend/conversation_screen.md` |
| `Client/trackmate/lib/features/chat/presentation/screens/tabs/chat_tab.dart` | `KnowledgeGraph/05_Conversation/frontend/chat_tab.md` |
| `Client/trackmate/lib/features/chat/presentation/screens/tabs/map_tab.dart` | `KnowledgeGraph/06_Map/frontend/map_tab.md` |

> **New file with no match?** Determine which feature it belongs to by its domain, then place it in `KnowledgeGraph/<feature>/backend/` or `KnowledgeGraph/<feature>/frontend/` and add it to that feature's `_index.md`.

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

7. After updating all notes, check if the feature's `_index.md` (e.g., `KnowledgeGraph/04_Home/backend/_index.md`) needs updating — for example, if a new file was added that isn't listed in the Files table yet. Update it if needed. Also update the parent feature `_index.md` if the feature's scope changed.

8. Finally, print a summary of which notes were created or updated.

## Rules

- Never delete an existing note — only update it.
- Keep Obsidian wiki-link syntax: `[[NoteTitle]]` or `[[path/NoteTitle|Display]]`.
- Mirror the exact frontmatter keys used in existing notes (`dart_path` for Dart files, `cs_path` for C# files).
- If a file has no meaningful logic (e.g., a generated `.g.dart`, `AssemblyInfo.cs`), write a brief note saying so and skip the sections that don't apply.
- Use the existing notes in `KnowledgeGraph/` as style references — match their tone and depth.
