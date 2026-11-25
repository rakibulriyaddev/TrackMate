namespace TrackMate.Application.Interfaces
{
    /// <summary>
    /// Authenticated symmetric encryption for individual sensitive fields stored in Mongo.
    /// <paramref name="associatedData"/> (e.g. the owning userId) is bound into the ciphertext:
    /// decrypting with different associated data fails, so a ciphertext can't be copied onto
    /// another user's document.
    /// </summary>
    public interface IFieldEncryptor
    {
        string Encrypt(byte[] plaintext, string associatedData);

        /// <summary>Throws <see cref="System.Security.Cryptography.CryptographicException"/> if the
        /// ciphertext was tampered with, encrypted under another key, or bound to other associated data.</summary>
        byte[] Decrypt(string ciphertext, string associatedData);
    }
}
