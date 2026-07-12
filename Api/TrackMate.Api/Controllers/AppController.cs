using System.Reflection;
using Microsoft.AspNetCore.Mvc;

namespace TrackMate.Api.Controllers;

[ApiController]
[Route("api/[controller]")]
public class AppController : ControllerBase
{
    [HttpGet("version")]
    public IActionResult GetVersion()
    {
        var version = Assembly.GetExecutingAssembly()
            .GetCustomAttribute<AssemblyInformationalVersionAttribute>()?.InformationalVersion
            ?? "unknown";
        var isAuthenticated = User.Identity?.IsAuthenticated == true;

        return Ok(new { version, isAuthenticated });
    }
}
