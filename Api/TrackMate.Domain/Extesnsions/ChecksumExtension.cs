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

        public static string ChecksumId(this string source)
        {
            return Checksum(source.GetBytes()).ToLower();
        }

        /// <summary>
        /// Lowercase hex SHA-256 of the string's bytes. For secrets that must be looked up but
        /// never stored as-is (e.g. refresh tokens) — not for deterministic IDs, use
        /// <see cref="ChecksumId"/> for those.
        /// </summary>
        public static string Sha256Hex(this string source)
        {
            // UTF-8, not StringExtension.GetBytes (raw UTF-16 chars): a standard encoding keeps
            // the hash reproducible outside this codebase (ops scripts, other services).
            return Convert.ToHexString(SHA256.HashData(Encoding.UTF8.GetBytes(source))).ToLowerInvariant();
        }
    }
}
