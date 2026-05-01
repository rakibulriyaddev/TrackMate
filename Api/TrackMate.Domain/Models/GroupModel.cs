namespace TrackMate.Domain.Models
{
    public class GroupModel : RepositoryItem
    {
        public string? GroupName { get; set; }
        public List<GroupMember> Members { get; set; } = [];
        public DateTime CreatedAt { get; set; } = DateTime.UtcNow;
        public string CreatedBy { get; set; }
        protected override string GetId()
        {
            return Id;
        }
    }

}
