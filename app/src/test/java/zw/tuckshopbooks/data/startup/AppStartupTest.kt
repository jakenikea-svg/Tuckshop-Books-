package zw.tuckshopbooks.data.startup

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import zw.tuckshopbooks.data.backup.BackupRepository
import zw.tuckshopbooks.data.db.LedgerDatabase
import zw.tuckshopbooks.data.local.TuckshopDatabase
import zw.tuckshopbooks.data.migration.LegacyDatabaseReader
import zw.tuckshopbooks.data.prefs.BookPrefs
import zw.tuckshopbooks.data.security.PinHasher
import zw.tuckshopbooks.money.CurrencyCode
import zw.tuckshopbooks.data.local.ProductEntity as LegacyProduct
import zw.tuckshopbooks.data.local.ShopEntity as LegacyShop
import zw.tuckshopbooks.data.local.UserEntity as LegacyUser

/**
 * The first launch, told from the database's point of view.
 *
 * Two owners meet this code: one who has never used the app (Setup, then a shop of their own)
 * and one who has been running 1.1.0 for a year (their shop appears, books intact, guarded by a
 * PIN only if 2.0 has one). `AppStartup` is where those two paths meet, so both are tested here
 * against real Room databases and a fake preferences holder.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppStartupTest {

    private lateinit var db: LedgerDatabase
    private lateinit var legacyDb: TuckshopDatabase
    private lateinit var prefs: FakePrefs
    private lateinit var startup: AppStartup

    private class FakePrefs(
        private var pin: String? = null,
        private var shop: String? = null
    ) : BookPrefs {
        override fun pinHash(): String? = pin
        override fun activeShopId(): String? = shop
        override fun savePinHash(hash: String) { pin = hash }
        override fun saveActiveShopId(shopId: String) { shop = shopId }
    }

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, LedgerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        legacyDb = Room.inMemoryDatabaseBuilder(context, TuckshopDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefs = FakePrefs()
        startup = AppStartup(
            db = db,
            backup = BackupRepository(db),
            legacy = LegacyDatabaseReader(legacyDb.tuckshopDao()),
            prefs = prefs
        )
    }

    @After
    fun tearDown() {
        db.close()
        legacyDb.close()
    }

    private fun newShop() = NewShop(
        ownerName = "Memory Chikafu",
        shopName = "KwaMemory Tuckshop",
        phone = "0771 000 000",
        currency = CurrencyCode.USD,
        pin = "1234"
    )

    @Test
    fun aPhoneThatHasNeverRunTheAppHasNoShop() = runBlocking {
        val state = startup.bootstrap()

        assertFalse(state.hasShop)
        assertFalse(state.hasPin)
        assertEquals(0, db.ledgerDao().shopCount())
    }

    @Test
    fun openingAShopStoresTheShopkeeperAndTheShop() = runBlocking {
        val state = startup.createShop(newShop())

        assertTrue(state.hasShop)
        assertEquals("KwaMemory Tuckshop", state.shopName)
        val shop = db.ledgerDao().activeShop()!!
        assertEquals("KwaMemory Tuckshop", shop.name)
        assertEquals(CurrencyCode.USD.code, shop.defaultCurrency)
        assertEquals(1, db.ledgerDao().shopCount())
        assertNotEquals("", shop.ownerId)
    }

    @Test
    fun thePinIsStoredAsAHashAndNotAsTheFourDigits() = runBlocking {
        startup.createShop(newShop())

        val stored = prefs.pinHash()!!
        assertNotEquals("1234", stored)
        assertTrue(PinHasher.verify("1234", stored))
        assertTrue(startup.verifyPin("1234"))
        assertFalse(startup.verifyPin("9999"))
    }

    @Test
    fun theNextLaunchAsksForThePinItWasGiven() = runBlocking {
        startup.createShop(newShop())

        val second = startup.bootstrap()

        assertTrue(second.hasShop)
        assertTrue(second.hasPin)
        assertEquals("KwaMemory Tuckshop", second.shopName)
        assertTrue(prefs.activeShopId() != null)
    }

    @Test
    fun aOneOneZeroShopAppearsOnTheFirstLaunchOfTwoPointZero() = runBlocking {
        val dao = legacyDb.tuckshopDao()
        dao.insertUser(LegacyUser(id = "user-1", fullName = "Memory Chikafu", phone = "0771 000 000"))
        dao.insertShop(
            LegacyShop(id = "shop-1", ownerId = "user-1", name = "KwaMemory Tuckshop", phone = "0771 000 000")
        )
        dao.insertProduct(
            LegacyProduct(
                id = "product-1",
                shopId = "shop-1",
                name = "Milk",
                category = "Dairy",
                unit = "Bottle",
                currency = "USD",
                costPriceMinor = 60,
                sellingPriceMinor = 100,
                quantity = 12
            )
        )

        val state = startup.bootstrap()

        assertTrue(state.hasShop)
        assertEquals("KwaMemory Tuckshop", state.shopName)
        assertEquals("Milk", db.ledgerDao().products(db.ledgerDao().activeShop()!!.id).single().name)
        // 1.1.0's PIN was never hashed, so 2.0 cannot ask for it and does not pretend to.
        assertFalse(state.hasPin)
    }

    @Test
    fun aFailedLegacyReadBlocksSetupInsteadOfOpeningAnEmptyShop() = runBlocking {
        legacyDb.close()

        val state = startup.bootstrap()

        assertTrue(state.legacyImportBlocked)
        assertFalse(state.hasShop)
        assertEquals(0, db.ledgerDao().shopCount())
    }
}
