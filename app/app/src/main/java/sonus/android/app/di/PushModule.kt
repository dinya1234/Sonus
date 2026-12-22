package sonus.android.app.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import sonus.android.core.push.FirebasePushTokenSource
import sonus.android.core.push.PushTokenSource
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class PushModule {

    @Binds
    @Singleton
    abstract fun bindPushTokenSource(impl: FirebasePushTokenSource): PushTokenSource
}
