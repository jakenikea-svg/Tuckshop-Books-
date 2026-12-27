package zw.tuckshopbooks.data.repository

import zw.tuckshopbooks.data.db.LedgerDatabase
import zw.tuckshopbooks.data.db.entity.SaleEntity
import zw.tuckshopbooks.data.db.entity.StockCountEntity
import zw.tuckshopbooks.data.db.entity.StockMovementEntity
import zw.tuckshopbooks.data.db.entity.StockSessionEntity
import zw.tuckshopbooks.data.model.StockMovementType
import zw.tuckshopbooks.money.Money

/** What the owner took for one currency when closing a stock count. */
data class CountPayments(
    val cash: Money,
    val mobile: Money,
    val creditCustomerId: String? = null
)

/**
 * Placeholder — the tests state the contract; this returns values that fail them.
 */
class StockRepository(
    private val db: LedgerDatabase,
    private val clock: () -> Long = System::currentTimeMillis
) {

    suspend fun recordMovement(
        shopId: String,
        actorUserId: String,
        productId: String,
        type: StockMovementType,
        quantityDelta: Int,
        reason: String
    ): StockMovementEntity = StockMovementEntity(
        shopId = shopId,
        productId = productId,
        productName = "",
        movementType = type.name,
        quantityChange = 0,
        reason = reason,
        createdAt = clock()
    )

    suspend fun startStockCount(shopId: String, actorUserId: String): StockSessionEntity =
        StockSessionEntity(shopId = shopId, mode = "INDIVIDUAL", status = "OPEN", startedAt = clock())

    suspend fun updateCountLine(
        count: StockCountEntity,
        closingQuantity: Int,
        restockedQuantity: Int,
        wastedQuantity: Int
    ): StockCountEntity = count

    suspend fun reconcileStockCount(
        shopId: String,
        actorUserId: String,
        sessionId: String,
        usd: CountPayments,
        zig: CountPayments
    ): List<SaleEntity> = emptyList()
}
