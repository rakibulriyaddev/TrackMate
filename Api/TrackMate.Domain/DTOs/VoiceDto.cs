namespace TrackMate.Domain.DTOs
{
    /// <summary>Voice-message details; the audio itself comes from
    /// <c>GET /api/chat/{conversationId}/messages/{messageId}/voice</c>.</summary>
    public class VoiceDto
    {
        public int DurationMs { get; set; }
        public long SizeBytes { get; set; }

        /// <summary>Loudness bars, each 0–100.</summary>
        public List<int> Waveform { get; set; } = new();

        /// <summary>UserIds who have played it (never includes the sender).</summary>
        public List<string> PlayedBy { get; set; } = new();
    }
}
