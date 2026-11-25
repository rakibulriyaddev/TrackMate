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
public class ChatController : ControllerBase
{
    private const int PreviewLength = 100;
    private const int MaxMentions = 50;
    private const int MaxEmojiLength = 16;
    private const string DeletedPreview = "Message deleted";

    private readonly IDatabaseContext _databaseContext;
    private readonly IHubContext<ChatHub> _hubContext;
    private readonly IPushNotificationService _pushNotificationService;

    public ChatController(
        IDatabaseContext databaseContext,
        IHubContext<ChatHub> hubContext,
        IPushNotificationService pushNotificationService)
    {
        _databaseContext = databaseContext;
        _hubContext = hubContext;
        _pushNotificationService = pushNotificationService;
    }

    // ─── Reads ──────────────────────────────────────────────────────────────────

    /// <summary>
    /// Returns a page of main-stream messages for a conversation, newest-first cursor pagination.
    /// Pass <paramref name="beforeOrder"/> (the previous page's NextCursor) to fetch
    /// the next older page. Response messages are ascending (oldest first). Thread replies are
    /// excluded (see <see cref="GetThread"/>); deleted messages are included as placeholders.
    /// </summary>
    [Authorize]
    [HttpGet("{conversationId}/messages")]
    public async Task<ActionResult<MessagesPageDto>> GetMessages(
        string conversationId,
        [FromQuery] int? beforeOrder,
        [FromQuery] int limit = 30)
    {
        if (string.IsNullOrWhiteSpace(conversationId))
            return BadRequest("ConversationId is required.");

        var callerId = TellMe.UserId;
        if (string.IsNullOrWhiteSpace(callerId))
            return Unauthorized();

        var callerUc = await GetMembershipAsync(conversationId, callerId);
        if (callerUc == null)
            return NotFound("Conversation not found.");

        limit = ClampLimit(limit);

        var page = await _databaseContext.GetItemsAsync<MessageModel>(
            m => m.ConversationId == conversationId
                && m.ThreadRootId == null
                && (beforeOrder == null || m.Order < beforeOrder),
            m => m.Order,
            sortDescending: true,
            limit: limit + 1);

        var hasMore = page.Count > limit;
        if (hasMore) page = page.Take(limit).ToList();
        page.Reverse(); // ascending (oldest first) for display

        var nameMap = await GetNameMapAsync(page.Select(m => m.SenderId));
        var messages = page.Select(m => ToMessageDto(m, nameMap)).ToList();

        await AckFetchedAsDeliveredAsync(page, callerId);

        int? peerLastReadMessageOrder = null;
        if (!callerUc.IsGroup)
        {
            var peerUcs = await _databaseContext.FindAsync<UserConversation>(
                uc => uc.ConversationId == conversationId && uc.UserId != callerId);
            var peerUc = peerUcs.FirstOrDefault();
            peerLastReadMessageOrder = peerUc?.LastReadMessageOrder;
        }

        return Ok(new MessagesPageDto
        {
            Messages = messages,
            HasMore = hasMore,
            NextCursor = messages.Count > 0 ? messages[0].Order : null,
            PeerLastReadMessageOrder = peerLastReadMessageOrder
        });
    }

    /// <summary>
    /// Returns a thread: its root message plus a page of replies (ascending), with the same
    /// <paramref name="beforeOrder"/> cursor pagination as <see cref="GetMessages"/>.
    /// </summary>
    [Authorize]
    [HttpGet("{conversationId}/threads/{rootId}")]
    public async Task<ActionResult<ThreadPageDto>> GetThread(
        string conversationId,
        string rootId,
        [FromQuery] int? beforeOrder,
        [FromQuery] int limit = 30)
    {
        var callerId = TellMe.UserId;
        if (string.IsNullOrWhiteSpace(callerId))
            return Unauthorized();

        if (await GetMembershipAsync(conversationId, callerId) == null)
            return NotFound("Conversation not found.");

        var root = await _databaseContext.GetItemByIdAsync<MessageModel>(rootId);
        if (root == null || root.ConversationId != conversationId || root.ThreadRootId != null)
            return NotFound("Thread not found.");

        limit = ClampLimit(limit);

        var page = await _databaseContext.GetItemsAsync<MessageModel>(
            m => m.ThreadRootId == rootId
                && (beforeOrder == null || m.Order < beforeOrder),
            m => m.Order,
            sortDescending: true,
            limit: limit + 1);

        var hasMore = page.Count > limit;
        if (hasMore) page = page.Take(limit).ToList();
        page.Reverse();

        var nameMap = await GetNameMapAsync(page.Select(m => m.SenderId).Append(root.SenderId));
        var replies = page.Select(m => ToMessageDto(m, nameMap)).ToList();

        await AckFetchedAsDeliveredAsync(page, callerId);

        return Ok(new ThreadPageDto
        {
            Root = ToMessageDto(root, nameMap),
            Replies = replies,
            HasMore = hasMore,
            NextCursor = replies.Count > 0 ? replies[0].Order : null
        });
    }

