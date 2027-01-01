package zw.tuckshopbooks.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.squareup.moshi.JsonClass
import java.util.UUID

/**
 * Offline-first Room schema matching the Tuckshop Books specification.
 * All money values are stored as integer minor units (Long cents).
 * All timestamps are UTC epoch milliseconds, formatted in Africa/Harare timezone.
 */

@JsonClass(generateAdapter = true)
@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val fullName: String,
    val phone: String,
    val email: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
@Entity(
    tableName = "shops",
    indices = [Index("ownerId")]
)
data class ShopEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val ownerId: String,
    val name: String,
    val phone: String,
    val address: String? = null,
    val defaultCurrency: String = "USD",
    val timezone: String = "Africa/Harare",
    val openingDate: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis(),
    val isActive: Boolean = true
)

@JsonClass(generateAdapter = true)
@Entity(
    tableName = "products",
    indices = [Index("shopId"), Index("category"), Index("currency")]
)
data class ProductEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val shopId: String,
    val name: String,
    val category: String,
    val unit: String,
    val currency: String,
    val costPriceMinor: Long,
    val sellingPriceMinor: Long,
    val quantity: Int,
    val lowStockLevel: Int = 5,
    val isActive: Boolean = true,
    val version: Int = 1,
    val updatedAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
@Entity(
    tableName = "customers",
    indices = [Index("shopId")]
)
data class CustomerEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val shopId: String,
    val name: String,
    val phone: String,
    val notes: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val isActive: Boolean = true,
    val version: Int = 1
)

@JsonClass(generateAdapter = true)
@Entity(
    tableName = "stock_sessions",
    indices = [Index("shopId"), Index("status")]
)
data class StockSessionEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val shopId: String,
    val mode: String,
    val status: String,
    val startedAt: Long = System.currentTimeMillis(),
    val closedAt: Long? = null,
    val notes: String? = null
)

@JsonClass(generateAdapter = true)
@Entity(
    tableName = "stock_counts",
    foreignKeys = [
        ForeignKey(
            entity = StockSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("sessionId"), Index("productId")]
)
data class StockCountEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val sessionId: String,
    val shopId: String,
    val productId: String,
    val productName: String,
    val currency: String,
    val costPriceMinor: Long,
    val sellingPriceMinor: Long,
    val openingQuantity: Int,
    val restockedQuantity: Int = 0,
    val wastedQuantity: Int = 0,
    val closingQuantity: Int? = null,
    val estimatedSold: Int = 0
)

@JsonClass(generateAdapter = true)
@Entity(
    tableName = "sales",
    indices = [Index("shopId"), Index("sessionId"), Index("customerId"), Index("createdAt"), Index("currency")]
)
data class SaleEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val shopId: String,
    val sessionId: String,
    val saleNumber: String,
    val saleMode: String,
    val customerId: String? = null,
    val currency: String,
    val subtotalMinor: Long,
    val discountMinor: Long = 0L,
    val totalMinor: Long,
    val status: String = "COMPLETED",
    val isEstimate: Boolean = false,
    val voidReason: String? = null,
    val reversedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
@Entity(
    tableName = "sale_items",
    foreignKeys = [
        ForeignKey(
            entity = SaleEntity::class,
            parentColumns = ["id"],
            childColumns = ["saleId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("saleId"), Index("productId")]
)
data class SaleItemEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val saleId: String,
    val productId: String,
    val productName: String,
    val quantity: Int,
    val costPriceMinor: Long,
    val sellingPriceMinor: Long,
    val lineTotalMinor: Long
)

@JsonClass(generateAdapter = true)
@Entity(
    tableName = "payments",
    foreignKeys = [
        ForeignKey(
            entity = SaleEntity::class,
            parentColumns = ["id"],
            childColumns = ["saleId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("saleId"), Index("shopId"), Index("currency")]
)
data class PaymentEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val shopId: String,
    val saleId: String,
    val amountMinor: Long,
    val currency: String,
    val paymentMethod: String,
    val createdAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
@Entity(
    tableName = "debt_payments",
    indices = [Index("shopId"), Index("customerId"), Index("currency"), Index("createdAt")]
)
data class DebtPaymentEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val shopId: String,
    val customerId: String,
    val saleId: String? = null,
    val amountMinor: Long,
    val currency: String,
    val paymentMethod: String,
    val note: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
@Entity(
    tableName = "expenses",
    indices = [Index("shopId"), Index("currency"), Index("createdAt")]
)
data class ExpenseEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val shopId: String,
    val category: String,
    val description: String,
    val amountMinor: Long,
    val currency: String,
    val paymentMethod: String,
    val receiptUri: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
@Entity(
    tableName = "stock_movements",
    indices = [Index("shopId"), Index("productId"), Index("createdAt")]
)
data class StockMovementEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val shopId: String,
    val productId: String,
    val productName: String,
    val movementType: String,
    val quantityChange: Int,
    val referenceId: String? = null,
    val reason: String,
    val createdAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
@Entity(
    tableName = "cash_sessions",
    indices = [Index("shopId"), Index("currency"), Index("paymentAccount"), Index("status")]
)
data class CashSessionEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val shopId: String,
    val currency: String,
    val paymentAccount: String,
    val openingBalanceMinor: Long,
    val expectedClosingMinor: Long,
    val actualClosingMinor: Long? = null,
    val differenceMinor: Long? = null,
    val status: String = "OPEN",
    val openedAt: Long = System.currentTimeMillis(),
    val closedAt: Long? = null
)

@JsonClass(generateAdapter = true)
@Entity(
    tableName = "audit_logs",
    indices = [Index("shopId"), Index("entityId"), Index("createdAt")]
)
data class AuditLogEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val shopId: String,
    val userId: String,
    val action: String,
    val entityType: String,
    val entityId: String,
    val details: String,
    val createdAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
@Entity(
    tableName = "sync_queue",
    indices = [Index("shopId"), Index("status"), Index("createdAt")]
)
data class SyncQueueEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val shopId: String,
    val entityType: String,
    val entityId: String,
    val operation: String,
    val payloadSummary: String,
    val status: String = "PENDING",
    val retryCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)
