package zw.tuckshopbooks.data.backup

import com.squareup.moshi.JsonClass
import zw.tuckshopbooks.data.db.entity.AuditLogEntity
import zw.tuckshopbooks.data.db.entity.CashSessionEntity
import zw.tuckshopbooks.data.db.entity.CustomerEntity
import zw.tuckshopbooks.data.db.entity.DebtPaymentEntity
import zw.tuckshopbooks.data.db.entity.ExpenseEntity
import zw.tuckshopbooks.data.db.entity.PaymentEntity
import zw.tuckshopbooks.data.db.entity.ProductEntity
import zw.tuckshopbooks.data.db.entity.SaleEntity
import zw.tuckshopbooks.data.db.entity.SaleItemEntity
import zw.tuckshopbooks.data.db.entity.ShopEntity
import zw.tuckshopbooks.data.db.entity.StockCountEntity
import zw.tuckshopbooks.data.db.entity.StockMovementEntity
import zw.tuckshopbooks.data.db.entity.StockSessionEntity
import zw.tuckshopbooks.data.db.entity.SyncQueueEntity
import zw.tuckshopbooks.data.db.entity.UserEntity

/**
 * A whole shop, as one JSON file an owner can email to themselves.
 *
 * Version 2 adds `syncQueue` to what 1.1.0 wrote; every other key keeps its 1.1.0 name and
 * shape, because the only backups that exist in the world were written by 1.1.0 and they
 * must keep importing. Every list defaults to empty so a 1.1.0 file — which has no
 * `syncQueue` key — still parses.
 */
@JsonClass(generateAdapter = true)
data class BackupDocument(
    val backupVersion: Int = CURRENT_VERSION,
    val exportedAt: Long = System.currentTimeMillis(),
    val user: UserEntity? = null,
    val shop: ShopEntity,
    val products: List<ProductEntity> = emptyList(),
    val customers: List<CustomerEntity> = emptyList(),
    val stockSessions: List<StockSessionEntity> = emptyList(),
    val stockCounts: List<StockCountEntity> = emptyList(),
    val sales: List<SaleEntity> = emptyList(),
    val saleItems: List<SaleItemEntity> = emptyList(),
    val payments: List<PaymentEntity> = emptyList(),
    val debtPayments: List<DebtPaymentEntity> = emptyList(),
    val expenses: List<ExpenseEntity> = emptyList(),
    val stockMovements: List<StockMovementEntity> = emptyList(),
    val cashSessions: List<CashSessionEntity> = emptyList(),
    val auditLogs: List<AuditLogEntity> = emptyList(),
    val syncQueue: List<SyncQueueEntity> = emptyList()
) {
    companion object {
        const val CURRENT_VERSION = 2

        /** The version 1.1.0 wrote, and the only older format that exists. */
        const val LEGACY_VERSION = 1

        val SUPPORTED_VERSIONS = setOf(LEGACY_VERSION, CURRENT_VERSION)
    }
}

/** What the restore screen shows before it is allowed to replace live data. */
data class BackupPreview(
    val shopName: String,
    val backupVersion: Int,
    val exportedAt: Long,
    val saleCount: Int,
    val customerCount: Int,
    val productCount: Int
)