    // ─── Send ───────────────────────────────────────────────────────────────────

    /// <summary>
    /// Sends a message in the given conversation. Main-stream messages take their Order from
    /// Conversation.MessageCnt; a thread reply (<see cref="SendMessageRequest.ThreadRootId"/>)
    /// takes it from the root's ThreadReplyCnt and leaves the conversation's counter, preview
    /// and unread counts untouched.
    /// </summary>
    [Authorize]
    [HttpPost("{conversationId}/messages")]
    [EnableRateLimiting(RateLimitPolicies.ChatSend)]
    public async Task<ActionResult<MessageDto>> SendMessage(
        string conversationId,
        [FromBody] SendMessageRequest request)
    {
        if (string.IsNullOrWhiteSpace(conversationId))
            return BadRequest("ConversationId is required.");

        if (string.IsNullOrWhiteSpace(request.Text))
            return BadRequest("Text is required.");

        var senderId = TellMe.UserId;
        if (string.IsNullOrWhiteSpace(senderId))
            return Unauthorized();

        var conversation = await _databaseContext.GetItemByIdAsync<Conversation>(conversationId);
        if (conversation == null)
            return NotFound("Conversation not found.");

        // Without this any signed-in user who knows (or derives — DM ids are MD5s of the two
        // user ids) a conversation id could post into it.
        if (await GetMembershipAsync(conversationId, senderId) == null)
            return NotFound("Conversation not found.");

        // Idempotent retry: a client that timed out on a send it doesn't know succeeded will
        // retry with the same ClientMessageId — recognize it and return the original message
        // instead of assigning a new Order/creating a duplicate.
        if (!string.IsNullOrWhiteSpace(request.ClientMessageId))
        {
            var existing = await _databaseContext.GetItemsAsync<MessageModel>(
                m => m.ConversationId == conversationId && m.ClientMessageId == request.ClientMessageId,
                m => m.Order,
                sortDescending: false,
                limit: 1);
            if (existing.Count > 0)
            {
                var dupNameMap = await GetNameMapAsync(new[] { existing[0].SenderId });
                return Ok(ToMessageDto(existing[0], dupNameMap));
            }
        }

        MessageModel? root = null;
        if (!string.IsNullOrWhiteSpace(request.ThreadRootId))
        {
            root = await _databaseContext.GetItemByIdAsync<MessageModel>(request.ThreadRootId);
            if (root == null || root.ConversationId != conversationId)
                return BadRequest("Thread root not found in this conversation.");
            if (root.ThreadRootId != null)
                return BadRequest("Can't start a thread on a thread reply.");
            if (root.SenderId == SystemSenderId)
                return BadRequest("Can't reply in a thread to a system message.");
        }

        var preview = Truncate(request.Text)!;

        // Quote-reply (swipe to reply): the quoted message must live in the same stream — the
        // main stream for a main-stream message, the same thread (or its root) for a thread reply.
        string? replyToMessageContent = null;
        if (!string.IsNullOrWhiteSpace(request.ReplyToMessageId))
        {
            var replied = await _databaseContext.GetItemByIdAsync<MessageModel>(request.ReplyToMessageId);
            var sameStream = replied != null
                && replied.ConversationId == conversationId
                && !replied.IsDeleted
                && (root == null
                    ? replied.ThreadRootId == null
                    : replied.ThreadRootId == root.Id || replied.Id == root.Id);
            if (sameStream)
                replyToMessageContent = Truncate(replied!.TextContent);
        }

        var memberIds = await GetConversationMemberIdsAsync(conversationId);
        var mentionedIds = SanitizeMentions(request.MentionedUserIds, memberIds, senderId);

        // Atomic $inc — a read-modify-write on the counter would let two concurrent sends
        // compute the same Order (and therefore the same deterministic message ID), the second
        // silently overwriting the first's document.
        var order = root == null
            ? await _databaseContext.IncrementAsync<Conversation>(conversationId, c => c.MessageCnt)
            : await _databaseContext.IncrementAsync<MessageModel>(root.Id, m => m.ThreadReplyCnt);

        var message = new MessageModel
        {
            ConversationId = conversationId,
            SenderId = senderId,
            Type = MessageType.Text,
            Order = order,
            TextContent = request.Text,
            ClientMessageId = request.ClientMessageId,
            ReplyToMessageId = replyToMessageContent != null ? request.ReplyToMessageId : null,
            ReplyToMessageContent = replyToMessageContent,
            MentionedUserIds = mentionedIds,
            ThreadRootId = root?.Id
        };

        await _databaseContext.SaveItemAsync(message);

        if (root == null)
        {
            // $set only — must not touch MessageCnt via a full-document replace, which would
            // clobber the atomic increment above under concurrent sends.
            await _databaseContext.SetFieldAsync<Conversation, string?>(conversationId, c => c.LastMessagePreview, preview);
            await _databaseContext.SetFieldAsync<Conversation, DateTime>(conversationId, c => c.UpdatedAt, DateTime.UtcNow);
            await _databaseContext.SetFieldAsync<UserConversation, int>(
                $"{senderId}/{conversationId}".ChecksumId(), uc => uc.LastReadMessageOrder, order);
        }
        else
        {
            await _databaseContext.SetFieldAsync<MessageModel, DateTime?>(root.Id, m => m.LastThreadReplyAt, message.SentAt);
            await _databaseContext.AddToSetAsync<MessageModel>(root.Id, m => m.ThreadParticipantIds, senderId);
        }

        var nameMap = await GetNameMapAsync(new[] { senderId });
        var dto = ToMessageDto(message, nameMap);

        await _hubContext.Clients.Groups(memberIds).SendAsync("NewMessage", dto);
        if (root != null)
            await BroadcastMessageUpdatedAsync(root.Id, memberIds); // reply count / last reply time

        await SendPushesAsync(conversationId, memberIds, senderId, dto.SenderName, preview, mentionedIds, root);

        return Ok(dto);
    }

