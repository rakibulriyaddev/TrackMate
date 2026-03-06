namespace TrackMate.Domain.Context;

public static class TellMe
{
    private static readonly AsyncLocal<RequestContext?> _context = new();

    public static RequestContext? Current => _context.Value;

    public static string? UserId   => _context.Value?.UserId;
    public static string? Username => _context.Value?.Username;
    public static string? Email    => _context.Value?.Email;
    public static string? Role     => _context.Value?.Role;

    public static void Populate(string? userId, string? username, string? email, string? role)
    {
        _context.Value = new RequestContext
        {
            UserId   = userId,
            Username = username,
            Email    = email,
            Role     = role,
        };
    }

    public static void Clear() => _context.Value = null;
}
