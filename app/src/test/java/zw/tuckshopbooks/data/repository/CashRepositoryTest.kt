package zw.tuckshopbooks.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import zw.tuckshopbooks.data.db.LedgerDatabase
import zw.tuckshopbooks.data.db.entity.CashSessionEntity
import zw.tuckshopbooks.data.db.entity.DebtPaymentEntity
import zw.tuckshopbooks.data.db.entity.ExpenseEntity
import zw.tuckshopbooks.data.db.entity.PaymentEntity
import zw.tuckshopbooks.data.db.entity.SaleEntity
import zw.tuckshopbooks.data.model.SaleMode
import zw.tuckshopbooks.data.model.SaleStatus
import zw.tuckshopbooks.data.model.ExpenseCategory
import zw.tuckshopbooks.data.model.PaymentMethod
import zw.tuckshopbooks.data.model.SessionStatus
import zw.tuckshopbooks.money.CurrencyCode
import zw.tuckshopbooks.money.Money

/**
 * The cash tin. Every rule here is one an owner checks with their own hands at closing time:
 * what should be in the tin, what is, and by how much the two disagree.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CashRepositoryTest {

    private lateinit var db: LedgerDatabase
    private lateinit var repository: CashRepository
    private val shopId = "shop-1"
    private val userId = "user-1"
    private var now = 1_000_000_000_000L

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, LedgerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = CashRepository(db) { now }
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun money(minor: Long, currency: CurrencyCode = CurrencyCode.USD) = Money.of(minor, currency)

    private suspend fun openTill(openingMinor: Long = 1_000, currency: CurrencyCode = CurrencyCode.USD): CashSessionEntity =
        repository.openSession(shopId, userId, currency, PaymentMethod.CASH, money(openingMinor, currency))

    /** Payments have a foreign key to their sale, so the sale has to exist first. */
    private suspend fun putMoneyInTheTin(
        saleId: String,
        amountMinor: Long,
        method: PaymentMethod = PaymentMethod.CASH
    ) {
        if (db.ledgerDao().saleById(saleId) == null) {
            db.ledgerDao().insertSale(
                SaleEntity(
                    id = saleId,
                    shopId = shopId,
                    sessionId = "session-1",
                    saleNumber = "S-$saleId",
                    saleMode = SaleMode.INDIVIDUAL.name,
                    currency = CurrencyCode.USD.code,
                    subtotalMinor = amountMinor,
                    discountMinor = 0,
                    totalMinor = amountMinor,
                    status = SaleStatus.COMPLETED.name,
                    createdAt = now
                )
            )
        }
        db.ledgerDao().insertPayments(
            listOf(
                PaymentEntity(
                    shopId = shopId,
                    saleId = saleId,
                    amountMinor = amountMinor,
                    currency = CurrencyCode.USD.code,
                    paymentMethod = method.name,
                    createdAt = now
                )
            )
        )
    }

    private suspend fun someonePaysOffTheirDebt(amountMinor: Long) {
        db.ledgerDao().insertDebtPayment(
            DebtPaymentEntity(
                shopId = shopId,
                customerId = "cust-1",
                amountMinor = amountMinor,
                currency = CurrencyCode.USD.code,
                paymentMethod = PaymentMethod.CASH.name,
                createdAt = now
            )
        )
    }

    private suspend fun payAnExpense(amountMinor: Long, method: PaymentMethod = PaymentMethod.CASH) {
        db.ledgerDao().insertExpense(
            ExpenseEntity(
                shopId = shopId,
                category = ExpenseCategory.TRANSPORT.name,
                description = "Kombi",
                amountMinor = amountMinor,
                currency = CurrencyCode.USD.code,
                paymentMethod = method.name,
                createdAt = now
            )
        )
    }

    @Test
    fun aFreshTillExpectsExactlyWhatWasCountedIntoIt() {
        runBlocking {
            val session = openTill(openingMinor = 1_000)

            assertEquals(1_000L, session.openingBalanceMinor)
            assertEquals(1_000L, session.expectedClosingMinor)
            assertEquals(SessionStatus.OPEN.name, session.status)

            val balance = repository.balance(shopId, session, counted = null)
            assertEquals(1_000L, balance.expectedClosing.minor)
            assertNull(balance.variance)
        }
    }

    @Test
    fun theTillKnowsWhatShouldBeInIt() {
        runBlocking {
            val session = openTill(openingMinor = 1_000)
            putMoneyInTheTin("sale-1", 4_000)
            someonePaysOffTheirDebt(2_000)
            payAnExpense(500)

            val balance = repository.balance(shopId, session, counted = null)

            assertEquals(6_500L, balance.expectedClosing.minor)
        }
    }

    @Test
    fun mobileMoneyIsNotInTheCashTin() {
        runBlocking {
            val session = openTill(openingMinor = 1_000)
            putMoneyInTheTin("sale-1", 3_000, method = PaymentMethod.MOBILE_MONEY)

            val balance = repository.balance(shopId, session, counted = null)

            assertEquals(1_000L, balance.expectedClosing.minor)
        }
    }

    @Test
    fun aShortTinShowsANegativeVariance() {
        runBlocking {
            val session = openTill(openingMinor = 1_000)
            putMoneyInTheTin("sale-1", 4_000)

            val balance = repository.balance(shopId, session, counted = money(4_800))

            assertEquals(5_000L, balance.expectedClosing.minor)
            assertEquals(-200L, balance.variance?.minor)
        }
    }

    @Test
    fun closingTheTillCarriesTheCountedMoneyIntoTheNextSession() {
        runBlocking {
            val session = openTill(openingMinor = 1_000)
            putMoneyInTheTin("sale-1", 4_000)

            val closed = repository.closeSession(shopId, userId, session.id, counted = money(5_200))

            assertEquals(SessionStatus.CLOSED.name, closed.status)
            assertEquals(5_000L, closed.expectedClosingMinor)
            assertEquals(5_200L, closed.actualClosingMinor)
            assertEquals(200L, closed.differenceMinor)

            val next = db.ledgerDao().cashSessions(shopId)
                .first { it.status == SessionStatus.OPEN.name }
            assertEquals(5_200L, next.openingBalanceMinor)
            assertEquals(5_200L, next.expectedClosingMinor)
        }
    }

    @Test
    fun openingTheSameTillTwiceJustResetsTheOpeningBalance() {
        runBlocking {
            openTill(openingMinor = 1_000)
            val reopened = openTill(openingMinor = 2_500)

            assertEquals(2_500L, reopened.openingBalanceMinor)
            assertEquals(2_500L, reopened.expectedClosingMinor)
            assertEquals(1, db.ledgerDao().cashSessions(shopId).size)
        }
    }

    @Test
    fun theTwoCurrenciesAreSeparateTills() {
        runBlocking {
            val usd = openTill(openingMinor = 1_000)
            val zig = openTill(openingMinor = 40_000, currency = CurrencyCode.ZIG)

            assertEquals(CurrencyCode.USD.code, usd.currency)
            assertEquals(CurrencyCode.ZIG.code, zig.currency)
            assertEquals(2, db.ledgerDao().cashSessions(shopId).size)
        }
    }

    @Test
    fun refusesToCountATillInAnotherCurrency() {
        runBlocking {
            val session = openTill(openingMinor = 1_000)

            assertThrows(IllegalArgumentException::class.java) {
                runBlocking {
                    repository.balance(shopId, session, counted = money(5_000, CurrencyCode.ZIG))
                }
            }
        }
    }

    @Test
    fun refusesToCloseATillThatIsNotOpen() {
        runBlocking {
            val session = openTill()
            repository.closeSession(shopId, userId, session.id, counted = money(1_000))

            assertThrows(IllegalStateException::class.java) {
                runBlocking { repository.closeSession(shopId, userId, session.id, counted = money(1_000)) }
            }
        }
    }
}
