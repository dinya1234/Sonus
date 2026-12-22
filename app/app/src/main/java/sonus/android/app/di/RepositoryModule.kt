package sonus.android.app.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import sonus.android.data.repository.AdminRepository
import sonus.android.data.repository.AdminRepositoryImpl
import sonus.android.data.repository.AttachmentFileReader
import sonus.android.data.repository.ChatRepository
import sonus.android.data.repository.ChatRepositoryImpl
import sonus.android.data.repository.ContentResolverAttachmentFileReader
import sonus.android.data.repository.ConcertRepository
import sonus.android.data.repository.ConcertRepositoryImpl
import sonus.android.data.repository.ContentResolverDocumentFileWriter
import sonus.android.data.repository.DashboardRepository
import sonus.android.data.repository.DashboardRepositoryImpl
import sonus.android.data.repository.DocumentFileWriter
import sonus.android.data.repository.DocumentRepository
import sonus.android.data.repository.DocumentRepositoryImpl
import sonus.android.data.repository.ManagerRepository
import sonus.android.data.repository.ManagerRepositoryImpl
import sonus.android.data.repository.MerchRepository
import sonus.android.data.repository.MerchRepositoryImpl
import sonus.android.data.repository.ProfileRepository
import sonus.android.data.repository.ProfileRepositoryImpl
import sonus.android.data.repository.RiderRepository
import sonus.android.data.repository.RiderRepositoryImpl
import sonus.android.data.repository.ScanRepository
import sonus.android.data.repository.ScanRepositoryImpl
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
