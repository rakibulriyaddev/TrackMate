namespace TrackMate.Domain.DTOs
{
    public class FriendRequestDto
    {
        public required string Id { get; set; }
        public required string SenderUsername { get; set; }
        public required string ReceiverUsername { get; set; }
        public required string Status { get; set; }
    }
}
