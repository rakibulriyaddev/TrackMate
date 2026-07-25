using System.Linq.Expressions;
using TrackMate.Domain.Models;

namespace TrackMate.Application.Interfaces
{
    public interface IDatabaseContext
    {
        Task SaveItemAsync<T>(T item) where T : RepositoryItem;
        Task<T> GetItemByIdAsync<T>(string id) where T : RepositoryItem;
        Task<List<T>> GetItemsAsync<T>() where T : RepositoryItem;

        /// <summary>
        /// Filtered, sorted, limited fetch — for cursor-based pagination.
        /// </summary>
        Task<List<T>> GetItemsAsync<T>(
            Expression<Func<T, bool>> filter,
            Expression<Func<T, object>> sortBy,
            bool sortDescending,
            int limit) where T : RepositoryItem;
    }
}