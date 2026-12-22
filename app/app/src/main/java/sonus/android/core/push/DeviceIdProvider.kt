package sonus.android.core.push

fun interface DeviceIdProvider {
    fun get(): String
}
