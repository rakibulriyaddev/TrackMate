using Microsoft.Extensions.Configuration;
using Microsoft.Extensions.Logging;
using MongoDB.Bson;
using MongoDB.Driver.GridFS;
using TrackMate.Application.Interfaces;
using TrackMate.Infrastructure.MongoDB;

namespace TrackMate.Infrastructure.Services
{
    /// <summary>
    /// Keeps voice-message audio in MongoDB GridFS (collections <c>voice.files</c> and
    /// <c>voice.chunks</c>), in the same database as the messages so one backup covers both.
    /// </summary>
    public sealed class GridFsVoiceStore : IVoiceStore
    {
        private readonly MongoClientFactory _mongoClientFactory;
        private readonly IConfiguration _configuration;
        private readonly ILogger<GridFsVoiceStore> _logger;

        public GridFsVoiceStore(
            MongoClientFactory mongoClientFactory,
            IConfiguration configuration,
            ILogger<GridFsVoiceStore> logger)
        {
            _mongoClientFactory = mongoClientFactory;
            _configuration = configuration;
            _logger = logger;
        }

        private GridFSBucket GetBucket()
        {
            var client = _mongoClientFactory.GetClient(_configuration["MongoDB:ConnectionString"]!);
            var database = client.GetDatabase(_configuration["MongoDB:DatabaseName"]!);
            return new GridFSBucket(database, new GridFSBucketOptions { BucketName = "voice" });
        }

        public async Task<string> SaveAsync(Stream audio, string fileName)
        {
            var id = await GetBucket().UploadFromStreamAsync(fileName, audio);
            return id.ToString();
        }

        public async Task<Stream?> OpenReadAsync(string fileId)
        {
            if (!ObjectId.TryParse(fileId, out var id)) return null;
            try
            {
                return await GetBucket().OpenDownloadStreamAsync(id);
            }
            catch (GridFSFileNotFoundException)
            {
                return null;
            }
        }

        public async Task DeleteAsync(string fileId)
        {
            if (!ObjectId.TryParse(fileId, out var id)) return;
            try
            {
                await GetBucket().DeleteAsync(id);
            }
            catch (GridFSFileNotFoundException)
            {
                // Already gone.
            }
            catch (Exception ex)
            {
                _logger.LogWarning(ex, "Failed to delete voice file '{FileId}' — it is now orphaned.", fileId);
            }
        }
    }
}
