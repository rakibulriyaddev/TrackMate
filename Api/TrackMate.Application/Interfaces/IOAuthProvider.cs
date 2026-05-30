using TrackMate.Domain.DTOs;

namespace TrackMate.Application.Interfaces
{
    public interface IOAuthProvider
    {
        string ProviderName { get; }
        Task<OAuthProfile> VerifyTokenAsync(string idToken);
    }
}
