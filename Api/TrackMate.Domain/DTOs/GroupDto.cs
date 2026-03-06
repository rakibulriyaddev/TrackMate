namespace TrackMate.Domain.DTOs
{
    public class GroupDto
    {
        public required string Id { get; set; }
        public required string Name { get; set; }
        public List<GroupMemberDto> Members { get; set; } = [];
    }
}