    // ─── Edit / delete / react ──────────────────────────────────────────────────

    /// <summary>Edits the text (and mentions) of the caller's own message. No time limit;
    /// only the sender may edit. Doesn't send new pushes.</summary>
    [Authorize]
    [HttpPut("{conversationId}/messages/{messageId}")]
    [EnableRateLimiting(RateLimitPolicies.ChatAction)]
    public async Task<ActionResult<MessageDto>> EditMessage(
        string conversationId,
        string messageId,
        [FromBody] EditMessageRequest request)
    {
        if (string.IsNullOrWhiteSpace(request.Text))
            return BadRequest("Text is required.");

        var callerId = TellMe.UserId;
        if (string.IsNullOrWhiteSpace(callerId))
            return Unauthorized();

        if (await GetMembershipAsync(conversationId, callerId) == null)
            return NotFound("Conversation not found.");

        var message = await _databaseContext.GetItemByIdAsync<MessageModel>(messageId);
        if (message == null || message.ConversationId != conversationId || message.IsDeleted)
            return NotFound("Message not found.");
        if (message.SenderId != callerId)
            return Forbid();

        // Compare-and-set so an edit can't land on a message deleted in the meantime.
        var edited = await _databaseContext.SetFieldIfAsync<MessageModel, string?>(
            messageId, m => m.SenderId == callerId && !m.IsDeleted, m => m.TextContent, request.Text);
        if (!edited)
            return NotFound("Message not found.");

        var memberIds = await GetConversationMemberIdsAsync(conversationId);
        var mentionedIds = SanitizeMentions(request.MentionedUserIds, memberIds, callerId);
        await _databaseContext.SetFieldAsync<MessageModel, DateTime?>(messageId, m => m.EditedAt, DateTime.UtcNow);
        await _databaseContext.SetFieldAsync<MessageModel, List<string>>(messageId, m => m.MentionedUserIds, mentionedIds);

        var preview = Truncate(request.Text);
        await RefreshDerivedTextAsync(message, conversationId, preview, preview);

        var dto = await BroadcastMessageUpdatedAsync(messageId, memberIds);
        return dto == null ? NotFound("Message not found.") : Ok(dto);
    }

