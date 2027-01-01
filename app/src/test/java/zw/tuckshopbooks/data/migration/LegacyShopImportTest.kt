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
import zw.tuckshopbooks.data.db.entity.ShopEntity as CurrentShop
import zw.tuckshopbooks.data.db.entity.UserEntity as CurrentUser
import zw.tuckshopbooks.data.local.TuckshopDatabase
import zw.tuckshopbooks.data.local.CustomerEntity as LegacyCustomer
import zw.tuckshopbooks.data.local.ProductEntity as LegacyProduct
import zw.tuckshopbooks.data.local.SaleEntity as LegacySale
import zw.tuckshopbooks.data.local.ShopEntity as LegacyShop
import zw.tuckshopbooks.data.local.UserEntity as LegacyUser

/**
 * The upgrade an existing owner takes silently, on first launch of 2.0: the 1.1.0 database on
 * the phone becomes the 2.0 database, once, without asking and without losing anything.
 *
 * The 1.1.0 side here is a real Room database holding 1.1.0's own entity classes, so the test
 * exercises the actual read path rather than a JSON fixture. The 2.0 side is the real
 * `BackupRepository` writing into a real (in-memory) 2.0 database.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LegacyShopImportTest {

    private lateinit var legacyDb: TuckshopDatabase
    private lateinit var db: LedgerDatabase
    private lateinit var importer: LegacyShopImporter
    private val shopId = "shop-1"

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        legacyDb = Room.inMemoryDatabaseBuilder(context, TuckshopDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        db = Room.inMemoryDatabaseBuilder(context, LedgerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        importer = importer()
    }

    @After
    fun tearDown() {
        legacyDb.close()
        db.close()
    }

    private fun importer() = LegacyShopImporter(
        reader = LegacyDatabaseReader(legacyDb.tuckshopDao()),
        backup = BackupRepository(db),
        hasAnyShop = { db.ledgerDao().shopById(shopId) != null }
    )

    /** Fills the 1.1.0 database the way 1.1.0 would have: one shop, one product, one sale. */
    private fun seedLegacyShop() = runBlocking {
        val dao = legacyDb.tuckshopDao()
        dao.insertUser(LegacyUser(id = "user-1", fullName = "Memory Chikafu", phone = "0771 000 000"))
        dao.insertShop(
            LegacyShop(id = shopId, ownerId = "user-1", name = "KwaMemory Tuckshop", phone = "0771 000 000")
        )
        dao.insertProduct(
            LegacyProduct(
                id = "product-1",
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
            LegacyCustomer(id = "cust-1", shopId = shopId, name = "Tendai", phone = "0772 000 000")
        )
        dao.insertSale(
            LegacySale(
                id = "sale-1",
                shopId = shopId,
                sessionId = "session-1",
                saleNumber = "S-0001",
                saleMode = "INDIVIDUAL",
                currency = "USD",
                subtotalMinor = 200,
                totalMinor = 200
            )
        )
    }

    @Test
    fun aOneOneZeroShopIsImportedOnFirstLaunch() = runBlocking {
        seedLegacyShop()
        var safetyCopies = 0

        val outcome = importer.importOnce { safetyCopies++ }

        assertTrue("Was: $outcome", outcome is LegacyImportOutcome.Imported)
        outcome as LegacyImportOutcome.Imported
        assertEquals("KwaMemory Tuckshop", outcome.shopName)
        assertEquals(1, outcome.products)
        assertEquals(1, outcome.sales)
        // Nothing was overwritten, so no safety copy was needed.
        assertEquals(0, safetyCopies)

        val product = db.ledgerDao().products(shopId).single()
        assertEquals("Milk", product.name)
        assertEquals(100L, product.sellingPriceMinor)
        assertEquals(12, product.quantity)
    }

    @Test
    fun theWholeHistoryCrossesNotJustTheShelf() = runBlocking {
        seedLegacyShop()

        importer.importOnce { }

        val sale = db.ledgerDao().sales(shopId).single()
        assertEquals("S-0001", sale.saleNumber)
        assertEquals(200L, sale.totalMinor)
        assertEquals("Tendai", db.ledgerDao().customers(shopId).single().name)
    }

    @Test
    fun importingTwiceDoesNotDoubleTheBooks() = runBlocking {
        seedLegacyShop()
        importer.importOnce { }

        val second = importer.importOnce { }

        assertEquals(LegacyImportOutcome.AlreadyImported, second)
        assertEquals(1, db.ledgerDao().products(shopId).size)
        assertEquals(1, db.ledgerDao().sales(shopId).size)
    }

    @Test
    fun anExistingTwoPointZeroShopDoesNotDependOnTheLegacyDatabase() = runBlocking {
        val dao = db.ledgerDao()
        dao.insertUser(CurrentUser(id = "new-user", fullName = "New Owner", phone = "0771 000 000"))
        dao.insertShop(
            CurrentShop(
                id = shopId,
                ownerId = "new-user",
                name = "Existing 2.0 shop",
                phone = "0771 000 000"
            )
        )
        legacyDb.close()

        val outcome = importer.importOnce { error("An existing shop must never be overwritten") }

        assertEquals(LegacyImportOutcome.AlreadyImported, outcome)
        assertEquals("Existing 2.0 shop", dao.shopById(shopId)?.name)
    }

    @Test
    fun aFreshInstallHasNothingToImport() = runBlocking {
        val outcome = importer.importOnce { }

        assertEquals(LegacyImportOutcome.NothingToImport, outcome)
        assertEquals(0, db.ledgerDao().products(shopId).size)
    }

    @Test
    fun theLegacyBooksAreLeftExactlyAsTheyWere() = runBlocking {
        seedLegacyShop()

        importer.importOnce { }

        val legacyProduct = legacyDb.tuckshopDao().getProductById("product-1")!!
        assertEquals(12, legacyProduct.quantity)
        assertEquals(100L, legacyProduct.sellingPriceMinor)
    }
}
