using TrackMate.Application.Interfaces;

namespace TrackMate.Infrastructure.OAuth
{
    public class OAuthProviderFactory : IOAuthProviderFactory
    {
        private readonly IEnumerable<IOAuthProvider> _providers;

        public OAuthProviderFactory(IEnumerable<IOAuthProvider> providers)
        {
            _providers = providers;
        }

        public IOAuthProvider GetProvider(string providerName)
        {
            return _providers.FirstOrDefault(
                       p => p.ProviderName.Equals(providerName, StringComparison.OrdinalIgnoreCase))
                   ?? throw new NotSupportedException($"OAuth provider '{providerName}' is not supported.");
        }
    }
}
