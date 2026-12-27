package zw.tuckshopbooks.data.backup

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import zw.tuckshopbooks.data.db.LedgerDatabase
import zw.tuckshopbooks.data.db.entity.ShopEntity

/**
 * Placeholder — the tests state the contract; this returns values that fail them.
 */
class BackupRepository(
    private val db: LedgerDatabase,
    private val clock: () -> Long = System::currentTimeMillis
) {

    private val adapter = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()
        .adapter(BackupDocument::class.java)

    suspend fun export(shopId: String): String = adapter.toJson(
        BackupDocument(shop = ShopEntity(id = shopId, ownerId = "", name = "", phone = ""))
    )

    suspend fun inspect(json: String): BackupPreview =
        BackupPreview(shopName = "", backupVersion = 0, exportedAt = 0, saleCount = 0, customerCount = 0, productCount = 0)

    suspend fun restore(json: String, writeSafetyCopy: suspend (String) -> Unit): ShopEntity =
        ShopEntity(id = "restored", ownerId = "", name = "", phone = "")
}
