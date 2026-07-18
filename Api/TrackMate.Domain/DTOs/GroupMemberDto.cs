using TrackMate.Domain.Models;

namespace TrackMate.Domain.DTOs
{
    public class GroupMemberDto
    {
        public required string UserId { get; set; }
        public string? Name { get; set; }
        public string? PhotoUrl { get; set; }
        public GroupMemberRole Role { get; set; }
        public LocationDto? Location { get; set; }
    }
}
