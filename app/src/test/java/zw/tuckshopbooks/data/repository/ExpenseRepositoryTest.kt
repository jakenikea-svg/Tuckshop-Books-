package zw.tuckshopbooks.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import zw.tuckshopbooks.data.db.LedgerDatabase
import zw.tuckshopbooks.data.model.ExpenseCategory
import zw.tuckshopbooks.data.model.PaymentMethod
import zw.tuckshopbooks.money.CurrencyCode
import zw.tuckshopbooks.money.Money

/** Money leaving the shop. It must be recorded with a category an owner would recognise. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExpenseRepositoryTest {

    private lateinit var db: LedgerDatabase
    private lateinit var repository: ExpenseRepository
    private val shopId = "shop-1"
    private val userId = "user-1"
    private var now = 1_000_000_000_000L

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, LedgerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = ExpenseRepository(db) { now }
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun money(minor: Long, currency: CurrencyCode = CurrencyCode.USD) = Money.of(minor, currency)

    @Test
    fun anExpenseIsRecordedInTheCurrencyItWasPaidIn() {
        runBlocking {
            val expense = repository.addExpense(
                shopId = shopId,
                actorUserId = userId,
                category = ExpenseCategory.TRANSPORT,
                description = "  Kombi to Mbare  ",
                amount = money(250),
                method = PaymentMethod.CASH,
                receiptUri = "content://receipts/1"
            )

            assertEquals(250L, expense.amountMinor)
            assertEquals(CurrencyCode.USD.code, expense.currency)
            assertEquals("Kombi to Mbare", expense.description)
            assertEquals(ExpenseCategory.TRANSPORT.name, expense.category)
            assertEquals(PaymentMethod.CASH.name, expense.paymentMethod)
            assertEquals("content://receipts/1", expense.receiptUri)
            assertEquals(1, db.ledgerDao().expenses(shopId).size)
            assertTrue(db.ledgerDao().auditLogs(shopId).any { it.action == "EXPENSE_ADDED" })
            assertEquals(1, db.ledgerDao().syncQueue(shopId).size)
        }
    }

    @Test
    fun aZiGExpenseKeepsItsOwnCurrency() {
        runBlocking {
            val expense = repository.addExpense(
                shopId = shopId,
                actorUserId = userId,
                category = ExpenseCategory.ELECTRICITY,
                description = "ZESA tokens",
                amount = money(15_000, CurrencyCode.ZIG),
                method = PaymentMethod.MOBILE_MONEY
            )

            assertEquals(CurrencyCode.ZIG.code, expense.currency)
            assertEquals(15_000L, expense.amountMinor)
            assertNull(expense.receiptUri)
        }
    }

    @Test
    fun anExpenseWithNoDescriptionUsesItsCategory() {
        runBlocking {
            val expense = repository.addExpense(
                shopId = shopId,
                actorUserId = userId,
                category = ExpenseCategory.WAGES,
                description = "   ",
                amount = money(5_000),
                method = PaymentMethod.CASH
            )

            assertEquals(ExpenseCategory.WAGES.label, expense.description)
        }
    }

    @Test
    fun refusesAnExpenseOfNothing() {
        runBlocking {
            val failure = assertThrows(IllegalArgumentException::class.java) {
                runBlocking {
                    repository.addExpense(
                        shopId = shopId,
                        actorUserId = userId,
                        category = ExpenseCategory.RENT,
                        description = "Rent",
                        amount = money(0),
                        method = PaymentMethod.CASH
                    )
                }
            }

            assertTrue("Was: ${failure.message}", failure.message.orEmpty().contains("greater than zero"))
            assertTrue(db.ledgerDao().expenses(shopId).isEmpty())
        }
    }
}
