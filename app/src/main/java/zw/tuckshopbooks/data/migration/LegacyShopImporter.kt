package zw.tuckshopbooks.data.migration

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.first
import zw.tuckshopbooks.data.backup.BackupRepository
import zw.tuckshopbooks.data.local.TuckshopDao
import zw.tuckshopbooks.data.repository.TuckshopBackupPayload

/** What happened when a 1.1.0 shop was offered to 2.0 on launch. */
sealed interface LegacyImportOutcome {
    /** A fresh install: there is no 1.1.0 database on this phone. */
    data object NothingToImport : LegacyImportOutcome

    /** 2.0 already has books, so the 1.1.0 ones were left alone. */
    data object AlreadyImported : LegacyImportOutcome

    data class Imported(val shopName: String, val products: Int, val sales: Int) : LegacyImportOutcome

    /** The 1.1.0 books exist but could not be read; 1.1.0 stays the app of record. */
    data class Failed(val reason: String) : LegacyImportOutcome
}

/**
 * Reads the live 1.1.0 database and writes it out as the 1.1.0 backup format.
 *
 * Deliberately goes through 1.1.0's own wire format rather than mapping 1.1.0 entities onto
 * 2.0 tables field by field: the format is already proven against 2.0's importer, it is the
 * same shape as the file an owner would restore by hand if this ever went wrong, and it means
 * there is one description of "what 1.1.0 looked like" instead of two.
 *
 * Read-only. Nothing here writes to the 1.1.0 database, so 1.1.0 keeps working if the import
 * has to be abandoned.
 */
class LegacyDatabaseReader(private val dao: TuckshopDao) {

    private val adapter = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()
        .adapter(TuckshopBackupPayload::class.java)

    /** The shop as a 1.1.0 backup file, or null when this phone has never run 1.1.0. */
    suspend fun readAsJson(): String? {
        val shop = dao.observeActiveShop().first() ?: return null
        val shopId = shop.id

        val payload = TuckshopBackupPayload(
            backupVersion = 1,
            exportedAt = System.currentTimeMillis(),
            user = dao.getPrimaryUser(),
            shop = shop,
            products = dao.getAllProducts(shopId),
            customers = dao.getAllCustomers(shopId),
            stockSessions = dao.getAllStockSessions(shopId),
            stockCounts = dao.getAllStockCounts(shopId),
            sales = dao.getAllSales(shopId),
            saleItems = dao.getAllSaleItems(shopId),
            payments = dao.getAllPayments(shopId),
            debtPayments = dao.getAllDebtPayments(shopId),
            expenses = dao.getAllExpenses(shopId),
            stockMovements = dao.getAllStockMovements(shopId),
            cashSessions = dao.getAllCashSessions(shopId),
            auditLogs = dao.getAllAuditLogs(shopId)
        )

        return adapter.toJson(payload)
    }
}

/**
 * Moves a 1.1.0 shop into 2.0, once.
 *
 * Two properties matter more than the mechanics:
 *
 * 1. **It cannot run twice.** `BackupRepository.restore` replaces everything, so a second run
 *    would wipe the 2.0 books and reload the old ones — the owner's week of 2.0 sales gone. The
 *    guard is the 2.0 database itself (does it already hold a shop?), not a flag that could get
 *    out of step with what is actually stored.
 * 2. **It fails towards 1.1.0.** If the old books cannot be read or the file cannot be parsed,
 *    the outcome says so and nothing is written, so 1.1.0 remains the app the owner opens.
 */
class LegacyShopImporter(
    private val reader: LegacyDatabaseReader,
    private val backup: BackupRepository,
    private val hasAnyShop: suspend () -> Boolean
) {

    suspend fun importOnce(writeSafetyCopy: suspend (String) -> Unit): LegacyImportOutcome {
        // Existing 2.0 data wins before we even open the old database. The legacy file may be
        // unavailable or damaged after a successful import; that must not block the new books.
        if (hasAnyShop()) return LegacyImportOutcome.AlreadyImported

        val json = runCatching { reader.readAsJson() }.getOrElse {
            return LegacyImportOutcome.Failed("The 1.1.0 books could not be read.")
        } ?: return LegacyImportOutcome.NothingToImport

        val preview = runCatching { backup.inspect(json) }.getOrElse {
            return LegacyImportOutcome.Failed("The 1.1.0 books are not in a shape 2.0 can read.")
        }

        return runCatching { backup.restore(json, writeSafetyCopy) }.fold(
            onSuccess = {
                LegacyImportOutcome.Imported(
                    shopName = preview.shopName,
                    products = preview.productCount,
                    sales = preview.saleCount
                )
            },
            onFailure = {
                LegacyImportOutcome.Failed("The 1.1.0 books could not be copied across.")
            }
        )
    }
}
