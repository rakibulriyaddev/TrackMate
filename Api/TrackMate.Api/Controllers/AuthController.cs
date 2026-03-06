using Microsoft.AspNetCore.Mvc;
using Microsoft.AspNetCore.RateLimiting;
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

    [HttpPost("register/username-password")]
    public async Task<IActionResult> RegisterWithUsernamePassword([FromBody] RegisterModel registerModel)
    {
        try
        {
            if (await _authService.IsUsernameExistsAsync(registerModel.Username))
                return BadRequest("Username is taken");

            var response = await _authService.RegisterWithUsernamePasswordAsync(registerModel);
            return Ok(response);
        }
        catch (Exception ex)
        {
            return BadRequest("An unexpected error occurred during registration: " + ex.Message);
        }
    }

    [HttpPost("login/username-password")]
    [EnableRateLimiting("login")]
    public async Task<IActionResult> LoginWithUsernamePassword([FromBody] LoginModel loginModel)
    {
        try
        {
            var response = await _authService.LoginWithUsernamePasswordAsync(loginModel);
            return Ok(response);
        }
        catch (UnauthorizedAccessException)
        {
            return Unauthorized("Invalid username or password");
        }
        catch (Exception ex)
        {
            return BadRequest("An unexpected error occurred during login: " + ex.Message);
        }
    }

    [HttpPost("refresh")]
    [EnableRateLimiting("login")]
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
