using TrackMate.Domain.Models;

namespace TrackMate.Application.Interfaces
{
    /// <summary>
    /// The only way in or out of the <c>userlocation</c> collection. Coordinates are encrypted
    /// at rest, so callers never touch <see cref="UserLocation"/> directly.
    /// </summary>
    public interface ILocationStore
    {
        Task SaveAsync(string userId, double latitude, double longitude, double accuracy);

        Task<GeoPoint?> GetAsync(string userId);

        /// <summary>Locations for the given users, keyed by userId; users with none are absent.</summary>
        Task<Dictionary<string, GeoPoint>> GetManyAsync(IEnumerable<string> userIds);

        /// <summary>
        /// Every location updated at or after <paramref name="staleBefore"/>, except
        /// <paramref name="excludeUserId"/>'s. Freshness is filtered in Mongo; distance can't be,
        /// since coordinates are encrypted — callers filter by distance in memory.
        /// </summary>
        Task<List<GeoPoint>> GetFreshAsync(DateTime staleBefore, string excludeUserId);
    }
}
