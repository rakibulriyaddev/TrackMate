using TrackMate.Domain.DTOs;

namespace TrackMate.Application.Interfaces
{
    public interface IAuthService
    {
        Task<AuthResponse> SignInWithOAuthAsync(string provider, string idToken);
        Task<AuthResponse> RefreshTokenAsync(string refreshToken);
        Task<AuthenticateResult> AuthenticateAsync(string? accessToken, string? refreshToken);
    }
}
