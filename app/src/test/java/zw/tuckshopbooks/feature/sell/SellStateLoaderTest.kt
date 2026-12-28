package zw.tuckshopbooks.feature.sell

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
import zw.tuckshopbooks.data.db.LedgerDatabase
import zw.tuckshopbooks.data.db.entity.ProductEntity
import zw.tuckshopbooks.money.CurrencyCode

/**
 * The sell screen must be fed from the real shelf, not from a fixture, so this drives a real
 * Room database: every product the owner has active appears, at its live price and quantity.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SellStateLoaderTest {

    private lateinit var db: LedgerDatabase
    private lateinit var loader: SellStateLoader
    private val shopId = "shop-1"

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, LedgerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        loader = SellStateLoader(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun insert(
        id: String,
        name: String,
        priceMinor: Long,
        quantity: Int,
        currency: CurrencyCode = CurrencyCode.USD,
        isActive: Boolean = true
    ) {
        db.ledgerDao().insertProduct(
            ProductEntity(
                id = id,
                shopId = shopId,
                name = name,
                category = "Groceries",
                unit = "Piece",
                currency = currency.code,
                costPriceMinor = priceMinor / 2,
                sellingPriceMinor = priceMinor,
                quantity = quantity,
                isActive = isActive
            )
        )
    }

    @Test
    fun offersTheProductsOnTheShelfInTheChosenCurrency() {
        runBlocking {
            insert("milk", "Milk", priceMinor = 1250, quantity = 12)
            insert("mealie", "Mealie meal", priceMinor = 4000, quantity = 8, currency = CurrencyCode.ZIG)

            val state = loader.load(shopId, CurrencyCode.USD)

            assertEquals(listOf("Milk"), state.products.map { it.name })
            assertEquals(1250L, state.products.single().unitPrice.minor)
            assertEquals(CurrencyCode.USD, state.currency)
        }
    }

    @Test
    fun archivedProductsAreNotOffered() {
        runBlocking {
            insert("milk", "Milk", priceMinor = 1250, quantity = 12)
            insert("soap", "Soap", priceMinor = 500, quantity = 5, isActive = false)

            val state = loader.load(shopId, CurrencyCode.USD)

            assertTrue(state.products.none { it.name == "Soap" })
        }
    }

    @Test
    fun theBasketIsKeptAcrossAReload() {
        runBlocking {
            insert("milk", "Milk", priceMinor = 1250, quantity = 12)
            val basket = listOf(
                SellLine("milk", "Milk", zw.tuckshopbooks.money.Money.of(1250, CurrencyCode.USD), 2)
            )

            val state = loader.load(shopId, CurrencyCode.USD, basket = basket)

            assertEquals(2, state.itemCount)
            assertEquals(2500L, state.total.minor)
        }
    }
}
