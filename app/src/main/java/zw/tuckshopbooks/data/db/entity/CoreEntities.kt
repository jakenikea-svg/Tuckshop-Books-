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
