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
public class ChatController : ControllerBase
{
    private readonly IDatabaseContext _databaseContext;

    public ChatController(IDatabaseContext databaseContext)
    {
        _databaseContext = databaseContext;
    }

    /// <summary>
    /// Returns all messages for a conversation.
    /// </summary>
    [HttpGet("{conversationId}/messages")]
    public async Task<ActionResult<List<MessageDto>>> GetMessages(string conversationId)
    {
        if (string.IsNullOrWhiteSpace(conversationId))
            return BadRequest("ConversationId is required.");

        var allMessages = await _databaseContext.GetItemsAsync<MessageModel>();
        var messages = allMessages
            .Where(m => string.Equals(m.ConversationId, conversationId, StringComparison.OrdinalIgnoreCase))
            .Where(m => !m.IsDeleted)
            .OrderBy(m => m.Order)
            .Select(m => new MessageDto
            {
                Id = m.Id,
                ConversationId = m.ConversationId,
                SenderId = m.SenderId,
                Order = m.Order,
                Text = m.TextContent,
                SentAt = m.SentAt
            })
            .ToList();

        return Ok(messages);
    }

    /// <summary>
    /// Sends a message in the given conversation.
    /// Increments Conversation.MessageCnt and assigns Order to the message.
    /// </summary>
    [Authorize]
    [HttpPost("{conversationId}/messages")]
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

        conversation.MessageCnt++;
        conversation.LastMessagePreview = request.Text.Length > 100
            ? string.Concat(request.Text.AsSpan(0, 100), "…")
            : request.Text;
        conversation.UpdatedAt = DateTime.UtcNow;

        var message = new MessageModel
        {
            ConversationId = conversationId,
            SenderId = senderId,
            Type = MessageType.Text,
            Order = conversation.MessageCnt,
            TextContent = request.Text
        };

        await _databaseContext.SaveItemAsync(message);
        await _databaseContext.SaveItemAsync(conversation);

        var senderUcId = $"userconversation/{senderId}/{conversationId}".ChecksumId();
        var senderUc = await _databaseContext.GetItemByIdAsync<UserConversation>(senderUcId);
        if (senderUc != null)
        {
            senderUc.LastReadMessageOrder = conversation.MessageCnt;
            await _databaseContext.SaveItemAsync(senderUc);
        }

        return Ok(new MessageDto
        {
            Id = message.Id,
            ConversationId = message.ConversationId,
            SenderId = message.SenderId,
            Order = message.Order,
            Text = message.TextContent,
            SentAt = message.SentAt
        });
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

        var userConversationId = $"userconversation/{userId}/{conversationId}".ChecksumId();
        var userConversation = await _databaseContext.GetItemByIdAsync<UserConversation>(userConversationId);

        if (userConversation == null)
            return NotFound("UserConversation not found.");

        userConversation.LastReadMessageOrder = conversation.MessageCnt;
        userConversation.LastReadAt = DateTime.UtcNow;

        await _databaseContext.SaveItemAsync(userConversation);

        return NoContent();
    }
}
