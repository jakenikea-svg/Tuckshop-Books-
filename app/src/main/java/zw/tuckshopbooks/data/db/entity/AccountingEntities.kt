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
