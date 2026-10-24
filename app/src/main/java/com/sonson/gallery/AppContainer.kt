package com.sonson.gallery

import android.app.Application
import android.os.Environment
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.gif.AnimatedImageDecoder
import coil3.video.VideoFrameDecoder
import com.sonson.gallery.data.files.FileSource
import kotlinx.coroutines.Dispatchers
import java.io.File

/** Manual dependency container (no DI framework at tier T1). */
class AppContainer {
    val fileSource = FileSource(Dispatchers.IO)
    val storageRoot: File get() = Environment.getExternalStorageDirectory()
}

class GalleryApp : Application(), SingletonImageLoader.Factory {
    val container = AppContainer()

    // Thumbnails and the viewer share one loader: animated GIF/WebP (ImageDecoder, API 28+, so always on minSdk 34)
    // and a first-frame decoder for videos.
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components {
                add(AnimatedImageDecoder.Factory())
                add(VideoFrameDecoder.Factory())
            }
            .build()
}
