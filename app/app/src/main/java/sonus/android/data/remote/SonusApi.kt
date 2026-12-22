package sonus.android.data.remote

import sonus.android.data.remote.dto.AccessListEntryRequestDto
import sonus.android.data.remote.dto.AccessListEntryResponseDto
import sonus.android.data.remote.dto.AssignEmploymentRequestDto
import sonus.android.data.remote.dto.BooleanFlagRequest
import sonus.android.data.remote.dto.ChatResponseDto
import sonus.android.data.remote.dto.CreateUserRequestDto
import sonus.android.data.remote.dto.ConcertDocumentResponseDto
import sonus.android.data.remote.dto.ConcertPinnedInfoRequestDto
import sonus.android.data.remote.dto.ConcertRequestDto
import sonus.android.data.remote.dto.ConcertResponseDto
import sonus.android.data.remote.dto.ConcertStatsResponseDto
import sonus.android.data.remote.dto.ConcertStatusRequestDto
import sonus.android.data.remote.dto.CreateChatRequestDto
import sonus.android.data.remote.dto.CreateTableDocumentRequestDto
import sonus.android.data.remote.dto.DashboardResponseDto
import sonus.android.data.remote.dto.DeviceTokenRequestDto
import sonus.android.data.remote.dto.DeviceTokenResponseDto
import sonus.android.data.remote.dto.EmploymentResponseDto
import sonus.android.data.remote.dto.GuideResponseDto
import sonus.android.data.remote.dto.MerchItemRequestDto
import sonus.android.data.remote.dto.MerchItemResponseDto
import sonus.android.data.remote.dto.MerchOperationResponseDto
import sonus.android.data.remote.dto.MerchStatsResponseDto
import sonus.android.data.remote.dto.MessagePageResponseDto
import sonus.android.data.remote.dto.MessageResponseDto
import sonus.android.data.remote.dto.PageResponseDto
import sonus.android.data.remote.dto.PurchaseRiderItemRequestDto
import sonus.android.data.remote.dto.RefreshTokenRequestDto
import sonus.android.data.remote.dto.RiderItemRequestDto
import sonus.android.data.remote.dto.RiderItemResponseDto
import sonus.android.data.remote.dto.RiderResponseDto
import sonus.android.data.remote.dto.ScanTicketRequestDto
import sonus.android.data.remote.dto.SellMerchRequestDto
import sonus.android.data.remote.dto.SendMessageRequestDto
import sonus.android.data.remote.dto.TicketImportRequestDto
import sonus.android.data.remote.dto.TicketImportResponseDto
import sonus.android.data.remote.dto.TestTicketResponseDto
import sonus.android.data.remote.dto.TicketScanResponseDto
import sonus.android.data.remote.dto.TimingRequestDto
import sonus.android.data.remote.dto.TimingResponseDto
import sonus.android.data.remote.dto.TypingRequestDto
import sonus.android.data.remote.dto.UpdateChatRequestDto
import sonus.android.data.remote.dto.UpdateDocumentRequestDto
import sonus.android.data.remote.dto.UpdateEmploymentRoleRequestDto
import sonus.android.data.remote.dto.UpdateMessageRequestDto
import sonus.android.data.remote.dto.UpdateProfileRequestDto
import sonus.android.data.remote.dto.UserPresenceResponseDto
import sonus.android.data.remote.dto.UserResponseDto
import sonus.android.data.remote.dto.UserSummaryDto
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming

interface SonusApi {

    @POST("auth/logout")
    suspend fun logout(@Body body: RefreshTokenRequestDto): Response<Unit>

    @GET("users")
    suspend fun getUsers(
        @Query("query") query: String? = null,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 50,
    ): PageResponseDto<UserSummaryDto>

    @GET("users/me")
    suspend fun getMe(): UserResponseDto

    @PUT("users/me")
    suspend fun updateMe(@Body body: UpdateProfileRequestDto): UserResponseDto

