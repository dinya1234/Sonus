package gng.android.app.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import gng.android.data.repository.AdminRepository
import gng.android.data.repository.AdminRepositoryImpl
import gng.android.data.repository.AttachmentFileReader
import gng.android.data.repository.ChatRepository
import gng.android.data.repository.ChatRepositoryImpl
import gng.android.data.repository.ContentResolverAttachmentFileReader
import gng.android.data.repository.ConcertRepository
import gng.android.data.repository.ConcertRepositoryImpl
import gng.android.data.repository.ContentResolverDocumentFileWriter
import gng.android.data.repository.DashboardRepository
import gng.android.data.repository.DashboardRepositoryImpl
import gng.android.data.repository.DocumentFileWriter
import gng.android.data.repository.DocumentRepository
import gng.android.data.repository.DocumentRepositoryImpl
import gng.android.data.repository.ManagerRepository
import gng.android.data.repository.ManagerRepositoryImpl
import gng.android.data.repository.MerchRepository
import gng.android.data.repository.MerchRepositoryImpl
import gng.android.data.repository.ProfileRepository
import gng.android.data.repository.ProfileRepositoryImpl
import gng.android.data.repository.RiderRepository
import gng.android.data.repository.RiderRepositoryImpl
import gng.android.data.repository.ScanRepository
import gng.android.data.repository.ScanRepositoryImpl
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindConcertRepository(impl: ConcertRepositoryImpl): ConcertRepository

    @Binds
    @Singleton
    abstract fun bindProfileRepository(impl: ProfileRepositoryImpl): ProfileRepository

    @Binds
    @Singleton
    abstract fun bindManagerRepository(impl: ManagerRepositoryImpl): ManagerRepository

    @Binds
    @Singleton
    abstract fun bindScanRepository(impl: ScanRepositoryImpl): ScanRepository

    @Binds
    @Singleton
    abstract fun bindMerchRepository(impl: MerchRepositoryImpl): MerchRepository

    @Binds
    @Singleton
    abstract fun bindDashboardRepository(impl: DashboardRepositoryImpl): DashboardRepository

    @Binds
    @Singleton
    abstract fun bindRiderRepository(impl: RiderRepositoryImpl): RiderRepository

    @Binds
    @Singleton
    abstract fun bindAdminRepository(impl: AdminRepositoryImpl): AdminRepository

    @Binds
    @Singleton
    abstract fun bindChatRepository(impl: ChatRepositoryImpl): ChatRepository

    @Binds
    @Singleton
    abstract fun bindAttachmentFileReader(
        impl: ContentResolverAttachmentFileReader,
    ): AttachmentFileReader

    @Binds
    @Singleton
    abstract fun bindDocumentRepository(impl: DocumentRepositoryImpl): DocumentRepository

    @Binds
    @Singleton
    abstract fun bindDocumentFileWriter(
        impl: ContentResolverDocumentFileWriter,
    ): DocumentFileWriter
}
