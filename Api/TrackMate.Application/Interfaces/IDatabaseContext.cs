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
        /// Server-side filtered fetch. Prefer this over <see cref="GetItemsAsync{T}()"/> + in-memory
        /// <c>Where</c> — the unfiltered overload pulls the whole collection over the wire and grows
        /// linearly with total users. For "these IDs" lookups pass a <c>List&lt;string&gt;</c> and use
        /// <c>ids.Contains(x.Id)</c> (translated to <c>$in</c>).
        /// </summary>
        Task<List<T>> FindAsync<T>(Expression<Func<T, bool>> filter) where T : RepositoryItem;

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
        /// Atomically removes every occurrence of <paramref name="value"/> from a list field via
        /// Mongo's <c>$pull</c> and returns whether it actually modified the document — the removal
        /// counterpart of <see cref="AddToSetAsync{T}"/>, for the same lost-update reason.
        /// </summary>
        Task<bool> PullAsync<T>(string id, Expression<Func<T, IEnumerable<string>>> field, string value) where T : RepositoryItem;

        /// <summary>
        /// <see cref="AddToSetAsync{T}"/> for a list of any element type, e.g. subdocuments like
        /// <c>MessageReaction</c>. Subdocument equality is whole-document (every field must match).
        /// </summary>
        Task<bool> AddToSetAsync<T, TItem>(string id, Expression<Func<T, IEnumerable<TItem>>> field, TItem value) where T : RepositoryItem;

        /// <summary><see cref="PullAsync{T}"/> for a list of any element type.</summary>
        Task<bool> PullAsync<T, TItem>(string id, Expression<Func<T, IEnumerable<TItem>>> field, TItem value) where T : RepositoryItem;

        /// <summary>
        /// Atomically sets a single field via <c>$set</c> on every document matching
        /// <paramref name="filter"/> (UpdateMany) — e.g. refreshing the quote snapshot on every
        /// message that quotes an edited/deleted one. Returns how many documents matched.
        /// </summary>
        Task<long> SetFieldWhereAsync<T, TField>(
            Expression<Func<T, bool>> filter,
            Expression<Func<T, TField>> field,
            TField value) where T : RepositoryItem;

        /// <summary>
        /// Atomically sets a single field via Mongo's <c>$set</c> — for updating one field
        /// (e.g. a preview/timestamp) without a full-document upsert-replace that could clobber
        /// a counter/list field another call just atomically mutated via
        /// <see cref="IncrementAsync{T}"/>/<see cref="AddToSetAsync{T}"/> on the same document.
        /// </summary>
        Task SetFieldAsync<T, TField>(string id, Expression<Func<T, TField>> field, TField value) where T : RepositoryItem;

        /// <summary>
        /// Atomically sets a single field via <c>$set</c>, but only if the document with
        /// <paramref name="id"/> also matches <paramref name="condition"/> — a compare-and-set.
        /// Returns whether a document matched (id + condition). Use it where a check and the write
        /// must not be split by a concurrent caller (e.g. revoking a refresh token only if it isn't
        /// already revoked, editing a message only if the caller sent it and it isn't deleted).
        /// </summary>
        Task<bool> SetFieldIfAsync<T, TField>(
            string id,
            Expression<Func<T, bool>> condition,
            Expression<Func<T, TField>> field,
            TField value) where T : RepositoryItem;
    }
}