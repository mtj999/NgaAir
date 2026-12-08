package com.ngaair.client.data.network

import com.ngaair.client.NgaAirApp
import okhttp3.Cache
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

/** 共享 OkHttp：版块/帖子请求走这里，自动带会话 Cookie。 */
object NgaHttp {
    val cookieJar = NgaCookieJar()

    /** 全站统一官方 Android UA（浏览器 UA 会 403）。 */
    const val USER_AGENT = "Nga_Official/80024(Android12)"

    /** GET 响应磁盘缓存上限。 */
    private const val CACHE_MAX_BYTES = 50L * 1024L * 1024L

    private val defaultHeaders = Interceptor { chain ->
        val req = chain.request().newBuilder()
            .header("User-Agent", USER_AGENT)
            .header("X-User-Agent", USER_AGENT)
            .header("Accept", "application/json, text/plain, */*")
            .build()
        chain.proceed(req)
    }

    val client: OkHttpClient by lazy {
        val cacheDir = File(NgaAirApp.instance.cacheDir, "okhttp").also { it.mkdirs() }
        OkHttpClient.Builder()
            .cookieJar(cookieJar)
            .cache(Cache(cacheDir, CACHE_MAX_BYTES))
            .addInterceptor(defaultHeaders)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    /** 设置「清理缓存」时可调用；不影响 Cookie。 */
    fun clearDiskCache() {
        runCatching { client.cache?.evictAll() }
    }
}
