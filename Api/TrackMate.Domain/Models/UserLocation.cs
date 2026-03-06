using System;
using System.Collections.Generic;
using System.Text;

namespace TrackMate.Domain.Models
{
    public class UserLocation : RepositoryItem
    {
        public double Latitude { get; set; }
        public double Longitude { get; set; }
        public double Accuracy { get; set; }
        public DateTime LastUpdated { get; set; }
        protected override string GetId()
        {
            return Id;
        }
    }
}
