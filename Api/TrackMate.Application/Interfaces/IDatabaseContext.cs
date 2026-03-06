using TrackMate.Domain.Models;

namespace TrackMate.Application.Interfaces
{
    public interface IDatabaseContext
    {
        Task SaveItemAsync<T>(T item) where T : RepositoryItem;
        Task<T> GetItemByIdAsync<T>(string id) where T : RepositoryItem;
        Task<List<T>> GetItemsAsync<T>() where T : RepositoryItem;
    }
}