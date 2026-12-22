package sonus.android.domain.model

data class MerchItem(
    val id: String,
    val name: String,
    val price: Double,
    val availableQuantity: Int,
    val description: String? = null,
    val imageUrl: String? = null,
)

data class MerchCartLine(
    val itemId: String,
    val quantity: Int,
)

data class MerchPendingSale(
    val key: String,
    val lines: List<MerchCartLine>,
)

data class MerchOperationItem(
    val itemId: String,
    val name: String,
    val quantity: Int,
    val unitPrice: Double,
    val lineTotal: Double,
)

data class MerchOperation(
    val id: String,
    val concertId: String,
    val totalAmount: Double,
    val seller: DirectoryUser? = null,
    val items: List<MerchOperationItem> = emptyList(),
    val createdAt: String? = null,
)

data class MerchStats(
    val concertId: String,
    val itemsTotal: Int = 0,
    val itemsSold: Int = 0,
    val itemsRemaining: Int = 0,
    val operationsCount: Int = 0,
    val revenue: Double = 0.0,
)
