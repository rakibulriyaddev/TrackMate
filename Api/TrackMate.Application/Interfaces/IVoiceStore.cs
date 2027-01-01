namespace TrackMate.Application.Interfaces
{
    /// <summary>
    /// Storage for the audio bytes of voice messages. Callers own access control — nothing here
    /// checks who is asking.
    /// </summary>
    public interface IVoiceStore
    {
        /// <summary>Stores the audio and returns the id to keep in <c>VoiceAttachment.FileId</c>.</summary>
        Task<string> SaveAsync(Stream audio, string fileName);

        /// <summary>Opens the audio for reading, or null if it no longer exists. The caller
        /// disposes the stream.</summary>
        Task<Stream?> OpenReadAsync(string fileId);

        /// <summary>Best-effort delete: a failure is logged, never thrown, because the message it
        /// belonged to is already gone for users by the time this runs.</summary>
        Task DeleteAsync(string fileId);
    }
}
