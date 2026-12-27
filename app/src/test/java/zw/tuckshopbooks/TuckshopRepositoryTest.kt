package zw.tuckshopbooks

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import zw.tuckshopbooks.data.local.TuckshopDatabase
import zw.tuckshopbooks.data.model.CurrencyCode
import zw.tuckshopbooks.data.model.SaleMode
import zw.tuckshopbooks.data.model.SaleStatus
import zw.tuckshopbooks.data.model.StockMovementType
import zw.tuckshopbooks.data.prefs.AppPreferences
import zw.tuckshopbooks.data.repository.CartLine
import zw.tuckshopbooks.data.repository.CheckoutPaymentInput
import zw.tuckshopbooks.data.repository.TuckshopRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TuckshopRepositoryTest {

    private lateinit var db: TuckshopDatabase
    private lateinit var repo: TuckshopRepository
    private lateinit var shopId: String

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, TuckshopDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = TuckshopRepository(db, AppPreferences(context))
        runBlocking {
            val shop = repo.setupShop(
                ownerName = "Owner",
                ownerPhone = "0771234567",
                ownerEmail = null,
                shopName = "Moyo Shop",
                shopAddress = "Harare",
                defaultCurrency = CurrencyCode.USD,
                openingUsdCashMinor = 1000L,
                openingUsdMobileMinor = 0L,
                openingZigCashMinor = 0L,
                openingZigMobileMinor = 0L,
                addStarterProducts = false
            )
            shopId = shop.id
        }
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun recordIndividualSaleUsesFreshDbPriceAndRejectsCurrencyMixAndExcessDiscount() = runBlocking {
        val usdProd = repo.addProduct(shopId, "Bread", "Groceries", "Loaf", CurrencyCode.USD, 70L, 120L, 10, 2)
        val zigProd = repo.addProduct(shopId, "Drink", "Drinks", "Bottle", CurrencyCode.ZIG, 500L, 1000L, 5, 1)

        // Update price in DB to 150c while passing stale 120c product in CartLine
        repo.updateProduct(usdProd.copy(sellingPriceMinor = 150L))

        val sale = repo.recordIndividualSale(
            shopId = shopId,
            currency = CurrencyCode.USD,
            lines = listOf(CartLine(usdProd, 2)),
            payment = CheckoutPaymentInput(cashPaidMinor = 300L, mobilePaidMinor = 0L, customerId = null)
        )
        assertEquals(300L, sale.totalMinor)

        try {
            repo.recordIndividualSale(
                shopId = shopId,
                currency = CurrencyCode.USD,
                lines = listOf(CartLine(zigProd, 1)),
                payment = CheckoutPaymentInput(cashPaidMinor = 1000L, mobilePaidMinor = 0L, customerId = null)
            )
            fail("Expected mixed currency sale to throw")
        } catch (_: IllegalArgumentException) {
            // Expected
        }

        try {
            repo.recordIndividualSale(
                shopId = shopId,
                currency = CurrencyCode.USD,
                lines = listOf(CartLine(usdProd, 1)),
                payment = CheckoutPaymentInput(cashPaidMinor = 0L, mobilePaidMinor = 0L, customerId = null, discountMinor = 500L)
            )
            fail("Expected discount exceeding subtotal to throw")
        } catch (_: IllegalArgumentException) {
            // Expected
        }
    }

    @Test
    fun negativeStockBlockedUnlessOwnerOverrideEnabled() = runBlocking {
        val prod = repo.addProduct(shopId, "Sugar", "Groceries", "kg", CurrencyCode.USD, 100L, 200L, 2, 1)

        try {
            repo.recordIndividualSale(
                shopId = shopId,
                currency = CurrencyCode.USD,
                lines = listOf(CartLine(prod, 3)),
                payment = CheckoutPaymentInput(cashPaidMinor = 600L, mobilePaidMinor = 0L, customerId = null)
            )
            fail("Expected short-stock sale without override to throw")
        } catch (_: IllegalStateException) {
            // Expected
        }

        repo.recordIndividualSale(
            shopId = shopId,
            currency = CurrencyCode.USD,
            lines = listOf(CartLine(prod, 3)),
            payment = CheckoutPaymentInput(
                cashPaidMinor = 600L,
                mobilePaidMinor = 0L,
                customerId = null,
                allowStockOverride = true
            )
        )
        assertEquals(-1, db.tuckshopDao().getProductById(prod.id)?.quantity)
    }

    @Test
    fun reverseSaleUsesCleanFallbackReason() = runBlocking {
        val prod = repo.addProduct(shopId, "Milk", "Dairy", "Litre", CurrencyCode.USD, 100L, 150L, 5, 1)
        val sale = repo.recordIndividualSale(
            shopId = shopId,
            currency = CurrencyCode.USD,
            lines = listOf(CartLine(prod, 2)),
            payment = CheckoutPaymentInput(cashPaidMinor = 300L, mobilePaidMinor = 0L, customerId = null)
        )
        repo.reverseSale(sale.id, "   ")
        val updatedSale = db.tuckshopDao().getSaleById(sale.id)
        assertEquals("Reversed by owner", updatedSale?.voidReason)
        val movements = db.tuckshopDao().getAllStockMovements(shopId)
        val reversal = movements.firstOrNull { it.movementType == StockMovementType.REVERSAL.name }
        assertNotNull(reversal)
        assertTrue(reversal!!.reason.endsWith("Reversed by owner"))
    }

    @Test
    fun stockCountTracksMidDayRestockAndRejectsOverpayment() = runBlocking {
        val prod = repo.addProduct(shopId, "Bread", "Groceries", "Loaf", CurrencyCode.USD, 70L, 100L, 10, 2)
        repo.closeCurrentSessionAndSwitchMode(shopId, SaleMode.STOCK_COUNT)
        val openSession = db.tuckshopDao().getOpenStockSession(shopId)!!

        // Mid-day restock +5 must shift closing from 10 to 15 so est. sold stays 0
        repo.recordStockMovement(prod, StockMovementType.RESTOCK, 5, "Delivery")
        val afterRestock = db.tuckshopDao().getStockCountsForSession(openSession.id).first()
        assertEquals(15, afterRestock.closingQuantity)
        assertEquals(5, afterRestock.restockedQuantity)
        assertEquals(0, afterRestock.estimatedSold)

        // Physically count 12 left -> est. sold = 10 + 5 - 12 = 3 ($3.00)
        repo.updateStockCountLine(afterRestock, closingQuantity = 12, restockedQuantity = 5, wastedQuantity = 0)

        try {
            repo.reconcileStockCountSession(
                shopId = shopId,
                sessionId = openSession.id,
                usdCashMinor = 400L, // exceeds $3.00
                usdMobileMinor = 0L,
                usdCreditCustomerId = null,
                zigCashMinor = 0L,
                zigMobileMinor = 0L,
                zigCreditCustomerId = null
            )
            fail("Expected stock-count overpayment to throw")
        } catch (_: IllegalArgumentException) {
            // Expected
        }
    }

    @Test
    fun restoreBackupRejectsUnsupportedVersionBeforeClearingExistingData() = runBlocking {
        val validJson = repo.exportBackupJson(shopId)
        val badJson = validJson.replace("\"backupVersion\":1", "\"backupVersion\":99")

        try {
            repo.restoreBackupJson(badJson)
            fail("Expected unsupported backup version to throw")
        } catch (_: IllegalArgumentException) {
            // Expected
        }
        assertNotNull(db.tuckshopDao().getShopById(shopId))
    }

    // --- Cash handling -------------------------------------------------------

    @Test
    fun cashTenderedAboveTotalIsBookedAsChangeNotRevenue() = runBlocking {
        val prod = repo.addProduct(shopId, "Bread", "Groceries", "Loaf", CurrencyCode.USD, 70L, 120L, 10, 2)

        val sale = repo.recordIndividualSale(
            shopId = shopId,
            currency = CurrencyCode.USD,
            lines = listOf(CartLine(prod, 1)),
            // Customer pays with a $5 note for a $1.20 loaf.
            payment = CheckoutPaymentInput(cashPaidMinor = 500L, mobilePaidMinor = 0L, customerId = null)
        )

        assertEquals(120L, sale.totalMinor)
        val payments = db.tuckshopDao().getAllPayments(shopId)
        assertEquals("only the amount owed may be booked as cash received", 120L, payments.sumOf { it.amountMinor })
        assertEquals(9, db.tuckshopDao().getProductById(prod.id)?.quantity)
    }

    @Test
    fun cashAndMobileTenderIsSplitSoOnlyTheTotalIsBooked() = runBlocking {
        val prod = repo.addProduct(shopId, "Sugar", "Groceries", "kg", CurrencyCode.USD, 100L, 200L, 10, 2)

        repo.recordIndividualSale(
            shopId = shopId,
            currency = CurrencyCode.USD,
            lines = listOf(CartLine(prod, 1)),
            // $2.00 sale: $5.00 cash tendered, $0 on mobile.
            payment = CheckoutPaymentInput(cashPaidMinor = 500L, mobilePaidMinor = 0L, customerId = null)
        )

        val payments = db.tuckshopDao().getAllPayments(shopId)
        assertEquals(200L, payments.sumOf { it.amountMinor })
        assertTrue(payments.all { it.amountMinor > 0L })
    }

    @Test
    fun mobileMoneyCannotBeTenderedAboveTheTotal() {
        // Block body on purpose: an expression body ending in assertThrows() would return
        // the expected exception, and JUnit 4 rejects non-void @Test methods.
        runBlocking {
            val prod = repo.addProduct(shopId, "Milk", "Dairy", "Litre", CurrencyCode.USD, 80L, 150L, 10, 2)

            assertThrows(IllegalArgumentException::class.java) {
                runBlocking {
                    repo.recordIndividualSale(
                        shopId = shopId,
                        currency = CurrencyCode.USD,
                        lines = listOf(CartLine(prod, 1)),
                        payment = CheckoutPaymentInput(cashPaidMinor = 0L, mobilePaidMinor = 500L, customerId = null)
                    )
                }
            }
        }
    }

    // --- Reversal rules ------------------------------------------------------

    @Test
    fun reversingAnEstimatedStockCountSaleLeavesStockAsPhysicallyCounted() = runBlocking {
        val prod = repo.addProduct(shopId, "Bread", "Groceries", "Loaf", CurrencyCode.USD, 70L, 100L, 10, 2)
        repo.closeCurrentSessionAndSwitchMode(shopId, SaleMode.STOCK_COUNT)
        val session = db.tuckshopDao().getOpenStockSession(shopId)!!
        val count = db.tuckshopDao().getStockCountsForSession(session.id).first()

        // Counted 7 left of 10 -> estimated 3 sold at $1.00 = $3.00, all cash.
        repo.updateStockCountLine(count, closingQuantity = 7, restockedQuantity = 0, wastedQuantity = 0)
        repo.reconcileStockCountSession(
            shopId = shopId,
            sessionId = session.id,
            usdCashMinor = 300L,
            usdMobileMinor = 0L,
            usdCreditCustomerId = null,
            zigCashMinor = 0L,
            zigMobileMinor = 0L,
            zigCreditCustomerId = null
        )
        val afterReconcile = db.tuckshopDao().getProductById(prod.id)!!.quantity
        assertEquals("stock must equal the physical count", 7, afterReconcile)
        val estimate = db.tuckshopDao().getAllSales(shopId).first { it.isEstimate }

        repo.reverseSale(estimate.id, "Counted the wrong shelf")

        assertEquals(
            "reversing an estimate must not add the estimated quantity back on top of the count",
            7,
            db.tuckshopDao().getProductById(prod.id)!!.quantity
        )
        assertEquals(SaleStatus.REVERSED.name, db.tuckshopDao().getSaleById(estimate.id)?.status)
    }

    @Test
    fun reversingTheSameSaleTwiceIsRejectedInsteadOfSilentlyIgnored() = runBlocking {
        val prod = repo.addProduct(shopId, "Soap", "Toiletries", "Piece", CurrencyCode.USD, 100L, 150L, 5, 1)
        val sale = repo.recordIndividualSale(
            shopId = shopId,
            currency = CurrencyCode.USD,
            lines = listOf(CartLine(prod, 1)),
            payment = CheckoutPaymentInput(cashPaidMinor = 150L, mobilePaidMinor = 0L, customerId = null)
        )

        repo.reverseSale(sale.id, "Wrong item")

        assertThrows(IllegalStateException::class.java) {
            runBlocking { repo.reverseSale(sale.id, "Wrong item") }
        }
        // Stock is only restored once, not twice.
        assertEquals(5, db.tuckshopDao().getProductById(prod.id)?.quantity)
    }

    // --- Backup safety -------------------------------------------------------

    @Test
    fun backupPreviewDescribesTheFileWithoutChangingAnything() = runBlocking {
        repo.addProduct(shopId, "Bread", "Groceries", "Loaf", CurrencyCode.USD, 70L, 100L, 4, 2)
        repo.addCustomer(shopId, "Amai Moyo", "0771234567", null)
        val saleCountBefore = db.tuckshopDao().getSaleCount(shopId)

        val json = repo.exportBackupJson(shopId)
        val preview = repo.inspectBackupJson(json)

        assertEquals("Moyo Shop", preview.shopName)
        assertEquals(1, preview.backupVersion)
        assertEquals(1, preview.productCount)
        assertEquals(1, preview.customerCount)
        assertEquals(saleCountBefore, preview.saleCount)
        // Inspection must be read-only.
        assertNotNull(db.tuckshopDao().getShopById(shopId))
        assertEquals(1, db.tuckshopDao().getAllProducts(shopId).size)
    }

    @Test
    fun inspectingGarbageOrNewerBackupsFailsWithoutTouchingTheDatabase() = runBlocking {
        assertThrows(IllegalStateException::class.java) {
            runBlocking { repo.inspectBackupJson("{not json") }
        }

        val valid = repo.exportBackupJson(shopId)
        val fromTheFuture = valid.replace("\"backupVersion\":1", "\"backupVersion\":42")
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { repo.inspectBackupJson(fromTheFuture) }
        }

        assertNotNull(db.tuckshopDao().getShopById(shopId))
    }
}
