package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.TuckshopDatabase
import com.example.data.model.CurrencyCode
import com.example.data.model.SaleMode
import com.example.data.model.StockMovementType
import com.example.data.prefs.AppPreferences
import com.example.data.repository.CartLine
import com.example.data.repository.CheckoutPaymentInput
import com.example.data.repository.TuckshopRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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
}
