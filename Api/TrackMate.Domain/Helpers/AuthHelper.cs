using System;
using System.Collections.Generic;
using System.Text;
using TrackMate.Domain.Extesnsions;
using TrackMate.Domain.Models;

namespace TrackMate.Domain.Helpers
{
    public class AuthHelper
    {
        public static string GetAuthId(AuthType authType, string identifier)
        {
            return $"{authType}/{identifier}".ChecksumId();
        }
    }
}
