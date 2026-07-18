using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using TrackMate.Application.Interfaces;
using TrackMate.Domain.Context;
using TrackMate.Domain.DTOs;
using TrackMate.Domain.Extesnsions;
using TrackMate.Domain.Models;

namespace TrackMate.Api.Controllers;

[ApiController]
[Route("api/[controller]")]
public class SocialController : ControllerBase
{
    private readonly IDatabaseContext _databaseContext;

    public SocialController(IDatabaseContext databaseContext)
    {
        _databaseContext = databaseContext;
    }

    // ─── Helpers ──────────────────────────────────────────────────────────────

    private static GroupDto ToGroupDto(GroupModel g,
        Dictionary<string, UserLocation>? locationMap = null,
        Dictionary<string, string>? nameMap = null) => new()
    {
        Id = g.Id,
        Name = g.GroupName ?? string.Empty,
        Members = g.Members.Select(m =>
        {
            var groupMemberDto = new GroupMemberDto
            {
                UserId = m.UserId,
                Name = nameMap?.GetValueOrDefault(m.UserId),
                Role = m.Role
            };
            if (locationMap is null)
            {
                return groupMemberDto;
            }
            locationMap.TryGetValue(m.UserId, out var loc);
            if (loc != null)
            {
                groupMemberDto.Location = new LocationDto
                {
                    Latitude = loc.Latitude,
                    Longitude = loc.Longitude,
                    Accuracy = loc.Accuracy,
                    UpdatedAt = loc.LastUpdated
                };
            }
            return groupMemberDto;
        }).ToList()
    };

    private async Task<Dictionary<string, UserLocation>> GetLocationMapAsync(
        IEnumerable<string> userIds)
    {
        var allLocations = await _databaseContext.GetItemsAsync<UserLocation>();
        return allLocations
            .Where(l => userIds.Contains(l.Id))
            .ToDictionary(l => l.Id);
    }

    private async Task<Dictionary<string, string>> GetNameMapAsync(IEnumerable<string> userIds)
    {
        var ids = userIds.ToHashSet();
        var accounts = await _databaseContext.GetItemsAsync<AccountModel>();
        var auths = await _databaseContext.GetItemsAsync<AuthModel>();

        return ids.ToDictionary(
            id => id,
            id => accounts.FirstOrDefault(a => a.Id == id)?.FullName?.Trim() is { Length: > 0 } fn
                  ? fn
                  : auths.FirstOrDefault(a => a.UserId == id && a.Type == AuthType.UsernamePassword)?.Identifier
                    ?? id);
    }

    // ─── User search ──────────────────────────────────────────────────────────

    /// <summary>
    /// Searches users by username (queries AuthModel.Identifier where Type == UsernamePassword).
    /// Excludes the caller.
    /// </summary>
    [Authorize]
    [HttpGet("users/search")]
    public async Task<ActionResult<List<FriendDto>>> SearchUsers([FromQuery] string q)
    {
        if (string.IsNullOrWhiteSpace(q)) return Ok(new List<FriendDto>());

        var callerId = TellMe.UserId;

        // Find all username-password auth records whose identifier matches the query
        var allAuthModels = await _databaseContext.GetItemsAsync<AuthModel>();
        var matchingAuth = allAuthModels
            .Where(a =>
                a.Type == AuthType.UsernamePassword &&
                a.UserId != callerId &&
                a.Identifier.Contains(q, StringComparison.OrdinalIgnoreCase))
            .ToList();

        if (matchingAuth.Count == 0) return Ok(new List<FriendDto>());

        // Load accounts for the matched user IDs
        var allAccounts = await _databaseContext.GetItemsAsync<AccountModel>();
        var accountLookup = allAccounts.ToDictionary(a => a.Id);

        var results = matchingAuth
            .Where(auth => accountLookup.ContainsKey(auth.UserId))
            .Select(auth =>
            {
                var account = accountLookup[auth.UserId];
                return new FriendDto
                {
                    Id = account.Id,
                    Name = auth.Identifier,
                    FullName = account.FullName,
                    PhotoUrl = account.PhotoUrl,
                    IsOnline = false
                };
            })
            .ToList();

        return Ok(results);
    }

