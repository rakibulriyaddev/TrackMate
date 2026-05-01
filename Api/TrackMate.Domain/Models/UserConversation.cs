using TrackMate.Domain.Extesnsions;

namespace TrackMate.Domain.Models
{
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
}
