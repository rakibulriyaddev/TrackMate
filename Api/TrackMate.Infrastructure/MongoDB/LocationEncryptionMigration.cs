using Microsoft.Extensions.Configuration;
using Microsoft.Extensions.Logging;
using MongoDB.Bson;
using MongoDB.Driver;
using TrackMate.Application.Interfaces;
using TrackMate.Infrastructure.Services;

namespace TrackMate.Infrastructure.MongoDB
{
    /// <summary>
    /// One-time, idempotent startup migration: encrypts every legacy <c>userlocation</c> document
    /// that still holds plaintext <c>Latitude</c>/<c>Longitude</c>/<c>Accuracy</c>, writing
    /// <c>Cipher</c> and <c>$unset</c>-ing the plaintext fields in one update. Works on raw
    /// <see cref="BsonDocument"/>s because the <c>UserLocation</c> model no longer has those fields.
    /// Run before the server starts listening (<c>ServiceExtensions.RunStartupMigrationsAsync</c>),
    /// so no request ever sees a half-migrated collection. Safe to leave in place: once nothing
    /// matches it's a single empty query per boot.
    /// </summary>
    public sealed class LocationEncryptionMigration
    {
        private readonly MongoClientFactory _mongoClientFactory;
        private readonly IConfiguration _configuration;
        private readonly IFieldEncryptor _encryptor;
        private readonly ILogger<LocationEncryptionMigration> _logger;

        public LocationEncryptionMigration(
            MongoClientFactory mongoClientFactory,
            IConfiguration configuration,
            IFieldEncryptor encryptor,
            ILogger<LocationEncryptionMigration> logger)
        {
            _mongoClientFactory = mongoClientFactory;
            _configuration = configuration;
            _encryptor = encryptor;
            _logger = logger;
        }

        public async Task RunAsync()
        {
            var client = _mongoClientFactory.GetClient(_configuration["MongoDB:ConnectionString"]!);
            var collection = client
                .GetDatabase(_configuration["MongoDB:DatabaseName"]!)
                .GetCollection<BsonDocument>("userlocation");

            var legacyFilter = Builders<BsonDocument>.Filter.Exists("Latitude");
            var legacyDocs = await collection.Find(legacyFilter).ToListAsync();
            if (legacyDocs.Count == 0) return;

            var migrated = 0;
            foreach (var doc in legacyDocs)
            {
                var userId = doc["_id"].AsString;
                var cipher = LocationStore.EncryptPayload(
                    _encryptor,
                    userId,
                    ToDouble(doc, "Latitude"),
                    ToDouble(doc, "Longitude"),
                    ToDouble(doc, "Accuracy"));

                var update = Builders<BsonDocument>.Update
                    .Set("Cipher", cipher)
                    .Unset("Latitude")
                    .Unset("Longitude")
                    .Unset("Accuracy");

                // Filter on Latitude still existing, so a concurrent fresh upload (already
                // encrypted, no Latitude) is never overwritten with this older position.
                var result = await collection.UpdateOneAsync(
                    Builders<BsonDocument>.Filter.And(
                        Builders<BsonDocument>.Filter.Eq("_id", userId),
                        legacyFilter),
                    update);
                migrated += (int)result.ModifiedCount;
            }

            _logger.LogInformation("Encrypted {Count} legacy plaintext location document(s).", migrated);
        }

        private static double ToDouble(BsonDocument doc, string field) =>
            doc.TryGetValue(field, out var value) && value.IsNumeric ? value.ToDouble() : 0d;
    }
}
