namespace TrackMate.Domain.Models
{
    public class Conversation : RepositoryItem
    {
        public string? LastMessagePreview { get; set; }
        public int MessageCnt { get; set; }
        public DateTime UpdatedAt { get; set; } = DateTime.UtcNow;

        protected override string GetId()
        {
            return Id;
        }
    }
}
