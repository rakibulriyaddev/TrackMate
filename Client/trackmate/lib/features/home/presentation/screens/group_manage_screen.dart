import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import 'package:trackmate/features/auth/presentation/providers/auth_provider.dart';
import 'package:trackmate/features/home/data/social_data_provider.dart';
import 'package:trackmate/features/home/domain/models/friend.dart';
import 'package:trackmate/features/home/domain/models/group.dart';

// ─────────────────────────────────────────────
//  Design tokens  — cool slate & navy palette
// ─────────────────────────────────────────────
class _K {
  static const bg        = Color(0xFFF0F2F5);   // cool off-white
  static const surface   = Color(0xFFFFFFFF);
  static const surface2  = Color(0xFFE8ECF2);   // slate tint
  static const card      = Color(0xFFFFFFFF);
  static const border    = Color(0xFFD4DAE6);   // slate border
  static const indigo    = Color(0xFF2C4A8F);   // navy — primary action
  static const indigoSft = Color(0xFFDDE4F5);   // navy soft
  static const violet    = Color(0xFF3A5F8A);   // slate-blue moderator
  static const gold      = Color(0xFF1A306B);   // deep navy admin
  static const goldSft   = Color(0xFFD6DDF0);
  static const red       = Color(0xFFC0392B);
  static const redSft    = Color(0xFFFCE8E8);
  static const text      = Color(0xFF0F1F3D);   // deep navy text
  static const textSub   = Color(0xFF5A6A85);   // slate text
  static const textMut   = Color(0xFFAAB4C8);   // muted slate
}

String _roleName(GroupRole role) {
  switch (role) {
    case GroupRole.admin:     return 'Admin';
    case GroupRole.moderator: return 'Moderator';
    case GroupRole.member:    return 'Member';
  }
}

Color _roleColor(GroupRole role) {
  switch (role) {
    case GroupRole.admin:     return _K.gold;
    case GroupRole.moderator: return _K.violet;
    case GroupRole.member:    return _K.indigo;
  }
}

Color _roleSoft(GroupRole role) {
  switch (role) {
    case GroupRole.admin:     return _K.goldSft;
    case GroupRole.moderator: return const Color(0xFF1E1530);
    case GroupRole.member:    return _K.indigoSft;
  }
}

IconData _roleIcon(GroupRole role) {
  switch (role) {
    case GroupRole.admin:     return Icons.shield_rounded;
    case GroupRole.moderator: return Icons.manage_accounts_rounded;
    case GroupRole.member:    return Icons.person_rounded;
  }
}

// ─────────────────────────────────────────────
//  Screen
// ─────────────────────────────────────────────
class GroupManageScreen extends ConsumerStatefulWidget {
  const GroupManageScreen({
    super.key,
    required this.groupId,
    required this.groupName,
  });

  final String groupId;
  final String groupName;

  @override
  ConsumerState<GroupManageScreen> createState() => _GroupManageScreenState();
}

class _GroupManageScreenState extends ConsumerState<GroupManageScreen> {
  final _bulkController = TextEditingController();
  GroupRole _selectedRole = GroupRole.member;
  bool _isAdding = false;

  List<Friend> _searchResults = [];
  bool _searchLoading = false;
  List<Friend> _selectedUsers = [];

  @override
  void dispose() {
    _bulkController.dispose();
    super.dispose();
  }

  Future<void> _searchUsers(String q) async {
    if (q.trim().isEmpty) {
      setState(() => _searchResults = []);
      return;
    }
    setState(() => _searchLoading = true);
    try {
      final client = ref.read(socialApiClientProvider);
      final results = await client.searchUsers(q.trim());
      setState(() {
        _searchResults = results
            .where((r) => !_selectedUsers.any((s) => s.id == r.id))
            .toList();
        _searchLoading = false;
      });
    } catch (_) {
      setState(() {
        _searchResults = [];
        _searchLoading = false;
      });
    }
  }

