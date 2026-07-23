using Microsoft.AspNetCore.Authentication.JwtBearer;
using Microsoft.AspNetCore.HttpOverrides;
using Microsoft.AspNetCore.RateLimiting;
using Microsoft.IdentityModel.Tokens;
using System.Net;
using System.Text;
using System.Threading.RateLimiting;
using TrackMate.Api.Hubs;
using TrackMate.Api.Middleware;
using TrackMate.Application.Interfaces;
using TrackMate.Infrastructure.MongoDB;
using TrackMate.Infrastructure.OAuth;
using TrackMate.Infrastructure.Services;

namespace TrackMate.Api.Extensions
{
    public static class ServiceExtensions
    {
        public static void AddApplicationServices(this WebApplicationBuilder builder)
        {
            builder.Services.AddControllers();
            builder.Services.AddSignalR();

            // nginx terminates TLS and reverse-proxies to Kestrel over loopback in prod —
            // trust its X-Forwarded-Proto/For headers only from that loopback proxy.
            builder.Services.Configure<ForwardedHeadersOptions>(options =>
            {
                options.ForwardedHeaders = ForwardedHeaders.XForwardedFor | ForwardedHeaders.XForwardedProto;
                options.KnownProxies.Add(IPAddress.Loopback);
                options.KnownProxies.Add(IPAddress.IPv6Loopback);
            });

            builder.Services.AddCors(options =>
            {
                options.AddDefaultPolicy(policy =>
                {
                    policy.AllowAnyOrigin()
                          .AllowAnyMethod()
                          .AllowAnyHeader();
                });
            });
            builder.Services.AddSingleton<MongoClientFactory>();

            builder.Services.AddSingleton<ITokenService, TokenService>();
            builder.Services.AddSingleton<IDatabaseContext, MongoDbContext>();

            // OAuth provider registration — add new providers here as more are supported
            builder.Services.AddHttpClient<GoogleOAuthProvider>();
            builder.Services.AddSingleton<IOAuthProvider, GoogleOAuthProvider>();
            builder.Services.AddSingleton<IOAuthProviderFactory, OAuthProviderFactory>();

            builder.Services.AddSingleton<IAuthService, AuthService>();

            // Safe no-op when Firebase:ServiceAccountKeyPath doesn't point at a real
            // file yet — see PushNotificationService for the fallback behavior.
            builder.Services.AddSingleton<IPushNotificationService, PushNotificationService>();
        }
        public static void AddAuthentication(this WebApplicationBuilder builder)
        {
            // ─── Read JWT config from appsettings / env vars ───
            var jwtSettings = builder.Configuration.GetSection("Jwt");
            var secret = jwtSettings["Secret"];
            var issuer = jwtSettings["Issuer"];
            var audience = jwtSettings["Audience"];

            // ─── Authentication ────────────────────────────────
            builder.Services
                .AddAuthentication(options =>
                {
                    options.DefaultAuthenticateScheme = JwtBearerDefaults.AuthenticationScheme;
                    options.DefaultChallengeScheme = JwtBearerDefaults.AuthenticationScheme;
                })
                .AddJwtBearer(options =>
                {
                    options.TokenValidationParameters = new TokenValidationParameters
                    {
                        // What to validate
                        ValidateIssuer = true,
                        ValidateAudience = true,
                        ValidateLifetime = true,
                        ValidateIssuerSigningKey = true,

                        // Expected values
                        ValidIssuer = issuer,
                        ValidAudience = audience,
                        IssuerSigningKey = new SymmetricSecurityKey(Encoding.UTF8.GetBytes(secret)),

                        // No clock skew tolerance (strict expiry)
                        ClockSkew = TimeSpan.Zero
                    };

                    // WebSocket handshakes cannot carry custom headers — SignalR passes
                    // the token as ?access_token= on the hub URL instead.
                    options.Events = new JwtBearerEvents
                    {
                        OnMessageReceived = context =>
                        {
                            var token = context.Request.Query["access_token"];
                            if (!string.IsNullOrEmpty(token) &&
                                context.HttpContext.Request.Path.StartsWithSegments("/hubs"))
                            {
                                context.Token = token;
                            }
                            return Task.CompletedTask;
                        }
                    };
                });

        }
        public static void AddAuthorization(this WebApplicationBuilder builder)
        {
            // ─── Authorization ─────────────────────────────────
            builder.Services.AddAuthorization(options =>
            {
                // Policy examples
                options.AddPolicy("AdminOnly", policy => policy.RequireRole("Admin"));
            });
        }

        public static void AddRateLimiting(this WebApplicationBuilder builder)
        {
            // ─── Rate Limiting ─────────────────────────────────
            // 5 login attempts per minute, partitioned per IP address
            builder.Services.AddRateLimiter(options =>
            {
                options.AddPolicy("login", context =>
                    RateLimitPartition.GetFixedWindowLimiter(
                        partitionKey: context.Connection.RemoteIpAddress?.ToString() ?? "unknown",
                        factory: _ => new FixedWindowRateLimiterOptions
                        {
                            PermitLimit = 5,
                            Window = TimeSpan.FromMinutes(1),
                            QueueProcessingOrder = QueueProcessingOrder.OldestFirst,
                            QueueLimit = 0
                        }));

                options.RejectionStatusCode = StatusCodes.Status429TooManyRequests;
            });
        }

        public static void UseApplicationServices(this WebApplication app)
        {
            app.UseForwardedHeaders();                       // trust X-Forwarded-Proto from the loopback reverse proxy in prod
            app.UseCors();
            // TLS is terminated by nginx in prod; Kestrel only ever speaks plain HTTP.
            app.UseRateLimiter();                            // 0th - rate limit before anything else
            app.UseAuthentication();                         // 1st - who are you?
            app.UseMiddleware<RequestContextMiddleware>();   // 2nd - populate TellMe.*
            app.UseAuthorization();                          // 3rd - what are you allowed to do?
            app.MapControllers();
            app.MapHub<ChatHub>("/hubs/chat");
        }
    }
}