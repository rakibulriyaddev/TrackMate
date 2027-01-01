namespace TrackMate.Api.Extensions
{
    /// <summary>
    /// Names of the rate-limit policies registered in <see cref="ServiceExtensions.AddRateLimiting"/>,
    /// for use in <c>[EnableRateLimiting(...)]</c>.
    /// </summary>
    public static class RateLimitPolicies
    {
        /// <summary>OAuth sign-in and token refresh — 5/min per IP.</summary>
        public const string Login = "login";

        /// <summary>Splash-screen cold-start auth check (may rotate tokens) — 30/min per IP.</summary>
        public const string AppAuth = "app-auth";

        /// <summary>Sending a chat message (text or voice, main stream or thread) — token bucket per user, ~30/min with a burst of 10.</summary>
        public const string ChatSend = "chat-send";

        /// <summary>Editing, deleting, reacting to or marking as played a chat message — 60/min per user.</summary>
        public const string ChatAction = "chat-action";

        /// <summary>Uploading the caller's own location — 6/min per user (the client sends every 30 s).</summary>
        public const string Location = "location";
    }
}
