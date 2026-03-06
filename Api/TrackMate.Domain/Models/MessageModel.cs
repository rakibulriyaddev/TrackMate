using TrackMate.Domain.Extesnsions;

namespace TrackMate.Domain.Models
{
    // ── Enums ────────────────────────────────────────────────────────────────────

    public enum MessageType { Text, Image, Video, Audio, Document, Location }
    public class Conversation : RepositoryItem
    {
        public string? LastMessagePreview { get; set; }
        public int MessageCnt { get; set; }
        public DateTime UpdatedAt { get; set; } = DateTime.UtcNow;

        protected override string GetId()
        {
            return Id;
        }
    }
    
    public class UserConversation : RepositoryItem
    {
        public required string UserId { get; set; }
        public required string ConversationId { get; set; }
        public required string Title { get; set; }
        public bool IsGroup { get; set; }
        public string? GroupId { get; set; }
        public int LastReadMessageOrder { get; set; }
        public DateTime? LastReadAt { get; set; }
        public bool IsMuted { get; set; }
        public bool IsPinned { get; set; }
        public bool IsArchived { get; set; }
        public bool IsDeleted { get; set; }
        public DateTime? DeletedAt { get; set; }

        protected override string GetId()
        {
            return $"{UserId}/{ConversationId}".ChecksumId();
        }
    }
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

