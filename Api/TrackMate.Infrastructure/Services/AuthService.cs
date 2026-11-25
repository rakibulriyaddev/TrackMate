using Microsoft.Extensions.Configuration;
using TrackMate.Application.Interfaces;
using TrackMate.Domain.DTOs;
using TrackMate.Domain.Extesnsions;
using TrackMate.Domain.Helpers;
using TrackMate.Domain.Models;

namespace TrackMate.Infrastructure.Services
{
    public class AuthService : IAuthService
    {
        private readonly ITokenService _tokenService;
        private readonly IDatabaseContext _databaseContext;
        private readonly IConfiguration _configuration;
        private readonly IOAuthProviderFactory _providerFactory;

        public AuthService(
            ITokenService tokenService,
            IDatabaseContext databaseContext,
            IConfiguration configuration,
            IOAuthProviderFactory providerFactory)
        {
            _tokenService    = tokenService;
            _databaseContext = databaseContext;
            _configuration   = configuration;
            _providerFactory = providerFactory;
        }

        public async Task<AuthResponse> SignInWithOAuthAsync(string provider, string idToken)
        {
            var oauthProvider = _providerFactory.GetProvider(provider);
            var profile       = await oauthProvider.VerifyTokenAsync(idToken);

            var authType = provider.ToLowerInvariant() switch
            {
                "google"   => AuthType.OAuthGoogle,
                "facebook" => AuthType.OAuthFacebook,
                _          => throw new NotSupportedException($"Provider '{provider}' is not mapped to an AuthType.")
            };

            var authId    = AuthHelper.GetAuthId(authType, profile.Sub);
            var authModel = await _databaseContext.GetItemByIdAsync<AuthModel>(authId);

            if (authModel is null)
            {
                var account = new AccountModel
                {
                    Id       = Guid.NewGuid().ToString(),
                    FullName = profile.DisplayName,
                    PhotoUrl = profile.PhotoUrl ?? string.Empty,
                };

                authModel = new AuthModel
                {
                    UserId      = account.GetItemId(),
                    Type        = authType,
                    Identifier  = profile.Sub,
                    DisplayName = profile.DisplayName,
                    IsVerified  = true,
                    LastUsedAt  = DateTime.UtcNow,
                };

                await _databaseContext.SaveItemAsync(account);
                await _databaseContext.SaveItemAsync(authModel);
            }
            else
            {
                authModel.DisplayName = profile.DisplayName;
                authModel.LastUsedAt  = DateTime.UtcNow;
                await _databaseContext.SaveItemAsync(authModel);
            }

            var accessToken  = _tokenService.GenerateAccessToken(authModel);
            var refreshToken = await CreateAndSaveRefreshTokenAsync(authModel);

            return new AuthResponse { AccessToken = accessToken, RefreshToken = refreshToken };
        }

        public async Task<AuthResponse> RefreshTokenAsync(string refreshToken)
        {
            if (string.IsNullOrWhiteSpace(refreshToken))
                throw new UnauthorizedAccessException("Invalid refresh token.");

            var storedToken = await _databaseContext.GetItemByIdAsync<RefreshTokenModel>(refreshToken.Sha256Hex())
                // Legacy fallback: tokens issued before hashing were stored with the raw token as
                // Id. Accepting one here rotates it into a hashed token below, so existing sessions
                // migrate on their next refresh instead of being logged out.
                // TODO: remove after 2026-12-31 — every pre-hashing token is expired by then
                // (Jwt:RefreshExpirationDays = 30).
                ?? await _databaseContext.GetItemByIdAsync<RefreshTokenModel>(refreshToken)
                ?? throw new UnauthorizedAccessException("Invalid refresh token.");

            if (storedToken.IsRevoked)
                throw new UnauthorizedAccessException("Refresh token has been revoked.");

            if (storedToken.ExpiresAt < DateTime.UtcNow)
                throw new UnauthorizedAccessException("Refresh token has expired.");

            // Revoke the used token (rotation — one-time use). Compare-and-set so two concurrent
            // refreshes with the same token can't both pass the IsRevoked check above and each get
            // a fresh pair — only the one that flips IsRevoked wins.
            var revoked = await _databaseContext.SetFieldIfAsync<RefreshTokenModel, bool>(
                storedToken.Id, t => !t.IsRevoked, t => t.IsRevoked, true);
            if (!revoked)
                throw new UnauthorizedAccessException("Refresh token has been revoked.");

            var authModel = await _databaseContext.GetItemByIdAsync<AuthModel>(storedToken.AuthId)
                ?? throw new UnauthorizedAccessException("Auth record not found.");

            var newAccessToken  = _tokenService.GenerateAccessToken(authModel);
            var newRefreshToken = await CreateAndSaveRefreshTokenAsync(authModel);

            return new AuthResponse { AccessToken = newAccessToken, RefreshToken = newRefreshToken };
        }

        public async Task<AuthenticateResult> AuthenticateAsync(string? accessToken, string? refreshToken)
        {
            if (!string.IsNullOrEmpty(accessToken) && _tokenService.ValidateAccessToken(accessToken))
            {
                return new AuthenticateResult { IsAuthenticated = true };
            }

            if (string.IsNullOrEmpty(refreshToken))
            {
                return new AuthenticateResult { IsAuthenticated = false };
            }

            try
            {
                var refreshed = await RefreshTokenAsync(refreshToken);
                return new AuthenticateResult
                {
                    IsAuthenticated = true,
                    AccessToken = refreshed.AccessToken,
                    RefreshToken = refreshed.RefreshToken,
                };
            }
            catch (UnauthorizedAccessException)
            {
                return new AuthenticateResult { IsAuthenticated = false };
            }
        }

        // ─── Helpers ──────────────────────────────────────────────────────────

        private async Task<string> CreateAndSaveRefreshTokenAsync(AuthModel authModel)
        {
            var refreshDays = int.TryParse(
                _configuration["Jwt:RefreshExpirationDays"], out var days) ? days : 30;

            var token = _tokenService.GenerateRefreshToken();
            var refreshTokenModel = new RefreshTokenModel
            {
                // Only the hash is persisted — the raw token is returned to the client and never stored.
                Id        = token.Sha256Hex(),
                UserId    = authModel.UserId,
                AuthId    = authModel.GetItemId(),
                ExpiresAt = DateTime.UtcNow.AddDays(refreshDays),
            };
            await _databaseContext.SaveItemAsync(refreshTokenModel);
            return token;
        }
    }
}
