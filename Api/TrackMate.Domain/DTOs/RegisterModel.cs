
namespace TrackMate.Domain.DTOs
{
    public class RegisterModel
    {
        public required string FullName { get; set; }
        public required string Username { get; set; }
        public required string Password { get; set; }
    }
}