    @POST("users/me/device-tokens")
    suspend fun registerDeviceToken(@Body body: DeviceTokenRequestDto): DeviceTokenResponseDto

    @GET("users/me/device-tokens")
    suspend fun getDeviceTokens(): List<DeviceTokenResponseDto>

    @DELETE("users/me/device-tokens/{tokenId}")
    suspend fun deleteDeviceToken(@Path("tokenId") tokenId: String): Response<Unit>

    @Multipart
    @POST("users/me/avatar")
    suspend fun uploadAvatar(@Part file: MultipartBody.Part): UserResponseDto

    @DELETE("users/me/avatar")
    suspend fun deleteAvatar(): Response<Unit>

    @Streaming
    @GET("users/{userId}/avatar")
    suspend fun getAvatar(@Path("userId") userId: String): ResponseBody

    @GET("me/employments")
    suspend fun getMyEmployments(): List<EmploymentResponseDto>

    @GET("me/employments/{employmentId}/dashboard")
    suspend fun getEmploymentDashboard(
        @Path("employmentId") employmentId: String,
    ): DashboardResponseDto

    @GET("me/employments/{employmentId}/guide")
    suspend fun getEmploymentGuide(@Path("employmentId") employmentId: String): GuideResponseDto

    @GET("concerts")
    suspend fun getConcerts(
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 50,
    ): PageResponseDto<ConcertResponseDto>

    @GET("concerts/{concertId}")
    suspend fun getConcert(@Path("concertId") concertId: String): ConcertResponseDto

    @POST("manager/concerts")
    suspend fun createConcert(@Body body: ConcertRequestDto): ConcertResponseDto

    @PUT("manager/concerts/{concertId}")
    suspend fun updateConcert(
        @Path("concertId") concertId: String,
        @Body body: ConcertRequestDto,
    ): ConcertResponseDto

    @PUT("manager/concerts/{concertId}/status")
    suspend fun changeConcertStatus(
        @Path("concertId") concertId: String,
        @Body body: ConcertStatusRequestDto,
    ): ConcertResponseDto

    @PUT("manager/concerts/{concertId}/pinned-info")
    suspend fun updatePinnedInfo(
        @Path("concertId") concertId: String,
        @Body body: ConcertPinnedInfoRequestDto,
    ): ConcertResponseDto

    @GET("manager/concerts/{concertId}/staff")
    suspend fun getStaff(@Path("concertId") concertId: String): List<EmploymentResponseDto>

    @POST("manager/concerts/{concertId}/staff")
    suspend fun assignStaff(
        @Path("concertId") concertId: String,
        @Body body: AssignEmploymentRequestDto,
    ): EmploymentResponseDto

    @PUT("manager/concerts/{concertId}/staff/{employmentId}")
    suspend fun updateStaffRole(
        @Path("concertId") concertId: String,
        @Path("employmentId") employmentId: String,
        @Body body: UpdateEmploymentRoleRequestDto,
    ): EmploymentResponseDto

    @DELETE("manager/concerts/{concertId}/staff/{employmentId}")
    suspend fun removeStaff(
        @Path("concertId") concertId: String,
        @Path("employmentId") employmentId: String,
    ): Response<Unit>

    @POST("concerts/{concertId}/scan/verify")
    suspend fun verifyTicket(
        @Path("concertId") concertId: String,
        @Body body: ScanTicketRequestDto,
    ): TicketScanResponseDto

    @GET("concerts/{concertId}/scan/access-list")
    suspend fun getScanAccessList(
        @Path("concertId") concertId: String,
    ): List<AccessListEntryResponseDto>

    @POST("concerts/{concertId}/scan/access-list/{entryId}/check")
    suspend fun checkAccessListEntry(
        @Path("concertId") concertId: String,
        @Path("entryId") entryId: String,
    ): AccessListEntryResponseDto

    @GET("concerts/{concertId}/scan/timing")
    suspend fun getScanTiming(@Path("concertId") concertId: String): List<TimingResponseDto>

    @GET("concerts/{concertId}/scan/stats")
    suspend fun getScanStats(@Path("concertId") concertId: String): ConcertStatsResponseDto

