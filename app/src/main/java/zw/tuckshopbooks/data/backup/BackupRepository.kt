package zw.tuckshopbooks.data.backup

import androidx.room.withTransaction
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import zw.tuckshopbooks.data.db.LedgerDatabase
import zw.tuckshopbooks.data.db.entity.ShopEntity

/**
 * Export, inspect and restore a whole shop as one JSON file.
 *
 * The order of operations is the whole design:
 *
 * 1. **Parse and validate first**, before a single row is touched. A corrupt file, or one
 *    written by a newer version of the app, must cost the owner nothing.
 * 2. **Copy the live books first.** The caller receives the current export and decides where
 *    to put it (it owns the file system; this class does not).
 * 3. **Replace inside one transaction**, children before parents on the way in and out, so a
 *    failure leaves the old books intact rather than half a shop.
 */
class BackupRepository(
    private val db: LedgerDatabase,
    private val clock: () -> Long = System::currentTimeMillis
) {

    private val dao get() = db.ledgerDao()

    private val adapter = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()
        .adapter(BackupDocument::class.java)

    suspend fun export(shopId: String): String {
        val shop = dao.shopById(shopId)
            ?: throw IllegalStateException("That shop no longer exists. Nothing to export.")

        val document = BackupDocument(
            backupVersion = BackupDocument.CURRENT_VERSION,
            exportedAt = clock(),
            user = dao.primaryUser(),
            shop = shop,
            products = dao.products(shopId),
            customers = dao.customers(shopId),
            stockSessions = dao.stockSessions(shopId),
            stockCounts = dao.stockCountsForShop(shopId),
            sales = dao.sales(shopId),
            saleItems = dao.saleItemsForShop(shopId),
            payments = dao.shopPayments(shopId),
            debtPayments = dao.debtPayments(shopId),
            expenses = dao.expenses(shopId),
            stockMovements = dao.stockMovements(shopId),
            cashSessions = dao.cashSessions(shopId),
            auditLogs = dao.auditLogs(shopId),
            syncQueue = dao.syncQueue(shopId)
        )

        return withContext(Dispatchers.Default) { adapter.toJson(document) }
    }

    suspend fun inspect(json: String): BackupPreview {
        val document = parse(json)
        return BackupPreview(
            shopName = document.shop.name,
            backupVersion = document.backupVersion,
            exportedAt = document.exportedAt,
            saleCount = document.sales.size,
            customerCount = document.customers.size,
            productCount = document.products.size
        )
    }

    suspend fun restore(json: String, writeSafetyCopy: suspend (String) -> Unit): ShopEntity {
        // Nothing before this line changes the database.
        val document = parse(json)

        if (dao.shopById(document.shop.id) != null) {
            writeSafetyCopy(export(document.shop.id))
        }

        return db.withTransaction {
            dao.clearSyncQueue()
            dao.clearAuditLogs()
            dao.clearCashSessions()
            dao.clearStockMovements()
            dao.clearExpenses()
            dao.clearDebtPayments()
            dao.clearPayments()
            dao.clearSaleItems()
            dao.clearSales()
            dao.clearStockCounts()
            dao.clearStockSessions()
            dao.clearCustomers()
            dao.clearProducts()
            dao.clearShops()
            dao.clearUsers()

            document.user?.let { dao.insertUser(it) }
            dao.insertShop(document.shop)
            if (document.products.isNotEmpty()) dao.insertProducts(document.products)
            if (document.customers.isNotEmpty()) dao.insertCustomers(document.customers)
            if (document.stockSessions.isNotEmpty()) dao.insertStockSessions(document.stockSessions)
            if (document.stockCounts.isNotEmpty()) dao.insertStockCounts(document.stockCounts)
            document.sales.forEach { dao.insertSale(it) }
            if (document.saleItems.isNotEmpty()) dao.insertSaleItems(document.saleItems)
            if (document.payments.isNotEmpty()) dao.insertPayments(document.payments)
            if (document.debtPayments.isNotEmpty()) dao.insertDebtPayments(document.debtPayments)
            if (document.expenses.isNotEmpty()) dao.insertExpenses(document.expenses)
            if (document.stockMovements.isNotEmpty()) dao.insertStockMovements(document.stockMovements)
            if (document.cashSessions.isNotEmpty()) dao.insertCashSessions(document.cashSessions)
            if (document.auditLogs.isNotEmpty()) dao.insertAuditLogs(document.auditLogs)
            if (document.syncQueue.isNotEmpty()) dao.insertSyncQueueRows(document.syncQueue)

            document.shop
        }
    }

    /** Parses and validates. Never touches the database, and never leaks Moshi's text. */
    private fun parse(json: String): BackupDocument {
        // Moshi can fail three ways here — bad JSON, a wrong shape, or a missing required
        // key via reflection — and none of them should reach the owner as Moshi's wording.
        val document = runCatching { adapter.fromJson(json) }.getOrElse { cause ->
            throw IllegalStateException(INVALID_FILE, cause)
        } ?: throw IllegalStateException(INVALID_FILE)

        if (document.backupVersion !in BackupDocument.SUPPORTED_VERSIONS) {
            throw IllegalStateException(
                "This backup was written by a newer version of Tuckshop Books " +
                    "(version ${document.backupVersion}). Update the app before restoring it."
            )
        }
        if (document.shop.id.isBlank() || document.shop.name.isBlank()) {
            throw IllegalStateException("Backup file is missing shop details.")
        }

        return document
    }

    private companion object {
        const val INVALID_FILE =
            "Invalid backup file. Choose a JSON file exported by Tuckshop Books."
    }
}
