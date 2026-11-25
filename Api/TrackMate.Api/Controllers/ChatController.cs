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

    /// <summary>
    /// Returns a page of messages for a conversation, newest-first cursor pagination.
    /// Pass <paramref name="beforeOrder"/> (the previous page's NextCursor) to fetch
    /// the next older page. Response messages are ascending (oldest first).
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

        var callerUcId = $"{callerId}/{conversationId}".ChecksumId();
        var callerUc = await _databaseContext.GetItemByIdAsync<UserConversation>(callerUcId);
        if (callerUc == null)
            return NotFound("Conversation not found.");

        limit = limit <= 0 ? 30 : Math.Min(limit, 100);

        var page = await _databaseContext.GetItemsAsync<MessageModel>(
            m => m.ConversationId == conversationId
                && !m.IsDeleted
                && (beforeOrder == null || m.Order < beforeOrder),
            m => m.Order,
            sortDescending: true,
            limit: limit + 1);

        var hasMore = page.Count > limit;
        if (hasMore) page = page.Take(limit).ToList();
        page.Reverse(); // ascending (oldest first) for display

        var nameMap = await GetNameMapAsync(page.Select(m => m.SenderId).Distinct());

        var messages = page.Select(m => new MessageDto
        {
            Id = m.Id,
            ConversationId = m.ConversationId,
            SenderId = m.SenderId,
            SenderName = nameMap.GetValueOrDefault(m.SenderId, m.SenderId),
            Order = m.Order,
            Text = m.TextContent,
            ReplyToMessageId = m.ReplyToMessageId,
            ReplyToMessageContent = m.ReplyToMessageContent,
            SentAt = m.SentAt,
            DeliveredTo = m.DeliveredTo,
            ClientMessageId = m.ClientMessageId
        }).ToList();

        // Catch-up delivered ack: a recipient who only ever loads via REST (never connected
        // live when SendMessage broadcast NewMessage) would otherwise never register as
        // delivered — ack every fetched message not already credited to this caller.
        foreach (var m in page)
        {
            if (m.SenderId != callerId && !m.DeliveredTo.Contains(callerId))
                await _databaseContext.AddToSetAsync<MessageModel>(m.Id, mm => mm.DeliveredTo, callerId);
        }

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
    /// Sends a message in the given conversation.
    /// Increments Conversation.MessageCnt and assigns Order to the message.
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

        var preview = request.Text.Length > 100
            ? string.Concat(request.Text.AsSpan(0, 100), "…")
            : request.Text;

        string? replyToMessageContent = null;
        if (!string.IsNullOrWhiteSpace(request.ReplyToMessageId))
        {
            var repliedMessage = await _databaseContext.GetItemByIdAsync<MessageModel>(request.ReplyToMessageId);
            if (repliedMessage != null && string.Equals(repliedMessage.ConversationId, conversationId, StringComparison.OrdinalIgnoreCase))
            {
                replyToMessageContent = repliedMessage.TextContent?.Length > 100
                    ? string.Concat(repliedMessage.TextContent.AsSpan(0, 100), "…")
                    : repliedMessage.TextContent;
            }
        }

        // Atomic $inc — a read-modify-write on Conversation.MessageCnt here would let two
        // concurrent sends compute the same Order (and therefore the same deterministic
        // message ID), the second silently overwriting the first's document.
        var order = await _databaseContext.IncrementAsync<Conversation>(conversationId, c => c.MessageCnt);

        var message = new MessageModel
        {
            ConversationId = conversationId,
            SenderId = senderId,
            Type = MessageType.Text,
            Order = order,
            TextContent = request.Text,
            ClientMessageId = request.ClientMessageId,
            ReplyToMessageId = replyToMessageContent != null ? request.ReplyToMessageId : null,
            ReplyToMessageContent = replyToMessageContent
        };

        await _databaseContext.SaveItemAsync(message);
        // $set only — must not touch MessageCnt via a full-document replace, which would
        // clobber the atomic increment above under concurrent sends.
        await _databaseContext.SetFieldAsync<Conversation, string?>(conversationId, c => c.LastMessagePreview, preview);
        await _databaseContext.SetFieldAsync<Conversation, DateTime>(conversationId, c => c.UpdatedAt, DateTime.UtcNow);

        var senderUcId = $"{senderId}/{conversationId}".ChecksumId();
        var senderUc = await _databaseContext.GetItemByIdAsync<UserConversation>(senderUcId);
        if (senderUc != null)
        {
            senderUc.LastReadMessageOrder = order;
            await _databaseContext.SaveItemAsync(senderUc);
        }

        var nameMap = await GetNameMapAsync(new[] { senderId });
        var dto = ToMessageDto(message, nameMap);

        var memberIds = await GetConversationMemberIdsAsync(conversationId);
        await _hubContext.Clients.Groups(memberIds).SendAsync("NewMessage", dto);

        // Push notifications are best-effort — a failure here must never break message sending.
        try
        {
            var recipientIds = memberIds.Where(id => id != senderId).ToList();
            if (recipientIds.Count > 0)
            {
                var recipientUcs = await _databaseContext.FindAsync<UserConversation>(uc =>
                    uc.ConversationId == conversationId && recipientIds.Contains(uc.UserId));
                var recipientUc = recipientUcs.FirstOrDefault();

                await _pushNotificationService.SendNewMessagePushAsync(
                    recipientIds,
                    conversationId,
                    conversationTitle: recipientUc?.Title ?? dto.SenderName,
                    senderName: dto.SenderName,
                    preview: preview ?? dto.Text,
                    isGroup: recipientUc?.IsGroup ?? false);
            }
        }
        catch (Exception)
        {
            // Swallow — push delivery issues are non-fatal for the chat flow.
        }

        return Ok(dto);
    }

    private static MessageDto ToMessageDto(MessageModel message, Dictionary<string, string> nameMap) => new()
    {
        Id = message.Id,
        ConversationId = message.ConversationId,
        SenderId = message.SenderId,
        SenderName = nameMap.GetValueOrDefault(message.SenderId, message.SenderId),
        Order = message.Order,
        Text = message.TextContent,
        ReplyToMessageId = message.ReplyToMessageId,
        ReplyToMessageContent = message.ReplyToMessageContent,
        SentAt = message.SentAt,
        DeliveredTo = message.DeliveredTo,
        ClientMessageId = message.ClientMessageId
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
