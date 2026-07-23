namespace TrackMate.Domain.DTOs
{
    public class AuthenticateResult
    {
        public required bool IsAuthenticated { get; set; }
        public string? AccessToken { get; set; }
        public string? RefreshToken { get; set; }
    }
}
