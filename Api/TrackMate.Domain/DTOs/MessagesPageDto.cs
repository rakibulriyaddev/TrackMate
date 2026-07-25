namespace TrackMate.Domain.DTOs
{
    public class MessagesPageDto
    {
        public required List<MessageDto> Messages { get; set; }
        public bool HasMore { get; set; }
        public int? NextCursor { get; set; }
    }
}
