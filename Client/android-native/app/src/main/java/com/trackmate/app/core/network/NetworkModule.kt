package com.trackmate.app.core.network

import com.trackmate.app.BuildConfig
import com.trackmate.app.data.remote.AppApi
import com.trackmate.app.data.remote.AuthApi
import com.trackmate.app.data.remote.ChatApi
import com.trackmate.app.data.remote.DeviceTokenApi
import com.trackmate.app.data.remote.OsrmApi
import com.trackmate.app.data.remote.SocialApi
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Qualifier
import javax.inject.Singleton

/** OkHttpClient/Retrofit that adds the Bearer header and retries once via [TokenAuthenticator]. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class MainClient

/**
 * OkHttpClient/Retrofit with no auth interceptor/authenticator at all — used
 * only for `/api/auth/signin/oauth`, `/api/auth/refresh` and the `/api/app`
 * endpoints, so the refresh call itself can never trigger [TokenAuthenticator]
 * recursively.
 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class RefreshClient

/**
 * Plain OkHttpClient for [com.trackmate.app.data.realtime.ChatHubClient]'s raw WebSocket —
 * no [AuthInterceptor]/[TokenAuthenticator] (the hub takes its JWT as a `?access_token=`
 * query param, not a header, and re-reads it fresh per connect attempt itself), no read
 * timeout (a long-lived socket must not be killed by the default per-read timeout), and a
 * short OkHttp-level ping interval as transport-layer keepalive so a silently-dead socket
 * (e.g. behind the local nginx reverse proxy) is detected and torn down promptly — this is
 * independent of and in addition to the SignalR JSON hub-protocol's own type-6 Ping messages.
 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class WebSocketClient

/**
 * OkHttpClient/Retrofit for the public OSRM demo routing server — no auth interceptor/
 * authenticator and a different base URL than the app's own API, mirroring `map_tab.dart`'s
 * fresh, unshared `Dio()` instance used only for in-app navigation routing.
 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class OsrmClient

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    @Provides
    @Singleton
    fun provideLoggingInterceptor(): HttpLoggingInterceptor =
        HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BODY
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
        }

    @Provides
    @Singleton
    @RefreshClient
    fun provideRefreshOkHttpClient(
        logging: HttpLoggingInterceptor,
        globalErrorInterceptor: GlobalErrorInterceptor,
    ): OkHttpClient =
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .addInterceptor(globalErrorInterceptor)
            .addInterceptor(logging)
            .build()

    @Provides
    @Singleton
    @MainClient
    fun provideMainOkHttpClient(
        logging: HttpLoggingInterceptor,
        authInterceptor: AuthInterceptor,
        tokenAuthenticator: TokenAuthenticator,
        globalErrorInterceptor: GlobalErrorInterceptor,
    ): OkHttpClient =
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .addInterceptor(authInterceptor)
            .authenticator(tokenAuthenticator)
            .addInterceptor(globalErrorInterceptor)
            .addInterceptor(logging)
            .build()

    @Provides
    @Singleton
    @WebSocketClient
    fun provideWebSocketOkHttpClient(logging: HttpLoggingInterceptor): OkHttpClient =
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.SECONDS)
            .pingInterval(20, TimeUnit.SECONDS)
            .addInterceptor(logging)
            .build()

    @Provides
    @Singleton
    @RefreshClient
    fun provideRefreshRetrofit(@RefreshClient client: OkHttpClient): Retrofit =
        Retrofit.Builder()
            .baseUrl(BuildConfig.API_BASE_URL)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()

    @Provides
    @Singleton
    @MainClient
    fun provideMainRetrofit(@MainClient client: OkHttpClient): Retrofit =
        Retrofit.Builder()
            .baseUrl(BuildConfig.API_BASE_URL)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()

    // AuthApi and AppApi are only ever called unauthenticated (sign-in, refresh,
    // version, authenticate-with-explicit-header) — both are bound to the
    // refresh-only Retrofit so TokenAuthenticator can safely depend on AuthApi
    // without any risk of recursing into itself.
    @Provides
    @Singleton
    fun provideAuthApi(@RefreshClient retrofit: Retrofit): AuthApi =
        retrofit.create(AuthApi::class.java)

    @Provides
    @Singleton
    fun provideAppApi(@RefreshClient retrofit: Retrofit): AppApi =
        retrofit.create(AppApi::class.java)

    // SocialApi needs the Bearer header + 401 auto-refresh, so it's bound to
    // the main (authenticated) Retrofit instance.
    @Provides
    @Singleton
    fun provideSocialApi(@MainClient retrofit: Retrofit): SocialApi =
        retrofit.create(SocialApi::class.java)

    // ChatApi shares the same auth requirements as SocialApi (POST/PUT are [Authorize],
    // GET isn't but sharing the authenticated client is harmless).
    @Provides
    @Singleton
    fun provideChatApi(@MainClient retrofit: Retrofit): ChatApi =
        retrofit.create(ChatApi::class.java)

    // DeviceTokenApi's endpoints are both [Authorize], so it's bound to the main
    // (authenticated) Retrofit instance, same as SocialApi/ChatApi.
    @Provides
    @Singleton
    fun provideDeviceTokenApi(@MainClient retrofit: Retrofit): DeviceTokenApi =
        retrofit.create(DeviceTokenApi::class.java)

    @Provides
    @Singleton
    @OsrmClient
    fun provideOsrmOkHttpClient(logging: HttpLoggingInterceptor): OkHttpClient =
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .addInterceptor(logging)
            .build()

    @Provides
    @Singleton
    @OsrmClient
    fun provideOsrmRetrofit(@OsrmClient client: OkHttpClient): Retrofit =
        Retrofit.Builder()
            .baseUrl("https://router.project-osrm.org/")
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()

    @Provides
    @Singleton
    fun provideOsrmApi(@OsrmClient retrofit: Retrofit): OsrmApi =
        retrofit.create(OsrmApi::class.java)
}
