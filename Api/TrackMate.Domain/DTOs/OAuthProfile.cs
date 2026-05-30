namespace TrackMate.Domain.DTOs
{
    public class OAuthProfile
    {
        public required string Sub         { get; set; }
        public required string DisplayName { get; set; }
        public string? Email   { get; set; }
        public string? PhotoUrl { get; set; }
    }
}
