using System.Collections.Concurrent;
using MongoDB.Driver;

namespace TrackMate.Infrastructure.MongoDB
{
    public class MongoClientFactory
    {
        private readonly ConcurrentDictionary<string, MongoClient> _clients;

        public MongoClientFactory()
        {
            _clients = new ConcurrentDictionary<string, MongoClient>();
        }

        public MongoClient GetClient(string connectionString)
        {
            if(_clients.TryGetValue(connectionString, out var client))
            {
                return client;
            }

            var newClient = new MongoClient(connectionString);

            _clients.TryAdd(connectionString, newClient);

            return newClient;
        }
    }
}