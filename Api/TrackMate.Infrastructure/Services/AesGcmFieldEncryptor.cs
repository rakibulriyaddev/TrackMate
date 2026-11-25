using System.Security.Cryptography;
using System.Text;
using Microsoft.Extensions.Configuration;
using TrackMate.Application.Interfaces;

namespace TrackMate.Infrastructure.Services
{
    /// <summary>
    /// AES-256-GCM field encryption. Output format: <c>"v1:" + base64(nonce[12] | ciphertext | tag[16])</c>.
    /// The version prefix leaves room for key rotation (a future "v2:" under a new key, with v1
    /// still decryptable). Key: <c>LocationEncryption:Key</c>, base64 of exactly 32 bytes —
    /// <c>LocationEncryption__Key</c> in the prod env file. Constructed eagerly at startup (the
    /// location migration resolves it), so a missing/invalid key fails the boot, not a request.
    /// </summary>
    public sealed class AesGcmFieldEncryptor : IFieldEncryptor
    {
        private const string VersionPrefix = "v1:";
        private const int NonceSize = 12;
        private const int TagSize = 16;

        private readonly byte[] _key;

        public AesGcmFieldEncryptor(IConfiguration configuration)
        {
            var encoded = configuration["LocationEncryption:Key"];
            if (string.IsNullOrWhiteSpace(encoded))
                throw new InvalidOperationException(
                    "LocationEncryption:Key is not configured (set LocationEncryption__Key to a base64 32-byte key).");

            try
            {
                _key = Convert.FromBase64String(encoded);
            }
            catch (FormatException)
            {
                throw new InvalidOperationException("LocationEncryption:Key is not valid base64.");
            }

            if (_key.Length != 32)
                throw new InvalidOperationException(
                    $"LocationEncryption:Key must decode to 32 bytes (AES-256), got {_key.Length}.");
        }

        public string Encrypt(byte[] plaintext, string associatedData)
        {
            var nonce = RandomNumberGenerator.GetBytes(NonceSize);
            var output = new byte[NonceSize + plaintext.Length + TagSize];
            var ciphertext = output.AsSpan(NonceSize, plaintext.Length);
            var tag = output.AsSpan(NonceSize + plaintext.Length, TagSize);
            nonce.CopyTo(output, 0);

            // AesGcm instances aren't documented as thread-safe; one per call is cheap.
            using var aes = new AesGcm(_key, TagSize);
            aes.Encrypt(nonce, plaintext, ciphertext, tag, Encoding.UTF8.GetBytes(associatedData));

            return VersionPrefix + Convert.ToBase64String(output);
        }

        public byte[] Decrypt(string ciphertext, string associatedData)
        {
            if (!ciphertext.StartsWith(VersionPrefix, StringComparison.Ordinal))
                throw new CryptographicException("Unknown field-encryption version.");

            var input = Convert.FromBase64String(ciphertext[VersionPrefix.Length..]);
            if (input.Length < NonceSize + TagSize)
                throw new CryptographicException("Ciphertext is too short.");

            var plainLength = input.Length - NonceSize - TagSize;
            var nonce = input.AsSpan(0, NonceSize);
            var body = input.AsSpan(NonceSize, plainLength);
            var tag = input.AsSpan(NonceSize + plainLength, TagSize);
            var plaintext = new byte[plainLength];

            using var aes = new AesGcm(_key, TagSize);
            aes.Decrypt(nonce, body, tag, plaintext, Encoding.UTF8.GetBytes(associatedData));
            return plaintext;
        }
    }
}
