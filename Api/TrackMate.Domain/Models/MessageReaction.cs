namespace TrackMate.Domain.Models
{
    /// <summary>One user's reaction with one emoji. Stored as a subdocument in
    /// <c>MessageModel.Reactions</c>; equality for <c>$addToSet</c>/<c>$pull</c> is by both fields.</summary>
    public class MessageReaction
    {
        public required string UserId { get; set; }
        public required string Emoji { get; set; }
    }
}
