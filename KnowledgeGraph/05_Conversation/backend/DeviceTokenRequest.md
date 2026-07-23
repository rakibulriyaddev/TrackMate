---
title: DeviceTokenRequest.cs
type: file
cs_path: TrackMate.Domain/DTOs/DeviceTokenRequest.cs
---

# DeviceTokenRequest.cs

## Purpose

Request body DTO for [[DeviceTokenController]]'s `POST`/`DELETE api/device-token` endpoints — registering/unregistering an FCM device token.

## Key Classes / Functions

- **`DeviceTokenRequest`** — `{ required string Token }`

## Dependencies

- [[DeviceTokenController]] — the only consumer
