using TrackMate.Api.Extensions;
using Scalar.AspNetCore;

// Create Host
// Read Environment Variables
// Load Configuration
// Initialize DI Container
// Configure Logging (console, debug etc.)

// Config Priority: appsettings -> Environment Variables -> Command-line args

var builder = WebApplication.CreateBuilder(args);

builder.AddAuthentication();
builder.AddAuthorization();
builder.AddRateLimiting();
builder.AddApplicationServices();

builder.Services.AddOpenApi();

// freezes the configuration 
// compile and lock DI container
// All registered services are validated
// The IConfiguration, IWebHostEnvironment, ILogger etc. are now fully resolved

var app = builder.Build();

if (app.Environment.IsDevelopment())
{
    app.MapOpenApi();
    app.MapScalarApiReference(); // Swagger-like UI
}

app.UseApplicationServices();

await app.RunStartupMigrationsAsync();

app.Run();