using System;
using System.Collections.Generic;
using System.Security.Cryptography;
using System.Text;

namespace TrackMate.Domain.Extesnsions
{
    public static class ChecksumExtension
    {
        public static string Checksum(this byte[] bytes)
        {
            var md5 = MD5.Create();
            var hashValue = md5.ComputeHash(bytes);
            var sbuilder = new StringBuilder();
            for (int i = 0; i < hashValue.Length; i++)
            {
                sbuilder.Append(hashValue[i].ToString("X2"));
            }
            md5.Clear();
            return sbuilder.ToString();
        }
        public static string Checksum(this string source)
        {
            return Checksum(source.GetBytes());
        }

        public static string ChecksumId(this string source)
        {
            return Checksum(source.GetBytes()).ToLower();
        }
    }
}
