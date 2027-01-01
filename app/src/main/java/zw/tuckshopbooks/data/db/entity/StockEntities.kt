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
