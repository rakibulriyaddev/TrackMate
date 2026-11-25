namespace TrackMate.Domain.Models
{
    /// <summary>
    /// One document per user (<c>Id</c> = userId) holding their latest position, encrypted at
    /// rest. Latitude/longitude/accuracy live only inside <see cref="Cipher"/> (AES-256-GCM, see
    /// <c>AesGcmFieldEncryptor</c>); never read or write this document directly — go through
    /// <c>ILocationStore</c>, which encrypts on save and decrypts to a <see cref="GeoPoint"/>.
    /// <see cref="LastUpdated"/> stays plaintext so freshness can still be filtered in Mongo.
    /// </summary>
    public class UserLocation : RepositoryItem
    {
        public string Cipher { get; set; } = string.Empty;
        public DateTime LastUpdated { get; set; }

        protected override string GetId()
        {
            return Id;
        }
    }
}
