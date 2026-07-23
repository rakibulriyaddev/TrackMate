namespace TrackMate.Domain.DTOs
{
    public class UserConversationDto
    {
        public required string ConversationId { get; set; }
        public required string Title { get; set; }
        public string? PhotoUrl { get; set; }
        public string? LastMessagePreview { get; set; }
        public int UnreadCount { get; set; }
        public int LastReadMessageOrder { get; set; }
        public int TotalMessages { get; set; }
        public DateTime UpdatedAt { get; set; }
        public bool IsMuted { get; set; }
        public bool IsPinned { get; set; }
        public bool IsArchived { get; set; }
        public bool IsGroup { get; set; }
        public string? GroupId { get; set; }
        public DateTime? PeerLastLocationAt { get; set; }
        public int? PeerLastReadMessageOrder { get; set; }
    }
}