    @POST("manager/concerts/{concertId}/tickets/import")
    suspend fun importTickets(
        @Path("concertId") concertId: String,
        @Body body: TicketImportRequestDto,
    ): TicketImportResponseDto

    @POST("manager/concerts/{concertId}/tickets/test")
    suspend fun createTestTicket(@Path("concertId") concertId: String): TestTicketResponseDto

    @GET("manager/concerts/{concertId}/access-list")
    suspend fun getManagerAccessList(
        @Path("concertId") concertId: String,
    ): List<AccessListEntryResponseDto>

    @POST("manager/concerts/{concertId}/access-list")
    suspend fun createAccessListEntry(
        @Path("concertId") concertId: String,
        @Body body: AccessListEntryRequestDto,
    ): AccessListEntryResponseDto

    @PUT("manager/concerts/{concertId}/access-list/{entryId}")
    suspend fun updateAccessListEntry(
        @Path("concertId") concertId: String,
        @Path("entryId") entryId: String,
        @Body body: AccessListEntryRequestDto,
    ): AccessListEntryResponseDto

    @DELETE("manager/concerts/{concertId}/access-list/{entryId}")
    suspend fun deleteAccessListEntry(
        @Path("concertId") concertId: String,
        @Path("entryId") entryId: String,
    ): Response<Unit>

    @GET("manager/concerts/{concertId}/timing")
    suspend fun getManagerTiming(@Path("concertId") concertId: String): List<TimingResponseDto>

    @POST("manager/concerts/{concertId}/timing")
    suspend fun createTimingEntry(
        @Path("concertId") concertId: String,
        @Body body: TimingRequestDto,
    ): TimingResponseDto

    @PUT("manager/concerts/{concertId}/timing/{timingId}")
    suspend fun updateTimingEntry(
        @Path("concertId") concertId: String,
        @Path("timingId") timingId: String,
        @Body body: TimingRequestDto,
    ): TimingResponseDto

    @DELETE("manager/concerts/{concertId}/timing/{timingId}")
    suspend fun deleteTimingEntry(
        @Path("concertId") concertId: String,
        @Path("timingId") timingId: String,
    ): Response<Unit>

    @GET("manager/concerts/{concertId}/stats")
    suspend fun getManagerStats(@Path("concertId") concertId: String): ConcertStatsResponseDto

    @GET("concerts/{concertId}/merch/items")
    suspend fun getMerchItems(@Path("concertId") concertId: String): List<MerchItemResponseDto>

    @POST("concerts/{concertId}/merch/sell")
    suspend fun sellMerch(
        @Path("concertId") concertId: String,
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body body: SellMerchRequestDto,
    ): MerchOperationResponseDto

    @GET("concerts/{concertId}/merch/operations")
    suspend fun getMerchOperations(
        @Path("concertId") concertId: String,
    ): List<MerchOperationResponseDto>

    @GET("concerts/{concertId}/merch/stats")
    suspend fun getMerchStats(@Path("concertId") concertId: String): MerchStatsResponseDto

    @GET("manager/concerts/{concertId}/merch/items")
    suspend fun getManagerMerchItems(
        @Path("concertId") concertId: String,
    ): List<MerchItemResponseDto>

    @POST("manager/concerts/{concertId}/merch/items")
    suspend fun createMerchItem(
        @Path("concertId") concertId: String,
        @Body body: MerchItemRequestDto,
    ): MerchItemResponseDto

    @PUT("manager/concerts/{concertId}/merch/items/{itemId}")
    suspend fun updateMerchItem(
        @Path("concertId") concertId: String,
        @Path("itemId") itemId: String,
        @Body body: MerchItemRequestDto,
    ): MerchItemResponseDto

    @DELETE("manager/concerts/{concertId}/merch/items/{itemId}")
    suspend fun deleteMerchItem(
        @Path("concertId") concertId: String,
        @Path("itemId") itemId: String,
    ): Response<Unit>

