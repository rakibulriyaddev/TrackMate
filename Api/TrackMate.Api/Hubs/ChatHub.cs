using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.SignalR;
using System.Security.Claims;
using TrackMate.Application.Interfaces;
using TrackMate.Domain.Models;

namespace TrackMate.Api.Hubs;

[Authorize]
public class ChatHub : Hub
{
    private readonly IDatabaseContext _db;

    public ChatHub(IDatabaseContext db) => _db = db;

    public override async Task OnConnectedAsync()
    {
        var userId = Context.User?.FindFirst("UserId")?.Value;
        if (!string.IsNullOrEmpty(userId))
        {
            var all = await _db.GetItemsAsync<UserConversation>();
            var ids = all
                .Where(uc => uc.UserId == userId && !uc.IsDeleted)
                .Select(uc => uc.ConversationId);

            foreach (var id in ids)
                await Groups.AddToGroupAsync(Context.ConnectionId, id);
        }
        await base.OnConnectedAsync();
    }
}