  // ── Bulk add ──────────────────────────────────────────────────────────────
  Future<void> _bulkAdd() async {
    if (_selectedUsers.isEmpty) return;

    final count = _selectedUsers.length;
    setState(() => _isAdding = true);
    try {
      final client = ref.read(socialApiClientProvider);
      await client.bulkAddMembers(
        widget.groupId,
        _selectedUsers.map((u) => u.id).toList(),
        role: _selectedRole,
      );
      setState(() {
        _selectedUsers = [];
        _searchResults = [];
      });
      _bulkController.clear();
      ref.invalidate(groupMembersProvider(widget.groupId));
      ref.invalidate(conversationListProvider);
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(
            content: Text('Added $count member(s)'),
            behavior: SnackBarBehavior.floating,
            backgroundColor: _K.text,
          ),
        );
      }
    } catch (_) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(
            content: Text('Failed to add members'),
            behavior: SnackBarBehavior.floating,
          ),
        );
      }
    } finally {
      if (mounted) setState(() => _isAdding = false);
    }
  }

  // ── Change role (original logic, unchanged) ───────────────────────────────
  Future<void> _changeRole(GroupMember member, GroupRole newRole) async {
    try {
      final client = ref.read(socialApiClientProvider);
      await client.updateMemberRole(widget.groupId, member.userId, newRole);
      ref.invalidate(groupMembersProvider(widget.groupId));
    } catch (_) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(
            content: Text('Failed to update role'),
            behavior: SnackBarBehavior.floating,
          ),
        );
      }
    }
  }

  // ── Remove member (original logic, unchanged) ────────────────────────────
  Future<void> _removeMember(GroupMember member) async {
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (ctx) => _ConfirmRemoveDialog(userId: member.userId),
    );
    if (confirmed != true) return;
    try {
      final client = ref.read(socialApiClientProvider);
      await client.removeMember(widget.groupId, member.userId);
      ref.invalidate(groupMembersProvider(widget.groupId));
      ref.invalidate(conversationListProvider);
    } catch (_) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(
            content: Text('Failed to remove member'),
            behavior: SnackBarBehavior.floating,
          ),
        );
      }
    }
  }

  // ── Can manage (original logic, unchanged) ────────────────────────────────
  bool _canManage(List<GroupMember> members) {
    final currentUserId =
        ref.read(authStateProvider).valueOrNull?.userId ?? '';
    final self = members.firstWhere(
      (m) => m.userId == currentUserId,
      orElse: () => const GroupMember(userId: '', name: '', role: GroupRole.member),
    );
    return self.role == GroupRole.admin || self.role == GroupRole.moderator;
  }

  @override
  Widget build(BuildContext context) {
    final asyncMembers = ref.watch(groupMembersProvider(widget.groupId));

    return Scaffold(
      backgroundColor: _K.bg,
      appBar: AppBar(
        backgroundColor: _K.bg,
        surfaceTintColor: Colors.transparent,
        elevation: 0,
        leading: Padding(
          padding: const EdgeInsets.only(left: 16),
          child: MouseRegion(
            cursor: SystemMouseCursors.click,
            child: InkWell(
              onTap: () => Navigator.of(context).pop(),
              borderRadius: BorderRadius.circular(12),
              child: Container(
                margin: const EdgeInsets.symmetric(vertical: 10),
                decoration: BoxDecoration(
                  color: _K.surface,
                  borderRadius: BorderRadius.circular(10),
                  border: Border.all(color: _K.border),
                ),
                child: const Icon(Icons.arrow_back_ios_new_rounded,
                    size: 15, color: _K.textSub),
              ),
            ),
          ),
        ),
        titleSpacing: 8,
        title: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          mainAxisSize: MainAxisSize.min,
          children: [
            Text(
              widget.groupName,
              style: const TextStyle(
                fontSize: 16,
                fontWeight: FontWeight.w800,
                color: _K.text,
                letterSpacing: -0.4,
              ),
            ),
            const Text(
              'Manage members',
              style: TextStyle(
                fontSize: 11,
                color: _K.textSub,
                fontWeight: FontWeight.w500,
              ),
            ),
          ],
        ),
        bottom: PreferredSize(
          preferredSize: const Size.fromHeight(1),
          child: Container(height: 1, color: _K.border),
        ),
      ),

      body: asyncMembers.when(
        loading: () => const Center(
          child: CircularProgressIndicator(color: _K.indigo, strokeWidth: 2),
        ),
        error: (_, __) => _ErrorView(
          onRetry: () => ref.invalidate(groupMembersProvider(widget.groupId)),
        ),
        data: (members) {
          final canManage = _canManage(members);
          return ListView(
            padding: const EdgeInsets.fromLTRB(16, 20, 16, 40),
            children: [
              // ── Add members card ────────────────────────────────────
              _BulkAddCard(
                controller: _bulkController,
                selectedRole: _selectedRole,
                onRoleChanged: (r) => setState(() => _selectedRole = r!),
                onAdd: (_isAdding || _selectedUsers.isEmpty) ? null : _bulkAdd,
                isAdding: _isAdding,
                searchResults: _searchResults,
                selectedUsers: _selectedUsers,
                searchLoading: _searchLoading,
                onSearch: _searchUsers,
                onSelectUser: (f) => setState(() {
                  _selectedUsers.add(f);
                  _searchResults.removeWhere((r) => r.id == f.id);
                  _bulkController.clear();
                }),
                onRemoveUser: (f) => setState(() => _selectedUsers.remove(f)),
              ),

              const SizedBox(height: 28),

              // ── Members header ──────────────────────────────────────
              Row(
                children: [
                  const Text(
                    'MEMBERS',
                    style: TextStyle(
                      fontSize: 10,
                      fontWeight: FontWeight.w700,
                      letterSpacing: 1.8,
                      color: _K.textMut,
                    ),
                  ),
                  const SizedBox(width: 8),
                  Container(
                    padding: const EdgeInsets.symmetric(
                        horizontal: 8, vertical: 3),
                    decoration: BoxDecoration(
                      color: _K.surface2,
                      borderRadius: BorderRadius.circular(20),
                      border: Border.all(color: _K.border),
                    ),
                    child: Text(
                      '${members.length}',
                      style: const TextStyle(
                        fontSize: 11,
                        fontWeight: FontWeight.w700,
                        color: _K.textSub,
                      ),
                    ),
                  ),
                ],
              ),
              const SizedBox(height: 12),

              // ── Member tiles ────────────────────────────────────────
              ...members.asMap().entries.map(
                    (e) => _MemberCard(
                      member: e.value,
                      index: e.key,
                      canManage: canManage,
                      onChangeRole: (role) => _changeRole(e.value, role),
                      onRemove: () => _removeMember(e.value),
                    ),
                  ),
            ],
          );
        },
      ),
    );
  }
}

