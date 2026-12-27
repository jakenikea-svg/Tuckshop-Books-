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
import zw.tuckshopbooks.data.db.entity.ProductEntity
import zw.tuckshopbooks.data.model.SaleStatus
import zw.tuckshopbooks.money.CurrencyCode
import zw.tuckshopbooks.money.Money

/**
 * The write path for a sale, ported from the 1.1.0 `TuckshopRepositoryTest` cases that
 * matter and extended for the `Money` type. Everything here is a rule an owner can feel:
 * the price charged, the change handed back, the stock on the shelf, the audit trail.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SalesRepositoryTest {

    private lateinit var db: LedgerDatabase
    private lateinit var repository: SalesRepository
    private val shopId = "shop-1"
    private val userId = "user-1"
    private var now = 1_000_000_000_000L

    private fun money(minor: Long, currency: CurrencyCode = CurrencyCode.USD) = Money.of(minor, currency)

    private fun product(
        id: String,
        priceMinor: Long,
        costMinor: Long,
        quantity: Int,
        currency: CurrencyCode = CurrencyCode.USD
    ) = ProductEntity(
        id = id,
        shopId = shopId,
        name = "Product $id",
        category = "Groceries",
        unit = "Piece",
        currency = currency.code,
        costPriceMinor = costMinor,
        sellingPriceMinor = priceMinor,
        quantity = quantity
    )

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, LedgerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = SalesRepository(db) { now }
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun insert(entity: ProductEntity) = db.ledgerDao().insertProduct(entity)

    private suspend fun sell(
        lines: List<BasketLine>,
        cash: Long = 0,
        mobile: Long = 0,
        discount: Long = 0,
        currency: CurrencyCode = CurrencyCode.USD,
        customerId: String? = null,
        allowStockOverride: Boolean = false
    ) = repository.recordIndividualSale(
        shopId = shopId,
        actorUserId = userId,
        currency = currency,
        lines = lines,
        discount = money(discount, currency),
        cashTendered = money(cash, currency),
        mobilePaid = money(mobile, currency),
        customerId = customerId,
        allowStockOverride = allowStockOverride
    )

    @Test
    fun recordsTheSaleAtTheLiveDatabasePriceAndDeductsStock() = runBlocking {
        insert(product("bread", priceMinor = 120, costMinor = 70, quantity = 10))

        val sale = sell(listOf(BasketLine("bread", 2)), cash = 240)

        assertEquals("S-0001", sale.saleNumber)
        assertEquals(240L, sale.totalMinor)
        assertEquals(SaleStatus.COMPLETED.name, sale.status)

        val items = db.ledgerDao().saleItems(sale.id)
        assertEquals(1, items.size)
        assertEquals(120L, items.first().sellingPriceMinor)
        assertEquals(70L, items.first().costPriceMinor)
        assertEquals(240L, items.first().lineTotalMinor)

        assertEquals(8, db.ledgerDao().productById("bread")!!.quantity)
    }

    @Test
    fun booksOnlyWhatIsOwedWhenANoteIsBiggerThanTheTotal() = runBlocking {
        insert(product("bread", priceMinor = 120, costMinor = 70, quantity = 10))

        val sale = sell(listOf(BasketLine("bread", 2)), cash = 500)

        val payments = db.ledgerDao().payments(sale.id)
        assertEquals(1, payments.size)
        assertEquals(240L, payments.first().amountMinor)
        assertEquals(240L, sale.totalMinor)
        // Change is handed back, never booked: the till would otherwise over-state by 300.
        assertTrue(db.ledgerDao().auditLogs(shopId).isNotEmpty())
    }

    @Test
    fun splitsCashAndMobileIntoTwoPaymentRows() = runBlocking {
        insert(product("sugar", priceMinor = 200, costMinor = 100, quantity = 5))

        val sale = sell(listOf(BasketLine("sugar", 1)), cash = 80, mobile = 150)

        val payments = db.ledgerDao().payments(sale.id).sortedBy { it.paymentMethod }
        assertEquals(listOf("CASH", "MOBILE_MONEY"), payments.map { it.paymentMethod })
        assertEquals(listOf(50L, 150L), payments.map { it.amountMinor })
    }

    @Test
    fun refusesToSellAZigProductInAUsdSale() {
        // Block body: expression-bodied tests ending in assertThrows return the Throwable and
        // JUnit 4 rejects the whole class. Third occurrence in this repo — now linted by
        // ArchitectureRulesTest so it cannot happen again.
        runBlocking {
            insert(product("soap", priceMinor = 1900, costMinor = 1400, quantity = 5, currency = CurrencyCode.ZIG))

            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { sell(listOf(BasketLine("soap", 1)), cash = 1900) }
            }
        }
    }

    @Test
    fun refusesMoreThanTheShelfHoldsUnlessTheOwnerOverrides() = runBlocking {
        insert(product("milk", priceMinor = 150, costMinor = 100, quantity = 1))

        val failure = assertThrows(IllegalStateException::class.java) {
            runBlocking { sell(listOf(BasketLine("milk", 3)), cash = 450) }
        }
        assertTrue(
            "Message should name the product and the shortfall, was: ${failure.message}",
            failure.message.orEmpty().contains("Product milk")
        )

        val sale = sell(listOf(BasketLine("milk", 3)), cash = 450, allowStockOverride = true)
        assertEquals(-2, db.ledgerDao().productById("milk")!!.quantity)
        assertEquals(450L, sale.totalMinor)
    }

    @Test
    fun requiresACustomerWhenPartOfTheSaleIsCredit() = runBlocking {
        insert(product("bread", priceMinor = 120, costMinor = 70, quantity = 10))

        val failure = assertThrows(IllegalArgumentException::class.java) {
            runBlocking { sell(listOf(BasketLine("bread", 2)), cash = 100) }
        }
        assertTrue(
            "Message should ask for a customer, was: ${failure.message}",
            failure.message.orEmpty().contains("customer")
        )

        val sale = sell(listOf(BasketLine("bread", 2)), cash = 100, customerId = "cust-1")
        assertEquals("cust-1", sale.customerId)
    }

    @Test
    fun writesAnAuditRowAndASyncQueueRowForTheSale() = runBlocking {
        insert(product("bread", priceMinor = 120, costMinor = 70, quantity = 10))

        val sale = sell(listOf(BasketLine("bread", 1)), cash = 120)

        val audit = db.ledgerDao().auditLogs(shopId)
        assertEquals(1, audit.size)
        assertEquals("SALE_RECORDED", audit.first().action)
        assertEquals(sale.id, audit.first().entityId)
        assertEquals(userId, audit.first().userId)

        val queue = db.ledgerDao().syncQueue(shopId)
        assertEquals(1, queue.size)
        assertEquals("sales", queue.first().entityType)
        assertEquals(sale.id, queue.first().entityId)
    }

    @Test
    fun recordsTheStockMovementThatExplainsTheDeduction() = runBlocking {
        insert(product("bread", priceMinor = 120, costMinor = 70, quantity = 10))

        val sale = sell(listOf(BasketLine("bread", 2)), cash = 240)

        val movements = db.ledgerDao().stockMovements(shopId)
        assertEquals(1, movements.size)
        assertEquals("SALE", movements.first().movementType)
        assertEquals(-2, movements.first().quantityChange)
        assertEquals(sale.id, movements.first().referenceId)
    }
}
