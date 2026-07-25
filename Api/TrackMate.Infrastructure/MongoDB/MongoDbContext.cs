using System.Linq.Expressions;
using Microsoft.Extensions.Configuration;
using MongoDB.Bson;
using MongoDB.Bson.Serialization.Serializers;
using MongoDB.Driver;
using TrackMate.Application.Interfaces;
using TrackMate.Domain.Models;

namespace TrackMate.Infrastructure.MongoDB
{
    public class MongoDbContext : IDatabaseContext
    {
        private readonly MongoClientFactory _mongoClientFactory;
        private readonly IConfiguration _configuration;

        public MongoDbContext(MongoClientFactory mongoClientFactory, IConfiguration configuration)
        {
            _configuration = configuration;
            _mongoClientFactory = mongoClientFactory;
        }

        private string GetConnectionString()
        {
            return _configuration["MongoDB:ConnectionString"]!;
        }
        private string GetDatabaseName()
        {
            return _configuration["MongoDB:DatabaseName"]!;
        }

        private IMongoCollection<T> GetCollection<T>() where T : RepositoryItem
        {
            var mongoClient = _mongoClientFactory.GetClient(GetConnectionString());
            var database = mongoClient.GetDatabase(GetDatabaseName());

            var collection = database.GetCollection<T>(typeof(T).Name.ToLower());

            return collection;
        }

        public async Task SaveItemAsync<T>(T item) where T : RepositoryItem
        {
            item.Id = item.GetItemId();

            var filter = Builders<T>.Filter.Eq(x => x.Id, item.Id);

            var collection = GetCollection<T>();
            var replaceOptions = new ReplaceOptions { IsUpsert = true };
            await collection.ReplaceOneAsync(filter, item, replaceOptions);
        }

        public async Task<T> GetItemByIdAsync<T>(string id) where T : RepositoryItem
        {
            if (string.IsNullOrWhiteSpace(id))
                throw new ArgumentException("Id cannot be null or empty", nameof(id));

            var collection = GetCollection<T>();

            return await collection
                .Find(x => x.Id == id)
                .FirstOrDefaultAsync();
        }

        public async Task<List<T>> GetItemsAsync<T>() where T : RepositoryItem
        {
            var collection = GetCollection<T>();
            var filter = Builders<T>.Filter.Empty;
            return await collection.Find(filter).ToListAsync();
        }

        public async Task<List<T>> GetItemsAsync<T>(
            Expression<Func<T, bool>> filter,
            Expression<Func<T, object>> sortBy,
            bool sortDescending,
            int limit) where T : RepositoryItem
        {
            var collection = GetCollection<T>();
            var find = collection.Find(filter);
            find = sortDescending ? find.SortByDescending(sortBy) : find.SortBy(sortBy);
            return await find.Limit(limit).ToListAsync();
        }
    }
}