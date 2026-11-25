using TrackMate.Domain.Models;

namespace TrackMate.Application.Interfaces
{
    /// <summary>
    /// Sends OS push notifications (Firebase Cloud Messaging) for new chat messages
    /// and manages per-user device token registration. Implementations must be a
    /// safe no-op when Firebase credentials are not configured — push failures must
    /// never break message sending.
    /// </summary>
    public interface IPushNotificationService
    {
        /// <summary>Registers (or refreshes) a device token for the given user. Dedupes.</summary>
        Task RegisterDeviceTokenAsync(string userId, string token);

        /// <summary>Removes a device token for the given user, e.g. on logout.</summary>
        Task UnregisterDeviceTokenAsync(string userId, string token);

        /// <summary>
        /// Sends a "new message" push to every device belonging to <paramref name="recipientUserIds"/>.
        /// The sender should already be excluded from that set by the caller.
        /// </summary>
        /// <param name="recipientUserIds">Users to notify (sender already excluded).</param>
        /// <param name="conversationId">Used as the Android collapse key/tag so repeated
        /// messages from the same conversation update a single system notification.</param>
        /// <param name="conversationTitle">Display title — group name for groups, peer name for DMs.</param>
        /// <param name="senderName">Display name of whoever sent the message.</param>
        /// <param name="preview">Truncated message preview text.</param>
        /// <param name="isGroup">True for group conversations, false for 1:1 DMs.</param>
        /// <param name="kind">Plain message, @mention or thread reply — changes the body wording
        /// and gives mentions/thread replies their own notification tag so they don't replace
        /// (or get replaced by) the conversation's regular message notification.</param>
        Task SendNewMessagePushAsync(
            IEnumerable<string> recipientUserIds,
            string conversationId,
            string conversationTitle,
            string senderName,
            string preview,
            bool isGroup,
            PushKind kind = PushKind.Message);
    }
}
