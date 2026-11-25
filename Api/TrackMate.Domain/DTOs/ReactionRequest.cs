namespace TrackMate.Domain.DTOs
{
    /// <summary>Add (<see cref="Add"/> = true) or remove the caller's reaction with <see cref="Emoji"/>. Idempotent.</summary>
    public class ReactionRequest
    {
        public required string Emoji { get; set; }
        public bool Add { get; set; }
    }
}
