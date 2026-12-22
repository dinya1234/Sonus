package sonus.android.data.remote

import sonus.android.data.remote.dto.AccessListEntryResponseDto
import sonus.android.data.remote.dto.AttachmentResponseDto
import sonus.android.data.remote.dto.AuthResponseDto
import sonus.android.data.remote.dto.ChatEventDto
import sonus.android.data.remote.dto.ChatResponseDto
import sonus.android.data.remote.dto.ConcertDocumentResponseDto
import sonus.android.data.remote.dto.ConcertResponseDto
import sonus.android.data.remote.dto.ConcertSummaryDto
import sonus.android.data.remote.dto.ConcertStatsResponseDto
import sonus.android.data.remote.dto.DashboardAccessListDto
import sonus.android.data.remote.dto.DashboardConcertDto
import sonus.android.data.remote.dto.DashboardResponseDto
import sonus.android.data.remote.dto.DashboardRiderDto
import sonus.android.data.remote.dto.DashboardTicketsDto
import sonus.android.data.remote.dto.EmploymentResponseDto
import sonus.android.data.remote.dto.GuideResponseDto
import sonus.android.data.remote.dto.MerchItemResponseDto
import sonus.android.data.remote.dto.MerchOperationItemDto
import sonus.android.data.remote.dto.MerchOperationResponseDto
import sonus.android.data.remote.dto.MerchStatsResponseDto
import sonus.android.data.remote.dto.MessagePageResponseDto
import sonus.android.data.remote.dto.MessageResponseDto
import sonus.android.data.remote.dto.PageResponseDto
import sonus.android.data.remote.dto.RiderItemResponseDto
import sonus.android.data.remote.dto.RiderResponseDto
import sonus.android.data.remote.dto.TicketImportResponseDto
import sonus.android.data.remote.dto.TicketScanResponseDto
import sonus.android.data.remote.dto.TestTicketResponseDto
import sonus.android.data.remote.dto.TimingResponseDto
import sonus.android.data.remote.dto.UserPresenceResponseDto
import sonus.android.data.remote.dto.UserResponseDto
import sonus.android.data.remote.dto.UserSummaryDto
import sonus.android.domain.model.AccessEntry
import sonus.android.domain.model.AuthTokens
import sonus.android.domain.model.ChatAttachment
import sonus.android.domain.model.ChatConcert
import sonus.android.domain.model.ChatEvent
import sonus.android.domain.model.ChatMessage
import sonus.android.domain.model.ChatPage
import sonus.android.domain.model.ChatSummary
import sonus.android.domain.model.Concert
import sonus.android.domain.model.ConcertDocument
import sonus.android.domain.model.ConcertPage
import sonus.android.domain.model.ConcertStats
import sonus.android.domain.model.DashboardConcert
import sonus.android.domain.model.DashboardCounts
import sonus.android.domain.model.DashboardRiderSummary
import sonus.android.domain.model.DirectoryUser
import sonus.android.domain.model.Employment
import sonus.android.domain.model.EmploymentDashboard
import sonus.android.domain.model.EmploymentGuide
import sonus.android.domain.model.MerchItem
import sonus.android.domain.model.MerchOperation
import sonus.android.domain.model.MerchOperationItem
import sonus.android.domain.model.UserPresence
import sonus.android.domain.model.MerchStats
import sonus.android.domain.model.MessagePage
import sonus.android.domain.model.Rider
import sonus.android.domain.model.RiderItem
import sonus.android.domain.model.StaffMember
import sonus.android.domain.model.TestTicket
import sonus.android.domain.model.TicketImportResult
import sonus.android.domain.model.TicketScanResult
import sonus.android.domain.model.TimingEntry
import sonus.android.domain.model.User

fun UserResponseDto.toDomain(): User = User(
    id = id,
    email = email,
    firstName = firstName,
    lastName = lastName,
    phone = phone,
    avatarUrl = avatarUrl,
    isManager = isManager,
    isAdmin = isAdmin,
    isBlocked = isBlocked,
)

fun AuthResponseDto.toTokens(): AuthTokens = AuthTokens(
    accessToken = accessToken,
    refreshToken = refreshToken,
)

fun ConcertResponseDto.toDomain(): Concert = Concert(
    id = id,
    title = title,
    description = description,
    pinnedText = pinnedText,
    contacts = contacts,
    city = city,
    venue = venue,
    startsAt = startsAt,
    status = status,
)

fun EmploymentResponseDto.toDomain(): Employment = Employment(
    id = id,
    concertId = concert.id,
    concertTitle = concert.title,
    city = concert.city,
    venue = concert.venue,
    startsAt = concert.startsAt,
    role = role,
    status = status,
)

