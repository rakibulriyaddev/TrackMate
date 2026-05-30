namespace TrackMate.Domain.DTOs
{
    public class OAuthSignInRequest
    {
        public required string Provider { get; set; }
        public required string IdToken  { get; set; }
    }
}
