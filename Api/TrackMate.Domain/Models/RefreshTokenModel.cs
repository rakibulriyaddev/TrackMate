namespace TrackMate.Domain.Models
{
    /// <summary>
    /// Represents a refresh token stored in the database.
    /// The Id field is the SHA-256 hex of the raw token (<c>Sha256Hex()</c>) — the raw token
    /// only ever lives on the client, so a database leak can't be replayed as a session.
    /// Lookup stays O(1) by hashing the presented token. Documents created before hashing was
    /// introduced still carry the raw token as Id; <c>AuthService.RefreshTokenAsync</c> migrates
    /// them on their next refresh.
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
