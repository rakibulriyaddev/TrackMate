using TrackMate.Domain.Models;

namespace TrackMate.Domain.DTOs
{
    public class BulkAddMembersRequest
    {
        public required List<string> MemberUserIds { get; set; }
        public GroupMemberRole Role { get; set; } = GroupMemberRole.Member;
    }
}
