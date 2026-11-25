namespace TrackMate.Domain.DTOs
{
    public class ReactionDto
    {
        public required string Emoji { get; set; }
        public List<string> UserIds { get; set; } = new();
    }
}