    @GET("concerts/{concertId}/rider")
    suspend fun getRider(@Path("concertId") concertId: String): RiderResponseDto

    @POST("concerts/{concertId}/rider/items")
    suspend fun createRiderItem(
        @Path("concertId") concertId: String,
        @Body body: RiderItemRequestDto,
    ): RiderItemResponseDto

    @PUT("concerts/{concertId}/rider/items/{itemId}")
    suspend fun updateRiderItem(
        @Path("concertId") concertId: String,
        @Path("itemId") itemId: String,
        @Body body: RiderItemRequestDto,
    ): RiderItemResponseDto

    @DELETE("concerts/{concertId}/rider/items/{itemId}")
    suspend fun deleteRiderItem(
        @Path("concertId") concertId: String,
        @Path("itemId") itemId: String,
    ): Response<Unit>

    @POST("concerts/{concertId}/rider/confirm")
    suspend fun confirmRider(@Path("concertId") concertId: String): RiderResponseDto

    @POST("concerts/{concertId}/rider/complete")
    suspend fun completeRider(@Path("concertId") concertId: String): RiderResponseDto

    @PUT("concerts/{concertId}/rider/items/{itemId}/purchase")
    suspend fun setRiderItemPurchased(
        @Path("concertId") concertId: String,
        @Path("itemId") itemId: String,
        @Body body: PurchaseRiderItemRequestDto,
    ): RiderItemResponseDto

    @GET("concerts/{concertId}/documents")
    suspend fun getDocuments(@Path("concertId") concertId: String): List<ConcertDocumentResponseDto>

    @GET("concerts/{concertId}/documents/{documentId}")
    suspend fun getDocument(
        @Path("concertId") concertId: String,
        @Path("documentId") documentId: String,
    ): ConcertDocumentResponseDto

    @Streaming
    @GET("concerts/{concertId}/documents/{documentId}/file")
    suspend fun getDocumentFile(
        @Path("concertId") concertId: String,
        @Path("documentId") documentId: String,
    ): ResponseBody

    @POST("manager/concerts/{concertId}/documents/table")
    suspend fun createTableDocument(
        @Path("concertId") concertId: String,
        @Body body: CreateTableDocumentRequestDto,
    ): ConcertDocumentResponseDto

    @Multipart
    @POST("manager/concerts/{concertId}/documents/file")
    suspend fun createFileDocument(
        @Path("concertId") concertId: String,
        @Part("title") title: RequestBody,
        @Part("description") description: RequestBody? = null,
        @Part("sortOrder") sortOrder: RequestBody? = null,
        @Part file: MultipartBody.Part,
    ): ConcertDocumentResponseDto

    @PUT("manager/concerts/{concertId}/documents/{documentId}")
    suspend fun updateDocument(
        @Path("concertId") concertId: String,
        @Path("documentId") documentId: String,
        @Body body: UpdateDocumentRequestDto,
    ): ConcertDocumentResponseDto

    @Multipart
    @PUT("manager/concerts/{concertId}/documents/{documentId}/file")
    suspend fun updateDocumentFile(
        @Path("concertId") concertId: String,
        @Path("documentId") documentId: String,
        @Part file: MultipartBody.Part,
    ): ConcertDocumentResponseDto

    @DELETE("manager/concerts/{concertId}/documents/{documentId}")
    suspend fun deleteDocument(
        @Path("concertId") concertId: String,
        @Path("documentId") documentId: String,
    ): Response<Unit>

    @GET("admin/users")
    suspend fun getAdminUsers(): List<UserResponseDto>

    @POST("admin/users")
    suspend fun createAdminUser(@Body body: CreateUserRequestDto): UserResponseDto

    @PUT("admin/users/{userId}/manager")
    suspend fun setManager(
        @Path("userId") userId: String,
        @Body body: BooleanFlagRequest,
    ): UserResponseDto

    @PUT("admin/users/{userId}/block")
    suspend fun setBlocked(
        @Path("userId") userId: String,
        @Body body: BooleanFlagRequest,
    ): UserResponseDto

