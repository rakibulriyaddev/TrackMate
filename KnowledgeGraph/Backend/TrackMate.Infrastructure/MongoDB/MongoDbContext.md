---
title: MongoDbContext.cs
type: file
cs_path: TrackMate.Infrastructure/MongoDB/MongoDbContext.cs
---

# MongoDbContext.cs

## Purpose

Implements `IDatabaseContext` using the official MongoDB .NET driver. Registered as a Singleton.

## Configuration

Reads from `IConfiguration`:
- `MongoDB:ConnectionString` — passed to `MongoClientFactory.GetClient()`
- `MongoDB:DatabaseName` — used to select the database

## Collection Naming

```csharp
database.GetCollection<T>(typeof(T).Name.ToLower())
```

| Model class | Collection name |
|-------------|----------------|
| `AccountModel` | `accountmodel` |
| `AuthModel` | `authmodel` |
| `Conversation` | `conversation` |
| `UserConversation` | `userconversation` |
| `MessageModel` | `messagemodel` |
| `GroupModel` | `groupmodel` |
| `RefreshTokenModel` | `refreshtokenmodel` |
| `UserLocation` | `userlocation` |

## Methods

### `SaveItemAsync<T>(T item)`
```csharp
item.Id = item.GetItemId();   // compute deterministic ID
var filter = Builders<T>.Filter.Eq(x => x.Id, item.Id);
await collection.ReplaceOneAsync(filter, item, new ReplaceOptions { IsUpsert = true });
```
Always upserts — no separate insert/update distinction.

### `GetItemByIdAsync<T>(string id)`
`Find(x => x.Id == id).FirstOrDefaultAsync()` — returns null if not found.

### `GetItemsAsync<T>()`
`Find(Filter.Empty).ToListAsync()` — full collection scan. No server-side filtering.

## Dependencies

- [[MongoClientFactory]]
- [[../../TrackMate.Application/Interfaces/IDatabaseContext]]
- [[../../TrackMate.Domain/Models/RepositoryItem]]
