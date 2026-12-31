package zw.tuckshopbooks.data.startup

import androidx.room.withTransaction
import java.util.UUID
import zw.tuckshopbooks.data.backup.BackupRepository
import zw.tuckshopbooks.data.db.LedgerDatabase
import zw.tuckshopbooks.data.db.entity.ShopEntity
import zw.tuckshopbooks.data.db.entity.UserEntity
import zw.tuckshopbooks.data.migration.LegacyImportOutcome
import zw.tuckshopbooks.data.migration.LegacyShopImporter
import zw.tuckshopbooks.data.migration.LegacyDatabaseReader
import zw.tuckshopbooks.data.prefs.BookPrefs
import zw.tuckshopbooks.data.security.PinHasher
import zw.tuckshopbooks.money.CurrencyCode

/** What the app knows about itself before the first frame is drawn. */
data class StartState(
    val hasShop: Boolean = false,
    val hasPin: Boolean = false,
    val shopName: String = "",
    val legacyImportBlocked: Boolean = false
)

/** The five things Setup collects, as the data layer wants them. */
data class NewShop(
    val ownerName: String,
    val shopName: String,
    val phone: String,
    val currency: CurrencyCode,
    val pin: String
)

/**
 * Everything that has to happen before the first screen: adopt a 1.1.0 shop if one is on the
 * phone, find the shop, notice whether a PIN exists, and (on Setup) create the shop.
 *
 * The import runs here rather than behind a button because it must complete before Home reads
 * the database — otherwise the first launch of 2.0 shows an empty shop and the owner concludes
 * their books are gone.
 */
class AppStartup(
    private val db: LedgerDatabase,
    private val backup: BackupRepository,
    private val legacy: LegacyDatabaseReader,
    private val prefs: BookPrefs,
    private val clock: () -> Long = System::currentTimeMillis
) {

    private val dao get() = db.ledgerDao()

    suspend fun bootstrap(): StartState {
        // No safety copy: this only ever runs while 2.0 has no books, so there is nothing to
        // overwrite. The importer refuses to run again once a shop exists.
        val importOutcome = LegacyShopImporter(legacy, backup) { dao.shopCount() > 0 }.importOnce { }

        val shop = dao.activeShop()
        if (shop != null) prefs.saveActiveShopId(shop.id)

        return StartState(
            hasShop = shop != null,
            hasPin = prefs.pinHash() != null,
            shopName = shop?.name ?: "",
            legacyImportBlocked = importOutcome is LegacyImportOutcome.Failed
        )
    }

    suspend fun createShop(shop: NewShop): StartState {
        val now = clock()
        val shopId = UUID.randomUUID().toString()
        val userId = UUID.randomUUID().toString()
        val ownerName = shop.ownerName.trim()
        val shopName = shop.shopName.trim()

        db.withTransaction {
            dao.insertUser(
                UserEntity(id = userId, fullName = ownerName, phone = shop.phone.trim(), createdAt = now)
            )
            dao.insertShop(
                ShopEntity(
                    id = shopId,
                    ownerId = userId,
                    name = shopName,
                    phone = shop.phone.trim(),
                    defaultCurrency = shop.currency.code,
                    openingDate = now,
                    createdAt = now
                )
            )
        }

        prefs.saveActiveShopId(shopId)
        prefs.savePinHash(PinHasher.hash(shop.pin))

        return StartState(hasShop = true, hasPin = true, shopName = shopName)
    }

    /** True only when the PIN matches the hash on this phone; false when there is no hash. */
    fun verifyPin(pin: String): Boolean {
        val stored = prefs.pinHash() ?: return false
        return PinHasher.verify(pin, stored)
    }
}
