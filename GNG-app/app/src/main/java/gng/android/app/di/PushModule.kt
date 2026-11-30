package gng.android.app.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import gng.android.core.push.FirebasePushTokenSource
import gng.android.core.push.PushTokenSource
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class PushModule {

    @Binds
    @Singleton
    abstract fun bindPushTokenSource(impl: FirebasePushTokenSource): PushTokenSource
}
