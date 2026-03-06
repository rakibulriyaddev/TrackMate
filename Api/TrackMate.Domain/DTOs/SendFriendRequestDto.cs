namespace TrackMate.Domain.DTOs
{
    public class SendFriendRequestDto
    {
        public required string SenderUsername { get; set; }
        public required string ReceiverUsername { get; set; }
    }
}