// ─────────────────────────────────────────────
//  Bulk Add Card
// ─────────────────────────────────────────────
class _BulkAddCard extends StatelessWidget {
  const _BulkAddCard({
    required this.controller,
    required this.selectedRole,
    required this.onRoleChanged,
    required this.onAdd,
    required this.isAdding,
    required this.searchResults,
    required this.selectedUsers,
    required this.searchLoading,
    required this.onSearch,
    required this.onSelectUser,
    required this.onRemoveUser,
  });

  final TextEditingController controller;
  final GroupRole selectedRole;
  final ValueChanged<GroupRole?> onRoleChanged;
  final VoidCallback? onAdd;
  final bool isAdding;
  final List<Friend> searchResults;
  final List<Friend> selectedUsers;
  final bool searchLoading;
  final ValueChanged<String> onSearch;
  final ValueChanged<Friend> onSelectUser;
  final ValueChanged<Friend> onRemoveUser;

  @override
  Widget build(BuildContext context) {
    return Container(
      decoration: BoxDecoration(
        color: _K.card,
        borderRadius: BorderRadius.circular(20),
        border: Border.all(color: _K.border),
        boxShadow: [
          BoxShadow(
            color: _K.indigo.withOpacity(0.06),
            blurRadius: 24,
            offset: const Offset(0, 6),
          ),
        ],
      ),
      padding: const EdgeInsets.all(20),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          // Card header
          Row(
            children: [
              Container(
                width: 36,
                height: 36,
                decoration: BoxDecoration(
                  color: _K.indigoSft,
                  borderRadius: BorderRadius.circular(10),
                  border: Border.all(
                      color: _K.indigo.withOpacity(0.3)),
                ),
                child: const Icon(Icons.group_add_rounded,
                    size: 18, color: _K.indigo),
              ),
              const SizedBox(width: 12),
              const Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    'Bulk Add Members',
                    style: TextStyle(
                      fontSize: 14,
                      fontWeight: FontWeight.w700,
                      color: _K.text,
                      letterSpacing: -0.2,
                    ),
                  ),
                  Text(
                    'Search and select members to add',
                    style: TextStyle(fontSize: 11, color: _K.textSub),
                  ),
                ],
              ),
            ],
          ),

          const SizedBox(height: 18),

          // Selected user chips
          if (selectedUsers.isNotEmpty) ...[
            Wrap(
              spacing: 6,
              runSpacing: 6,
              children: selectedUsers.map((u) {
                return Chip(
                  materialTapTargetSize: MaterialTapTargetSize.shrinkWrap,
                  backgroundColor: _K.indigoSft,
                  side: BorderSide(color: _K.indigo.withOpacity(0.3)),
                  label: Text(
                    '@${u.name}',
                    style: const TextStyle(
                      fontSize: 12,
                      fontWeight: FontWeight.w600,
                      color: _K.indigo,
                    ),
                  ),
                  deleteIcon: const Icon(Icons.close, size: 14, color: _K.indigo),
                  onDeleted: () => onRemoveUser(u),
                );
              }).toList(),
            ),
            const SizedBox(height: 12),
          ],

          // Username search input
          TextField(
            controller: controller,
            style: const TextStyle(color: _K.text, fontSize: 13),
            cursorColor: _K.indigo,
            textInputAction: TextInputAction.search,
            onChanged: onSearch,
            decoration: InputDecoration(
              hintText: 'Search by username...',
              hintStyle:
                  const TextStyle(color: _K.textMut, fontSize: 13),
              prefixIcon: searchLoading
                  ? const Padding(
                      padding: EdgeInsets.all(12),
                      child: SizedBox(
                        width: 14,
                        height: 14,
                        child: CircularProgressIndicator(
                            strokeWidth: 1.5, color: _K.indigo),
                      ),
                    )
                  : const Icon(Icons.search_rounded,
                      size: 17, color: _K.textSub),
              filled: true,
              fillColor: _K.surface2,
              contentPadding: const EdgeInsets.symmetric(
                  horizontal: 16, vertical: 13),
              enabledBorder: OutlineInputBorder(
                borderRadius: BorderRadius.circular(12),
                borderSide: const BorderSide(color: _K.border),
              ),
              focusedBorder: OutlineInputBorder(
                borderRadius: BorderRadius.circular(12),
                borderSide: BorderSide(
                    color: _K.indigo.withOpacity(0.6), width: 1.5),
              ),
            ),
          ),

          // Search suggestions
          if (searchResults.isNotEmpty) ...[
            const SizedBox(height: 6),
            Container(
              constraints: const BoxConstraints(maxHeight: 200),
              decoration: BoxDecoration(
                color: _K.surface,
                borderRadius: BorderRadius.circular(12),
                border: Border.all(color: _K.border),
                boxShadow: [
                  BoxShadow(
                    color: _K.indigo.withOpacity(0.08),
                    blurRadius: 12,
                    offset: const Offset(0, 4),
                  ),
                ],
              ),
              child: ListView.separated(
                padding: const EdgeInsets.symmetric(vertical: 6),
                shrinkWrap: true,
                itemCount: searchResults.length,
                separatorBuilder: (_, __) =>
                    Divider(height: 1, color: _K.border),
                itemBuilder: (context, i) {
                  final user = searchResults[i];
                  final initial = user.name.isNotEmpty
                      ? user.name[0].toUpperCase()
                      : '?';
                  return InkWell(
                    onTap: () => onSelectUser(user),
                    borderRadius: i == 0
                        ? const BorderRadius.vertical(
                            top: Radius.circular(12))
                        : i == searchResults.length - 1
                            ? const BorderRadius.vertical(
                                bottom: Radius.circular(12))
                            : BorderRadius.zero,
                    child: Padding(
                      padding: const EdgeInsets.symmetric(
                          horizontal: 12, vertical: 9),
                      child: Row(
                        children: [
                          Container(
                            width: 36,
                            height: 36,
                            decoration: BoxDecoration(
                              color: _K.indigoSft,
                              borderRadius: BorderRadius.circular(10),
                              border: Border.all(
                                  color: _K.indigo.withOpacity(0.2)),
                            ),
                            child: Center(
                              child: Text(
                                initial,
                                style: const TextStyle(
                                  fontSize: 15,
                                  fontWeight: FontWeight.w700,
                                  color: _K.indigo,
                                ),
                              ),
                            ),
                          ),
                          const SizedBox(width: 10),
                          Expanded(
                            child: Column(
                              crossAxisAlignment: CrossAxisAlignment.start,
                              children: [
                                Text(
                                  user.name,
                                  style: const TextStyle(
                                    fontSize: 13,
                                    fontWeight: FontWeight.w600,
                                    color: _K.text,
                                  ),
                                ),
                                if (user.fullName != null &&
                                    user.fullName!.isNotEmpty)
                                  Text(
                                    user.fullName!,
                                    style: const TextStyle(
                                      fontSize: 11,
                                      color: _K.textSub,
                                    ),
                                  ),
                              ],
                            ),
                          ),
                          const Icon(Icons.add_circle_outline_rounded,
                              size: 17, color: _K.indigo),
                        ],
                      ),
                    ),
                  );
                },
              ),
            ),
          ],

          const SizedBox(height: 12),

          // Role selector row
          Row(
            children: GroupRole.values.map((role) {
              final selected = selectedRole == role;
              return Expanded(
                child: Padding(
                  padding: EdgeInsets.only(
                      right: role != GroupRole.member ? 8 : 0),
                  child: MouseRegion(
                    cursor: SystemMouseCursors.click,
                    child: GestureDetector(
                      onTap: () => onRoleChanged(role),
                      child: AnimatedContainer(
                        duration: const Duration(milliseconds: 180),
                        height: 44,
                        decoration: BoxDecoration(
                          color: selected
                              ? _roleSoft(role)
                              : _K.surface2,
                          borderRadius: BorderRadius.circular(10),
                          border: Border.all(
                            color: selected
                                ? _roleColor(role).withOpacity(0.4)
                                : _K.border,
                            width: selected ? 1.5 : 1,
                          ),
                        ),
                        child: Row(
                          mainAxisAlignment: MainAxisAlignment.center,
                          children: [
                            Icon(
                              _roleIcon(role),
                              size: 14,
                              color: selected
                                  ? _roleColor(role)
                                  : _K.textSub,
                            ),
                            const SizedBox(width: 5),
                            Text(
                              _roleName(role),
                              style: TextStyle(
                                fontSize: 11,
                                fontWeight: FontWeight.w700,
                                color: selected
                                    ? _roleColor(role)
                                    : _K.textSub,
                              ),
                            ),
                          ],
                        ),
                      ),
                    ),
                  ),
                ),
              );
            }).toList(),
          ),

          const SizedBox(height: 14),

          // Add button
          MouseRegion(
            cursor: SystemMouseCursors.click,
            child: Material(
              color: Colors.transparent,
              child: InkWell(
                onTap: onAdd,
                borderRadius: BorderRadius.circular(12),
                splashColor: Colors.white.withOpacity(0.1),
                child: Ink(
                  height: 46,
                  decoration: BoxDecoration(
                    gradient: onAdd != null
                        ? const LinearGradient(
                            colors: [
                              Color(0xFF2C4A8F),
                              Color(0xFF1A306B),
                            ],
                            begin: Alignment.topLeft,
                            end: Alignment.bottomRight,
                          )
                        : null,
                    color: onAdd == null ? _K.surface2 : null,
                    borderRadius: BorderRadius.circular(12),
                    boxShadow: onAdd != null
                        ? [
                            BoxShadow(
                              color: _K.indigo.withOpacity(0.35),
                              blurRadius: 14,
                              offset: const Offset(0, 4),
                            ),
                          ]
                        : null,
                  ),
                  child: Row(
                    mainAxisAlignment: MainAxisAlignment.center,
                    children: [
                      if (isAdding)
                        const SizedBox(
                          width: 16,
                          height: 16,
                          child: CircularProgressIndicator(
                              strokeWidth: 2,
                              color: Colors.white),
                        )
                      else
                        const Icon(Icons.add_rounded,
                            size: 18, color: Colors.white),
                      const SizedBox(width: 8),
                      Text(
                        isAdding ? 'Adding...' : 'Add Members',
                        style: TextStyle(
                          fontSize: 13,
                          fontWeight: FontWeight.w700,
                          color: onAdd != null
                              ? Colors.white
                              : _K.textMut,
                        ),
                      ),
                    ],
                  ),
                ),
              ),
            ),
          ),
        ],
      ),
    );
  }
}

