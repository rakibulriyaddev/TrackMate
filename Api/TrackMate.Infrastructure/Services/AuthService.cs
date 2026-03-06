using Microsoft.Extensions.Configuration;
using System.Security.Cryptography;
using TrackMate.Application.Interfaces;
using TrackMate.Domain.DTOs;
using TrackMate.Domain.Helpers;
using TrackMate.Domain.Models;

namespace TrackMate.Infrastructure.Services
{
    public class AuthService : IAuthService
    {
        private readonly ITokenService _tokenService;
        private readonly IDatabaseContext _databaseContext;
        private readonly IConfiguration _configuration;

        private const int SaltSize = 32;
        private const int HashSize = 32;
        private const int Iterations = 100_000;
        private static readonly HashAlgorithmName Algorithm = HashAlgorithmName.SHA256;

        public AuthService(ITokenService tokenService, IDatabaseContext databaseContext, IConfiguration configuration)
        {
            _tokenService = tokenService;
            _databaseContext = databaseContext;
            _configuration = configuration;
        }

        public async Task<bool> IsUsernameExistsAsync(string username)
        {
            var authId = AuthHelper.GetAuthId(AuthType.UsernamePassword, username);
            var account = await _databaseContext.GetItemByIdAsync<AuthModel>(authId);
            return account is not null;
        }

        public async Task<AuthResponse> RegisterWithUsernamePasswordAsync(RegisterModel registerModel)
        {
            var account = new AccountModel
            {
                Id = Guid.NewGuid().ToString(),
                FullName = registerModel.FullName
            };
            var authModel = new AuthModel
            {
                UserId = account.GetItemId(),
                Type = AuthType.UsernamePassword,
                Identifier = registerModel.Username,
                Secret = HashPassword(registerModel.Password),
                LastUsedAt = DateTime.UtcNow
            };

            var accessToken = _tokenService.GenerateAccessToken(authModel);
            var refreshToken = await CreateAndSaveRefreshTokenAsync(authModel);

            await _databaseContext.SaveItemAsync(account);
            await _databaseContext.SaveItemAsync(authModel);

            return new AuthResponse { AccessToken = accessToken, RefreshToken = refreshToken };
        }

        public async Task<AuthResponse> LoginWithUsernamePasswordAsync(LoginModel loginModel)
        {
            var authId = AuthHelper.GetAuthId(AuthType.UsernamePassword, loginModel.Username);

            var authModel = await _databaseContext.GetItemByIdAsync<AuthModel>(authId)
                ?? throw new UnauthorizedAccessException("Invalid username or password");

            if (authModel.Secret == null)
                throw new UnauthorizedAccessException("Invalid auth type.");

            if (!VerifyPassword(loginModel.Password, authModel.Secret))
                throw new UnauthorizedAccessException("Invalid username or password");

            var accessToken = _tokenService.GenerateAccessToken(authModel);
            var refreshToken = await CreateAndSaveRefreshTokenAsync(authModel);

            authModel.LastUsedAt = DateTime.UtcNow;
            await _databaseContext.SaveItemAsync(authModel);

            return new AuthResponse { AccessToken = accessToken, RefreshToken = refreshToken };
        }

        public async Task<AuthResponse> RefreshTokenAsync(string refreshToken)
        {
            var storedToken = await _databaseContext.GetItemByIdAsync<RefreshTokenModel>(refreshToken)
                ?? throw new UnauthorizedAccessException("Invalid refresh token.");

            if (storedToken.IsRevoked)
                throw new UnauthorizedAccessException("Refresh token has been revoked.");

            if (storedToken.ExpiresAt < DateTime.UtcNow)
                throw new UnauthorizedAccessException("Refresh token has expired.");

            // Revoke the used token (rotation — one-time use)
            storedToken.IsRevoked = true;
            await _databaseContext.SaveItemAsync(storedToken);

            var authModel = await _databaseContext.GetItemByIdAsync<AuthModel>(storedToken.AuthId)
                ?? throw new UnauthorizedAccessException("Auth record not found.");

            var newAccessToken = _tokenService.GenerateAccessToken(authModel);
            var newRefreshToken = await CreateAndSaveRefreshTokenAsync(authModel);

            return new AuthResponse { AccessToken = newAccessToken, RefreshToken = newRefreshToken };
        }

        // ─── Helpers ──────────────────────────────────────────────────────────

        private async Task<string> CreateAndSaveRefreshTokenAsync(AuthModel authModel)
        {
            var refreshDays = int.TryParse(
                _configuration["Jwt:RefreshExpirationDays"], out var days) ? days : 30;

            var token = _tokenService.GenerateRefreshToken();
            var refreshTokenModel = new RefreshTokenModel
            {
                Id = token,
                UserId = authModel.UserId,
                AuthId = authModel.GetItemId(),
                ExpiresAt = DateTime.UtcNow.AddDays(refreshDays),
            };
            await _databaseContext.SaveItemAsync(refreshTokenModel);
            return token;
        }

        // Store as: [salt (32 bytes)][hash (32 bytes)] = 64 bytes total
        private static byte[] HashPassword(string password)
        {
            var salt = RandomNumberGenerator.GetBytes(SaltSize);
            var hash = Rfc2898DeriveBytes.Pbkdf2(password, salt, Iterations, Algorithm, HashSize);

            var result = new byte[SaltSize + HashSize];
            Buffer.BlockCopy(salt, 0, result, 0, SaltSize);
            Buffer.BlockCopy(hash, 0, result, SaltSize, HashSize);
            return result;
        }

        private static bool VerifyPassword(string password, byte[] storedBytes)
        {
            if (storedBytes.Length != SaltSize + HashSize)
                return false;

            var salt = storedBytes[..SaltSize];
            var storedHash = storedBytes[SaltSize..];

            var hash = Rfc2898DeriveBytes.Pbkdf2(password, salt, Iterations, Algorithm, HashSize);
            return CryptographicOperations.FixedTimeEquals(hash, storedHash);
        }
    }
}
