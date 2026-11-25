using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.AspNetCore.RateLimiting;
using Microsoft.AspNetCore.SignalR;
using TrackMate.Api.Extensions;
using TrackMate.Api.Hubs;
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
    private readonly IHubContext<ChatHub> _hubContext;

    public SocialController(IDatabaseContext databaseContext, IHubContext<ChatHub> hubContext)
    {
        _databaseContext = databaseContext;
        _hubContext = hubContext;
    }

    // ─── Helpers ──────────────────────────────────────────────────────────────

    private static GroupDto ToGroupDto(GroupModel g,
        Dictionary<string, UserLocation>? locationMap = null,
        Dictionary<string, string>? nameMap = null,
        Dictionary<string, string?>? photoMap = null) => new()
    {
        Id = g.Id,
        Name = g.GroupName ?? string.Empty,
        Members = g.Members.Select(m =>
        {
            var groupMemberDto = new GroupMemberDto
            {
                UserId = m.UserId,
                Name = nameMap?.GetValueOrDefault(m.UserId),
                PhotoUrl = photoMap?.GetValueOrDefault(m.UserId),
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
        var ids = userIds.Distinct().ToList();
        var locations = await _databaseContext.FindAsync<UserLocation>(l => ids.Contains(l.Id));
        return locations.ToDictionary(l => l.Id);
    }

    private async Task<Dictionary<string, string>> GetNameMapAsync(IEnumerable<string> userIds)
    {
        var ids = userIds.Distinct().ToList();
        var accounts = await _databaseContext.FindAsync<AccountModel>(a => ids.Contains(a.Id));
        var auths = await _databaseContext.FindAsync<AuthModel>(
            a => ids.Contains(a.UserId) && a.Type == AuthType.UsernamePassword);

        return ids.ToDictionary(
            id => id,
            id => accounts.FirstOrDefault(a => a.Id == id)?.FullName?.Trim() is { Length: > 0 } fn
                  ? fn
                  : auths.FirstOrDefault(a => a.UserId == id && a.Type == AuthType.UsernamePassword)?.Identifier
                    ?? id);
    }

    private async Task<Dictionary<string, string?>> GetPhotoMapAsync(IEnumerable<string> userIds)
    {
        var ids = userIds.Distinct().ToList();
        var accounts = await _databaseContext.FindAsync<AccountModel>(a => ids.Contains(a.Id));
        return ids.ToDictionary(
            id => id,
            id => accounts.FirstOrDefault(a => a.Id == id)?.PhotoUrl is { Length: > 0 } photoUrl
                  ? photoUrl
                  : null);
    }

    // ─── Own profile ────────────────────────────────────────────────────────────

    /// <summary>Returns the caller's own account (name + photo).</summary>
    [Authorize]
    [HttpGet("me")]
    public async Task<ActionResult<FriendDto>> GetMe()
    {
        var callerId = TellMe.UserId;
        if (string.IsNullOrWhiteSpace(callerId)) return Unauthorized();

        var account = await _databaseContext.GetItemByIdAsync<AccountModel>(callerId);
        if (account is null) return NotFound();

        return Ok(new FriendDto
        {
            Id = account.Id,
            Name = account.FullName,
            FullName = account.FullName,
            PhotoUrl = string.IsNullOrEmpty(account.PhotoUrl) ? null : account.PhotoUrl,
            IsOnline = true
        });
    }

    // ─── User search ──────────────────────────────────────────────────────────

    /// <summary>
    /// Searches users by display name (AccountModel.FullName), falling back to the
    /// username for legacy UsernamePassword accounts. Excludes the caller.
    /// </summary>
    [Authorize]
    [HttpGet("users/search")]
    public async Task<ActionResult<List<FriendDto>>> SearchUsers([FromQuery] string q)
    {
        if (string.IsNullOrWhiteSpace(q)) return Ok(new List<FriendDto>());

        var callerId = TellMe.UserId;

        var allAccounts = await _databaseContext.GetItemsAsync<AccountModel>();
        var allAuth = await _databaseContext.GetItemsAsync<AuthModel>();

        var results = new List<FriendDto>();
        foreach (var account in allAccounts.Where(a => a.Id != callerId))
        {
            var usernameAuth = allAuth.FirstOrDefault(a =>
                a.UserId == account.Id && a.Type == AuthType.UsernamePassword);
            var displayName = account.FullName?.Trim() is { Length: > 0 } fn
                ? fn
                : usernameAuth?.Identifier ?? account.Id;

            var matches = displayName.Contains(q, StringComparison.OrdinalIgnoreCase) ||
                (usernameAuth != null && usernameAuth.Identifier.Contains(q, StringComparison.OrdinalIgnoreCase));
            if (!matches) continue;

            results.Add(new FriendDto
            {
                Id = account.Id,
                Name = usernameAuth?.Identifier ?? displayName,
                FullName = account.FullName,
                PhotoUrl = account.PhotoUrl,
                IsOnline = false
            });
        }

        return Ok(results);
    }

    // ─── Nearby users ───────────────────────────────────────────────────────────

    private const double EarthRadiusMeters = 6371000;
    private const double MaxNearbyRadiusMeters = 50_000;

    private static double HaversineMeters(double lat1, double lon1, double lat2, double lon2)
    {
        double ToRad(double deg) => deg * Math.PI / 180;
        var dLat = ToRad(lat2 - lat1);
        var dLon = ToRad(lon2 - lon1);
        var a = Math.Sin(dLat / 2) * Math.Sin(dLat / 2) +
                Math.Cos(ToRad(lat1)) * Math.Cos(ToRad(lat2)) *
                Math.Sin(dLon / 2) * Math.Sin(dLon / 2);
        var c = 2 * Math.Atan2(Math.Sqrt(a), Math.Sqrt(1 - a));
        return EarthRadiusMeters * c;
    }

    /// <summary>
    /// Fresh locations (other than the caller's) inside the lat/lon bounding box of the
    /// <see cref="MaxNearbyRadiusMeters"/> circle around <paramref name="center"/>, filtered
    /// server-side. The box is a superset of the circle; the caller still applies the exact
    /// haversine cut. Near the poles or across the antimeridian the longitude bound is
    /// dropped (latitude and freshness still filter), which only widens the candidate set.
    /// </summary>
    private async Task<List<UserLocation>> FindFreshLocationsInBoxAsync(
        string callerId, UserLocation center, DateTime staleBefore)
    {
        var angularRadius = MaxNearbyRadiusMeters / EarthRadiusMeters;
        var latDelta = angularRadius * 180 / Math.PI;
        var minLat = center.Latitude - latDelta;
        var maxLat = center.Latitude + latDelta;

        // Exact max longitude extent of a spherical cap: asin(sin(r) / cos(lat)).
        var lonRatio = Math.Sin(angularRadius) / Math.Cos(center.Latitude * Math.PI / 180);
        if (lonRatio < 1)
        {
            var lonDelta = Math.Asin(lonRatio) * 180 / Math.PI;
            var minLon = center.Longitude - lonDelta;
            var maxLon = center.Longitude + lonDelta;
            if (minLon >= -180 && maxLon <= 180)
            {
                return await _databaseContext.FindAsync<UserLocation>(l =>
                    l.Id != callerId && l.LastUpdated >= staleBefore &&
                    l.Latitude >= minLat && l.Latitude <= maxLat &&
                    l.Longitude >= minLon && l.Longitude <= maxLon);
            }
        }

        return await _databaseContext.FindAsync<UserLocation>(l =>
            l.Id != callerId && l.LastUpdated >= staleBefore &&
            l.Latitude >= minLat && l.Latitude <= maxLat);
    }

    /// <summary>
    /// Returns up to the 10 closest users to the caller by straight-line distance,
    /// excluding the caller, anyone farther than 50km, and any location not
    /// updated in the last 15 minutes. Empty if the caller has no location on
    /// file yet, or no one else is within range.
    /// </summary>
    [Authorize]
    [HttpGet("users/nearby")]
    public async Task<ActionResult<List<NearbyUserDto>>> GetNearbyUsers()
    {
        var callerId = TellMe.UserId;
        if (string.IsNullOrWhiteSpace(callerId)) return Unauthorized();

        var callerLocation = await _databaseContext.GetItemByIdAsync<UserLocation>(callerId);
        if (callerLocation is null) return Ok(new List<NearbyUserDto>());

        var staleBefore = DateTime.UtcNow - TimeSpan.FromMinutes(15);
        var candidates = await FindFreshLocationsInBoxAsync(callerId, callerLocation, staleBefore);
        var closest = candidates
            .Select(l => new
            {
                l.Id,
                DistanceMeters = HaversineMeters(
                    callerLocation.Latitude, callerLocation.Longitude,
                    l.Latitude, l.Longitude)
            })
            .Where(l => l.DistanceMeters <= MaxNearbyRadiusMeters)
            .OrderBy(l => l.DistanceMeters)
            .Take(10)
            .ToList();

        if (closest.Count == 0) return Ok(new List<NearbyUserDto>());

        var nearbyIds = closest.Select(l => l.Id);
        var nameMap = await GetNameMapAsync(nearbyIds);
        var photoMap = await GetPhotoMapAsync(nearbyIds);

        var nearbyIdList = nearbyIds.ToList();
        var accounts = await _databaseContext.FindAsync<AccountModel>(a => nearbyIdList.Contains(a.Id));
        var fullNameMap = accounts.ToDictionary(a => a.Id, a => a.FullName);

        var result = closest.Select(l => new NearbyUserDto
        {
            Id = l.Id,
            Name = nameMap.GetValueOrDefault(l.Id, l.Id),
            FullName = fullNameMap.GetValueOrDefault(l.Id),
            PhotoUrl = photoMap.GetValueOrDefault(l.Id),
            DistanceMeters = l.DistanceMeters
        }).ToList();

        return Ok(result);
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

        var targetAccount = await _databaseContext.GetItemByIdAsync<AccountModel>(request.TargetUserId);
        var targetPhotoUrl = string.IsNullOrEmpty(targetAccount?.PhotoUrl) ? null : targetAccount.PhotoUrl;

        var existing = await _databaseContext.GetItemByIdAsync<Conversation>(conversationId);
        if (existing != null)
        {
            // Conversation already exists — return caller's UserConversation
            var callerUcId = $"{callerId}/{conversationId}".ChecksumId();
            var callerUc = await _databaseContext.GetItemByIdAsync<UserConversation>(callerUcId);
            if (callerUc != null)
            {
                var existingTargetUcId = $"{request.TargetUserId}/{conversationId}".ChecksumId();
                var existingTargetUc = await _databaseContext.GetItemByIdAsync<UserConversation>(existingTargetUcId);
                return Ok(ToUserConversationDto(callerUc, existing, targetPhotoUrl, existingTargetUc?.LastReadMessageOrder ?? 0));
            }
        }

        // Resolve display names for titles
        var dmNameMap = await GetNameMapAsync(new[] { callerId, request.TargetUserId });
        var callerName = dmNameMap.GetValueOrDefault(callerId, callerId);
        var targetName = dmNameMap.GetValueOrDefault(request.TargetUserId, request.TargetUserId);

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

        return Ok(ToUserConversationDto(callerUserConversation, conversation, targetPhotoUrl, targetUserConversation.LastReadMessageOrder));
    }

    private static UserConversationDto ToUserConversationDto(UserConversation uc, Conversation c, string? photoUrl = null, int? peerLastReadMessageOrder = null) => new()
    {
        ConversationId = uc.ConversationId,
        Title = uc.Title,
        PhotoUrl = photoUrl,
        LastMessagePreview = c.LastMessagePreview,
        UnreadCount = c.MessageCnt - uc.LastReadMessageOrder,
        LastReadMessageOrder = uc.LastReadMessageOrder,
        TotalMessages = c.MessageCnt,
        UpdatedAt = c.UpdatedAt,
        IsMuted = uc.IsMuted,
        IsPinned = uc.IsPinned,
        IsArchived = uc.IsArchived,
        IsGroup = uc.IsGroup,
        GroupId = uc.GroupId,
        PeerLastReadMessageOrder = uc.IsGroup ? null : peerLastReadMessageOrder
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

        var userConversations = await _databaseContext.FindAsync<UserConversation>(
            uc => uc.UserId == userId && !uc.IsDeleted);

        if (userConversations.Count == 0) return Ok(new List<UserConversationDto>());

        var conversationIds = userConversations.Select(uc => uc.ConversationId).Distinct().ToList();
        var conversations = await _databaseContext.FindAsync<Conversation>(c => conversationIds.Contains(c.Id));
        var conversationLookup = conversations.ToDictionary(c => c.Id);

        // For DMs, the peer is the other UserConversation row sharing the same ConversationId.
        var dmConversationIds = userConversations
            .Where(uc => !uc.IsGroup)
            .Select(uc => uc.ConversationId)
            .Distinct()
            .ToList();
        var peerUcs = dmConversationIds.Count == 0
            ? new List<UserConversation>()
            : await _databaseContext.FindAsync<UserConversation>(
                o => dmConversationIds.Contains(o.ConversationId) && o.UserId != userId);
        var peerUcByConversationId = userConversations
            .Where(uc => !uc.IsGroup)
            .ToDictionary(
                uc => uc.ConversationId,
                uc => peerUcs.FirstOrDefault(o => o.ConversationId == uc.ConversationId));
        var peerIds = peerUcByConversationId.Values.Where(v => v != null).Select(v => v!.UserId).Distinct();
        var photoMap = await GetPhotoMapAsync(peerIds);
        var locationMap = await GetLocationMapAsync(peerIds);

        var result = userConversations
            .Select(uc =>
            {
                conversationLookup.TryGetValue(uc.ConversationId, out var conversation);
                string? photoUrl = null;
                DateTime? peerLastLocationAt = null;
                int? peerLastReadMessageOrder = null;
                if (peerUcByConversationId.TryGetValue(uc.ConversationId, out var peerUc) && peerUc != null)
                {
                    photoUrl = photoMap.GetValueOrDefault(peerUc.UserId);
                    peerLastLocationAt = locationMap.TryGetValue(peerUc.UserId, out var loc) ? loc.LastUpdated : null;
                    peerLastReadMessageOrder = peerUc.LastReadMessageOrder;
                }
                return new UserConversationDto
                {
                    ConversationId = uc.ConversationId,
                    Title = uc.Title,
                    PhotoUrl = photoUrl,
                    LastMessagePreview = conversation?.LastMessagePreview,
                    UnreadCount = (conversation?.MessageCnt ?? 0) - uc.LastReadMessageOrder,
                    LastReadMessageOrder = uc.LastReadMessageOrder,
                    TotalMessages = conversation?.MessageCnt ?? 0,
                    UpdatedAt = conversation?.UpdatedAt ?? DateTime.MinValue,
                    IsMuted = uc.IsMuted,
                    IsPinned = uc.IsPinned,
                    IsArchived = uc.IsArchived,
                    IsGroup = uc.IsGroup,
                    GroupId = uc.GroupId,
                    PeerLastLocationAt = peerLastLocationAt,
                    PeerLastReadMessageOrder = uc.IsGroup ? null : peerLastReadMessageOrder
                };
            })
            .OrderByDescending(uc => uc.UpdatedAt)
            .ToList();

        return Ok(result);
    }

    /// <summary>
    /// Returns the caller's and the DM peer's live locations, shaped as a
    /// 2-entry member list so the client can reuse its group-map rendering.
    /// </summary>
    [Authorize]
    [HttpGet("conversations/{conversationId}/location")]
    public async Task<ActionResult<List<GroupMemberDto>>> GetDmLocation(string conversationId)
    {
        var callerId = TellMe.UserId;
        if (string.IsNullOrWhiteSpace(callerId)) return Unauthorized();

        var callerUcId = $"{callerId}/{conversationId}".ChecksumId();
        var callerUc = await _databaseContext.GetItemByIdAsync<UserConversation>(callerUcId);
        if (callerUc is null || callerUc.IsGroup) return NotFound();

        var peerUcs = await _databaseContext.FindAsync<UserConversation>(
            uc => uc.ConversationId == conversationId && uc.UserId != callerId);
        var peerUc = peerUcs.FirstOrDefault();
        if (peerUc is null) return NotFound();

        var userIds = new[] { callerId, peerUc.UserId };
        var locationMap = await GetLocationMapAsync(userIds);
        var nameMap = await GetNameMapAsync(userIds);
        var photoMap = await GetPhotoMapAsync(userIds);

        var result = userIds.Select(id =>
        {
            var dto = new GroupMemberDto
            {
                UserId = id,
                Name = nameMap.GetValueOrDefault(id),
                PhotoUrl = photoMap.GetValueOrDefault(id),
                Role = GroupMemberRole.Member
            };
            if (locationMap.TryGetValue(id, out var loc))
            {
                dto.Location = new LocationDto
                {
                    Latitude = loc.Latitude,
                    Longitude = loc.Longitude,
                    Accuracy = loc.Accuracy,
                    UpdatedAt = loc.LastUpdated
                };
            }
            return dto;
        }).ToList();

        return Ok(result);
    }

    // ─── Groups ───────────────────────────────────────────────────────────────

    // ─── Location ─────────────────────────────────────────────────────────────

    /// <summary>Updates the caller's current location.</summary>
    [Authorize]
    [HttpPut("location")]
    [EnableRateLimiting(RateLimitPolicies.Location)]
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

        var myGroups = await _databaseContext.FindAsync<GroupModel>(
            g => g.Members.Any(m => m.UserId == userId));

        if (myGroups.Count == 0) return Ok(new List<GroupDto>());

        var memberIds = myGroups.SelectMany(g => g.Members.Select(m => m.UserId)).Distinct();
        var locationMap = await GetLocationMapAsync(memberIds);
        var nameMap = await GetNameMapAsync(memberIds);
        var photoMap = await GetPhotoMapAsync(memberIds);

        return Ok(myGroups.Select(g => ToGroupDto(g, locationMap, nameMap, photoMap)).ToList());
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
        var photoMap = await GetPhotoMapAsync(memberIds);

        return Ok(ToGroupDto(group, locationMap, nameMap, photoMap));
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

        var createdSystemMessage = new MessageModel
        {
            ConversationId = conversation.Id,
            SenderId = "system",
            Type = MessageType.Text,
            Order = 1,
            TextContent = createdMsg
        };
        await _databaseContext.SaveItemAsync(createdSystemMessage);

        await _hubContext.Clients.Groups(group.Members.Select(m => m.UserId).ToList())
            .SendAsync("NewMessage", new MessageDto
            {
                Id = createdSystemMessage.Id,
                ConversationId = createdSystemMessage.ConversationId,
                SenderId = createdSystemMessage.SenderId,
                SenderName = createdSystemMessage.SenderId,
                Order = createdSystemMessage.Order,
                Text = createdSystemMessage.TextContent,
                SentAt = createdSystemMessage.SentAt
            });

        // Without this the creator would see their own "You created this group." system
        // message as unread (UnreadCount = MessageCnt(1) - LastReadMessageOrder(0) = 1).
        var creatorUcId = $"{userId}/{group.Id}".ChecksumId();
        await _databaseContext.SetFieldAsync<UserConversation, int>(creatorUcId, uc => uc.LastReadMessageOrder, 1);

        var createNameMap = await GetNameMapAsync(group.Members.Select(m => m.UserId));
        var createPhotoMap = await GetPhotoMapAsync(group.Members.Select(m => m.UserId));
        return Ok(ToGroupDto(group, nameMap: createNameMap, photoMap: createPhotoMap));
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
        var memberPhotoMap = await GetPhotoMapAsync(group.Members.Select(m => m.UserId));
        return Ok(group.Members.Select(m => new GroupMemberDto
        {
            UserId = m.UserId,
            Name = memberNameMap.GetValueOrDefault(m.UserId),
            PhotoUrl = memberPhotoMap.GetValueOrDefault(m.UserId),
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
            var addedNameMap = await GetNameMapAsync(newUserIds);
            var names = newUserIds
                .Select(uid => addedNameMap.GetValueOrDefault(uid, uid))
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
                // Atomic $inc, same reasoning as ChatController.SendMessage — a concurrent text
                // message landing at the same time must not collide on Order/deterministic ID.
                var order = await _databaseContext.IncrementAsync<Conversation>(group.Id, c => c.MessageCnt);
                await _databaseContext.SetFieldAsync<Conversation, string?>(group.Id, c => c.LastMessagePreview, preview);
                await _databaseContext.SetFieldAsync<Conversation, DateTime>(group.Id, c => c.UpdatedAt, DateTime.UtcNow);

                var addedSystemMessage = new MessageModel
                {
                    ConversationId = conv.Id,
                    SenderId = "system",
                    Type = MessageType.Text,
                    Order = order,
                    TextContent = preview
                };
                await _databaseContext.SaveItemAsync(addedSystemMessage);

                await _hubContext.Clients.Groups(group.Members.Select(m => m.UserId).ToList())
                    .SendAsync("NewMessage", new MessageDto
                    {
                        Id = addedSystemMessage.Id,
                        ConversationId = addedSystemMessage.ConversationId,
                        SenderId = addedSystemMessage.SenderId,
                        SenderName = addedSystemMessage.SenderId,
                        Order = addedSystemMessage.Order,
                        Text = addedSystemMessage.TextContent,
                        SentAt = addedSystemMessage.SentAt
                    });

                // Without this the caller (who triggered this system message by adding
                // members) would see their own group's new message as unread.
                var callerUcId = $"{callerId}/{group.Id}".ChecksumId();
                await _databaseContext.SetFieldAsync<UserConversation, int>(callerUcId, uc => uc.LastReadMessageOrder, order);
            }
        }

        var bulkNameMap = await GetNameMapAsync(group.Members.Select(m => m.UserId));
        var bulkPhotoMap = await GetPhotoMapAsync(group.Members.Select(m => m.UserId));
        return Ok(ToGroupDto(group, nameMap: bulkNameMap, photoMap: bulkPhotoMap));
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
        var rolePhotoMap = await GetPhotoMapAsync(new[] { member.UserId });
        return Ok(new GroupMemberDto
        {
            UserId = member.UserId,
            Name = roleNameMap.GetValueOrDefault(member.UserId),
            PhotoUrl = rolePhotoMap.GetValueOrDefault(member.UserId),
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
