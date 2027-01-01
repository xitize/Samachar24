package com.kshitiz.samachar24.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.Cache
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
class NetworkModule {
    @Provides
    @Singleton
    fun provideOkhttpClient(@ApplicationContext appContext: Context): OkHttpClient {
        val loggingInterceptor = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.NONE
        }
        return OkHttpClient.Builder().addInterceptor(loggingInterceptor)
            .addNetworkInterceptor(RevalidateInterceptor)
            .cache(Cache(File(appContext.cacheDir, "http_cache"), HTTP_CACHE_BYTES))
            .connectTimeout(30, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS).build()
    }
}

private const val HTTP_CACHE_BYTES = 20L * 1024L * 1024L

/**
 * Makes cached responses revalidate with the server on every request. Unchanged feeds then cost a
 * short 304 reply, and pull-to-refresh never shows a stale feed because of a server's max-age.
 */
internal object RevalidateInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val response = chain.proceed(chain.request())
        if (response.cacheControl.noStore) return response
        return response.newBuilder()
            .header("Cache-Control", "no-cache")
            .removeHeader("Pragma")
            .build()
    }
}
