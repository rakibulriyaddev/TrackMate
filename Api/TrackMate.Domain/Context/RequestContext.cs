namespace TrackMate.Domain.Context;

public class RequestContext
{
    public string? UserId   { get; init; }
    public string? Username { get; init; }
    public string? Email    { get; init; }
    public string? Role     { get; init; }
}
