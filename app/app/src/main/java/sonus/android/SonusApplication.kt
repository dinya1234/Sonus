package sonus.android

import android.app.Application
import coil.Coil
import coil.ImageLoader
import dagger.hilt.android.HiltAndroidApp
import sonus.android.core.push.PushNotifications
import javax.inject.Inject

@HiltAndroidApp
class SonusApplication : Application() {

    @Inject
    lateinit var imageLoader: ImageLoader

    override fun onCreate() {
        super.onCreate()
        Coil.setImageLoader(imageLoader)
        PushNotifications.ensureChannel(this)
    }
}