    @DELETE("admin/users/{userId}")
    suspend fun deleteAdminUser(@Path("userId") userId: String): Response<Unit>

    @GET("admin/concerts")
    suspend fun getAdminConcerts(
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 50,
    ): PageResponseDto<ConcertResponseDto>

    @DELETE("admin/concerts/{concertId}")
    suspend fun deleteConcert(@Path("concertId") concertId: String): Response<Unit>

    @GET("admin/chats")
    suspend fun getAdminChats(
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 50,
    ): PageResponseDto<ChatResponseDto>

    @GET("admin/chats/search")
    suspend fun searchAdminChats(
        @Query("query") query: String,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 50,
    ): PageResponseDto<ChatResponseDto>

    @GET("admin/chats/messages/search")
    suspend fun searchAdminMessages(
        @Query("query") query: String,
        @Query("chatId") chatId: String? = null,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 50,
    ): MessagePageResponseDto

    @GET("admin/chats/{chatId}/messages")
    suspend fun getAdminMessages(
        @Path("chatId") chatId: String,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 50,
    ): MessagePageResponseDto

    @GET("chats")
    suspend fun getChats(
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 50,
    ): PageResponseDto<ChatResponseDto>

    @GET("chats/search")
    suspend fun searchChats(
        @Query("query") query: String,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 50,
    ): PageResponseDto<ChatResponseDto>

    @GET("chats/messages/search")
    suspend fun searchMessages(
        @Query("query") query: String,
        @Query("chatId") chatId: String? = null,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 50,
    ): MessagePageResponseDto

    @POST("chats")
    suspend fun createChat(@Body body: CreateChatRequestDto): ChatResponseDto

    @GET("chats/{chatId}")
    suspend fun getChat(@Path("chatId") chatId: String): ChatResponseDto

    @PUT("chats/{chatId}")
    suspend fun updateChat(
        @Path("chatId") chatId: String,
        @Body body: UpdateChatRequestDto,
    ): ChatResponseDto

    @DELETE("chats/{chatId}")
    suspend fun deleteChat(@Path("chatId") chatId: String): Response<Unit>

    @GET("chats/{chatId}/messages")
    suspend fun getMessages(
        @Path("chatId") chatId: String,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 50,
    ): MessagePageResponseDto

    @POST("chats/{chatId}/messages")
    suspend fun sendMessage(
        @Path("chatId") chatId: String,
        @Body body: SendMessageRequestDto,
    ): MessageResponseDto

    @Multipart
    @POST("chats/{chatId}/messages/attachments")
    suspend fun sendMessageWithAttachments(
        @Path("chatId") chatId: String,
        @Part("text") text: RequestBody? = null,
        @Part files: List<MultipartBody.Part>,
    ): MessageResponseDto

    @PUT("chats/{chatId}/messages/{messageId}")
    suspend fun updateMessage(
        @Path("chatId") chatId: String,
        @Path("messageId") messageId: String,
        @Body body: UpdateMessageRequestDto,
    ): MessageResponseDto

    @DELETE("chats/{chatId}/messages/{messageId}")
    suspend fun deleteMessage(
        @Path("chatId") chatId: String,
        @Path("messageId") messageId: String,
    ): Response<Unit>

    @Streaming
    @GET("chats/{chatId}/attachments/{attachmentId}")
    suspend fun downloadAttachment(
        @Path("chatId") chatId: String,
        @Path("attachmentId") attachmentId: String,
    ): ResponseBody

    @POST("chats/{chatId}/read")
    suspend fun markChatRead(@Path("chatId") chatId: String): ChatResponseDto

    @POST("chats/{chatId}/typing")
    suspend fun sendTyping(
        @Path("chatId") chatId: String,
        @Body body: TypingRequestDto,
    ): Response<Unit>

    @GET("chats/{chatId}/presence")
    suspend fun getChatPresence(@Path("chatId") chatId: String): List<UserPresenceResponseDto>
}
