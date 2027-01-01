namespace TrackMate.Domain.Models
{
    /// <summary>The recorded audio of a voice message. The bytes live in <c>IVoiceStore</c>
    /// (GridFS); this is the part embedded in the <see cref="MessageModel"/> document.</summary>
    public class VoiceAttachment
    {
        /// <summary>Id of the audio in <c>IVoiceStore</c>. Internal — never sent to clients, who
        /// download by message id so membership is always checked.</summary>
        public required string FileId { get; set; }
        public int DurationMs { get; set; }
        public long SizeBytes { get; set; }

        /// <summary>Loudness bars for the bubble, each 0–100, at most 64 of them.</summary>
        public List<int> Waveform { get; set; } = new();
    }
}