    // ─── DM conversations ─────────────────────────────────────────────────────

    /// <summary>
    /// Gets or creates a direct-message conversation between the caller and the target user.
    /// The conversation ID is deterministic (sorted user IDs) so calling this twice returns the same conversation.
    /// </summary>
    [Authorize]
    [HttpPost("conversations/dm")]
    public async Task<ActionResult<UserConversationDto>> StartDm([FromBody] StartDmRequest request)
    {
        if (string.IsNullOrWhiteSpace(request.TargetUserId))
            return BadRequest("TargetUserId is required.");

        var callerId = TellMe.UserId;
        if (string.IsNullOrWhiteSpace(callerId)) return Unauthorized();

        if (callerId == request.TargetUserId)
            return BadRequest("Cannot start a DM with yourself.");

        // Deterministic conversation ID — same regardless of who initiates
        var ids = new[] { callerId, request.TargetUserId };
        Array.Sort(ids, StringComparer.Ordinal);
        var conversationId = $"dm/{ids[0]}/{ids[1]}".ChecksumId();

        var existing = await _databaseContext.GetItemByIdAsync<Conversation>(conversationId);
        if (existing != null)
        {
            // Conversation already exists — return caller's UserConversation
            var callerUcId = $"{callerId}/{conversationId}".ChecksumId();
            var callerUc = await _databaseContext.GetItemByIdAsync<UserConversation>(callerUcId);
            if (callerUc != null)
                return Ok(ToUserConversationDto(callerUc, existing));
        }

        // Resolve usernames for titles
        var allAuth = await _databaseContext.GetItemsAsync<AuthModel>();
        var callerAuth = allAuth.FirstOrDefault(a => a.UserId == callerId && a.Type == AuthType.UsernamePassword);
        var targetAuth = allAuth.FirstOrDefault(a => a.UserId == request.TargetUserId && a.Type == AuthType.UsernamePassword);

        var callerName = callerAuth?.Identifier ?? callerId;
        var targetName = targetAuth?.Identifier ?? request.TargetUserId;

        // Create conversation
        var conversation = new Conversation { Id = conversationId };
        await _databaseContext.SaveItemAsync(conversation);

        // UserConversation for caller (title = target's username)
        var callerUserConversation = new UserConversation
        {
            UserId = callerId,
            ConversationId = conversationId,
            Title = targetName
        };
        await _databaseContext.SaveItemAsync(callerUserConversation);

        // UserConversation for target (title = caller's username)
        var targetUserConversation = new UserConversation
        {
            UserId = request.TargetUserId,
            ConversationId = conversationId,
            Title = callerName
        };
        await _databaseContext.SaveItemAsync(targetUserConversation);

        return Ok(ToUserConversationDto(callerUserConversation, conversation));
    }

    private static UserConversationDto ToUserConversationDto(UserConversation uc, Conversation c) => new()
    {
        ConversationId = uc.ConversationId,
        Title = uc.Title,
        LastMessagePreview = c.LastMessagePreview,
        UnreadCount = c.MessageCnt - uc.LastReadMessageOrder,
        LastReadMessageOrder = uc.LastReadMessageOrder,
        TotalMessages = c.MessageCnt,
        UpdatedAt = c.UpdatedAt,
        IsMuted = uc.IsMuted,
        IsPinned = uc.IsPinned,
        IsArchived = uc.IsArchived,
        IsGroup = uc.IsGroup,
        GroupId = uc.GroupId
    };

    // ─── Conversations ────────────────────────────────────────────────────────

