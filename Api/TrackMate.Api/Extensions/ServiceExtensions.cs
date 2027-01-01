using Microsoft.AspNetCore.Authentication.JwtBearer;
using Microsoft.AspNetCore.HttpOverrides;
using Microsoft.AspNetCore.RateLimiting;
using Microsoft.IdentityModel.Tokens;
using System.Globalization;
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

            // Location field encryption at rest — throws at startup (via the migration below)
            // if LocationEncryption:Key is missing or not a base64 32-byte key.
            builder.Services.AddSingleton<IFieldEncryptor, AesGcmFieldEncryptor>();
            builder.Services.AddSingleton<ILocationStore, LocationStore>();
            builder.Services.AddSingleton<LocationEncryptionMigration>();

            // Voice-message audio (MongoDB GridFS).
            builder.Services.AddSingleton<IVoiceStore, GridFsVoiceStore>();
        }

        /// <summary>
        /// One-off data migrations, awaited after <c>Build()</c> and before <c>Run()</c> so no
        /// request is served against half-migrated data. Each must be idempotent.
        /// </summary>
        public static async Task RunStartupMigrationsAsync(this WebApplication app)
        {
            await app.Services.GetRequiredService<LocationEncryptionMigration>().RunAsync();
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
            // Unauthenticated endpoints partition per IP; authenticated ones per user (JWT "UserId"
            // claim), falling back to IP. Per-user partitioning needs context.User, which is why
            // UseRateLimiter runs after UseAuthentication in UseApplicationServices.
            builder.Services.AddRateLimiter(options =>
            {
                options.AddPolicy(RateLimitPolicies.Login, context =>
                    FixedWindow(IpKey(context), permitLimit: 5, window: TimeSpan.FromMinutes(1)));

                options.AddPolicy(RateLimitPolicies.AppAuth, context =>
                    FixedWindow(IpKey(context), permitLimit: 30, window: TimeSpan.FromMinutes(1)));

                options.AddPolicy(RateLimitPolicies.ChatSend, context =>
                    RateLimitPartition.GetTokenBucketLimiter(
                        partitionKey: UserOrIpKey(context),
                        factory: _ => new TokenBucketRateLimiterOptions
                        {
                            TokenLimit = 10,
                            TokensPerPeriod = 1,
                            ReplenishmentPeriod = TimeSpan.FromSeconds(2),
                            AutoReplenishment = true,
                            QueueProcessingOrder = QueueProcessingOrder.OldestFirst,
                            QueueLimit = 0
                        }));

                options.AddPolicy(RateLimitPolicies.ChatAction, context =>
                    FixedWindow(UserOrIpKey(context), permitLimit: 60, window: TimeSpan.FromMinutes(1)));

                options.AddPolicy(RateLimitPolicies.Location, context =>
                    FixedWindow(UserOrIpKey(context), permitLimit: 6, window: TimeSpan.FromMinutes(1)));

                options.RejectionStatusCode = StatusCodes.Status429TooManyRequests;

                // Tell the client when to retry; the JSON "message" is what the Android
                // GlobalErrorInterceptor shows in its snackbar.
                options.OnRejected = async (context, cancellationToken) =>
                {
                    var seconds = context.Lease.TryGetMetadata(MetadataName.RetryAfter, out var retryAfter)
                        ? Math.Max(1, (int)Math.Ceiling(retryAfter.TotalSeconds))
                        : 60;
                    context.HttpContext.Response.Headers.RetryAfter =
                        seconds.ToString(CultureInfo.InvariantCulture);
                    await context.HttpContext.Response.WriteAsJsonAsync(
                        new { message = $"Too many requests, try again in {seconds} s." },
                        cancellationToken);
                };
            });
        }

        private static string IpKey(HttpContext context) =>
            "ip:" + (context.Connection.RemoteIpAddress?.ToString() ?? "unknown");

        private static string UserOrIpKey(HttpContext context)
        {
            var userId = context.User.FindFirst("UserId")?.Value;
            return string.IsNullOrEmpty(userId) ? IpKey(context) : "user:" + userId;
        }

        private static RateLimitPartition<string> FixedWindow(string key, int permitLimit, TimeSpan window) =>
            RateLimitPartition.GetFixedWindowLimiter(
                partitionKey: key,
                factory: _ => new FixedWindowRateLimiterOptions
                {
                    PermitLimit = permitLimit,
                    Window = window,
                    QueueProcessingOrder = QueueProcessingOrder.OldestFirst,
                    QueueLimit = 0
                });

        public static void UseApplicationServices(this WebApplication app)
        {
            app.UseForwardedHeaders();                       // trust X-Forwarded-Proto from the loopback reverse proxy in prod
            app.UseCors();
            // TLS is terminated by nginx in prod; Kestrel only ever speaks plain HTTP.
            app.UseAuthentication();                         // 1st - who are you?
            app.UseRateLimiter();                            // 2nd - after auth, so per-user policies can read context.User
            app.UseMiddleware<RequestContextMiddleware>();   // 3rd - populate TellMe.*
            app.UseAuthorization();                          // 4th - what are you allowed to do?
            app.MapControllers();
            app.MapHub<ChatHub>("/hubs/chat");
        }
    }
}