package im.spaces.nativeapp

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import im.spaces.nativeapp.core.SpacesApi

class SpacesNativeApp : Application(), ImageLoaderFactory {
    override fun onCreate() {
        super.onCreate()
        SpacesApi.init(this)
        im.spaces.nativeapp.player.MusicStore.init(this)
        im.spaces.nativeapp.player.PlayerController.init(this)
    }

    /** Картинки грузятся тем же клиентом, что и API: с cookie-сессией и нужным User-Agent. */
    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this).okHttpClient { SpacesApi.httpClient }.crossfade(true).build()
}
