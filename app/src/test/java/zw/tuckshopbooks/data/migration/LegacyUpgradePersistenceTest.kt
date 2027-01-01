package zw.tuckshopbooks.data.migration

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import zw.tuckshopbooks.data.backup.BackupRepository
import zw.tuckshopbooks.data.db.LedgerDatabase
import zw.tuckshopbooks.data.local.TuckshopDatabase
import zw.tuckshopbooks.data.local.CustomerEntity as LegacyCustomer
import zw.tuckshopbooks.data.local.PaymentEntity as LegacyPayment
import zw.tuckshopbooks.data.local.ProductEntity as LegacyProduct
import zw.tuckshopbooks.data.local.SaleEntity as LegacySale
import zw.tuckshopbooks.data.local.SaleItemEntity as LegacySaleItem
import zw.tuckshopbooks.data.local.ShopEntity as LegacyShop
import zw.tuckshopbooks.data.local.UserEntity as LegacyUser

/**
 * Complements the in-memory importer tests with the file-backed path used by an upgraded install.
 *
 * The legacy database is populated, closed, and reopened before 2.0 reads it. The imported ledger
 * is then closed and reopened too, proving that the result is durable and that a later launch does
 * not import over it. This tests database-file behavior, not APK installation or signing.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LegacyUpgradePersistenceTest {

    private lateinit var context: Context
    private val legacyDatabaseName = "legacy_upgrade_persistence_test.db"
    private val ledgerDatabaseName = "ledger_upgrade_persistence_test.db"
    private val shopId = "upgrade-shop"

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(legacyDatabaseName)
        context.deleteDatabase(ledgerDatabaseName)
        runBlocking { seedLegacyDatabaseAndCloseIt() }
    }

    @After
    fun tearDown() {
        context.deleteDatabase(legacyDatabaseName)
        context.deleteDatabase(ledgerDatabaseName)
    }

    private suspend fun seedLegacyDatabaseAndCloseIt() {
        val legacy = Room.databaseBuilder(context, TuckshopDatabase::class.java, legacyDatabaseName)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = legacy.tuckshopDao()
            dao.insertUser(LegacyUser(id = "upgrade-user", fullName = "Memory Chikafu", phone = "0771 000 000"))
            dao.insertShop(
                LegacyShop(
                    id = shopId,
                    ownerId = "upgrade-user",
                    name = "KwaMemory Tuckshop",
                    phone = "0771 000 000"
                )
            )
            dao.insertProduct(
                LegacyProduct(
                    id = "upgrade-product",
                    shopId = shopId,
                    name = "Milk",
                    category = "Dairy",
                    unit = "Bottle",
                    currency = "USD",
                    costPriceMinor = 60,
                    sellingPriceMinor = 100,
                    quantity = 12
                )
            )
            dao.insertCustomer(
                LegacyCustomer(id = "upgrade-customer", shopId = shopId, name = "Tendai", phone = "0772 000 000")
            )
            dao.insertSale(
                LegacySale(
                    id = "upgrade-sale",
                    shopId = shopId,
                    sessionId = "upgrade-session",
                    saleNumber = "S-0001",
                    saleMode = "INDIVIDUAL",
                    currency = "USD",
                    subtotalMinor = 200,
                    totalMinor = 200
                )
            )
            dao.insertSaleItems(
                listOf(
                    LegacySaleItem(
                        id = "upgrade-sale-item",
                        saleId = "upgrade-sale",
                        productId = "upgrade-product",
                        productName = "Milk",
                        quantity = 2,
                        costPriceMinor = 60,
                        sellingPriceMinor = 100,
                        lineTotalMinor = 200
                    )
                )
            )
            dao.insertPayments(
                listOf(
                    LegacyPayment(
                        id = "upgrade-payment",
                        shopId = shopId,
                        saleId = "upgrade-sale",
                        amountMinor = 200,
                        currency = "USD",
                        paymentMethod = "CASH"
                    )
                )
            )
        } finally {
            legacy.close()
        }
    }

    @Test
    fun fileBackedLegacyBooksImportOnceAndRemainDurableWithoutChangingTheOldDatabase() = runBlocking {
        val legacy = Room.databaseBuilder(context, TuckshopDatabase::class.java, legacyDatabaseName)
            .allowMainThreadQueries()
            .build()
        val ledger = Room.databaseBuilder(context, LedgerDatabase::class.java, ledgerDatabaseName)
            .allowMainThreadQueries()
            .build()

        val firstImport = try {
            LegacyShopImporter(
                reader = LegacyDatabaseReader(legacy.tuckshopDao()),
                backup = BackupRepository(ledger),
                hasAnyShop = { ledger.ledgerDao().shopById(shopId) != null }
            ).importOnce { }
        } finally {
            legacy.close()
            ledger.close()
        }
        assertTrue("Was: $firstImport", firstImport is LegacyImportOutcome.Imported)

        val reopenedLedger = Room.databaseBuilder(context, LedgerDatabase::class.java, ledgerDatabaseName)
            .allowMainThreadQueries()
            .build()
        val reopenedLegacy = Room.databaseBuilder(context, TuckshopDatabase::class.java, legacyDatabaseName)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = reopenedLedger.ledgerDao()
            assertEquals("KwaMemory Tuckshop", dao.shopById(shopId)?.name)
            assertEquals("Milk", dao.products(shopId).single().name)
            assertEquals(12, dao.products(shopId).single().quantity)
            assertEquals("Tendai", dao.customers(shopId).single().name)
            assertEquals("S-0001", dao.sales(shopId).single().saleNumber)
            assertEquals(200L, dao.sales(shopId).single().totalMinor)
            assertEquals("Milk", dao.saleItemsForShop(shopId).single().productName)
            assertEquals(2, dao.saleItemsForShop(shopId).single().quantity)
            assertEquals(200L, dao.saleItemsForShop(shopId).single().lineTotalMinor)
            assertEquals(200L, dao.shopPayments(shopId).single().amountMinor)
            assertEquals("upgrade-sale", dao.shopPayments(shopId).single().saleId)

            val repeatedImport = LegacyShopImporter(
                reader = LegacyDatabaseReader(reopenedLegacy.tuckshopDao()),
                backup = BackupRepository(reopenedLedger),
                hasAnyShop = { dao.shopById(shopId) != null }
            ).importOnce { }
            assertEquals(LegacyImportOutcome.AlreadyImported, repeatedImport)
            assertEquals(1, dao.products(shopId).size)
            assertEquals(1, dao.sales(shopId).size)

            val legacyProduct = reopenedLegacy.tuckshopDao().getProductById("upgrade-product")!!
            assertEquals(12, legacyProduct.quantity)
            assertEquals(100L, legacyProduct.sellingPriceMinor)
        } finally {
            reopenedLedger.close()
            reopenedLegacy.close()
        }
    }
}
