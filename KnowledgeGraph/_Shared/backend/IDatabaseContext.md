---
title: IDatabaseContext.cs
type: file
cs_path: TrackMate.Application/Interfaces/IDatabaseContext.cs
---

# IDatabaseContext.cs

## `IDatabaseContext`

Generic persistence abstraction. All three methods are constrained to `RepositoryItem` subclasses.

| Method | Description |
|--------|-------------|
| `SaveItemAsync<T>(T item)` | Upsert — always `ReplaceOne` with `IsUpsert = true`. Calls `item.GetItemId()` before saving. |
| `GetItemByIdAsync<T>(string id)` | Finds a single document by ID. Returns `null` if not found. |
| `GetItemsAsync<T>()` | Returns all documents in the collection for type `T`. |

## Collection Naming

`MongoDbContext` maps `T` → collection name via `typeof(T).Name.ToLower()`. For example, `MessageModel` → collection `"messagemodel"`.

## Notes

`GetItemsAsync` returns full collections — no filtering at the DB level. Filtering is done in-process in the controllers (LINQ `.Where()`). This works for the current data scale but would not scale to large datasets.

## Implementation

[[../../TrackMate.Infrastructure/MongoDB/MongoDbContext]]
