/// Tracks the conversationId of whichever conversation screen is currently
/// on-screen, so [PushNotificationService] can skip showing a redundant
/// local notification for a chat the user already has open (the live
/// SignalR message-append flow already covers that case).
///
/// Set from `ConversationScreen`'s initState/dispose — see
/// conversation_screen.dart.
class ActiveConversationTracker {
  ActiveConversationTracker._();

  static String? current;
}
