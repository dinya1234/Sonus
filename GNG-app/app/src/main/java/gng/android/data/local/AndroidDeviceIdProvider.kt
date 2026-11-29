package gng.android.data.local

import android.annotation.SuppressLint
import android.content.Context
import android.provider.Settings
import dagger.hilt.android.qualifiers.ApplicationContext
import gng.android.core.push.DeviceIdProvider
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidDeviceIdProvider @Inject constructor(
    @ApplicationContext private val context: Context,
) : DeviceIdProvider {

    @SuppressLint("HardwareIds")
    override fun get(): String =
        Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID).orEmpty()
}
