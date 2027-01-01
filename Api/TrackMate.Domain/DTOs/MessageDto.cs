namespace TrackMate.Domain.DTOs
{
    public class MessageDto
    {
        public required string Id { get; set; }
        public required string ConversationId { get; set; }
        public required string SenderId { get; set; }
        public required string SenderName { get; set; }
        public int Order { get; set; }

        /// <summary>Lower-case <c>MessageType</c>: "text" or "audio".</summary>
        public string Type { get; set; } = "text";

        /// <summary>Null when <see cref="IsDeleted"/>. On a voice message, a text label for
        /// clients that can't play it.</summary>
        public string? Text { get; set; }

        /// <summary>Set on voice messages only; null when <see cref="IsDeleted"/>.</summary>
        public VoiceDto? Voice { get; set; }
        public string? ReplyToMessageId { get; set; }
        public string? ReplyToMessageContent { get; set; }
        public DateTime SentAt { get; set; }
        public List<string> DeliveredTo { get; set; } = new();
        public string? ClientMessageId { get; set; }

        public bool IsDeleted { get; set; }
        public DateTime? EditedAt { get; set; }

        /// <summary>Grouped by emoji, in order of each emoji's first use. Empty when deleted.</summary>
        public List<ReactionDto> Reactions { get; set; } = new();
        public List<string> MentionedUserIds { get; set; } = new();

        /// <summary>Set on thread replies only.</summary>
        public string? ThreadRootId { get; set; }

        /// <summary>On a thread root: reply count and time of the latest reply.</summary>
        public int ThreadReplyCount { get; set; }
        public DateTime? LastThreadReplyAt { get; set; }
    }
}
