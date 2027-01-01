package zw.tuckshopbooks.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import zw.tuckshopbooks.data.db.LedgerDatabase
import zw.tuckshopbooks.data.model.StockMovementType
import zw.tuckshopbooks.money.CurrencyCode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProductCreationRepositoryTest {
    private lateinit var db: LedgerDatabase
    private lateinit var repository: ProductCreationRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, LedgerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = ProductCreationRepository(db) { 1_000L }
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun addProductPersistsOpeningStockAndAuditAtomically() = runBlocking {
        val product = repository.addProduct(
            shopId = "shop-1",
            actorUserId = "owner-1",
            name = "  Maize meal  ",
            category = "Groceries",
            unit = "Bag",
            currency = CurrencyCode.ZIG,
            costPriceMinor = 800,
            sellingPriceMinor = 1_000,
            openingQuantity = 6,
            lowStockLevel = 2
        )

        assertEquals("Maize meal", product.name)
        assertEquals("ZIG", product.currency)
        assertEquals(6, db.ledgerDao().productById(product.id)?.quantity)
        val movement = db.ledgerDao().stockMovements("shop-1").single()
        assertEquals(StockMovementType.OPENING.name, movement.movementType)
        assertEquals(6, movement.quantityChange)
        assertTrue(db.ledgerDao().auditLogs("shop-1").any { it.entityId == product.id })
        assertEquals(2, db.ledgerDao().syncQueue("shop-1").size)
    }

    @Test
    fun invalidOpeningQuantityWritesNothing() {
        val failure = assertThrows(IllegalArgumentException::class.java) {
            runBlocking {
                repository.addProduct(
                    shopId = "shop-1",
                    actorUserId = "owner-1",
                    name = "Milk",
                    category = "Dairy",
                    unit = "Packet",
                    currency = CurrencyCode.USD,
                    costPriceMinor = 50,
                    sellingPriceMinor = 100,
                    openingQuantity = -1,
                    lowStockLevel = 3
                )
            }
        }
        assertTrue(failure.message.orEmpty().contains("quantity"))
        runBlocking { assertTrue(db.ledgerDao().products("shop-1").isEmpty()) }
    }

    @Test
    fun zeroOpeningQuantityDoesNotCreateFakeMovement() = runBlocking {
        val product = repository.addProduct(
            shopId = "shop-1",
            actorUserId = "owner-1",
            name = "Soap",
            category = "Household",
            unit = "Bar",
            currency = CurrencyCode.USD,
            costPriceMinor = 50,
            sellingPriceMinor = 100,
            openingQuantity = 0,
            lowStockLevel = 5
        )

        assertEquals(0, product.quantity)
        assertTrue(db.ledgerDao().stockMovements("shop-1").isEmpty())
        assertEquals(1, db.ledgerDao().syncQueue("shop-1").size)
    }
}
