package com.s2by.files

import android.app.Application
import android.os.Build
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.gif.AnimatedImageDecoder
import coil3.gif.GifDecoder
import coil3.request.crossfade
import coil3.svg.SvgDecoder
import coil3.video.VideoFrameDecoder
import com.s2by.files.core.media.ApkIconFetcher
import com.s2by.files.core.media.ApkIconKeyer
import com.s2by.files.core.remote.SafFileSystem
import com.s2by.files.core.root.RootManager
import com.s2by.files.core.shizuku.ShizukuManager
import com.s2by.files.core.sound.SoundPoolDevice
import com.s2by.files.core.sound.UiSounds
import com.s2by.files.core.util.Formatters
import com.s2by.files.core.vault.Vault
import com.s2by.files.ui.i18n.AppLocales
import com.s2by.files.ui.security.AppLock
import com.s2by.files.core.util.PerfLog

class StrataApp : Application(), SingletonImageLoader.Factory {

    override fun onCreate() {
        super.onCreate()
        PerfLog.init(this)
        AppLocales.install(this)
        Formatters.locale = resources.configuration.locales[0]
        Vault.init(filesDir, cacheDir)
        AppLock.track(this)
        RootManager.init(this)
        SafFileSystem.appContext = this
        runCatching { ShizukuManager.init(this) }
        runCatching { UiSounds.device = SoundPoolDevice(this).also { it.trackActivities(this) } }
        PerfLog.i("startup", "Application.onCreate done")
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components {
                add(VideoFrameDecoder.Factory())
                if (Build.VERSION.SDK_INT >= 28) add(AnimatedImageDecoder.Factory()) else add(GifDecoder.Factory())
                add(SvgDecoder.Factory())
                add(ApkIconFetcher.Factory())
                add(ApkIconKeyer())
            }
            .crossfade(true)
            .build()
}