    /// <summary>Deletes the caller's own message for everyone (soft delete — a placeholder
    /// stays so order, quotes and its thread keep working). Only the sender may delete.</summary>
    [Authorize]
    [HttpDelete("{conversationId}/messages/{messageId}")]
    [EnableRateLimiting(RateLimitPolicies.ChatAction)]
    public async Task<ActionResult<MessageDto>> DeleteMessage(string conversationId, string messageId)
    {
        var callerId = TellMe.UserId;
        if (string.IsNullOrWhiteSpace(callerId))
            return Unauthorized();

        if (await GetMembershipAsync(conversationId, callerId) == null)
            return NotFound("Conversation not found.");

        var message = await _databaseContext.GetItemByIdAsync<MessageModel>(messageId);
        if (message == null || message.ConversationId != conversationId || message.IsDeleted)
            return NotFound("Message not found.");
        if (message.SenderId != callerId)
            return Forbid();

        var deleted = await _databaseContext.SetFieldIfAsync<MessageModel, bool>(
            messageId, m => m.SenderId == callerId && !m.IsDeleted, m => m.IsDeleted, true);
        if (!deleted)
            return NotFound("Message not found.");

        await _databaseContext.SetFieldAsync<MessageModel, DateTime?>(messageId, m => m.DeletedAt, DateTime.UtcNow);
        await _databaseContext.SetFieldAsync<MessageModel, string?>(messageId, m => m.TextContent, null);
        await _databaseContext.SetFieldAsync<MessageModel, List<string>>(messageId, m => m.MentionedUserIds, new List<string>());
        await _databaseContext.SetFieldAsync<MessageModel, List<MessageReaction>>(messageId, m => m.Reactions, new List<MessageReaction>());

        await RefreshDerivedTextAsync(message, conversationId, conversationPreview: DeletedPreview, quoteSnapshot: null);

        var memberIds = await GetConversationMemberIdsAsync(conversationId);
        var dto = await BroadcastMessageUpdatedAsync(messageId, memberIds);
        return dto == null ? NotFound("Message not found.") : Ok(dto);
    }

    /// <summary>Adds or removes the caller's reaction with one emoji. Idempotent; a user may
    /// react with several different emoji on the same message.</summary>
    [Authorize]
    [HttpPut("{conversationId}/messages/{messageId}/reactions")]
    [EnableRateLimiting(RateLimitPolicies.ChatAction)]
    public async Task<ActionResult<MessageDto>> SetReaction(
        string conversationId,
        string messageId,
        [FromBody] ReactionRequest request)
    {
        var emoji = request.Emoji?.Trim();
        if (string.IsNullOrEmpty(emoji) || emoji.Length > MaxEmojiLength || emoji.Any(char.IsWhiteSpace))
            return BadRequest("A single emoji is required.");

        var callerId = TellMe.UserId;
        if (string.IsNullOrWhiteSpace(callerId))
            return Unauthorized();

        if (await GetMembershipAsync(conversationId, callerId) == null)
            return NotFound("Conversation not found.");

        var message = await _databaseContext.GetItemByIdAsync<MessageModel>(messageId);
        if (message == null || message.ConversationId != conversationId || message.IsDeleted)
            return NotFound("Message not found.");
        if (message.SenderId == SystemSenderId)
            return BadRequest("Can't react to a system message.");

        var reaction = new MessageReaction { UserId = callerId, Emoji = emoji };
        if (request.Add)
            await _databaseContext.AddToSetAsync<MessageModel, MessageReaction>(messageId, m => m.Reactions, reaction);
        else
            await _databaseContext.PullAsync<MessageModel, MessageReaction>(messageId, m => m.Reactions, reaction);

        var memberIds = await GetConversationMemberIdsAsync(conversationId);
        var dto = await BroadcastMessageUpdatedAsync(messageId, memberIds);
        return dto == null ? NotFound("Message not found.") : Ok(dto);
    }

    // ─── Read state ─────────────────────────────────────────────────────────────

