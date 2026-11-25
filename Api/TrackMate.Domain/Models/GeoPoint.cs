namespace TrackMate.Domain.Models
{
    /// <summary>A user's decrypted location, as returned by <c>ILocationStore</c>.</summary>
    public sealed record GeoPoint(
        string UserId,
        double Latitude,
        double Longitude,
        double Accuracy,
        DateTime LastUpdated);
}