// ─────────────────────────────────────────────
//  Member Card
// ─────────────────────────────────────────────
class _MemberCard extends StatelessWidget {
  const _MemberCard({
    required this.member,
    required this.index,
    required this.canManage,
    required this.onChangeRole,
    required this.onRemove,
  });

  final GroupMember member;
  final int index;
  final bool canManage;
  final ValueChanged<GroupRole> onChangeRole;
  final VoidCallback onRemove;

  Color get _avatarColor {
    const palette = [
      Color(0xFF7B8CDE),
      Color(0xFFA78BFA),
      Color(0xFF34D1BF),
      Color(0xFFFFBF47),
      Color(0xFFFF8FAB),
      Color(0xFF5BE3A4),
    ];
    final idx =
        member.userId.codeUnits.fold(0, (a, b) => a + b);
    return palette[idx % palette.length];
  }

  @override
  Widget build(BuildContext context) {
    final roleColor = _roleColor(member.role);
    final roleSoft = _roleSoft(member.role);

    return Container(
      margin: const EdgeInsets.only(bottom: 8),
      decoration: BoxDecoration(
        color: _K.card,
        borderRadius: BorderRadius.circular(16),
        border: Border.all(color: _K.border),
      ),
      padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 12),
      child: Row(
        children: [
          // Avatar
          Container(
            width: 44,
            height: 44,
            decoration: BoxDecoration(
              color: _avatarColor.withOpacity(0.12),
              borderRadius: BorderRadius.circular(13),
              border: Border.all(
                  color: _avatarColor.withOpacity(0.3), width: 1.5),
            ),
            child: Center(
              child: Text(
                member.userId.isNotEmpty
                    ? member.userId[0].toUpperCase()
                    : '?',
                style: TextStyle(
                  fontSize: 17,
                  fontWeight: FontWeight.w800,
                  color: _avatarColor,
                ),
              ),
            ),
          ),
          const SizedBox(width: 12),

          // Name + role
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  member.userId,
                  style: const TextStyle(
                    fontSize: 14,
                    fontWeight: FontWeight.w600,
                    color: _K.text,
                    letterSpacing: -0.2,
                  ),
                ),
                const SizedBox(height: 4),
                Row(
                  children: [
                    Icon(_roleIcon(member.role),
                        size: 11, color: roleColor),
                    const SizedBox(width: 4),
                    Container(
                      padding: const EdgeInsets.symmetric(
                          horizontal: 7, vertical: 2),
                      decoration: BoxDecoration(
                        color: roleSoft,
                        borderRadius: BorderRadius.circular(20),
                        border: Border.all(
                            color: roleColor.withOpacity(0.3)),
                      ),
                      child: Text(
                        _roleName(member.role),
                        style: TextStyle(
                          fontSize: 10,
                          fontWeight: FontWeight.w700,
                          color: roleColor,
                          letterSpacing: 0.2,
                        ),
                      ),
                    ),
                  ],
                ),
              ],
            ),
          ),

          // Actions menu
          if (canManage)
            MouseRegion(
              cursor: SystemMouseCursors.click,
              child: PopupMenuButton<String>(
                icon: const Icon(Icons.more_horiz_rounded,
                    color: _K.textSub, size: 20),
                color: _K.surface,
                shape: RoundedRectangleBorder(
                  borderRadius: BorderRadius.circular(14),
                  side: const BorderSide(color: _K.border),
                ),
                onSelected: (value) {
                  if (value == 'remove') {
                    onRemove();
                  } else {
                    final role = GroupRole.values
                        .firstWhere((r) => r.name == value);
                    onChangeRole(role);
                  }
                },
                itemBuilder: (_) => [
                  _popupItem('admin', Icons.shield_rounded,
                      'Make Admin', _K.gold),
                  _popupItem('moderator', Icons.manage_accounts_rounded,
                      'Make Moderator', _K.violet),
                  _popupItem('member', Icons.person_rounded,
                      'Make Member', _K.indigo),
                  const PopupMenuDivider(height: 1),
                  _popupItem('remove', Icons.person_remove_rounded,
                      'Remove', _K.red),
                ],
              ),
            ),
        ],
      ),
    );
  }

  PopupMenuItem<String> _popupItem(
      String value, IconData icon, String label, Color color) {
    return PopupMenuItem<String>(
      value: value,
      padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 4),
      child: Row(
        children: [
          Container(
            width: 30,
            height: 30,
            decoration: BoxDecoration(
              color: color.withOpacity(0.12),
              borderRadius: BorderRadius.circular(8),
            ),
            child: Icon(icon, size: 15, color: color),
          ),
          const SizedBox(width: 10),
          Text(
            label,
            style: TextStyle(
              fontSize: 13,
              fontWeight: FontWeight.w600,
              color: value == 'remove' ? _K.red : _K.text,
            ),
          ),
        ],
      ),
    );
  }
}

