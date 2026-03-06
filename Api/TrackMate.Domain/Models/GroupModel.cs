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

    public class GroupMember
    {
        public required string UserId { get; set; }
        public GroupMemberRole Role { get; set; } = GroupMemberRole.Member;
    }

    public enum GroupMemberRole
    {
        Member,
        Moderator,
        Admin
    }
}
