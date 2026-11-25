namespace TrackMate.Domain.DTOs
{
    public class EditMessageRequest
    {
        public required string Text { get; set; }

        /// <summary>Replaces the message's mentions; non-members are dropped server-side.</summary>
        public List<string>? MentionedUserIds { get; set; }
    }
}
