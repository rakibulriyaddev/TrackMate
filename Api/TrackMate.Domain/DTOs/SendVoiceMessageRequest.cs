namespace TrackMate.Domain.DTOs
{
    /// <summary>Form fields sent alongside the <c>audio</c> file part of a voice message.</summary>
    public class SendVoiceMessageRequest
    {
        public int DurationMs { get; set; }

        /// <summary>Comma-separated loudness bars, each 0–100 ("12,40,88"), at most 64.</summary>
        public string? Waveform { get; set; }

        /// <summary>See <see cref="SendMessageRequest.ReplyToMessageId"/>.</summary>
        public string? ReplyToMessageId { get; set; }

        /// <summary>See <see cref="SendMessageRequest.ClientMessageId"/>.</summary>
        public string? ClientMessageId { get; set; }

        /// <summary>See <see cref="SendMessageRequest.ThreadRootId"/>.</summary>
        public string? ThreadRootId { get; set; }
    }
}
