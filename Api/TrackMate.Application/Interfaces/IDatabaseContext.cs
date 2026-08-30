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

        /// <summary>
        /// Atomically increments an int field via Mongo's <c>$inc</c> and returns the new value.
        /// Use this instead of read-modify-write (fetch, mutate in memory, <see cref="SaveItemAsync{T}"/>)
        /// for any counter a concurrent writer could also be incrementing — a full-document
        /// upsert-replace on a counter is a lost-update race, this is not.
        /// </summary>
        Task<int> IncrementAsync<T>(string id, Expression<Func<T, int>> field, int amount = 1) where T : RepositoryItem;

        /// <summary>
        /// Atomically adds <paramref name="value"/> to a list field via Mongo's <c>$addToSet</c>
        /// (no-op if already present) and returns whether it actually modified the document.
        /// Use this instead of read-modify-write for any list a concurrent writer could also be
        /// appending to (e.g. <c>MessageModel.DeliveredTo</c>) — a full-document upsert-replace
        /// there silently drops whichever append loses the race.
        /// </summary>
        Task<bool> AddToSetAsync<T>(string id, Expression<Func<T, IEnumerable<string>>> field, string value) where T : RepositoryItem;

        /// <summary>
        /// Atomically sets a single field via Mongo's <c>$set</c> — for updating one field
        /// (e.g. a preview/timestamp) without a full-document upsert-replace that could clobber
        /// a counter/list field another call just atomically mutated via
        /// <see cref="IncrementAsync{T}"/>/<see cref="AddToSetAsync{T}"/> on the same document.
        /// </summary>
        Task SetFieldAsync<T, TField>(string id, Expression<Func<T, TField>> field, TField value) where T : RepositoryItem;
    }
}