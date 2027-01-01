using TrackMate.Domain.Extesnsions;

namespace TrackMate.Domain.Models
{
    public class MessageModel : RepositoryItem
    {
        public required string ConversationId { get; set; }
        public required string SenderId { get; set; }
        public required MessageType Type { get; set; }

        /// <summary>Position in the main stream (allocated from <c>Conversation.MessageCnt</c>),
        /// or, for a thread reply, position inside its thread (allocated from the root's
        /// <see cref="ThreadReplyCnt"/>).</summary>
        public int Order { get; set; }

        /// <summary>For a voice message (<see cref="MessageType.Audio"/>) this is a server-written
        /// label ("🎤 Voice message (0:12)"), so previews, quotes, pushes and older clients work
        /// without knowing about <see cref="Voice"/>.</summary>
        public string? TextContent { get; set; }

        /// <summary>Set on voice messages only; cleared on delete along with the stored audio.</summary>
        public VoiceAttachment? Voice { get; set; }

        /// <summary>On a voice message: UserIds who have played it (never the sender). Mutated
        /// only via atomic <c>$addToSet</c>.</summary>
        public List<string> PlayedBy { get; set; } = new();
        public string? ReplyToMessageId { get; set; }

        /// <summary>Snapshot of the quoted message's text (≤100 chars). Kept in sync when the
        /// quoted message is edited; set to null when it's deleted (the client then shows
        /// "Deleted message" since <see cref="ReplyToMessageId"/> is still set).</summary>
        public string? ReplyToMessageContent { get; set; }

        /// <summary>Soft delete by the sender ("deleted for everyone"). The document stays so
        /// order, quotes and threads keep working; <see cref="TextContent"/> is cleared.</summary>
        public bool IsDeleted { get; set; } = false;
        public DateTime? DeletedAt { get; set; }
        public DateTime? EditedAt { get; set; }

        /// <summary>Client-generated id for the logical send attempt (stable across the
        /// sender's own retries of the same message) — lets <c>SendMessage</c> recognize a
        /// retried request that already succeeded and return the original message instead of
        /// creating a duplicate. Null for the system messages the server generates itself.</summary>
        public string? ClientMessageId { get; set; }

        /// <summary>UserIds who have live-acked receipt via ChatHub.AckDelivered —
        /// persisted so the sender's "delivered" tick survives a dropped ack
        /// connection and a client reconnect/refetch.</summary>
        public List<string> DeliveredTo { get; set; } = new();
        public DateTime SentAt { get; set; } = DateTime.UtcNow;

        /// <summary>One entry per (user, emoji). Mutated only via atomic <c>$addToSet</c>/<c>$pull</c>.</summary>
        public List<MessageReaction> Reactions { get; set; } = new();

        /// <summary>UserIds @mentioned in the text (validated against conversation members).</summary>
        public List<string> MentionedUserIds { get; set; } = new();

        // ─── Threads (Google Chat style) ───────────────────────────────────────
        // A thread reply has ThreadRootId set and never appears in the main stream; it does not
        // touch Conversation.MessageCnt, so unread counts and the conversation preview ignore it.
        // The root carries the summary fields below.

        /// <summary>Id of the main-stream message this is a thread reply to; null for main-stream messages.</summary>
        public string? ThreadRootId { get; set; }

        /// <summary>On a root: number of thread replies, and the counter thread reply Orders are allocated from.</summary>
        public int ThreadReplyCnt { get; set; }
        public DateTime? LastThreadReplyAt { get; set; }

        /// <summary>On a root: everyone who has replied in the thread — push recipients for new replies.</summary>
        public List<string> ThreadParticipantIds { get; set; } = new();

        protected override string GetId()
        {
            return ThreadRootId is null
                ? $"{ConversationId}/{Order}".ChecksumId()
                : $"{ThreadRootId}/t/{Order}".ChecksumId();
        }
    }
}
