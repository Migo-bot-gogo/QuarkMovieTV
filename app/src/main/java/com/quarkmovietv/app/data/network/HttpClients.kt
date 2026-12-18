package com.quarkmovietv.app.data.network

import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

object HttpClients {
    const val DESKTOP_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
    const val MOBILE_UA =
        "Mozilla/5.0 (iPhone; CPU iPhone OS 17_5 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.5 Mobile/15E148 Safari/604.1"

    val defaultClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    val noRedirectClient: OkHttpClient by lazy {
        defaultClient.newBuilder()
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }

    val imageClient: OkHttpClient by lazy {
        defaultClient.newBuilder()
            .addInterceptor { chain ->
                val req = chain.request()
                val host = req.url.host
                val builder = req.newBuilder()
                    .header("User-Agent", DESKTOP_UA)
                if (host.contains("doubanio.com") || host.contains("douban.com")) {
                    builder.header("Referer", "https://movie.douban.com/")
                }
                chain.proceed(builder.build())
            }
            .build()
    }
}
