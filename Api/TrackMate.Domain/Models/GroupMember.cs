namespace TrackMate.Domain.Models
{
    public class GroupMember
    {
        public required string UserId { get; set; }
        public GroupMemberRole Role { get; set; } = GroupMemberRole.Member;
    }
}
