namespace TrackMate.Domain.DTOs
{
    public class MessagesPageDto
    {
        public required List<MessageDto> Messages { get; set; }
        public bool HasMore { get; set; }
        public int? NextCursor { get; set; }

        /// <summary>DM peer's current read watermark (null for groups, or for a DM whose peer
        /// has no UserConversation row yet) — lets the client show an accurate "seen" tick as
        /// soon as this page loads instead of waiting for the first live `MessagesRead` event.</summary>
        public int? PeerLastReadMessageOrder { get; set; }
    }
}
