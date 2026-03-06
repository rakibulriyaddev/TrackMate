using TrackMate.Domain.DTOs;

namespace TrackMate.Application.Interfaces
{
    public interface IAuthService
    {
        Task<bool> IsUsernameExistsAsync(string username);
        Task<AuthResponse> RegisterWithUsernamePasswordAsync(RegisterModel registerModel);
        Task<AuthResponse> LoginWithUsernamePasswordAsync(LoginModel loginModel);
        Task<AuthResponse> RefreshTokenAsync(string refreshToken);
    }
}