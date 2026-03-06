import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../features/auth/auth_routes.dart';
import '../../features/auth/presentation/providers/auth_provider.dart';
import '../../features/auth/presentation/screens/login_screen.dart';
import '../../features/auth/presentation/screens/register_screen.dart';
import '../../features/chat/presentation/screens/conversation_screen.dart';
import '../../features/home/domain/models/conversation_item.dart';
import '../../features/home/home_routes.dart';
import '../../features/home/presentation/screens/group_manage_screen.dart';
import '../../features/home/presentation/screens/add_conversation_screen.dart';
import '../../features/home/presentation/screens/home_screen.dart';

final _authRefreshNotifierProvider = Provider<_AuthRefreshNotifier>((ref) {
  final notifier = _AuthRefreshNotifier();
  ref.listen(authStateProvider, (prev, next) {
    notifier.refresh();
  });
  return notifier;
});

class _AuthRefreshNotifier extends ChangeNotifier {
  void refresh() => notifyListeners();
}

final goRouterProvider = Provider<GoRouter>((ref) {
  final refreshNotifier = ref.watch(_authRefreshNotifierProvider);
  return GoRouter(
    refreshListenable: refreshNotifier,
    initialLocation: AuthRoutes.login,
    redirect: (context, state) {
      final auth = ref.read(authStateProvider);
      if (auth.isLoading) return null;
      final user = auth.valueOrNull;
      final isAuthRoute = state.matchedLocation == AuthRoutes.login ||
          state.matchedLocation == AuthRoutes.register;
      if (user != null && isAuthRoute) return AuthRoutes.home;
      if (user == null && state.matchedLocation == AuthRoutes.home) {
        return AuthRoutes.login;
      }
      if (user == null &&
          state.matchedLocation.startsWith(HomeRoutes.conversation)) {
        return AuthRoutes.login;
      }
      return null;
    },
    routes: [
      GoRoute(
        path: AuthRoutes.login,
        builder: (context, state) => const LoginScreen(),
      ),
      GoRoute(
        path: AuthRoutes.register,
        builder: (context, state) => const RegisterScreen(),
      ),
      GoRoute(
        path: AuthRoutes.home,
        builder: (context, state) => const HomeScreen(),
      ),
      GoRoute(
        path: '${HomeRoutes.conversation}/:id',
        builder: (context, state) {
          final id = state.pathParameters['id'] ?? '';
          final conversation = state.extra is Conversation
              ? state.extra as Conversation
              : null;
          return ConversationScreen(conversationId: id, item: conversation);
        },
      ),
      GoRoute(
        path: HomeRoutes.addConversation,
        builder: (context, state) => const AddConversationScreen(),
      ),
      GoRoute(
        path: '/group/:id/manage',
        builder: (context, state) {
          final id = state.pathParameters['id'] ?? '';
          final name = state.extra is String ? state.extra as String : 'Group';
          return GroupManageScreen(groupId: id, groupName: name);
        },
      ),
    ],
  );
});