    /// <summary>
    /// Returns the caller's conversations sorted by most recently active first.
    /// UnreadCount = Conversation.MessageCnt - UserConversation.LastReadMessageOrder
    /// </summary>
    //[Authorize]
    [HttpGet("conversations")]
    public async Task<ActionResult<List<UserConversationDto>>> GetConversations()
    {
        var userId = TellMe.UserId;
        if (string.IsNullOrWhiteSpace(userId)) return Unauthorized();

        var allUserConversations = await _databaseContext.GetItemsAsync<UserConversation>();
        var userConversations = allUserConversations
            .Where(uc => uc.UserId == userId && !uc.IsDeleted)
            .ToList();

        if (userConversations.Count == 0) return Ok(new List<UserConversationDto>());

        var allConversations = await _databaseContext.GetItemsAsync<Conversation>();
        var conversationLookup = allConversations.ToDictionary(c => c.Id);

        var result = userConversations
            .Select(uc =>
            {
                conversationLookup.TryGetValue(uc.ConversationId, out var conversation);
                return new UserConversationDto
                {
                    ConversationId = uc.ConversationId,
                    Title = uc.Title,
                    LastMessagePreview = conversation?.LastMessagePreview,
                    UnreadCount = (conversation?.MessageCnt ?? 0) - uc.LastReadMessageOrder,
                    LastReadMessageOrder = uc.LastReadMessageOrder,
                    TotalMessages = conversation?.MessageCnt ?? 0,
                    UpdatedAt = conversation?.UpdatedAt ?? DateTime.MinValue,
                    IsMuted = uc.IsMuted,
                    IsPinned = uc.IsPinned,
                    IsArchived = uc.IsArchived,
                    IsGroup = uc.IsGroup,
                    GroupId = uc.GroupId
                };
            })
            .OrderByDescending(uc => uc.UpdatedAt)
            .ToList();

        return Ok(result);
    }

    // ─── Groups ───────────────────────────────────────────────────────────────

    // ─── Location ─────────────────────────────────────────────────────────────

    /// <summary>Updates the caller's current location.</summary>
    [Authorize]
    [HttpPut("location")]
    public async Task<IActionResult> UpdateLocation([FromBody] UpdateLocationRequest request)
    {
        var userId = TellMe.UserId;
        if (string.IsNullOrWhiteSpace(userId)) return Unauthorized();

        var location = new UserLocation
        {
            Id = userId,
            Latitude = request.Latitude,
            Longitude = request.Longitude,
            Accuracy = request.Accuracy,
            LastUpdated = DateTime.UtcNow
        };

        await _databaseContext.SaveItemAsync(location);
        return Ok();
    }

    // ─── Groups ───────────────────────────────────────────────────────────────

    /// <summary>Returns all groups the caller belongs to, including member locations.</summary>
    [Authorize]
    [HttpGet("groups")]
    public async Task<ActionResult<List<GroupDto>>> GetGroups()
    {
        var userId = TellMe.UserId;
        if (string.IsNullOrWhiteSpace(userId)) return Unauthorized();

        var groupModels = await _databaseContext.GetItemsAsync<GroupModel>();
        var myGroups = groupModels
            .Where(g => g.Members.Any(m => m.UserId == userId))
            .ToList();

        if (myGroups.Count == 0) return Ok(new List<GroupDto>());

        var memberIds = myGroups.SelectMany(g => g.Members.Select(m => m.UserId)).Distinct();
        var locationMap = await GetLocationMapAsync(memberIds);
        var nameMap = await GetNameMapAsync(memberIds);

        return Ok(myGroups.Select(g => ToGroupDto(g, locationMap, nameMap)).ToList());
    }

    /// <summary>Returns a single group by ID, including member locations.</summary>
    [Authorize]
    [HttpGet("groups/{id}")]
    public async Task<ActionResult<GroupDto>> GetGroup(string id)
    {
        var group = await _databaseContext.GetItemByIdAsync<GroupModel>(id);
        if (group is null) return NotFound($"Group '{id}' not found.");

        var memberIds = group.Members.Select(m => m.UserId);
        var locationMap = await GetLocationMapAsync(memberIds);
        var nameMap = await GetNameMapAsync(memberIds);

        return Ok(ToGroupDto(group, locationMap, nameMap));
    }

