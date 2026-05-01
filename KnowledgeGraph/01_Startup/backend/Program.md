---
title: Program.cs
type: file
cs_path: TrackMate.Api/Program.cs
---

# Program.cs

## Purpose

Entry point. Delegates all configuration to extension methods in `ServiceExtensions` to keep this file minimal.

## Startup Sequence

```csharp
var builder = WebApplication.CreateBuilder(args);

builder.AddAuthentication();       // JWT Bearer + TokenValidationParameters
builder.AddAuthorization();        // Policies (AdminOnly)
builder.AddRateLimiting();         // "login" fixed-window policy
builder.AddApplicationServices();  // Controllers, CORS, singletons

builder.Services.AddOpenApi();

var app = builder.Build();

if (Development) {
    app.MapOpenApi();
    app.MapScalarApiReference();   // Scalar UI (like Swagger)
}

app.UseApplicationServices();      // middleware pipeline
app.Run();
```

## Notes

- Config priority: `appsettings.json` → Environment Variables → Command-line args (standard ASP.NET Core order).
- `app.Build()` freezes and validates the DI container.
- Scalar is used instead of Swagger UI for the OpenAPI explorer.

## Dependencies

- [[Extensions/ServiceExtensions]]
