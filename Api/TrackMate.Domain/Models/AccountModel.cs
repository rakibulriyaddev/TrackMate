using TrackMate.Domain.Helpers;

namespace TrackMate.Domain.Models
{
    public enum AuthType
    {
        UsernamePassword,
        EmailOtp,
        PhoneOtp,
        OAuthGoogle,
        OAuthFacebook,
        Passkey
    }
    public class AuthModel : RepositoryItem
    {
        public required string UserId { get; set; }
        public required AuthType Type { get; set; }
        public required string Identifier { get; set; }
        public byte[]? Secret { get; set; }
        public bool IsVerified { get; set; }
        public DateTime LastUsedAt { get; set; }
        protected override string GetId()
        {
            return AuthHelper.GetAuthId(Type, Identifier);
        }
    }

    public class AccountModel : RepositoryItem
    {
        public string FullName { get; set; } = string.Empty;
        public string Nickname { get; set; } = string.Empty;
        public string PhotoUrl { get; set; } = string.Empty;
        public DateTime CreatedAt { get; set; } = DateTime.UtcNow;
        
        protected override string GetId()
        {
            return Id;
        }
    }
}