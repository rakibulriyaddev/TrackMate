using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.SignalR;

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
    /// Ephemeral — nothing is persisted, this just relays to the sender's group.
    /// </summary>
    public async Task AckDelivered(string conversationId, string messageId, string senderId)
    {
        if (string.IsNullOrEmpty(senderId)) return;
        await Clients.Group(senderId).SendAsync("MessageDelivered", new { conversationId, messageId });
    }
}
