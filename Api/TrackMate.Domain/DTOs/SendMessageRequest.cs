namespace TrackMate.Domain.DTOs
{
    public class SendMessageRequest
    {
        public required string Text { get; set; }
        public string? ReplyToMessageId { get; set; }

        /// <summary>Client-generated id, stable across the sender's own retries of the same
        /// logical send — lets the server recognize a retried request that already succeeded
        /// server-side and return the original message instead of creating a duplicate.</summary>
        public string? ClientMessageId { get; set; }

        /// <summary>Set to post this as a reply in the thread under that main-stream message.</summary>
        public string? ThreadRootId { get; set; }

        /// <summary>UserIds @mentioned in <see cref="Text"/>; non-members are dropped server-side.</summary>
        public List<string>? MentionedUserIds { get; set; }
    }
}