fun PageResponseDto<ConcertResponseDto>.toConcertPage(): ConcertPage = ConcertPage(
    items = items.map { it.toDomain() },
    page = page,
    size = size,
    totalElements = totalElements,
    totalPages = totalPages,
    hasNext = hasNext,
    hasPrevious = hasPrevious,
)

val UserSummaryDto.displayName: String
    get() = listOf(firstName, lastName).filter { it.isNotBlank() }.joinToString(" ").ifBlank {
        email.orEmpty()
    }

fun UserSummaryDto.toDirectoryUser(): DirectoryUser = DirectoryUser(
    id = id,
    fullName = displayName,
    email = email,
)

fun EmploymentResponseDto.toStaffMember(): StaffMember = StaffMember(
    id = id,
    userId = user.id,
    userName = user.displayName,
    email = user.email,
    role = role,
    status = status,
)

fun AccessListEntryResponseDto.toDomain(): AccessEntry = AccessEntry(
    id = id,
    fullName = fullName,
    phone = phone,
    note = note,
    used = used,
    usedAt = usedAt,
    checkedBy = checkedBy?.toDirectoryUser(),
)

fun TicketScanResponseDto.toDomain(): TicketScanResult = TicketScanResult(
    ticketId = ticketId,
    number = number,
    used = used,
    usedAt = usedAt,
    scannedBy = scannedBy?.toDirectoryUser(),
)

fun TimingResponseDto.toDomain(): TimingEntry = TimingEntry(
    id = id,
    title = title,
    description = description,
    type = type,
    startsAt = startsAt,
    endsAt = endsAt,
    sortOrder = sortOrder,
)

fun ConcertStatsResponseDto.toDomain(): ConcertStats = ConcertStats(
    concertId = concertId,
    ticketsTotal = ticketsTotal,
    ticketsScanned = ticketsScanned,
    ticketsRemaining = ticketsRemaining,
    accessListTotal = accessListTotal,
    accessListChecked = accessListChecked,
    accessListRemaining = accessListRemaining,
)

fun TicketImportResponseDto.toDomain(): TicketImportResult = TicketImportResult(
    concertId = concertId,
    imported = imported,
    skipped = skipped,
)

fun TestTicketResponseDto.toDomain(): TestTicket = TestTicket(
    concertId = concertId,
    ticketId = ticketId,
    number = number,
    qrCode = qrCode,
    concertTitle = concertTitle,
    concertStatus = concertStatus,
    doorsOpenAt = doorsOpenAt,
)

fun MerchItemResponseDto.toDomain(): MerchItem = MerchItem(
    id = id,
    name = name,
    price = price,
    availableQuantity = availableQuantity,
    description = description,
    imageUrl = imageUrl,
)

fun MerchOperationItemDto.toDomain(): MerchOperationItem = MerchOperationItem(
    itemId = itemId,
    name = name,
    quantity = quantity,
    unitPrice = unitPrice,
    lineTotal = lineTotal,
)

fun MerchOperationResponseDto.toDomain(): MerchOperation = MerchOperation(
    id = id,
    concertId = concertId,
    totalAmount = totalAmount,
    seller = seller?.toDirectoryUser(),
    items = items.map { it.toDomain() },
    createdAt = createdAt,
)

fun MerchStatsResponseDto.toDomain(): MerchStats = MerchStats(
    concertId = concertId,
    itemsTotal = itemsTotal,
    itemsSold = itemsSold,
    itemsRemaining = itemsRemaining,
    operationsCount = operationsCount,
    revenue = revenue,
)

fun DashboardConcertDto.toDomain(): DashboardConcert = DashboardConcert(
    id = id,
    title = title,
    city = city,
    venue = venue,
    startsAt = startsAt,
    status = status,
    pinnedText = pinnedText,
    contacts = contacts,
)

fun DashboardTicketsDto.toDomain(): DashboardCounts = DashboardCounts(
    total = total,
    done = scanned,
    remaining = remaining,
)

fun DashboardAccessListDto.toDomain(): DashboardCounts = DashboardCounts(
    total = total,
    done = checked,
    remaining = remaining,
)

fun DashboardRiderDto.toDomain(): DashboardRiderSummary = DashboardRiderSummary(
    exists = exists,
    status = status,
    itemsTotal = itemsTotal,
    itemsPurchased = itemsPurchased,
    itemsRemaining = itemsRemaining,
    editable = editable,
)

fun DashboardResponseDto.toDomain(): EmploymentDashboard = EmploymentDashboard(
    employmentId = employmentId,
    role = role,
    status = status,
    concert = concert.toDomain(),
    tickets = tickets?.toDomain(),
    accessList = accessList?.toDomain(),
    merch = merch?.toDomain(),
    rider = rider?.toDomain(),
)