// ─────────────────────────────────────────────
//  Confirm Remove Dialog
// ─────────────────────────────────────────────
class _ConfirmRemoveDialog extends StatelessWidget {
  const _ConfirmRemoveDialog({required this.userId});
  final String userId;

  @override
  Widget build(BuildContext context) {
    return Dialog(
      backgroundColor: _K.surface,
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.circular(20),
        side: const BorderSide(color: _K.border),
      ),
      child: Padding(
        padding: const EdgeInsets.all(24),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            Container(
              width: 56,
              height: 56,
              decoration: BoxDecoration(
                color: _K.redSft,
                shape: BoxShape.circle,
                border: Border.all(color: _K.red.withOpacity(0.3)),
              ),
              child: const Icon(Icons.person_remove_rounded,
                  color: _K.red, size: 26),
            ),
            const SizedBox(height: 16),
            const Text(
              'Remove member',
              style: TextStyle(
                fontSize: 16,
                fontWeight: FontWeight.w800,
                color: _K.text,
                letterSpacing: -0.3,
              ),
            ),
            const SizedBox(height: 8),
            Text(
              'Remove @$userId from this group?',
              textAlign: TextAlign.center,
              style: const TextStyle(
                  fontSize: 13, color: _K.textSub, height: 1.5),
            ),
            const SizedBox(height: 24),
            Row(
              children: [
                Expanded(
                  child: MouseRegion(
                    cursor: SystemMouseCursors.click,
                    child: Material(
                      color: Colors.transparent,
                      child: InkWell(
                        onTap: () => Navigator.pop(context, false),
                        borderRadius: BorderRadius.circular(12),
                        child: Ink(
                          height: 44,
                          decoration: BoxDecoration(
                            color: _K.surface2,
                            borderRadius: BorderRadius.circular(12),
                            border: Border.all(color: _K.border),
                          ),
                          child: const Center(
                            child: Text('Cancel',
                                style: TextStyle(
                                    fontSize: 13,
                                    fontWeight: FontWeight.w600,
                                    color: _K.textSub)),
                          ),
                        ),
                      ),
                    ),
                  ),
                ),
                const SizedBox(width: 10),
                Expanded(
                  child: MouseRegion(
                    cursor: SystemMouseCursors.click,
                    child: Material(
                      color: Colors.transparent,
                      child: InkWell(
                        onTap: () => Navigator.pop(context, true),
                        borderRadius: BorderRadius.circular(12),
                        splashColor: _K.red.withOpacity(0.15),
                        child: Ink(
                          height: 44,
                          decoration: BoxDecoration(
                            color: _K.redSft,
                            borderRadius: BorderRadius.circular(12),
                            border: Border.all(
                                color: _K.red.withOpacity(0.35)),
                          ),
                          child: const Center(
                            child: Text('Remove',
                                style: TextStyle(
                                    fontSize: 13,
                                    fontWeight: FontWeight.w700,
                                    color: _K.red)),
                          ),
                        ),
                      ),
                    ),
                  ),
                ),
              ],
            ),
          ],
        ),
      ),
    );
  }
}

