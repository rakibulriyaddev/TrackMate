using System.Buffers.Binary;
using System.Security.Cryptography;
using Microsoft.Extensions.Logging;
using TrackMate.Application.Interfaces;
using TrackMate.Domain.Models;

namespace TrackMate.Infrastructure.Services
{
    /// <summary>
    /// Encrypts lat/lon/accuracy into <see cref="UserLocation.Cipher"/> (24-byte payload: three
    /// little-endian doubles, associated data = userId) and decrypts on read. A document that
    /// fails to decrypt (wrong key, tampering) is logged and treated as "no location" rather than
    /// failing the whole request — the owner's next 30 s upload overwrites it.
    /// </summary>
    public sealed class LocationStore : ILocationStore
    {
        private const int PayloadSize = 3 * sizeof(double);

        private readonly IDatabaseContext _databaseContext;
        private readonly IFieldEncryptor _encryptor;
        private readonly ILogger<LocationStore> _logger;

        public LocationStore(IDatabaseContext databaseContext, IFieldEncryptor encryptor, ILogger<LocationStore> logger)
        {
            _databaseContext = databaseContext;
            _encryptor = encryptor;
            _logger = logger;
        }

        public Task SaveAsync(string userId, double latitude, double longitude, double accuracy)
        {
            var location = new UserLocation
            {
                Id = userId,
                Cipher = EncryptPayload(_encryptor, userId, latitude, longitude, accuracy),
                LastUpdated = DateTime.UtcNow
            };
            return _databaseContext.SaveItemAsync(location);
        }

        public async Task<GeoPoint?> GetAsync(string userId)
        {
            var location = await _databaseContext.GetItemByIdAsync<UserLocation>(userId);
            return location is null ? null : TryDecrypt(location);
        }

        public async Task<Dictionary<string, GeoPoint>> GetManyAsync(IEnumerable<string> userIds)
        {
            var ids = userIds.Distinct().ToList();
            if (ids.Count == 0) return new Dictionary<string, GeoPoint>();

            var locations = await _databaseContext.FindAsync<UserLocation>(l => ids.Contains(l.Id));
            return locations
                .Select(TryDecrypt)
                .OfType<GeoPoint>()
                .ToDictionary(p => p.UserId);
        }

        public async Task<List<GeoPoint>> GetFreshAsync(DateTime staleBefore, string excludeUserId)
        {
            var locations = await _databaseContext.FindAsync<UserLocation>(
                l => l.Id != excludeUserId && l.LastUpdated >= staleBefore);
            return locations.Select(TryDecrypt).OfType<GeoPoint>().ToList();
        }

        /// <summary>Shared with <c>LocationEncryptionMigration</c> so both write the same format.</summary>
        internal static string EncryptPayload(
            IFieldEncryptor encryptor, string userId, double latitude, double longitude, double accuracy)
        {
            var payload = new byte[PayloadSize];
            BinaryPrimitives.WriteDoubleLittleEndian(payload.AsSpan(0, 8), latitude);
            BinaryPrimitives.WriteDoubleLittleEndian(payload.AsSpan(8, 8), longitude);
            BinaryPrimitives.WriteDoubleLittleEndian(payload.AsSpan(16, 8), accuracy);
            return encryptor.Encrypt(payload, userId);
        }

        private GeoPoint? TryDecrypt(UserLocation location)
        {
            if (string.IsNullOrEmpty(location.Cipher)) return null;
            try
            {
                var payload = _encryptor.Decrypt(location.Cipher, location.Id);
                if (payload.Length != PayloadSize)
                    throw new CryptographicException($"Unexpected location payload size {payload.Length}.");

                return new GeoPoint(
                    location.Id,
                    BinaryPrimitives.ReadDoubleLittleEndian(payload.AsSpan(0, 8)),
                    BinaryPrimitives.ReadDoubleLittleEndian(payload.AsSpan(8, 8)),
                    BinaryPrimitives.ReadDoubleLittleEndian(payload.AsSpan(16, 8)),
                    location.LastUpdated);
            }
            catch (Exception ex) when (ex is CryptographicException or FormatException)
            {
                _logger.LogWarning(ex, "Could not decrypt location for user {UserId}; treating as absent.", location.Id);
                return null;
            }
        }
    }
}
