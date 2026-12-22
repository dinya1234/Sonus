package sonus.android.app.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import sonus.android.core.auth.TokenStore
import sonus.android.core.push.DeviceIdProvider
import sonus.android.core.push.PushTokenStore
import sonus.android.data.local.AndroidDeviceIdProvider
import sonus.android.data.local.EncryptedTokenStore
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class StorageModule {

    @Binds
    @Singleton
    abstract fun bindTokenStore(impl: EncryptedTokenStore): TokenStore

    @Binds
    @Singleton
    abstract fun bindPushTokenStore(impl: EncryptedTokenStore): PushTokenStore

    @Binds
    @Singleton
    abstract fun bindDeviceIdProvider(impl: AndroidDeviceIdProvider): DeviceIdProvider
}
