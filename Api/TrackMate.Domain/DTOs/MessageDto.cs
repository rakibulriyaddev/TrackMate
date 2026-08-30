namespace TrackMate.Domain.DTOs
{
    public class MessageDto
    {
        public required string Id { get; set; }
        public required string ConversationId { get; set; }
        public required string SenderId { get; set; }
        public required string SenderName { get; set; }
        public int Order { get; set; }
        public string? Text { get; set; }
        public string? ReplyToMessageId { get; set; }
        public string? ReplyToMessageContent { get; set; }
        public DateTime SentAt { get; set; }
        public List<string> DeliveredTo { get; set; } = new();
        public string? ClientMessageId { get; set; }
    }
}

