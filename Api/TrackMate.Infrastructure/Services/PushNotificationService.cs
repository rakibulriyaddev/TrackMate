using FirebaseAdmin;
using FirebaseAdmin.Messaging;
using Google.Apis.Auth.OAuth2;
using Microsoft.Extensions.Configuration;
using Microsoft.Extensions.Logging;
using TrackMate.Application.Interfaces;
using TrackMate.Domain.Models;

namespace TrackMate.Infrastructure.Services
{
    /// <summary>
    /// Firebase Cloud Messaging-backed push notification service. Initializes the
    /// Firebase Admin SDK lazily from a service-account key file on disk. If that
    /// file is missing (e.g. the secret hasn't been provisioned yet), this becomes
    /// a safe no-op — it logs a single warning and every send/register call is a
    /// harmless skip instead of throwing, so push notifications are purely additive
    /// and never break the rest of the app.
    /// </summary>
    public class PushNotificationService : IPushNotificationService
    {
        private readonly IDatabaseContext _databaseContext;
        private readonly ILogger<PushNotificationService> _logger;
        private readonly FirebaseMessaging? _messaging;
        private bool _warnedOnce;

        public PushNotificationService(
            IDatabaseContext databaseContext,
            IConfiguration configuration,
            ILogger<PushNotificationService> logger)
        {
            _databaseContext = databaseContext;
            _logger = logger;
            _messaging = TryInitializeMessaging(configuration, logger);
        }

        private static FirebaseMessaging? TryInitializeMessaging(IConfiguration configuration, ILogger logger)
        {
            var keyPath = configuration["Firebase:ServiceAccountKeyPath"];
            if (string.IsNullOrWhiteSpace(keyPath))
            {
                logger.LogWarning(
                    "Firebase:ServiceAccountKeyPath is not configured — push notifications are disabled.");
                return null;
            }

            var fullPath = Path.IsPathRooted(keyPath)
                ? keyPath
                : Path.Combine(AppContext.BaseDirectory, keyPath);

            if (!File.Exists(fullPath))
            {
                logger.LogWarning(
                    "Firebase service account key not found at '{Path}' — push notifications are disabled " +
                    "until it is provisioned (Firebase console → Project Settings → Service Accounts → " +
                    "Generate new private key).", fullPath);
                return null;
            }

            try
            {
                // FirebaseApp is a process-wide singleton — reuse it if something else
                // (or a previous request in this same app) already created the default app.
                var app = FirebaseApp.DefaultInstance ?? FirebaseApp.Create(new AppOptions
                {
                    Credential = GoogleCredential.FromFile(fullPath)
                });

                return FirebaseMessaging.GetMessaging(app);
            }
            catch (Exception ex)
            {
                logger.LogWarning(ex,
                    "Failed to initialize the Firebase Admin SDK — push notifications are disabled.");
                return null;
            }
        }

        /// <summary>Logs the "push disabled" warning at most once per process, so a
        /// chatty client doesn't spam the log for every message/registration attempt.</summary>
        private bool EnsureEnabled()
        {
            if (_messaging != null) return true;

            if (!_warnedOnce)
            {
                _warnedOnce = true;
                _logger.LogWarning("Push notification requested but Firebase is not configured — skipping.");
            }
            return false;
        }

        public async Task RegisterDeviceTokenAsync(string userId, string token)
        {
            if (string.IsNullOrWhiteSpace(userId) || string.IsNullOrWhiteSpace(token))
                return;

            // Atomic $addToSet: two devices registering at once can't overwrite each other's
            // token, which a load-mutate-SaveItemAsync replace could. No-op if the account is gone.
            await _databaseContext.AddToSetAsync<AccountModel>(userId, a => a.DeviceTokens, token);
        }

        public async Task UnregisterDeviceTokenAsync(string userId, string token)
        {
            if (string.IsNullOrWhiteSpace(userId) || string.IsNullOrWhiteSpace(token))
                return;

            // Atomic $pull — see RegisterDeviceTokenAsync.
            await _databaseContext.PullAsync<AccountModel>(userId, a => a.DeviceTokens, token);
        }

        public async Task SendNewMessagePushAsync(
            IEnumerable<string> recipientUserIds,
            string conversationId,
            string conversationTitle,
            string senderName,
            string preview,
            bool isGroup,
            PushKind kind = PushKind.Message)
        {
            if (!EnsureEnabled())
                return;

            var recipientIds = recipientUserIds.Where(id => !string.IsNullOrWhiteSpace(id)).Distinct().ToList();
            if (recipientIds.Count == 0)
                return;

            var accounts = await _databaseContext.FindAsync<AccountModel>(a => recipientIds.Contains(a.Id));
            var tokens = accounts
                .Where(a => a.DeviceTokens is { Count: > 0 })
                .SelectMany(a => a.DeviceTokens)
                .Distinct()
                .ToList();
            if (tokens.Count == 0)
                return;

            var body = kind switch
            {
                PushKind.Mention => $"{senderName} mentioned you: {preview}",
                PushKind.ThreadReply => $"{senderName} replied in a thread: {preview}",
                _ => isGroup ? $"{senderName}: {preview}" : preview
            };
            // Mentions and thread replies get their own tag so they neither replace nor get
            // replaced by the conversation's regular collapsed message notification.
            var tag = kind switch
            {
                PushKind.Mention => $"{conversationId}:mention",
                PushKind.ThreadReply => $"{conversationId}:thread",
                _ => conversationId
            };

            var message = new MulticastMessage
            {
                Tokens = tokens,
                Notification = new Notification
                {
                    Title = conversationTitle,
                    Body = body
                },
                Data = new Dictionary<string, string>
                {
                    ["conversationId"] = conversationId,
                    ["type"] = isGroup ? "group" : "dm",
                    ["kind"] = kind.ToString().ToLowerInvariant(),
                    ["title"] = conversationTitle,
                    ["body"] = body
                },
                Android = new AndroidConfig
                {
                    // Per-conversation collapse so repeated messages from the same
                    // conversation replace/update one system notification instead of
                    // stacking duplicates (WhatsApp/Messenger-style grouping).
                    CollapseKey = tag,
                    Notification = new AndroidNotification
                    {
                        Tag = tag
                    },
                    Priority = Priority.High
                }
            };

            try
            {
                await _messaging!.SendEachForMulticastAsync(message);
            }
            catch (Exception ex)
            {
                _logger.LogWarning(ex, "Failed to send FCM push for conversation '{ConversationId}'.", conversationId);
            }
        }
    }
}
