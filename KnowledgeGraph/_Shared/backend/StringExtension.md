---
title: StringExtension.cs
type: file
cs_path: TrackMate.Domain/Extesnsions/StringExtension.cs
---

# StringExtension.cs

## Purpose

General-purpose string utility extension methods. Used across the domain and by `ChecksumExtension`.

## Key Methods

| Method | Description |
|--------|-------------|
| `GetBytes(string)` | Converts string to raw bytes using `Buffer.BlockCopy` (UTF-16 LE) — used by `ChecksumExtension` |
| `ToVariableName(string)` | PascalCase conversion from any separator-delimited string |
| `ToId(string)` | `ToVariableName().ToLower()` — slug-style ID |
| `IsEqual(string, string)` | Case-insensitive trimmed equality check |
| `IsPlaceholder(string)` | Returns true if string is `[like this]` |
| `GetPlaceholderKey(string)` | Strips `[` and `]` from a placeholder string |
| `IsNumber(string)` | Tries Int16, Int32, Int64 parsing |
| `IsDouble(string)` | `double.TryParse` |
| `IsDateTime(string)` | `DateTime.TryParse` |
| `IsBoolean(string)` | `bool.TryParse` + check against `"yes"/"no"/"true"/"false"` |
| `ToCommaSeparatedString(IEnumerable<string>)` | Joins with `","` |
| `ToSemicolonSeparatedString(IEnumerable<string>)` | Joins with `"; "` |
| `FromCommaSeparatedStringToList(string)` | Splits on `','` and trims |

## Notes

`GetBytes` encodes as UTF-16 LE (2 bytes per char), which is the same encoding `string` uses internally on .NET. This means the same string always produces the same bytes — important for deterministic ID generation.
