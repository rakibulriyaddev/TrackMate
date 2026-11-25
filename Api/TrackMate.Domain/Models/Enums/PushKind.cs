namespace TrackMate.Domain.Models
{
    /// <summary>Why a chat push is being sent — changes its wording and notification tag.</summary>
    public enum PushKind
    {
        /// <summary>A new message in the conversation.</summary>
        Message,

        /// <summary>The recipient was @mentioned.</summary>
        Mention,

        /// <summary>A reply in a thread the recipient started or replied in.</summary>
        ThreadReply
    }
}
