namespace TrackMate.Domain.Models
{
    /// <summary>
    /// Represents a refresh token stored in the database.
    /// The Id field is set to the raw token string before saving,
    /// enabling O(1) lookup by token value.
    /// </summary>
    public class RefreshTokenModel : RepositoryItem
    {
        public required string UserId { get; set; }
        public required string AuthId { get; set; }
        public bool IsRevoked { get; set; }
        public DateTime ExpiresAt { get; set; }
        public DateTime CreatedAt { get; set; } = DateTime.UtcNow;

        protected override string GetId() => Id;
    }
}