fun GuideResponseDto.toDomain(): EmploymentGuide = EmploymentGuide(
    id = id,
    role = role,
    title = title,
    content = content,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun RiderItemResponseDto.toDomain(): RiderItem = RiderItem(
    id = id,
    name = name,
    quantity = quantity,
    description = description,
    unit = unit,
    purchased = purchased,
    purchasedBy = purchasedBy?.toDirectoryUser(),
    purchasedAt = purchasedAt,
)

fun RiderResponseDto.toDomain(): Rider = Rider(
    id = id,
    concertId = concertId,
    status = status,
    items = items.map { it.toDomain() },
    createdBy = createdBy?.toDirectoryUser(),
    confirmedBy = confirmedBy?.toDirectoryUser(),
    confirmedAt = confirmedAt,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun ConcertDocumentResponseDto.toDomain(): ConcertDocument = ConcertDocument(
    id = id,
    concertId = concertId,
    kind = kind,
    title = title,
    description = description,
    content = content,
    fileName = fileName,
    contentType = contentType,
    sizeBytes = sizeBytes,
    url = url,
    sortOrder = sortOrder,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun ConcertSummaryDto.toDomain(): ChatConcert = ChatConcert(
    id = id,
    title = title,
    city = city,
    venue = venue,
    startsAt = startsAt,
    status = status,
)

fun AttachmentResponseDto.toDomain(): ChatAttachment = ChatAttachment(
    id = id,
    fileName = fileName,
    contentType = contentType,
    sizeBytes = sizeBytes,
    url = url,
)

fun MessageResponseDto.toDomain(): ChatMessage = ChatMessage(
    id = id,
    chatId = chatId,
    sender = sender.toDirectoryUser(),
    text = text.orEmpty(),
    attachments = attachments.map { it.toDomain() },
    editedAt = editedAt,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun ChatResponseDto.toDomain(): ChatSummary = ChatSummary(
    id = id,
    type = type,
    title = title,
    description = description,
    concert = concert?.toDomain(),
    createdBy = createdBy?.toDirectoryUser(),
    members = members.map { it.toDirectoryUser() },
    lastMessage = lastMessage?.toDomain(),
    unreadCount = unreadCount,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun PageResponseDto<ChatResponseDto>.toChatPage(): ChatPage = ChatPage(
    items = items.map { it.toDomain() },
    page = page,
    size = size,
    totalElements = totalElements,
    totalPages = totalPages,
    hasNext = hasNext,
    hasPrevious = hasPrevious,
)

fun MessagePageResponseDto.toMessagePage(): MessagePage = MessagePage(
    items = items.map { it.toDomain() },
    page = page,
    size = size,
    totalElements = totalElements,
    totalPages = totalPages,
    hasNext = hasNext,
    hasPrevious = hasPrevious,
)

fun UserPresenceResponseDto.toDomain(): UserPresence = UserPresence(
    userId = userId,
    online = online,
    lastSeen = lastSeen,
)

fun ChatEventDto.toDomain(): ChatEvent? {
    val eventChatId = chatId?.takeIf { it.isNotBlank() }
    val eventUserId = userId?.takeIf { it.isNotBlank() }
    val eventMessageId = messageId?.takeIf { it.isNotBlank() }
    return when (type.trim().uppercase()) {
        "MESSAGE_CREATED" -> message?.toDomain()?.let {
            ChatEvent.MessageCreated(eventChatId ?: it.chatId, it, at)
        }

        "MESSAGE_UPDATED" -> message?.toDomain()?.let {
            ChatEvent.MessageUpdated(eventChatId ?: it.chatId, it, at)
        }

        "MESSAGE_DELETED" -> if (eventChatId != null && eventMessageId != null) {
            ChatEvent.MessageDeleted(eventChatId, eventMessageId, at)
        } else {
            null
        }

        "MESSAGE_READ", "CHAT_READ", "MESSAGES_READ", "READ" ->
            if (eventChatId != null && eventUserId != null) {
                ChatEvent.MessageRead(eventChatId, eventUserId, eventMessageId, at)
            } else {
                null
            }

        "TYPING_STARTED" -> if (eventChatId != null && eventUserId != null) {
            ChatEvent.TypingStarted(eventChatId, eventUserId, at)
        } else {
            null
        }

        "TYPING_STOPPED", "TYPING_END" -> if (eventChatId != null && eventUserId != null) {
            ChatEvent.TypingStopped(eventChatId, eventUserId, at)
        } else {
            null
        }

        "USER_ONLINE" -> if (eventUserId != null && online != false) {
            ChatEvent.UserOnline(eventChatId, eventUserId, at)
        } else {
            null
        }

        "USER_OFFLINE" -> if (eventUserId != null) {
            ChatEvent.UserOffline(eventChatId, eventUserId, at)
        } else {
            null
        }

        else -> null
    }
}
