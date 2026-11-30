@file:OptIn(UnstableApi::class)

package com.anmedia.player.network

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheKeyFactory
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import java.io.File

/**
 * On-disk cache of streamed media, so playing the same YouTube song again (repeat, playlists,
 * going back a track) comes from storage instead of downloading it again.
 *
 * YouTube CDN URLs are signed and change every time a video is resolved, so caching by URL
 * would never hit. Instead googlevideo.com requests are keyed by the stream's format (itag),
 * byte length (clen) and last-modified time (lmt), which together identify the exact encoded
 * file and stay the same across re-resolutions.
 */
object MediaCache {

    private const val MAX_BYTES = 300L * 1024 * 1024

    @Volatile
    private var cache: SimpleCache? = null

    private fun get(context: Context): SimpleCache =
        cache ?: synchronized(this) {
            cache ?: SimpleCache(
                File(context.cacheDir, "media"),
                LeastRecentlyUsedCacheEvictor(MAX_BYTES),
                StandaloneDatabaseProvider(context)
            ).also { cache = it }
        }

    private val keyFactory = CacheKeyFactory { dataSpec: DataSpec ->
        youtubeKey(dataSpec.uri) ?: dataSpec.key ?: dataSpec.uri.toString()
    }

    private fun youtubeKey(uri: Uri): String? {
        val host = uri.host ?: return null
        if (!host.endsWith("googlevideo.com")) return null
        val itag = uri.getQueryParameter("itag") ?: return null
        val clen = uri.getQueryParameter("clen") ?: return null
        val lmt = uri.getQueryParameter("lmt").orEmpty()
        return "yt:$itag:$clen:$lmt"
    }

    fun dataSourceFactory(context: Context, upstream: DataSource.Factory): DataSource.Factory =
        CacheDataSource.Factory()
            .setCache(get(context.applicationContext))
            .setUpstreamDataSourceFactory(upstream)
            .setCacheKeyFactory(keyFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
}
