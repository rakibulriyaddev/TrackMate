namespace TrackMate.Domain.Models
{
    public abstract class RepositoryItem
    {
        public string Id { get; set; }
        public string GetItemId()
        {
            Id = GetId();
            if (string.IsNullOrWhiteSpace(Id))
                throw new ArgumentException("Id cannot be null or empty");

            return Id;
        }
        protected abstract string GetId();
    }
}