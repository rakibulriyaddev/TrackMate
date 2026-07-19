namespace TrackMate.Domain.DTOs
{
    public class NearbyUserDto
    {
        public required string Id { get; set; }
        public required string Name { get; set; }
        public string? FullName { get; set; }
        public string? PhotoUrl { get; set; }
        public double DistanceMeters { get; set; }
    }
}