// ─────────────────────────────────────────────
//  Error view
// ─────────────────────────────────────────────
class _ErrorView extends StatelessWidget {
  const _ErrorView({required this.onRetry});
  final VoidCallback onRetry;

  @override
  Widget build(BuildContext context) {
    return Center(
      child: Column(
        mainAxisAlignment: MainAxisAlignment.center,
        children: [
          Container(
            width: 68,
            height: 68,
            decoration: BoxDecoration(
              color: _K.redSft,
              shape: BoxShape.circle,
              border: Border.all(color: _K.red.withOpacity(0.2)),
            ),
            child: const Icon(Icons.wifi_off_rounded,
                size: 30, color: _K.red),
          ),
          const SizedBox(height: 16),
          const Text('Failed to load members',
              style: TextStyle(
                  fontSize: 15,
                  fontWeight: FontWeight.w700,
                  color: _K.text)),
          const SizedBox(height: 12),
          MouseRegion(
            cursor: SystemMouseCursors.click,
            child: Material(
              color: Colors.transparent,
              child: InkWell(
                onTap: onRetry,
                borderRadius: BorderRadius.circular(12),
                splashColor: _K.indigo.withOpacity(0.1),
                child: Ink(
                  padding: const EdgeInsets.symmetric(
                      horizontal: 24, vertical: 11),
                  decoration: BoxDecoration(
                    color: _K.indigoSft,
                    borderRadius: BorderRadius.circular(12),
                    border:
                        Border.all(color: _K.indigo.withOpacity(0.3)),
                  ),
                  child: const Text('Try again',
                      style: TextStyle(
                          fontSize: 13,
                          fontWeight: FontWeight.w700,
                          color: _K.indigo)),
                ),
              ),
            ),
          ),
        ],
      ),
    );
  }
}