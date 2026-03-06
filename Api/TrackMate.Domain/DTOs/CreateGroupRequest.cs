namespace TrackMate.Domain.DTOs
{
    public class CreateGroupRequest
    {
        public required string Name { get; set; }
        public List<string>? MemberUserIds { get; set; }
    }
}
