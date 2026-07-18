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
    case GroupRole.admin:  return 'Admin';
    case GroupRole.member: return 'Member';
  }
}

Color _roleColor(GroupRole role) {
  switch (role) {
    case GroupRole.admin:  return _K.gold;
    case GroupRole.member: return _K.indigo;
  }
}

Color _roleSoft(GroupRole role) {
  switch (role) {
    case GroupRole.admin:  return _K.goldSft;
    case GroupRole.member: return _K.indigoSft;
  }
}

IconData _roleIcon(GroupRole role) {
  switch (role) {
    case GroupRole.admin:  return Icons.shield_rounded;
    case GroupRole.member: return Icons.person_rounded;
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
  Future<void> _openAddMembersSheet() async {
    final existingMembers = ref.read(groupMembersProvider(widget.groupId)).valueOrNull ?? const [];
    final existingMemberIds = existingMembers.map((m) => m.userId).toSet();
    final addedCount = await showModalBottomSheet<int>(
      context: context,
      isScrollControlled: true,
      backgroundColor: Colors.transparent,
      builder: (_) => _AddMembersSheet(
        groupId: widget.groupId,
        existingMemberIds: existingMemberIds,
      ),
    );
    if (addedCount != null && addedCount > 0) {
      ref.invalidate(groupMembersProvider(widget.groupId));
      ref.invalidate(conversationListProvider);
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(
            content: Text('Added $addedCount member(s)'),
            behavior: SnackBarBehavior.floating,
            backgroundColor: _K.text,
          ),
        );
      }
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
      builder: (ctx) => _ConfirmRemoveDialog(name: member.name),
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
    return self.role == GroupRole.admin;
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

      floatingActionButton: FloatingActionButton.extended(
        onPressed: _openAddMembersSheet,
        backgroundColor: _K.indigo,
        foregroundColor: Colors.white,
        icon: const Icon(Icons.person_add_alt_1_rounded, size: 18),
        label: const Text(
          'Add members',
          style: TextStyle(fontSize: 13, fontWeight: FontWeight.w700),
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
          final currentUserId =
              ref.read(authStateProvider).valueOrNull?.userId ?? '';
          return ListView(
            padding: const EdgeInsets.fromLTRB(16, 20, 16, 100),
            children: [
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
                      isSelf: e.value.userId == currentUserId,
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
//  Add Members bottom sheet
// ─────────────────────────────────────────────
class _AddMembersSheet extends ConsumerStatefulWidget {
  const _AddMembersSheet({required this.groupId, required this.existingMemberIds});
  final String groupId;
  final Set<String> existingMemberIds;

  @override
  ConsumerState<_AddMembersSheet> createState() => _AddMembersSheetState();
}

class _AddMembersSheetState extends ConsumerState<_AddMembersSheet> {
  final _searchController = TextEditingController();
  List<Friend> _searchResults = [];
  bool _searchLoading = false;
  final List<Friend> _selectedUsers = [];
  bool _isAdding = false;

  @override
  void dispose() {
    _searchController.dispose();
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
      if (!mounted) return;
      setState(() {
        _searchResults = results
            .where((r) =>
                !_selectedUsers.any((s) => s.id == r.id) &&
                !widget.existingMemberIds.contains(r.id))
            .toList();
        _searchLoading = false;
      });
    } catch (_) {
      if (!mounted) return;
      setState(() {
        _searchResults = [];
        _searchLoading = false;
      });
    }
  }

  Future<void> _addToGroup() async {
    if (_selectedUsers.isEmpty) return;
    final count = _selectedUsers.length;
    setState(() => _isAdding = true);
    try {
      final client = ref.read(socialApiClientProvider);
      await client.bulkAddMembers(
        widget.groupId,
        _selectedUsers.map((u) => u.id).toList(),
        role: GroupRole.member,
      );
      if (mounted) Navigator.of(context).pop(count);
    } catch (_) {
      if (mounted) {
        setState(() => _isAdding = false);
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(
            content: Text('Failed to add members'),
            behavior: SnackBarBehavior.floating,
          ),
        );
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    return Padding(
      // Keep the sheet clear of the on-screen keyboard.
      padding: EdgeInsets.only(bottom: MediaQuery.of(context).viewInsets.bottom),
      child: Container(
        decoration: const BoxDecoration(
          color: _K.surface,
          borderRadius: BorderRadius.vertical(top: Radius.circular(22)),
        ),
        padding: const EdgeInsets.fromLTRB(20, 12, 20, 24),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            // Drag handle
            Center(
              child: Container(
                width: 36,
                height: 4,
                margin: const EdgeInsets.only(bottom: 16),
                decoration: BoxDecoration(
                  color: _K.border,
                  borderRadius: BorderRadius.circular(3),
                ),
              ),
            ),

            const Text(
              'Add members',
              style: TextStyle(
                fontSize: 15,
                fontWeight: FontWeight.w800,
                color: _K.text,
                letterSpacing: -0.3,
              ),
            ),
            const SizedBox(height: 4),
            const Text(
              'Everyone added joins as Member. Promote them from the list afterward.',
              style: TextStyle(fontSize: 11.5, color: _K.textSub, height: 1.4),
            ),
            const SizedBox(height: 14),

            // Selected user chips
            if (_selectedUsers.isNotEmpty) ...[
              Wrap(
                spacing: 6,
                runSpacing: 6,
                children: _selectedUsers.map((u) {
                  return Chip(
                    materialTapTargetSize: MaterialTapTargetSize.shrinkWrap,
                    backgroundColor: _K.indigoSft,
                    side: BorderSide(color: _K.indigo.withOpacity(0.3)),
                    avatar: CircleAvatar(
                      backgroundColor: _K.indigo.withOpacity(0.15),
                      backgroundImage: u.photoUrl != null && u.photoUrl!.isNotEmpty
                          ? NetworkImage(u.photoUrl!)
                          : null,
                      child: u.photoUrl == null || u.photoUrl!.isEmpty
                          ? Text(
                              u.avatarInitial,
                              style: const TextStyle(
                                fontSize: 10,
                                fontWeight: FontWeight.w700,
                                color: _K.indigo,
                              ),
                            )
                          : null,
                    ),
                    label: Text(
                      '@${u.name}',
                      style: const TextStyle(
                        fontSize: 12,
                        fontWeight: FontWeight.w600,
                        color: _K.indigo,
                      ),
                    ),
                    deleteIcon: const Icon(Icons.close, size: 14, color: _K.indigo),
                    onDeleted: () => setState(() => _selectedUsers.remove(u)),
                  );
                }).toList(),
              ),
              const SizedBox(height: 10),
            ],

            // Username search input
            TextField(
              controller: _searchController,
              autofocus: true,
              style: const TextStyle(color: _K.text, fontSize: 13),
              cursorColor: _K.indigo,
              textInputAction: TextInputAction.search,
              onChanged: _searchUsers,
              decoration: InputDecoration(
                hintText: 'Search by username...',
                hintStyle: const TextStyle(color: _K.textMut, fontSize: 13),
                prefixIcon: _searchLoading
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
                contentPadding:
                    const EdgeInsets.symmetric(horizontal: 16, vertical: 13),
                enabledBorder: OutlineInputBorder(
                  borderRadius: BorderRadius.circular(12),
                  borderSide: const BorderSide(color: _K.border),
                ),
                focusedBorder: OutlineInputBorder(
                  borderRadius: BorderRadius.circular(12),
                  borderSide:
                      BorderSide(color: _K.indigo.withOpacity(0.6), width: 1.5),
                ),
              ),
            ),

            // Search suggestions
            if (_searchResults.isNotEmpty) ...[
              const SizedBox(height: 8),
              Container(
                constraints: const BoxConstraints(maxHeight: 220),
                decoration: BoxDecoration(
                  color: _K.surface,
                  borderRadius: BorderRadius.circular(12),
                  border: Border.all(color: _K.border),
                ),
                child: ListView.separated(
                  padding: const EdgeInsets.symmetric(vertical: 6),
                  shrinkWrap: true,
                  itemCount: _searchResults.length,
                  separatorBuilder: (_, __) =>
                      Divider(height: 1, color: _K.border),
                  itemBuilder: (context, i) {
                    final user = _searchResults[i];
                    final initial =
                        user.name.isNotEmpty ? user.name[0].toUpperCase() : '?';
                    return InkWell(
                      onTap: () => setState(() {
                        _selectedUsers.add(user);
                        _searchResults.removeWhere((r) => r.id == user.id);
                        _searchController.clear();
                      }),
                      child: Padding(
                        padding: const EdgeInsets.symmetric(
                            horizontal: 12, vertical: 9),
                        child: Row(
                          children: [
                            Container(
                              width: 34,
                              height: 34,
                              decoration: BoxDecoration(
                                color: _K.indigoSft,
                                borderRadius: BorderRadius.circular(10),
                                border: Border.all(
                                    color: _K.indigo.withOpacity(0.2)),
                              ),
                              child: user.photoUrl != null &&
                                      user.photoUrl!.isNotEmpty
                                  ? ClipRRect(
                                      borderRadius: BorderRadius.circular(8.5),
                                      child: Image.network(
                                        user.photoUrl!,
                                        fit: BoxFit.cover,
                                        width: 34,
                                        height: 34,
                                        errorBuilder: (_, __, ___) =>
                                            _SearchTileAvatarInitial(initial),
                                      ),
                                    )
                                  : _SearchTileAvatarInitial(initial),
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
                                          fontSize: 11, color: _K.textSub),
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

            const SizedBox(height: 16),

            // Add button
            MouseRegion(
              cursor: SystemMouseCursors.click,
              child: Material(
                color: Colors.transparent,
                child: InkWell(
                  onTap: (_isAdding || _selectedUsers.isEmpty)
                      ? null
                      : _addToGroup,
                  borderRadius: BorderRadius.circular(12),
                  splashColor: Colors.white.withOpacity(0.1),
                  child: Ink(
                    height: 46,
                    decoration: BoxDecoration(
                      gradient: _selectedUsers.isNotEmpty
                          ? const LinearGradient(
                              colors: [Color(0xFF2C4A8F), Color(0xFF1A306B)],
                              begin: Alignment.topLeft,
                              end: Alignment.bottomRight,
                            )
                          : null,
                      color: _selectedUsers.isEmpty ? _K.surface2 : null,
                      borderRadius: BorderRadius.circular(12),
                      boxShadow: _selectedUsers.isNotEmpty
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
                        if (_isAdding)
                          const SizedBox(
                            width: 16,
                            height: 16,
                            child: CircularProgressIndicator(
                                strokeWidth: 2, color: Colors.white),
                          )
                        else
                          const Icon(Icons.add_rounded,
                              size: 18, color: Colors.white),
                        const SizedBox(width: 8),
                        Text(
                          _isAdding
                              ? 'Adding...'
                              : _selectedUsers.isEmpty
                                  ? 'Add to group'
                                  : 'Add ${_selectedUsers.length} to group',
                          style: TextStyle(
                            fontSize: 13,
                            fontWeight: FontWeight.w700,
                            color: _selectedUsers.isNotEmpty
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
    required this.isSelf,
    required this.onChangeRole,
    required this.onRemove,
  });

  final GroupMember member;
  final int index;
  final bool canManage;
  final bool isSelf;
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
            child: member.photoUrl != null && member.photoUrl!.isNotEmpty
                ? ClipRRect(
                    borderRadius: BorderRadius.circular(11.5),
                    child: Image.network(
                      member.photoUrl!,
                      fit: BoxFit.cover,
                      width: 44,
                      height: 44,
                      errorBuilder: (_, __, ___) =>
                          _MemberAvatarInitial(member.name, _avatarColor),
                    ),
                  )
                : _MemberAvatarInitial(member.name, _avatarColor),
          ),
          const SizedBox(width: 12),

          // Name + role
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Row(
                  children: [
                    Flexible(
                      child: Text(
                        member.name,
                        overflow: TextOverflow.ellipsis,
                        style: const TextStyle(
                          fontSize: 14,
                          fontWeight: FontWeight.w600,
                          color: _K.text,
                          letterSpacing: -0.2,
                        ),
                      ),
                    ),
                    if (isSelf) ...[
                      const SizedBox(width: 5),
                      const Text(
                        '(You)',
                        style: TextStyle(
                          fontSize: 12,
                          fontWeight: FontWeight.w600,
                          color: _K.textSub,
                        ),
                      ),
                    ],
                  ],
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

          // Actions menu — admins only, and never on their own row (an
          // admin can't demote or remove themselves, which keeps the group
          // from ever dropping to zero admins).
          if (canManage && !isSelf)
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
                  if (member.role == GroupRole.member)
                    _popupItem('admin', Icons.shield_rounded,
                        'Make Admin', _K.gold)
                  else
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

class _SearchTileAvatarInitial extends StatelessWidget {
  const _SearchTileAvatarInitial(this.initial);
  final String initial;

  @override
  Widget build(BuildContext context) {
    return Center(
      child: Text(
        initial,
        style: const TextStyle(
          fontSize: 14,
          fontWeight: FontWeight.w700,
          color: _K.indigo,
        ),
      ),
    );
  }
}

class _MemberAvatarInitial extends StatelessWidget {
  const _MemberAvatarInitial(this.name, this.color);
  final String name;
  final Color color;

  @override
  Widget build(BuildContext context) {
    return Center(
      child: Text(
        name.isNotEmpty ? name[0].toUpperCase() : '?',
        style: TextStyle(
          fontSize: 17,
          fontWeight: FontWeight.w800,
          color: color,
        ),
      ),
    );
  }
}

// ─────────────────────────────────────────────
//  Confirm Remove Dialog
// ─────────────────────────────────────────────
class _ConfirmRemoveDialog extends StatelessWidget {
  const _ConfirmRemoveDialog({required this.name});
  final String name;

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
              'Remove $name from this group?',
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
