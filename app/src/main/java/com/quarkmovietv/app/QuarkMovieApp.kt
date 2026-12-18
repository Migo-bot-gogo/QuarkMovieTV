package com.quarkmovietv.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.quarkmovietv.app.data.network.HttpClients

class QuarkMovieApp : Application(), ImageLoaderFactory {
    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .okHttpClient { HttpClients.imageClient }
            .crossfade(true)
            .build()
    }
}
