import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../data/social_data_provider.dart';
import '../../domain/models/friend.dart';
import '../../home_routes.dart';

// ─────────────────────────────────────────────
//  Design tokens (mirrored from home_screen)
// ─────────────────────────────────────────────
class _C {
  static const bg          = Color(0xFFF0F2F5);
  static const surface     = Color(0xFFFFFFFF);
  static const surface2    = Color(0xFFE8ECF2);
  static const border      = Color(0xFFD4DAE6);
  static const accent      = Color(0xFF2C4A8F);
  static const textPrimary = Color(0xFF0F1F3D);
  static const textSub     = Color(0xFF5A6A85);
  static const textMuted   = Color(0xFFAAB4C8);
}

class AddConversationScreen extends ConsumerStatefulWidget {
  const AddConversationScreen({super.key});

  @override
  ConsumerState<AddConversationScreen> createState() =>
      _AddConversationScreenState();
}

class _AddConversationScreenState
    extends ConsumerState<AddConversationScreen> {
  final _controller = TextEditingController();
  List<Friend> _results = [];
  bool _loading = false;
  String? _error;
  String? _startingDmFor; // userId being opened

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  Future<void> _search(String q) async {
    if (q.trim().isEmpty) {
      setState(() { _results = []; _error = null; });
      return;
    }
    setState(() { _loading = true; _error = null; });
    try {
      final client = ref.read(socialApiClientProvider);
      final results = await client.searchUsers(q.trim());
      setState(() { _results = results; _loading = false; });
    } catch (_) {
      setState(() { _error = 'Search failed'; _loading = false; });
    }
  }

  Future<void> _startDm(Friend user) async {
    setState(() => _startingDmFor = user.id);
    try {
      final client = ref.read(socialApiClientProvider);
      final conversation = await client.startDm(user.id);
      ref.invalidate(conversationListProvider);
      if (mounted) {
        context.pushReplacement(
          HomeRoutes.conversationPath(conversation.conversationId),
          extra: conversation,
        );
      }
    } catch (_) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(
            content: Text('Could not open conversation'),
            behavior: SnackBarBehavior.floating,
          ),
        );
      }
    } finally {
      if (mounted) setState(() => _startingDmFor = null);
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      backgroundColor: _C.bg,
      appBar: AppBar(
        backgroundColor: _C.bg,
        surfaceTintColor: Colors.transparent,
        elevation: 0,
        titleSpacing: 4,
        title: const Text(
          'New Message',
          style: TextStyle(
            fontSize: 17,
            fontWeight: FontWeight.w700,
            color: _C.textPrimary,
            letterSpacing: -0.3,
          ),
        ),
        bottom: PreferredSize(
          preferredSize: const Size.fromHeight(1),
          child: Container(height: 1, color: _C.border),
        ),
      ),
      body: Column(
        children: [
          Padding(
            padding: const EdgeInsets.fromLTRB(16, 14, 16, 0),
            child: TextField(
              controller: _controller,
              autofocus: true,
              onChanged: _search,
              style: const TextStyle(color: _C.textPrimary, fontSize: 14),
              decoration: InputDecoration(
                hintText: 'Search by username...',
                hintStyle: const TextStyle(color: _C.textMuted, fontSize: 14),
                prefixIcon: const Icon(Icons.search_rounded,
                    color: _C.textMuted, size: 20),
                filled: true,
                fillColor: _C.surface,
                contentPadding:
                    const EdgeInsets.symmetric(horizontal: 20, vertical: 12),
                enabledBorder: OutlineInputBorder(
                  borderRadius: BorderRadius.circular(12),
                  borderSide: const BorderSide(color: _C.border),
                ),
                focusedBorder: OutlineInputBorder(
                  borderRadius: BorderRadius.circular(12),
                  borderSide: BorderSide(
                      color: _C.accent.withOpacity(0.5), width: 1.5),
                ),
              ),
              cursorColor: _C.accent,
            ),
          ),
          const SizedBox(height: 8),
          Expanded(child: _buildBody()),
        ],
      ),
    );
  }

  Widget _buildBody() {
    if (_loading) {
      return const Center(
        child: CircularProgressIndicator(color: _C.accent, strokeWidth: 2),
      );
    }
    if (_error != null) {
      return Center(
        child: Text(_error!,
            style: const TextStyle(color: _C.textMuted, fontSize: 14)),
      );
    }
    if (_results.isEmpty) {
      return Center(
        child: Text(
          _controller.text.isEmpty ? 'Type a username to search' : 'No users found',
          style: const TextStyle(color: _C.textMuted, fontSize: 14),
        ),
      );
    }
    return ListView.builder(
      padding: EdgeInsets.zero,
      itemCount: _results.length,
      itemBuilder: (context, index) {
        final user = _results[index];
        final isOpening = _startingDmFor == user.id;
        return InkWell(
          onTap: isOpening ? null : () => _startDm(user),
          child: Padding(
            padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 2),
            child: Container(
              decoration: const BoxDecoration(
                border: Border(
                  bottom: BorderSide(color: _C.border, width: 1),
                ),
              ),
              padding: const EdgeInsets.symmetric(vertical: 12),
              child: Row(
                children: [
                  Container(
                    width: 46,
                    height: 46,
                    decoration: BoxDecoration(
                      borderRadius: BorderRadius.circular(14),
                      color: _C.accent.withOpacity(0.1),
                      border: Border.all(color: _C.accent.withOpacity(0.2)),
                    ),
                    child: user.photoUrl != null && user.photoUrl!.isNotEmpty
                        ? ClipRRect(
                            borderRadius: BorderRadius.circular(12.5),
                            child: Image.network(
                              user.photoUrl!,
                              fit: BoxFit.cover,
                              width: 46,
                              height: 46,
                              errorBuilder: (_, __, ___) =>
                                  _SearchResultAvatarInitial(user.avatarInitial),
                            ),
                          )
                        : _SearchResultAvatarInitial(user.avatarInitial),
                  ),
                  const SizedBox(width: 14),
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          user.name,
                          style: const TextStyle(
                            fontSize: 14,
                            fontWeight: FontWeight.w600,
                            color: _C.textPrimary,
                            letterSpacing: -0.2,
                          ),
                        ),
                        if (user.fullName != null &&
                            user.fullName!.isNotEmpty) ...[
                          const SizedBox(height: 2),
                          Text(
                            user.fullName!,
                            style: const TextStyle(
                              fontSize: 12,
                              color: _C.textSub,
                            ),
                          ),
                        ],
                      ],
                    ),
                  ),
                  if (isOpening)
                    const SizedBox(
                      width: 18,
                      height: 18,
                      child: CircularProgressIndicator(
                          color: _C.accent, strokeWidth: 2),
                    )
                  else
                    const Icon(Icons.chevron_right_rounded,
                        color: _C.textMuted, size: 18),
                ],
              ),
            ),
          ),
        );
      },
    );
  }
}

class _SearchResultAvatarInitial extends StatelessWidget {
  const _SearchResultAvatarInitial(this.initial);
  final String initial;

  @override
  Widget build(BuildContext context) {
    return Center(
      child: Text(
        initial,
        style: const TextStyle(
          fontSize: 18,
          fontWeight: FontWeight.w700,
          color: _C.accent,
        ),
      ),
    );
  }
}
