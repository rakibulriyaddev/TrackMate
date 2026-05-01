---
title: Conversation.cs
type: file
cs_path: TrackMate.Domain/Models/Conversation.cs
---

# Conversation.cs

## Purpose

Top-level conversation document in the `conversation` MongoDB collection. One document per conversation (DM or group). Holds the message counter used for ordering and unread-count arithmetic.

## Key Classes / Functions

- **`Conversation : RepositoryItem`** — conversation aggregate

## `Conversation` — MongoDB collection: `conversation`

| Field | Type | Description |
|-------|------|-------------|
| `LastMessagePreview` | `string?` | Denormalised snippet of the latest message |
| `MessageCnt` | `int` | Atomic counter; drives `MessageModel.Order` and unread counts |
| `UpdatedAt` | `DateTime` | Timestamp of the last message |

**ID**:
- **DM** — MD5 of the two sorted participant IDs (deterministic, enables O(1) lookup)
- **Group** — same as `GroupModel.Id` (group and conversation share an ID)

## Dependencies

- [[RepositoryItem]] — base class
- [[UserConversation]] — per-user view that references this document's ID
- [[MessageModel]] — messages that belong to this conversation
- [[ChecksumExtension]] — used to derive the DM conversation ID

## Notes

`MessageCnt` is incremented atomically (MongoDB `$inc`) before a message is inserted so the new value becomes the message's `Order`. This guarantees gap-free ordering even under concurrent sends.
