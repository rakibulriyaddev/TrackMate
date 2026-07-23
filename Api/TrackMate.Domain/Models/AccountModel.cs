namespace TrackMate.Domain.Models
{
    public class AccountModel : RepositoryItem
    {
        public string FullName { get; set; } = string.Empty;
        public string Nickname { get; set; } = string.Empty;
        public string PhotoUrl { get; set; } = string.Empty;
        public DateTime CreatedAt { get; set; } = DateTime.UtcNow;
        public List<string> DeviceTokens { get; set; } = new();
        
        protected override string GetId()
        {
            return Id;
        }
    }
}