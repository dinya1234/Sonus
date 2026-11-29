package gng.android.app.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import gng.android.core.auth.TokenStore
import gng.android.core.push.DeviceIdProvider
import gng.android.core.push.PushTokenStore
import gng.android.data.local.AndroidDeviceIdProvider
import gng.android.data.local.EncryptedTokenStore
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
