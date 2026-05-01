using TrackMate.Domain.Extesnsions;

namespace TrackMate.Domain.Models
{
    public class MessageModel : RepositoryItem
    {
        public required string ConversationId { get; set; }
        public required string SenderId { get; set; }
        public required MessageType Type { get; set; }
        public int Order { get; set; }
        public string? TextContent { get; set; }
        public string? ReplyToMessageId { get; set; }
        public string? ReplyToMessageContent { get; set; }
        public bool IsDeleted { get; set; } = false;
        public DateTime SentAt { get; set; } = DateTime.UtcNow;

        protected override string GetId()
        {
            return $"{ConversationId}/{Order}".ChecksumId();
        }
    }
}

