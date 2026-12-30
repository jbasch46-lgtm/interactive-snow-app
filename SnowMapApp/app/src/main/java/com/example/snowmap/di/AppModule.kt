package com.example.snowmap.di

import android.content.Context
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.Cache
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import java.io.File
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideOkHttpClient(@ApplicationContext context: Context): OkHttpClient {
        val httpCache = Cache(
            directory = File(context.cacheDir, "http_cache"),
            maxSize = 100L * 1024 * 1024  // a snow depth grid is about 10 MB
        )

        return OkHttpClient.Builder()
            .cache(httpCache)
            // Keep good answers for a while even if the server says no-cache. Failures are never
            // kept, so Retry really retries. The latest maps and grid go stale sooner.
            .addNetworkInterceptor { chain ->
                val request = chain.request()
                val response = chain.proceed(request)
                val dated = request.url.queryParameter("dy") != null ||
                    "TTNATS" in request.url.encodedPath
                // The map server reports problems as a web page with status 200
                val notAMap = request.url.encodedPath.endsWith("map_only.php") &&
                    response.body?.contentType()?.type != "image"
                val cacheControl = when {
                    response.code != 304 && (!response.isSuccessful || notAMap) -> "no-store"
                    dated -> "max-age=3600, public"
                    else -> "max-age=900, public"
                }
                response.newBuilder().header("Cache-Control", cacheControl).build()
            }
            .addInterceptor(
                HttpLoggingInterceptor().apply {
                    level = HttpLoggingInterceptor.Level.BASIC
                }
            )
            .build()
    }

    @Provides
    @Singleton
    fun provideImageLoader(
        @ApplicationContext context: Context,
        okHttpClient: OkHttpClient
    ): ImageLoader {
        return ImageLoader.Builder(context)
            .okHttpClient { okHttpClient }
            .memoryCache {
                MemoryCache.Builder(context)
                    .maxSizePercent(0.25) // 25% of available memory
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(context.cacheDir, "image_cache"))
                    .maxSizeBytes(100L * 1024 * 1024) // 100 MB disk image cache
                    .build()
            }
            .crossfade(true)
            .build()
    }
}
