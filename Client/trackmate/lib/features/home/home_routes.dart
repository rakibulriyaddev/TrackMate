/// Home and conversation route paths.
class HomeRoutes {
  HomeRoutes._();

  static const String home = '/';
  static const String conversation = '/conversation';
  static const String addConversation = '/add-conversation';

  static String conversationPath(String id) => '$conversation/$id';
}
