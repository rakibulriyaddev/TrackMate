---
title: ChecksumExtension.cs
type: file
cs_path: TrackMate.Domain/Extesnsions/ChecksumExtension.cs
---

# ChecksumExtension.cs

## Purpose

Provides MD5-based checksum helpers used to generate deterministic IDs for conversations, messages, auth records, and `UserConversation` records.

## Methods

| Method | Input | Returns | Description |
|--------|-------|---------|-------------|
| `Checksum(byte[])` | raw bytes | uppercase hex string (32 chars) | MD5 hash of bytes |
| `Checksum(string)` | string | uppercase hex string | Converts string → bytes, then hashes |
| `ChecksumId(string)` | string | lowercase hex string | Same as `Checksum(string)` but `.ToLower()` |

## Usage Patterns

```csharp
// DM conversation ID — sorted user IDs, deterministic
var conversationId = $"dm/{id0}/{id1}".ChecksumId();

// Message ID
message.Id = $"{conversationId}/{order}".ChecksumId();

// UserConversation ID
var ucId = $"{userId}/{conversationId}".ChecksumId();

// Auth record ID
var authId = $"{AuthType.UsernamePassword}/{username}".ChecksumId();
```

## Notes

- Uses `string.GetBytes()` from `StringExtension` (UTF-16LE encoding via `Buffer.BlockCopy`).
- MD5 is used purely for deterministic ID generation, not for security. Passwords use PBKDF2-SHA256 in `AuthService`.

## Dependencies

- [[StringExtension]] — `GetBytes()`