    /// <summary>
    /// Marks all messages in a conversation as read for the calling user.
    /// Sets LastReadMessageOrder = Conversation.MessageCnt so unread count becomes 0.
    /// Unread count = Conversation.MessageCnt - UserConversation.LastReadMessageOrder
    /// </summary>
    [Authorize]
    [HttpPut("{conversationId}/read")]
    public async Task<IActionResult> MarkAsRead(string conversationId)
    {
        if (string.IsNullOrWhiteSpace(conversationId))
            return BadRequest("ConversationId is required.");

        var userId = TellMe.UserId;
        if (string.IsNullOrWhiteSpace(userId))
            return Unauthorized();

        var conversation = await _databaseContext.GetItemByIdAsync<Conversation>(conversationId);
        if (conversation == null)
            return NotFound("Conversation not found.");

        var userConversationId = $"{userId}/{conversationId}".ChecksumId();
        var userConversation = await _databaseContext.GetItemByIdAsync<UserConversation>(userConversationId);

        if (userConversation == null)
            return NotFound("UserConversation not found.");

        userConversation.LastReadMessageOrder = conversation.MessageCnt;
        userConversation.LastReadAt = DateTime.UtcNow;

        await _databaseContext.SaveItemAsync(userConversation);

        var memberIds = await GetConversationMemberIdsAsync(conversationId);
        await _hubContext.Clients.Groups(memberIds).SendAsync("MessagesRead", new
        {
            conversationId,
            userId,
            lastReadMessageOrder = userConversation.LastReadMessageOrder
        });

        return NoContent();
    }

    // ─── Helpers ────────────────────────────────────────────────────────────────

    private const string SystemSenderId = "system";

    private static int ClampLimit(int limit) => limit <= 0 ? 30 : Math.Min(limit, 100);

    private static string? Truncate(string? text) =>
        text is { Length: > PreviewLength } ? string.Concat(text.AsSpan(0, PreviewLength), "…") : text;

    /// <summary>The caller's (non-deleted) UserConversation for this conversation, or null if
    /// they aren't a member — every chat endpoint gates on this.</summary>
    private async Task<UserConversation?> GetMembershipAsync(string conversationId, string userId)
    {
        var uc = await _databaseContext.GetItemByIdAsync<UserConversation>($"{userId}/{conversationId}".ChecksumId());
        return uc is { IsDeleted: false } ? uc : null;
    }

    /// <summary>Distinct, capped, member-only, never the sender.</summary>
    private static List<string> SanitizeMentions(IEnumerable<string>? requested, List<string> memberIds, string senderId) =>
        (requested ?? Enumerable.Empty<string>())
            .Where(id => id != senderId && memberIds.Contains(id))
            .Distinct()
            .Take(MaxMentions)
            .ToList();

    /// <summary>
    /// After an edit or delete: keep the text other documents copied from this message in sync —
    /// the conversation's last-message preview (if this is the newest main-stream message) and
    /// the quote snapshot on every message that quotes it.
    /// </summary>
    private async Task RefreshDerivedTextAsync(
        MessageModel message, string conversationId, string? conversationPreview, string? quoteSnapshot)
    {
        if (message.ThreadRootId == null)
        {
            var conversation = await _databaseContext.GetItemByIdAsync<Conversation>(conversationId);
            if (conversation != null && conversation.MessageCnt == message.Order)
                await _databaseContext.SetFieldAsync<Conversation, string?>(conversationId, c => c.LastMessagePreview, conversationPreview);
        }

        var messageId = message.Id;
        await _databaseContext.SetFieldWhereAsync<MessageModel, string?>(
            m => m.ReplyToMessageId == messageId, m => m.ReplyToMessageContent, quoteSnapshot);
    }

    /// <summary>Re-reads the message and pushes its current state as <c>MessageUpdated</c> —
    /// one event for edits, deletes, reactions and thread-summary changes.</summary>
    private async Task<MessageDto?> BroadcastMessageUpdatedAsync(string messageId, List<string> memberIds)
    {
        var message = await _databaseContext.GetItemByIdAsync<MessageModel>(messageId);
        if (message == null) return null;

        var nameMap = await GetNameMapAsync(new[] { message.SenderId });
        var dto = ToMessageDto(message, nameMap);
        await _hubContext.Clients.Groups(memberIds).SendAsync("MessageUpdated", dto);
        return dto;
    }

