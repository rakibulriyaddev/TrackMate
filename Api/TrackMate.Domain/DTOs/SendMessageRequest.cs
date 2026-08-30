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
    }
}

