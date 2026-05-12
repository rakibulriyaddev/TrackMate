using System.ComponentModel.DataAnnotations;

namespace TrackMate.Domain.DTOs
{
    public class RegisterModel
    {
        [Required]
        [MinLength(2, ErrorMessage = "Full name must be at least 2 characters")]
        public required string FullName { get; set; }

        [Required]
        [MinLength(3, ErrorMessage = "Username must be at least 3 characters")]
        [RegularExpression(@"^[a-zA-Z0-9_]+$",
            ErrorMessage = "Username can only contain letters, numbers, and underscores")]
        public required string Username { get; set; }

        [Required]
        [RegularExpression(
            @"^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[^a-zA-Z0-9\s]).{8,}$",
            ErrorMessage = "Password must be at least 8 characters and contain at least 1 uppercase letter, 1 lowercase letter, 1 number, and 1 special character")]
        public required string Password { get; set; }
    }
}