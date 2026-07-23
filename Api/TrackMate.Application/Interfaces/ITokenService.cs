using TrackMate.Domain.Models;

namespace TrackMate.Application.Interfaces
{
    public interface ITokenService
    {
        string GenerateAccessToken(AuthModel authModel);
        string GenerateRefreshToken();
        bool ValidateAccessToken(string token);
    }
}