    /// <summary>Creates a new group. Caller is automatically assigned the Admin role.</summary>
    [Authorize]
    [HttpPost("groups")]
    public async Task<ActionResult<GroupDto>> CreateGroup([FromBody] CreateGroupRequest request)
    {
        if (string.IsNullOrWhiteSpace(request.Name))
            return BadRequest("Group name is required.");

        var userId = TellMe.UserId;
        if (string.IsNullOrWhiteSpace(userId)) return Unauthorized();

        var members = new List<GroupMember>
        {
            new() { UserId = userId, Role = GroupMemberRole.Admin }
        };

        if (request.MemberUserIds != null)
        {
            foreach (var uid in request.MemberUserIds)
            {
                if (!members.Any(m => m.UserId == uid))
                    members.Add(new GroupMember { UserId = uid, Role = GroupMemberRole.Member });
            }
        }

        var group = new GroupModel
        {
            Id = Guid.NewGuid().ToString("N"),
            GroupName = request.Name,
            Members = members,
            CreatedBy = userId
        };

        await _databaseContext.SaveItemAsync(group);

        // Create a Conversation + UserConversation for every member so the
        // group appears in each member's conversation list.
        var conversation = new Conversation { Id = group.Id };
        await _databaseContext.SaveItemAsync(conversation);

        foreach (var member in members)
        {
            var uc = new UserConversation
            {
                UserId = member.UserId,
                ConversationId = group.Id,
                Title = request.Name,
                IsGroup = true,
                GroupId = group.Id
            };
            await _databaseContext.SaveItemAsync(uc);
        }

        const string createdMsg = "You created this group.";
        conversation.MessageCnt = 1;
        conversation.LastMessagePreview = createdMsg;
        conversation.UpdatedAt = DateTime.UtcNow;
        await _databaseContext.SaveItemAsync(conversation);

        await _databaseContext.SaveItemAsync(new MessageModel
        {
            ConversationId = conversation.Id,
            SenderId = "system",
            Type = MessageType.Text,
            Order = 1,
            TextContent = createdMsg
        });

        var createNameMap = await GetNameMapAsync(group.Members.Select(m => m.UserId));
        return Ok(ToGroupDto(group, nameMap: createNameMap));
    }

    // ─── Member management ────────────────────────────────────────────────────

    private static bool IsAdmin(GroupModel group, string? userId) =>
        !string.IsNullOrWhiteSpace(userId) &&
        group.Members.Any(m => m.UserId == userId && m.Role == GroupMemberRole.Admin);

    /// <summary>Returns the full member list for a group.</summary>
    [Authorize]
    [HttpGet("groups/{id}/members")]
    public async Task<ActionResult<List<GroupMemberDto>>> GetGroupMembers(string id)
    {
        var group = await _databaseContext.GetItemByIdAsync<GroupModel>(id);
        if (group is null) return NotFound($"Group '{id}' not found.");

        var memberNameMap = await GetNameMapAsync(group.Members.Select(m => m.UserId));
        return Ok(group.Members.Select(m => new GroupMemberDto
        {
            UserId = m.UserId,
            Name = memberNameMap.GetValueOrDefault(m.UserId),
            Role = m.Role
        }).ToList());
    }

