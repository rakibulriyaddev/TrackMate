using System.Net.Http.Json;
using System.Text.Json.Serialization;
using Microsoft.Extensions.Configuration;
using TrackMate.Application.Interfaces;
using TrackMate.Domain.DTOs;

namespace TrackMate.Infrastructure.OAuth
{
    public class GoogleOAuthProvider : IOAuthProvider
    {
        private const string TokenInfoUrl =
            "https://oauth2.googleapis.com/tokeninfo?id_token={0}";

        private readonly HttpClient _http;
        private readonly HashSet<string> _allowedClientIds;

        public string ProviderName => "google";

        public GoogleOAuthProvider(HttpClient http, IConfiguration configuration)
        {
            _http = http;

            _allowedClientIds = new HashSet<string>(StringComparer.OrdinalIgnoreCase);

            var androidClientId = configuration["Google:AndroidClientId"];
            var webClientId     = configuration["Google:WebClientId"];

            if (!string.IsNullOrWhiteSpace(androidClientId)) _allowedClientIds.Add(androidClientId);
            if (!string.IsNullOrWhiteSpace(webClientId))     _allowedClientIds.Add(webClientId);
        }

        public async Task<OAuthProfile> VerifyTokenAsync(string idToken)
        {
            var url      = string.Format(TokenInfoUrl, Uri.EscapeDataString(idToken));
            var response = await _http.GetAsync(url);

            if (!response.IsSuccessStatusCode)
                throw new UnauthorizedAccessException("Google token verification failed.");

            var payload = await response.Content.ReadFromJsonAsync<GoogleTokenInfoPayload>()
                          ?? throw new UnauthorizedAccessException("Empty tokeninfo response.");

            if (_allowedClientIds.Count > 0 && !_allowedClientIds.Contains(payload.Aud ?? string.Empty))
                throw new UnauthorizedAccessException("Token audience mismatch.");

            if (string.IsNullOrWhiteSpace(payload.Sub))
                throw new UnauthorizedAccessException("Token missing subject claim.");

            return new OAuthProfile
            {
                Sub         = payload.Sub,
                DisplayName = payload.Name ?? payload.Email ?? "Unknown",
                Email       = payload.Email,
                PhotoUrl    = payload.Picture,
            };
        }

        private sealed class GoogleTokenInfoPayload
        {
            [JsonPropertyName("sub")]
            public string? Sub { get; set; }

            [JsonPropertyName("aud")]
            public string? Aud { get; set; }

            [JsonPropertyName("name")]
            public string? Name { get; set; }

            [JsonPropertyName("email")]
            public string? Email { get; set; }

            [JsonPropertyName("picture")]
            public string? Picture { get; set; }
        }
    }
}
