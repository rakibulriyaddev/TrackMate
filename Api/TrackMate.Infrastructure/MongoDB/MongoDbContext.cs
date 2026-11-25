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

        public async Task<List<T>> FindAsync<T>(Expression<Func<T, bool>> filter) where T : RepositoryItem
        {
            var collection = GetCollection<T>();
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

        public async Task<int> IncrementAsync<T>(string id, Expression<Func<T, int>> field, int amount = 1) where T : RepositoryItem
        {
            var collection = GetCollection<T>();
            var filter = Builders<T>.Filter.Eq(x => x.Id, id);
            var update = Builders<T>.Update.Inc(field, amount);
            var options = new FindOneAndUpdateOptions<T> { ReturnDocument = ReturnDocument.After };

            var updated = await collection.FindOneAndUpdateAsync(filter, update, options);
            return field.Compile()(updated);
        }

        public Task<bool> AddToSetAsync<T>(string id, Expression<Func<T, IEnumerable<string>>> field, string value) where T : RepositoryItem =>
            AddToSetAsync<T, string>(id, field, value);

        public Task<bool> PullAsync<T>(string id, Expression<Func<T, IEnumerable<string>>> field, string value) where T : RepositoryItem =>
            PullAsync<T, string>(id, field, value);

        public async Task<bool> AddToSetAsync<T, TItem>(string id, Expression<Func<T, IEnumerable<TItem>>> field, TItem value) where T : RepositoryItem
        {
            var collection = GetCollection<T>();
            var filter = Builders<T>.Filter.Eq(x => x.Id, id);
            var update = Builders<T>.Update.AddToSet(field, value);

            var result = await collection.UpdateOneAsync(filter, update);
            return result.ModifiedCount > 0;
        }

        public async Task<bool> PullAsync<T, TItem>(string id, Expression<Func<T, IEnumerable<TItem>>> field, TItem value) where T : RepositoryItem
        {
            var collection = GetCollection<T>();
            var filter = Builders<T>.Filter.Eq(x => x.Id, id);
            var update = Builders<T>.Update.Pull(field, value);

            var result = await collection.UpdateOneAsync(filter, update);
            return result.ModifiedCount > 0;
        }

        public async Task<long> SetFieldWhereAsync<T, TField>(
            Expression<Func<T, bool>> filter,
            Expression<Func<T, TField>> field,
            TField value) where T : RepositoryItem
        {
            var collection = GetCollection<T>();
            var update = Builders<T>.Update.Set(field, value);
            var result = await collection.UpdateManyAsync(filter, update);
            return result.MatchedCount;
        }

        public async Task SetFieldAsync<T, TField>(string id, Expression<Func<T, TField>> field, TField value) where T : RepositoryItem
        {
            var collection = GetCollection<T>();
            var filter = Builders<T>.Filter.Eq(x => x.Id, id);
            var update = Builders<T>.Update.Set(field, value);
            await collection.UpdateOneAsync(filter, update);
        }

        public async Task<bool> SetFieldIfAsync<T, TField>(
            string id,
            Expression<Func<T, bool>> condition,
            Expression<Func<T, TField>> field,
            TField value) where T : RepositoryItem
        {
            var collection = GetCollection<T>();
            var filter = Builders<T>.Filter.And(
                Builders<T>.Filter.Eq(x => x.Id, id),
                Builders<T>.Filter.Where(condition));
            var update = Builders<T>.Update.Set(field, value);

            var result = await collection.UpdateOneAsync(filter, update);
            // Matched, not Modified: setting a field to the value it already holds (e.g. an edit
            // with unchanged text) still counts as the condition holding.
            return result.MatchedCount > 0;
        }
    }
}