---
title: MongoClientFactory.cs
type: file
cs_path: TrackMate.Infrastructure/MongoDB/MongoClientFactory.cs
---

# MongoClientFactory.cs

## Purpose

Thread-safe factory that creates and caches `MongoClient` instances keyed by connection string. Prevents creating a new client on every request.

## Implementation

Uses `ConcurrentDictionary<string, MongoClient>` — `TryGetValue` first, then `TryAdd` if not found. Safe for concurrent access without locking.

## `GetClient(string connectionString)`

Returns the cached `MongoClient` for the connection string, creating one if it doesn't exist.

## Notes

Registered as a **Singleton** in DI. `MongoClient` is itself thread-safe and meant to be long-lived (it manages its own connection pool internally). The factory adds a layer of safety to prevent accidental multiple-client creation.
