using TrackMate.Domain.Context;

namespace TrackMate.Api.Middleware;

public class RequestContextMiddleware(RequestDelegate next)
{
    public async Task InvokeAsync(HttpContext context)
    {
        if (context.User.Identity?.IsAuthenticated == true)
        {
            TellMe.Populate(
                userId:   context.User.FindFirst("UserId")?.Value,
                username: context.User.FindFirst("Username")?.Value,
                email:    context.User.FindFirst("Email")?.Value,
                role:     context.User.FindFirst("Role")?.Value
            );
        }

        try
        {
            await next(context);
        }
        finally
        {
            TellMe.Clear();
        }
    }
}
