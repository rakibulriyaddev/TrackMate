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

            var account = await _databaseContext.GetItemByIdAsync<AccountModel>(userId);
            if (account == null)
                return;

            if (!account.DeviceTokens.Contains(token))
            {
                account.DeviceTokens.Add(token);
                await _databaseContext.SaveItemAsync(account);
            }
        }

        public async Task UnregisterDeviceTokenAsync(string userId, string token)
        {
            if (string.IsNullOrWhiteSpace(userId) || string.IsNullOrWhiteSpace(token))
                return;

            var account = await _databaseContext.GetItemByIdAsync<AccountModel>(userId);
            if (account == null)
                return;

            if (account.DeviceTokens.Remove(token))
            {
                await _databaseContext.SaveItemAsync(account);
            }
        }

        public async Task SendNewMessagePushAsync(
            IEnumerable<string> recipientUserIds,
            string conversationId,
            string conversationTitle,
            string senderName,
            string preview,
            bool isGroup)
        {
            if (!EnsureEnabled())
                return;

            var recipientIds = recipientUserIds.Where(id => !string.IsNullOrWhiteSpace(id)).Distinct().ToList();
            if (recipientIds.Count == 0)
                return;

            var tokens = new List<string>();
            foreach (var userId in recipientIds)
            {
                var account = await _databaseContext.GetItemByIdAsync<AccountModel>(userId);
                if (account?.DeviceTokens is { Count: > 0 })
                    tokens.AddRange(account.DeviceTokens);
            }

            tokens = tokens.Distinct().ToList();
            if (tokens.Count == 0)
                return;

            var body = isGroup ? $"{senderName}: {preview}" : preview;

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
                    ["title"] = conversationTitle,
                    ["body"] = body
                },
                Android = new AndroidConfig
                {
                    // Per-conversation collapse so repeated messages from the same
                    // conversation replace/update one system notification instead of
                    // stacking duplicates (WhatsApp/Messenger-style grouping).
                    CollapseKey = conversationId,
                    Notification = new AndroidNotification
                    {
                        Tag = conversationId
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
