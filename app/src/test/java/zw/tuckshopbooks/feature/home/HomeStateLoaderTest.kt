package zw.tuckshopbooks.feature.home

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import zw.tuckshopbooks.data.db.LedgerDatabase
import zw.tuckshopbooks.data.db.entity.CustomerEntity
import zw.tuckshopbooks.data.db.entity.ProductEntity
import zw.tuckshopbooks.data.db.entity.SaleEntity
import zw.tuckshopbooks.data.db.entity.ShopEntity
import zw.tuckshopbooks.data.model.SaleMode
import zw.tuckshopbooks.data.model.SaleStatus
import zw.tuckshopbooks.money.CurrencyCode

/**
 * Home read from the real books: today's takings per currency, what is running out, and who
 * owes what — each from its own table, none of them added to another currency.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HomeStateLoaderTest {

    private lateinit var db: LedgerDatabase
    private lateinit var loader: HomeStateLoader
    private val shopId = "shop-1"
    private var now = 1_600_000_000_000L
    private val day = 24L * 60L * 60L * 1000L

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, LedgerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        loader = HomeStateLoader(db) { now }
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun seed(shopName: String = "KwaMemory Tuckshop") {
        db.ledgerDao().insertUser(
            zw.tuckshopbooks.data.db.entity.UserEntity(id = "user-1", fullName = "Memory", phone = "0771")
        )
        db.ledgerDao().insertShop(
            ShopEntity(id = shopId, ownerId = "user-1", name = shopName, phone = "0771")
        )
    }

    private suspend fun insertSale(id: String, totalMinor: Long, at: Long, currency: CurrencyCode = CurrencyCode.USD, customer: String? = null) {
        db.ledgerDao().insertSale(
            SaleEntity(
                id = id,
                shopId = shopId,
                sessionId = "session-1",
                saleNumber = "S-$id",
                saleMode = SaleMode.INDIVIDUAL.name,
                customerId = customer,
                currency = currency.code,
                subtotalMinor = totalMinor,
                discountMinor = 0,
                totalMinor = totalMinor,
                status = SaleStatus.COMPLETED.name,
                createdAt = at
            )
        )
    }

    @Test
    fun namesTheShopAndTodaysTakingsInBothCurrencies() {
        runBlocking {
            seed()
            insertSale("a", 12650, now)
            insertSale("b", 84000, now, currency = CurrencyCode.ZIG)

            val state = loader.load(shopId)

            assertEquals("KwaMemory Tuckshop", state.shopName)
            assertEquals(2, state.todaySalesCount)
            assertEquals(12650L, state.todayUsd.minor)
            assertEquals(84000L, state.todayZig.minor)
            assertFalse(state.isLoading)
        }
    }

    @Test
    fun yesterdaysSalesAreNotToday() {
        runBlocking {
            seed()
            insertSale("old", 5000, now - day)

            val state = loader.load(shopId)

            assertEquals(0, state.todaySalesCount)
            assertEquals(0L, state.todayUsd.minor)
        }
    }

    @Test
    fun namesWhatIsRunningOutLowestFirst() {
        runBlocking {
            seed()
            db.ledgerDao().insertProduct(
                ProductEntity(id = "bread", shopId = shopId, name = "Bread", category = "Bakery", unit = "Loaf", currency = "USD", costPriceMinor = 800, sellingPriceMinor = 1000, quantity = 1)
            )
            db.ledgerDao().insertProduct(
                ProductEntity(id = "milk", shopId = shopId, name = "Milk", category = "Dairy", unit = "Bottle", currency = "USD", costPriceMinor = 600, sellingPriceMinor = 1000, quantity = 3)
            )
            db.ledgerDao().insertProduct(
                ProductEntity(id = "salt", shopId = shopId, name = "Salt", category = "Grocery", unit = "Bag", currency = "USD", costPriceMinor = 100, sellingPriceMinor = 200, quantity = 40)
            )

            val state = loader.load(shopId)

            assertEquals(listOf("Bread", "Milk"), state.lowStockNames)
            assertEquals("Bread and Milk are running out", state.lowStockSummary)
        }
    }

    @Test
    fun reportsWhatCustomersOweWithoutAddingTheCurrenciesTogether() {
        runBlocking {
            seed()
            db.ledgerDao().insertCustomer(
                CustomerEntity(id = "cust-1", shopId = shopId, name = "Tendai", phone = "0772")
            )
            insertSale("usd", 5000, now, customer = "cust-1")
            insertSale("zig", 90000, now, currency = CurrencyCode.ZIG, customer = "cust-1")

            val state = loader.load(shopId)

            assertEquals(5000L, state.debtsUsd.minor)
            assertEquals(90000L, state.debtsZig.minor)
        }
    }

    @Test
    fun anUnopenedTinIsNotPretendedToBeZeroBalanced() {
        runBlocking {
            seed()

            val state = loader.load(shopId)

            assertTrue(state.cashCountedUsd == null)
            assertEquals(0L, state.cashExpectedUsd.minor)
        }
    }
}
