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
import zw.tuckshopbooks.data.model.SaleMode
import zw.tuckshopbooks.data.model.SessionStatus
import zw.tuckshopbooks.data.model.StockMovementType
import zw.tuckshopbooks.money.CurrencyCode
import zw.tuckshopbooks.money.Money

/**
 * Stock is the part of a tuckshop an owner can physically check, so every rule here is one
 * they can catch the app breaking: the shelf number, the movement history that explains it,
 * and the end-of-day count that turns a shelf into sales.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StockRepositoryTest {

    private lateinit var db: LedgerDatabase
    private lateinit var repository: StockRepository
    private val shopId = "shop-1"
    private val userId = "user-1"
    private var now = 1_000_000_000_000L

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, LedgerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = StockRepository(db) { now }
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun money(minor: Long, currency: CurrencyCode = CurrencyCode.USD) = Money.of(minor, currency)

    private suspend fun insert(
        id: String,
        quantity: Int,
        priceMinor: Long = 100,
        costMinor: Long = 60,
        currency: CurrencyCode = CurrencyCode.USD,
        isActive: Boolean = true
    ) {
        db.ledgerDao().insertProduct(
            ProductEntity(
                id = id,
                shopId = shopId,
                name = "Product $id",
                category = "Groceries",
                unit = "Piece",
                currency = currency.code,
                costPriceMinor = costMinor,
                sellingPriceMinor = priceMinor,
                quantity = quantity,
                isActive = isActive
            )
        )
    }

    @Test
    fun restockingRaisesTheShelfAndExplainsWhy() {
        runBlocking {
            insert("milk", quantity = 5)

            val movement = repository.recordMovement(
                shopId = shopId,
                actorUserId = userId,
                productId = "milk",
                type = StockMovementType.RESTOCK,
                quantityDelta = 12,
                reason = "  Delivery from Musina  "
            )

            assertEquals(17, db.ledgerDao().productById("milk")?.quantity)
            assertEquals(12, movement.quantityChange)
            assertEquals(StockMovementType.RESTOCK.name, movement.movementType)
            assertEquals("Delivery from Musina", movement.reason)
            assertTrue(db.ledgerDao().auditLogs(shopId).any { it.action == "STOCK_RESTOCK" })
            assertEquals(1, db.ledgerDao().syncQueue(shopId).size)
        }
    }

    @Test
    fun aBlankReasonFallsBackToTheMovementLabel() {
        runBlocking {
            insert("milk", quantity = 5)

            val movement = repository.recordMovement(
                shopId = shopId,
                actorUserId = userId,
                productId = "milk",
                type = StockMovementType.DAMAGED,
                quantityDelta = -2,
                reason = "   "
            )

            assertEquals(StockMovementType.DAMAGED.label, movement.reason)
            assertEquals(3, db.ledgerDao().productById("milk")?.quantity)
        }
    }

    @Test
    fun refusesToPushTheShelfBelowZero() {
        runBlocking {
            insert("milk", quantity = 5)

            val failure = assertThrows(IllegalStateException::class.java) {
                runBlocking {
                    repository.recordMovement(
                        shopId = shopId,
                        actorUserId = userId,
                        productId = "milk",
                        type = StockMovementType.DAMAGED,
                        quantityDelta = -9,
                        reason = "Dropped the crate"
                    )
                }
            }

            assertTrue("Was: ${failure.message}", failure.message.orEmpty().contains("Product milk (5 left, need 9)"))
            assertEquals(5, db.ledgerDao().productById("milk")?.quantity)
            assertTrue(db.ledgerDao().stockMovements(shopId).isEmpty())
        }
    }

    @Test
    fun startingACountSnapshotsEveryActiveProduct() {
        runBlocking {
            insert("milk", quantity = 5)
            insert("bread", quantity = 3)
            insert("soap", quantity = 4, isActive = false)

            val session = repository.startStockCount(shopId, userId)
            val counts = db.ledgerDao().stockCounts(session.id)

            assertEquals(SaleMode.STOCK_COUNT.name, session.mode)
            assertEquals(SessionStatus.OPEN.name, session.status)
            assertEquals(listOf("bread", "milk"), counts.map { it.productId }.sorted())
            assertTrue(counts.all { it.openingQuantity == it.closingQuantity })
            assertTrue(counts.all { it.estimatedSold == 0 })
        }
    }

    @Test
    fun aCountLineEstimatesWhatLeftTheShelf() {
        runBlocking {
            insert("milk", quantity = 10)
            val session = repository.startStockCount(shopId, userId)
            val line = db.ledgerDao().stockCounts(session.id).first { it.productId == "milk" }

            val counted = repository.updateCountLine(
                count = line,
                closingQuantity = 4,
                restockedQuantity = 2,
                wastedQuantity = 1
            )

            assertEquals(4, counted.closingQuantity)
            assertEquals(7, counted.estimatedSold)
            assertEquals(7, db.ledgerDao().stockCounts(session.id).first { it.productId == "milk" }.estimatedSold)
        }
    }

    @Test
    fun aCountThatFindsMoreStockThanExpectedNeverInventsSales() {
        runBlocking {
            insert("milk", quantity = 10)
            val session = repository.startStockCount(shopId, userId)
            val line = db.ledgerDao().stockCounts(session.id).first { it.productId == "milk" }

            val counted = repository.updateCountLine(
                count = line,
                closingQuantity = 14,
                restockedQuantity = 0,
                wastedQuantity = 0
            )

            assertEquals(0, counted.estimatedSold)
        }
    }

    @Test
    fun reconcilingTurnsTheCountIntoSalesAndReopensTheShop() {
        runBlocking {
            insert("milk", quantity = 10, priceMinor = 100, costMinor = 60)
            insert("mealie", quantity = 10, priceMinor = 500, costMinor = 300, currency = CurrencyCode.ZIG)

            val session = repository.startStockCount(shopId, userId)
            val counts = db.ledgerDao().stockCounts(session.id)
            counts.forEach { count ->
                val closing = if (count.productId == "milk") 6 else 8
                repository.updateCountLine(count, closingQuantity = closing, restockedQuantity = 0, wastedQuantity = 0)
            }

            val sales = repository.reconcileStockCount(
                shopId = shopId,
                actorUserId = userId,
                sessionId = session.id,
                usd = CountPayments(cash = money(400), mobile = money(0)),
                zig = CountPayments(cash = money(0, CurrencyCode.ZIG), mobile = money(1000, CurrencyCode.ZIG))
            )

            assertEquals(2, sales.size)
            val usd = sales.first { it.currency == CurrencyCode.USD.code }
            val zig = sales.first { it.currency == CurrencyCode.ZIG.code }
            assertEquals("E-0001", usd.saleNumber)
            assertEquals("E-0002", zig.saleNumber)
            assertEquals(400L, usd.totalMinor)
            assertEquals(1000L, zig.totalMinor)
            assertTrue(usd.isEstimate && zig.isEstimate)
            assertEquals(SaleMode.STOCK_COUNT.name, usd.saleMode)

            assertEquals(6, db.ledgerDao().productById("milk")?.quantity)
            assertEquals(8, db.ledgerDao().productById("mealie")?.quantity)
            assertEquals(400L, db.ledgerDao().payments(usd.id).single().amountMinor)

            assertEquals(
                SessionStatus.CLOSED.name,
                db.ledgerDao().stockSessionById(session.id)?.status
            )
            assertEquals(
                SaleMode.INDIVIDUAL.name,
                db.ledgerDao().openStockSession(shopId)?.mode
            )
        }
    }

    @Test
    fun reconcilingRefusesCreditThatIsNotAllocatedToACustomer() {
        runBlocking {
            insert("milk", quantity = 10, priceMinor = 100, costMinor = 60)
            val session = repository.startStockCount(shopId, userId)
            val line = db.ledgerDao().stockCounts(session.id).first()
            repository.updateCountLine(line, closingQuantity = 6, restockedQuantity = 0, wastedQuantity = 0)

            val failure = assertThrows(IllegalArgumentException::class.java) {
                runBlocking {
                    repository.reconcileStockCount(
                        shopId = shopId,
                        actorUserId = userId,
                        sessionId = session.id,
                        usd = CountPayments(cash = money(100), mobile = money(0)),
                        zig = CountPayments(cash = money(0, CurrencyCode.ZIG), mobile = money(0, CurrencyCode.ZIG))
                    )
                }
            }

            assertTrue("Was: ${failure.message}", failure.message.orEmpty().contains("customer"))
            assertTrue(db.ledgerDao().sales(shopId).isEmpty())
        }
    }

    @Test
    fun reconcilingRefusesMobileMoneyBeyondTheEstimate() {
        // Cash can be overpaid — that is change. Mobile money cannot: the owner has no way to
        // hand change back through it, so the app must refuse instead of recording a fiction.
        runBlocking {
            insert("milk", quantity = 10, priceMinor = 100, costMinor = 60)
            val session = repository.startStockCount(shopId, userId)
            val line = db.ledgerDao().stockCounts(session.id).first()
            repository.updateCountLine(line, closingQuantity = 6, restockedQuantity = 0, wastedQuantity = 0)

            assertThrows(IllegalArgumentException::class.java) {
                runBlocking {
                    repository.reconcileStockCount(
                        shopId = shopId,
                        actorUserId = userId,
                        sessionId = session.id,
                        usd = CountPayments(cash = money(0), mobile = money(900)),
                        zig = CountPayments(cash = money(0, CurrencyCode.ZIG), mobile = money(0, CurrencyCode.ZIG))
                    )
                }
            }
        }
    }

    @Test
    fun overpayingInCashIsChangeAndIsNeverBooked() {
        runBlocking {
            insert("milk", quantity = 10, priceMinor = 100, costMinor = 60)
            val session = repository.startStockCount(shopId, userId)
            val line = db.ledgerDao().stockCounts(session.id).first()
            repository.updateCountLine(line, closingQuantity = 6, restockedQuantity = 0, wastedQuantity = 0)

            val sale = repository.reconcileStockCount(
                shopId = shopId,
                actorUserId = userId,
                sessionId = session.id,
                usd = CountPayments(cash = money(900), mobile = money(0)),
                zig = CountPayments(cash = money(0, CurrencyCode.ZIG), mobile = money(0, CurrencyCode.ZIG))
            ).single()

            assertEquals(400L, sale.totalMinor)
            assertEquals(400L, db.ledgerDao().payments(sale.id).single().amountMinor)
        }
    }
}
