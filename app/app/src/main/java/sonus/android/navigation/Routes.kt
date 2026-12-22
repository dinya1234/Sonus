package sonus.android.navigation

object Routes {
    const val SPLASH = "splash"
    const val LOGIN = "login"
    const val BLOCKED = "blocked"
    const val HOME = "home"

    const val CONCERT_DETAIL_ARG = "concertId"
    const val CONCERT_DETAIL = "concert_detail/{$CONCERT_DETAIL_ARG}"

    const val CONCERT_NEW = "concert_new"
    const val CONCERT_EDIT_ARG = "concertId"
    const val CONCERT_EDIT = "concert_edit/{$CONCERT_EDIT_ARG}"
    const val CONCERT_MANAGE = "concert_manage/{$CONCERT_DETAIL_ARG}"
    const val CONCERT_STAFF = "concert_staff/{$CONCERT_DETAIL_ARG}"
    const val CONCERT_ACCESS = "concert_access/{$CONCERT_DETAIL_ARG}"
    const val CONCERT_TIMING = "concert_timing/{$CONCERT_DETAIL_ARG}"
    const val CONCERT_TICKETS = "concert_tickets/{$CONCERT_DETAIL_ARG}"
    const val CONCERT_TEST_TICKET = "concert_test_ticket/{$CONCERT_DETAIL_ARG}"
    const val CONCERT_SCAN = "concert_scan/{$CONCERT_DETAIL_ARG}"
    const val CONCERT_MERCH = "concert_merch/{$CONCERT_DETAIL_ARG}"
    const val CONCERT_RIDER = "concert_rider/{$CONCERT_DETAIL_ARG}"
    const val CONCERT_DOCUMENTS = "concert_documents/{$CONCERT_DETAIL_ARG}"

    const val EMPLOYMENT_DASHBOARD_ARG = "employmentId"
    const val EMPLOYMENT_DASHBOARD = "employment_dashboard/{$EMPLOYMENT_DASHBOARD_ARG}"
    const val EMPLOYMENT_GUIDE = "employment_guide/{$EMPLOYMENT_DASHBOARD_ARG}"

    const val ADMIN_USERS = "admin_users"
    const val ADMIN_CONCERTS = "admin_concerts"
    const val ADMIN_CHATS = "admin_chats"
    const val ADMIN_CHAT_MESSAGES_ARG = "chatId"
    const val ADMIN_CHAT_MESSAGES = "admin_chat_messages/{$ADMIN_CHAT_MESSAGES_ARG}"

    const val CHATS = "chats"
    const val CHAT_MESSAGES_ARG = "chatId"
    const val CHAT_MESSAGES = "chat_messages/{$CHAT_MESSAGES_ARG}"

    const val PROFILE_EDIT = "profile_edit"

    fun concertDetail(concertId: String): String = "concert_detail/$concertId"
    fun concertEdit(concertId: String): String = "concert_edit/$concertId"
    fun concertManage(concertId: String): String = "concert_manage/$concertId"
    fun concertStaff(concertId: String): String = "concert_staff/$concertId"
    fun concertAccess(concertId: String): String = "concert_access/$concertId"
    fun concertTiming(concertId: String): String = "concert_timing/$concertId"
    fun concertTickets(concertId: String): String = "concert_tickets/$concertId"
    fun concertTestTicket(concertId: String): String = "concert_test_ticket/$concertId"
    fun concertScan(concertId: String): String = "concert_scan/$concertId"
    fun concertMerch(concertId: String): String = "concert_merch/$concertId"
    fun concertRider(concertId: String): String = "concert_rider/$concertId"
    fun concertDocuments(concertId: String): String = "concert_documents/$concertId"
    fun employmentDashboard(employmentId: String): String = "employment_dashboard/$employmentId"
    fun employmentGuide(employmentId: String): String = "employment_guide/$employmentId"
    fun adminChatMessages(chatId: String): String = "admin_chat_messages/$chatId"
    fun chatMessages(chatId: String): String = "chat_messages/$chatId"
}
