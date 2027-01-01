package zw.tuckshopbooks.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.squareup.moshi.JsonClass
import java.util.UUID

/*
 * 2.0 tables. The design is congruent with docs/data-model.md and with the 1.1.0 database,
 * so a JSON export from 1.1.0 imports without translation — but the file is separate
 * (`tuckshop_books_v2.db`), so an old database can never be half-migrated by accident.
 *
 * Money stays flat: `Long` minor units plus a currency code column. `Money` begins at the
 * repository boundary, not in the schema — Room cannot persist a two-field type as one
 * column, and a type converter here would hide the currency behind a string anyway.
 */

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
