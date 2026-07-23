using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using TrackMate.Application.Interfaces;
using TrackMate.Domain.Context;
using TrackMate.Domain.DTOs;

namespace TrackMate.Api.Controllers;

/// <summary>
/// Registers/unregisters the calling user's FCM device tokens for push notifications.
/// </summary>
[ApiController]
[Route("api/device-token")]
[Authorize]
public class DeviceTokenController : ControllerBase
{
    private readonly IPushNotificationService _pushNotificationService;

    public DeviceTokenController(IPushNotificationService pushNotificationService)
    {
        _pushNotificationService = pushNotificationService;
    }

    [HttpPost]
    public async Task<IActionResult> Register([FromBody] DeviceTokenRequest request)
    {
        if (string.IsNullOrWhiteSpace(request.Token))
            return BadRequest("Token is required.");

        var userId = TellMe.UserId;
        if (string.IsNullOrWhiteSpace(userId))
            return Unauthorized();

        await _pushNotificationService.RegisterDeviceTokenAsync(userId, request.Token);
        return NoContent();
    }

    [HttpDelete]
    public async Task<IActionResult> Unregister([FromBody] DeviceTokenRequest request)
    {
        if (string.IsNullOrWhiteSpace(request.Token))
            return BadRequest("Token is required.");

        var userId = TellMe.UserId;
        if (string.IsNullOrWhiteSpace(userId))
            return Unauthorized();

        await _pushNotificationService.UnregisterDeviceTokenAsync(userId, request.Token);
        return NoContent();
    }
}
