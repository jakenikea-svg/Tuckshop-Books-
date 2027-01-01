package zw.tuckshopbooks.data.repository

import androidx.room.withTransaction
import zw.tuckshopbooks.data.db.LedgerDatabase
import zw.tuckshopbooks.data.db.entity.AuditLogEntity
import zw.tuckshopbooks.data.db.entity.ProductEntity
import zw.tuckshopbooks.data.db.entity.StockMovementEntity
import zw.tuckshopbooks.data.db.entity.SyncQueueEntity
import zw.tuckshopbooks.data.model.StockMovementType
import zw.tuckshopbooks.money.CurrencyCode

/** Creates a product and records its opening stock without changing any legacy records. */
class ProductCreationRepository(
    private val db: LedgerDatabase,
    private val clock: () -> Long = System::currentTimeMillis
) {
    suspend fun addProduct(
        shopId: String,
        actorUserId: String,
        name: String,
        category: String,
        unit: String,
        currency: CurrencyCode,
        costPriceMinor: Long,
        sellingPriceMinor: Long,
        openingQuantity: Int,
        lowStockLevel: Int
    ): ProductEntity = db.withTransaction {
        require(name.isNotBlank()) { "Product name cannot be empty." }
        require(category.isNotBlank()) { "Product category cannot be empty." }
        require(unit.isNotBlank()) { "Product unit cannot be empty." }
        require(costPriceMinor >= 0L) { "Cost price cannot be negative." }
        require(sellingPriceMinor > 0L) { "Selling price must be greater than zero." }
        require(openingQuantity >= 0) { "Opening quantity cannot be negative." }
        require(lowStockLevel >= 0) { "Low-stock alert cannot be negative." }

        val dao = db.ledgerDao()
        val now = clock()
        val product = ProductEntity(
            shopId = shopId,
            name = name.trim(),
            category = category.trim(),
            unit = unit.trim(),
            currency = currency.code,
            costPriceMinor = costPriceMinor,
            sellingPriceMinor = sellingPriceMinor,
            quantity = openingQuantity,
            lowStockLevel = lowStockLevel,
            updatedAt = now
        )
        dao.insertProduct(product)

        if (openingQuantity > 0) {
            val movement = StockMovementEntity(
                shopId = shopId,
                productId = product.id,
                productName = product.name,
                movementType = StockMovementType.OPENING.name,
                quantityChange = openingQuantity,
                reason = "Opening stock",
                createdAt = now
            )
            dao.insertStockMovement(movement)
            dao.insertSyncQueue(
                SyncQueueEntity(
                    shopId = shopId,
                    entityType = "stock_movements",
                    entityId = movement.id,
                    operation = "INSERT",
                    payloadSummary = "${product.name} +$openingQuantity opening stock",
                    createdAt = now
                )
            )
        }

        dao.insertAuditLog(
            AuditLogEntity(
                shopId = shopId,
                userId = actorUserId,
                action = "PRODUCT_ADDED",
                entityType = "products",
                entityId = product.id,
                details = "Added ${product.name} with $openingQuantity opening stock",
                createdAt = now
            )
        )
        dao.insertSyncQueue(
            SyncQueueEntity(
                shopId = shopId,
                entityType = "products",
                entityId = product.id,
                operation = "INSERT",
                payloadSummary = "Added ${product.name} (${currency.code})",
                createdAt = now
            )
        )
        product
    }
}