    /// <summary>
    /// Best-effort pushes for a new message — a failure here must never break sending.
    /// Main stream: everyone but the sender; @mentioned users get the "mentioned you" variant.
    /// Thread reply: only the root's sender, earlier thread participants and @mentioned users.
    /// </summary>
    private async Task SendPushesAsync(
        string conversationId,
        List<string> memberIds,
        string senderId,
        string senderName,
        string preview,
        List<string> mentionedIds,
        MessageModel? root)
    {
        try
        {
            var others = memberIds.Where(id => id != senderId).ToList();
            if (others.Count == 0) return;

            var recipientUcs = await _databaseContext.FindAsync<UserConversation>(uc =>
                uc.ConversationId == conversationId && others.Contains(uc.UserId));
            var recipientUc = recipientUcs.FirstOrDefault();
            var title = recipientUc?.Title ?? senderName;
            var isGroup = recipientUc?.IsGroup ?? false;

            var mentioned = others.Where(mentionedIds.Contains).ToList();
            var regular = root == null
                ? others.Except(mentioned).ToList()
                : others
                    .Where(id => id == root.SenderId || root.ThreadParticipantIds.Contains(id))
                    .Except(mentioned)
                    .ToList();

            if (mentioned.Count > 0)
                await _pushNotificationService.SendNewMessagePushAsync(
                    mentioned, conversationId, title, senderName, preview, isGroup, PushKind.Mention);

            if (regular.Count > 0)
                await _pushNotificationService.SendNewMessagePushAsync(
                    regular, conversationId, title, senderName, preview, isGroup,
                    root == null ? PushKind.Message : PushKind.ThreadReply);
        }
        catch (Exception)
        {
            // Swallow — push delivery issues are non-fatal for the chat flow.
        }
    }

    /// <summary>
    /// Catch-up delivered ack: a recipient who only ever loads via REST (never connected live
    /// when SendMessage broadcast NewMessage) would otherwise never register as delivered —
    /// ack every fetched message not already credited to this caller.
    /// </summary>
    private async Task AckFetchedAsDeliveredAsync(IEnumerable<MessageModel> messages, string callerId)
    {
        foreach (var m in messages)
        {
            if (m.SenderId != callerId && !m.DeliveredTo.Contains(callerId))
                await _databaseContext.AddToSetAsync<MessageModel>(m.Id, mm => mm.DeliveredTo, callerId);
        }
    }

    private static MessageDto ToMessageDto(MessageModel message, Dictionary<string, string> nameMap) => new()
    {
        Id = message.Id,
        ConversationId = message.ConversationId,
        SenderId = message.SenderId,
        SenderName = nameMap.GetValueOrDefault(message.SenderId, message.SenderId),
        Order = message.Order,
        Text = message.IsDeleted ? null : message.TextContent,
        ReplyToMessageId = message.ReplyToMessageId,
        ReplyToMessageContent = message.ReplyToMessageContent,
        SentAt = message.SentAt,
        DeliveredTo = message.DeliveredTo,
        ClientMessageId = message.ClientMessageId,
        IsDeleted = message.IsDeleted,
        EditedAt = message.EditedAt,
        Reactions = message.IsDeleted
            ? new List<ReactionDto>()
            : message.Reactions
                .GroupBy(r => r.Emoji) // GroupBy keeps first-appearance order
                .Select(g => new ReactionDto { Emoji = g.Key, UserIds = g.Select(r => r.UserId).Distinct().ToList() })
                .ToList(),
        MentionedUserIds = message.IsDeleted ? new List<string>() : message.MentionedUserIds,
        ThreadRootId = message.ThreadRootId,
        ThreadReplyCount = message.ThreadReplyCnt,
        LastThreadReplyAt = message.LastThreadReplyAt
    };

    /// <summary>Every user (by UserId) who has this conversation in their list —
    /// used as the SignalR broadcast target, since each connection's own group
    /// is its UserId, not the conversation.</summary>
    private async Task<List<string>> GetConversationMemberIdsAsync(string conversationId)
    {
        var members = await _databaseContext.FindAsync<UserConversation>(
            uc => uc.ConversationId == conversationId && !uc.IsDeleted);
        return members
            .Select(uc => uc.UserId)
            .Distinct()
            .ToList();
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
}
