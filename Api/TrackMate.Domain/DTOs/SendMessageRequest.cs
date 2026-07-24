namespace TrackMate.Domain.DTOs
{
    public class SendMessageRequest
    {
        public required string Text { get; set; }
        public string? ReplyToMessageId { get; set; }
    }
}

