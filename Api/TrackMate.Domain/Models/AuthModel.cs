using TrackMate.Domain.Helpers;

namespace TrackMate.Domain.Models
{
    public class AuthModel : RepositoryItem
    {
        public required string UserId { get; set; }
        public required AuthType Type { get; set; }
        public required string Identifier { get; set; }
        public byte[]? Secret { get; set; }
        public string? DisplayName { get; set; }
        public bool IsVerified { get; set; }
        public DateTime LastUsedAt { get; set; }
        protected override string GetId()
        {
            return AuthHelper.GetAuthId(Type, Identifier);
        }
    }
}
