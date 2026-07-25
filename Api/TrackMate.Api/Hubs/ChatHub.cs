using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.SignalR;
using TrackMate.Application.Interfaces;
using TrackMate.Domain.Models;

namespace TrackMate.Api.Hubs;

/// <summary>
/// Each connection joins a single group named after its own UserId — the user's
/// personal channel. Senders broadcast to the recipients' UserId groups directly
/// (see ChatController/SocialController), so delivery doesn't depend on a
/// per-conversation group snapshot taken at connect time.
/// </summary>
[Authorize]
public class ChatHub : Hub
{
    private readonly IDatabaseContext _databaseContext;

    public ChatHub(IDatabaseContext databaseContext)
    {
        _databaseContext = databaseContext;
    }

    public override async Task OnConnectedAsync()
    {
        var userId = Context.User?.FindFirst("UserId")?.Value;
        if (!string.IsNullOrEmpty(userId))
            await Groups.AddToGroupAsync(Context.ConnectionId, userId);
        await base.OnConnectedAsync();
    }

    /// <summary>
    /// Called by a recipient's client as soon as it receives a message live via
    /// "NewMessage", so the sender can flip that message's tick to "delivered".
    /// Persists the ack onto the message (DeliveredTo) so a reconnect/refetch
    /// still shows "delivered" even if this live relay to the sender is dropped.
    /// </summary>
    public async Task AckDelivered(string conversationId, string messageId, string senderId)
    {
        if (string.IsNullOrEmpty(senderId)) return;

        var recipientId = Context.User?.FindFirst("UserId")?.Value;
        if (!string.IsNullOrEmpty(recipientId))
        {
            var message = await _databaseContext.GetItemByIdAsync<MessageModel>(messageId);
            if (message != null && !message.DeliveredTo.Contains(recipientId))
            {
                message.DeliveredTo.Add(recipientId);
                await _databaseContext.SaveItemAsync(message);
            }
        }

        await Clients.Group(senderId).SendAsync("MessageDelivered", new { conversationId, messageId });
    }
}
