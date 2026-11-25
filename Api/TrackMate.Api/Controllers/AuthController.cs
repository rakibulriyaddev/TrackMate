using Microsoft.AspNetCore.Mvc;
using Microsoft.AspNetCore.RateLimiting;
using TrackMate.Api.Extensions;
using TrackMate.Application.Interfaces;
using TrackMate.Domain.DTOs;

namespace TrackMate.Api.Controllers;

[ApiController]
[Route("api/[controller]")]
public class AuthController : ControllerBase
{
    private readonly IAuthService _authService;

    public AuthController(IAuthService authService)
    {
        _authService = authService;
    }

    [HttpPost("signin/oauth")]
    [EnableRateLimiting(RateLimitPolicies.Login)]
    public async Task<IActionResult> SignInWithOAuth([FromBody] OAuthSignInRequest request)
    {
        try
        {
            var response = await _authService.SignInWithOAuthAsync(request.Provider, request.IdToken);
            return Ok(response);
        }
        catch (NotSupportedException ex)
        {
            return BadRequest(ex.Message);
        }
        catch (UnauthorizedAccessException)
        {
            return Unauthorized("OAuth token verification failed.");
        }
        catch (Exception ex)
        {
            return BadRequest("An unexpected error occurred: " + ex.Message);
        }
    }

    [HttpPost("refresh")]
    [EnableRateLimiting(RateLimitPolicies.Login)]
    public async Task<IActionResult> Refresh([FromBody] RefreshRequest request)
    {
        try
        {
            var response = await _authService.RefreshTokenAsync(request.RefreshToken);
            return Ok(response);
        }
        catch (UnauthorizedAccessException)
        {
            return Unauthorized("Invalid or expired refresh token");
        }
        catch (Exception ex)
        {
            return BadRequest("An unexpected error occurred: " + ex.Message);
        }
    }
}
