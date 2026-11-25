using System.Reflection;
using Microsoft.AspNetCore.Mvc;
using Microsoft.AspNetCore.RateLimiting;
using TrackMate.Api.Extensions;
using TrackMate.Application.Interfaces;
using TrackMate.Domain.DTOs;

namespace TrackMate.Api.Controllers;

[ApiController]
[Route("api/[controller]")]
public class AppController : ControllerBase
{
    private readonly IAuthService _authService;

    public AppController(IAuthService authService)
    {
        _authService = authService;
    }

    /// Version only, no payload — deploy-api skill hits this to confirm a
    /// deploy picked up the right binaries.
    [HttpGet("version")]
    public IActionResult GetVersion()
    {
        return Ok(new { version = GetAssemblyVersion() });
    }

    /// Splash-screen startup check: validates the access token, silently
    /// refreshes via the refresh token if it's expired, and reports the
    /// single source of truth for whether the app should land on home or
    /// login. Rotated tokens (if any) are returned so the client can persist
    /// them before making its routing decision.
    [HttpPost("authenticate")]
    [EnableRateLimiting(RateLimitPolicies.AppAuth)]
    public async Task<IActionResult> Authenticate([FromBody] AuthenticateRequest request)
    {
        var header = Request.Headers["Authorization"].ToString();
        var accessToken = header.StartsWith("Bearer ") ? header["Bearer ".Length..] : null;

        var result = await _authService.AuthenticateAsync(accessToken, request.RefreshToken);

        return Ok(new
        {
            version = GetAssemblyVersion(),
            isAuthenticated = result.IsAuthenticated,
            accessToken = result.AccessToken,
            refreshToken = result.RefreshToken,
        });
    }

    private static string GetAssemblyVersion()
    {
        return Assembly.GetExecutingAssembly()
            .GetCustomAttribute<AssemblyInformationalVersionAttribute>()?.InformationalVersion
            ?? "unknown";
    }
}
