namespace TrackMate.Application.Interfaces
{
    public interface IOAuthProviderFactory
    {
        IOAuthProvider GetProvider(string providerName);
    }
}
