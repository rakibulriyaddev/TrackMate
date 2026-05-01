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
}
