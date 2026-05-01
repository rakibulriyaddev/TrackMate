---
title: MessageType.cs
type: file
cs_path: TrackMate.Domain/Models/Enums/MessageType.cs
---

# MessageType.cs

## Purpose

Enum that discriminates the content type of a `MessageModel`. Stored as an integer index in MongoDB.

## Key Classes / Functions

- **`MessageType`** — `Text` (0), `Image` (1), `Video` (2), `Audio` (3), `Document` (4), `Location` (5)

## Notes

Only `Text` is fully implemented. Media types (`Image`, `Video`, `Audio`, `Document`) and `Location` are defined for future use. As with all C# enums stored by index, reordering values would corrupt existing records.

## Dependencies

- [[MessageModel]] — uses `MessageType` as a required field
