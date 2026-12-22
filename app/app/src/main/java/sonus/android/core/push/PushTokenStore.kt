package sonus.android.core.push

interface PushTokenStore {
    val fcmToken: String?
    val deviceTokenId: String?

    fun saveFcmToken(token: String)

    fun saveDeviceTokenId(id: String?)

    fun clearDeviceToken()
}
