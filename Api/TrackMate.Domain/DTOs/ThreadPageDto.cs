namespace TrackMate.Domain.DTOs
{
    /// <summary>A page of thread replies (ascending) plus the thread's root message.
    /// Pagination mirrors <see cref="MessagesPageDto"/>: pass <see cref="NextCursor"/> as
    /// <c>beforeOrder</c> for the next older page.</summary>
    public class ThreadPageDto
    {
        public required MessageDto Root { get; set; }
        public required List<MessageDto> Replies { get; set; }
        public bool HasMore { get; set; }
        public int? NextCursor { get; set; }
    }
}