    /// <summary>Bulk-adds members to a group. Skips duplicates. Caller must already
    /// be a member; new members always join as Member regardless of what the
    /// request asks for — role is only ever raised afterward via UpdateMemberRole.</summary>
    [Authorize]
    [HttpPost("groups/{id}/members")]
    public async Task<ActionResult<GroupDto>> BulkAddMembers(
        string id,
        [FromBody] BulkAddMembersRequest request)
    {
        if (request.MemberUserIds.Count == 0)
            return BadRequest("At least one user ID is required.");

        var group = await _databaseContext.GetItemByIdAsync<GroupModel>(id);
        if (group is null) return NotFound($"Group '{id}' not found.");

        var callerId = TellMe.UserId;
        if (string.IsNullOrWhiteSpace(callerId)) return Unauthorized();
        if (!group.Members.Any(m => m.UserId == callerId))
            return Forbid();

        var newUserIds = new List<string>();
        foreach (var uid in request.MemberUserIds)
        {
            if (!group.Members.Any(m => m.UserId == uid))
            {
                group.Members.Add(new GroupMember { UserId = uid, Role = GroupMemberRole.Member });
                newUserIds.Add(uid);
            }
        }

        await _databaseContext.SaveItemAsync(group);

        // Ensure new members get a UserConversation so the group shows in their list.
        foreach (var uid in newUserIds)
        {
            var uc = new UserConversation
            {
                UserId = uid,
                ConversationId = group.Id,
                Title = group.GroupName ?? string.Empty,
                IsGroup = true,
                GroupId = group.Id
            };
            await _databaseContext.SaveItemAsync(uc);
        }

        if (newUserIds.Count > 0)
        {
            var allAuth = await _databaseContext.GetItemsAsync<AuthModel>();
            var names = newUserIds
                .Select(uid => allAuth.FirstOrDefault(a =>
                    a.UserId == uid && a.Type == AuthType.UsernamePassword)?.Identifier ?? uid)
                .ToList();

            var preview = names.Count switch
            {
                1 => $"{names[0]} added.",
                2 => $"{names[0]} and {names[1]} added.",
                _ => $"{names[0]}, {names[1]} and {names.Count - 2} others added."
            };

            var conv = await _databaseContext.GetItemByIdAsync<Conversation>(group.Id);
            if (conv != null)
            {
                conv.MessageCnt++;
                conv.LastMessagePreview = preview;
                conv.UpdatedAt = DateTime.UtcNow;
                await _databaseContext.SaveItemAsync(conv);

                await _databaseContext.SaveItemAsync(new MessageModel
                {
                    ConversationId = conv.Id,
                    SenderId = "system",
                    Type = MessageType.Text,
                    Order = conv.MessageCnt,
                    TextContent = preview
                });
            }
        }

        var bulkNameMap = await GetNameMapAsync(group.Members.Select(m => m.UserId));
        return Ok(ToGroupDto(group, nameMap: bulkNameMap));
    }

    /// <summary>Updates the role of a single member. Admin-only; an admin can't
    /// change their own role, and the last remaining admin can't be demoted —
    /// a group must always keep at least one.</summary>
    [Authorize]
    [HttpPut("groups/{id}/members/{userId}")]
    public async Task<ActionResult<GroupMemberDto>> UpdateMemberRole(
        string id,
        string userId,
        [FromBody] UpdateMemberRoleRequest request)
    {
        var group = await _databaseContext.GetItemByIdAsync<GroupModel>(id);
        if (group is null) return NotFound($"Group '{id}' not found.");

        var callerId = TellMe.UserId;
        if (!IsAdmin(group, callerId)) return Forbid();
        if (userId == callerId) return BadRequest("You can't change your own role.");

        var member = group.Members.FirstOrDefault(m => m.UserId == userId);
        if (member is null) return NotFound($"User '{userId}' is not a member of this group.");

        if (member.Role == GroupMemberRole.Admin && request.Role != GroupMemberRole.Admin &&
            group.Members.Count(m => m.Role == GroupMemberRole.Admin) <= 1)
            return BadRequest("A group must have at least one admin.");

        member.Role = request.Role;
        await _databaseContext.SaveItemAsync(group);

        var roleNameMap = await GetNameMapAsync(new[] { member.UserId });
        return Ok(new GroupMemberDto
        {
            UserId = member.UserId,
            Name = roleNameMap.GetValueOrDefault(member.UserId),
            Role = member.Role
        });
    }

    /// <summary>Removes a member from a group. Admin-only; an admin can't remove
    /// themselves, and the last remaining admin can't be removed.</summary>
    [Authorize]
    [HttpDelete("groups/{id}/members/{userId}")]
    public async Task<IActionResult> RemoveMember(string id, string userId)
    {
        var group = await _databaseContext.GetItemByIdAsync<GroupModel>(id);
        if (group is null) return NotFound($"Group '{id}' not found.");

        var callerId = TellMe.UserId;
        if (!IsAdmin(group, callerId)) return Forbid();
        if (userId == callerId) return BadRequest("You can't remove yourself.");

        var target = group.Members.FirstOrDefault(m => m.UserId == userId);
        if (target is null) return NotFound($"User '{userId}' is not a member of this group.");

        if (target.Role == GroupMemberRole.Admin &&
            group.Members.Count(m => m.Role == GroupMemberRole.Admin) <= 1)
            return BadRequest("A group must have at least one admin.");

        group.Members.Remove(target);
        await _databaseContext.SaveItemAsync(group);
        return Ok();
    }
}
