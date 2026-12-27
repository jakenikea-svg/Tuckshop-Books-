package zw.tuckshopbooks.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import zw.tuckshopbooks.data.db.LedgerDatabase
import zw.tuckshopbooks.data.db.entity.PaymentEntity
import zw.tuckshopbooks.data.db.entity.SaleEntity
import zw.tuckshopbooks.data.model.PaymentMethod
import zw.tuckshopbooks.data.model.SaleMode
import zw.tuckshopbooks.data.model.SaleStatus
import zw.tuckshopbooks.money.CurrencyCode
import zw.tuckshopbooks.money.Money

/**
 * The credit book: who owes what, in which currency, and how old the debt is.
 *
 * These are the numbers an owner recites to a customer standing in front of them, so the
 * tests are written from the customer's side: "I paid you" must reduce exactly what they owe.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CreditRepositoryTest {

    private lateinit var db: LedgerDatabase
    private lateinit var repository: CreditRepository
    private val shopId = "shop-1"
    private val userId = "user-1"
    private val customerId = "cust-1"
    private var now = 1_000_000_000_000L

    private val day = 24L * 60L * 60L * 1000L

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, LedgerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = CreditRepository(db) { now }
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun money(minor: Long, currency: CurrencyCode = CurrencyCode.USD) = Money.of(minor, currency)

    private suspend fun insertCreditSale(
        id: String,
        totalMinor: Long,
        createdAt: Long,
        currency: CurrencyCode = CurrencyCode.USD,
        customer: String? = customerId,
        status: SaleStatus = SaleStatus.COMPLETED
    ) {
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
                status = status.name,
                createdAt = createdAt
            )
        )
    }

    private suspend fun insertCashPaidOnSale(saleId: String, amountMinor: Long) {
        db.ledgerDao().insertPayments(
            listOf(
                PaymentEntity(
                    shopId = shopId,
                    saleId = saleId,
                    amountMinor = amountMinor,
                    currency = CurrencyCode.USD.code,
                    paymentMethod = PaymentMethod.CASH.name
                )
            )
        )
    }

    private suspend fun addCustomer(name: String = "Memory Chikafu"): String =
        repository.addCustomer(shopId, userId, name, "0771 000 000", "Borrows on Fridays").id

    @Test
    fun addingACustomerTrimsTheDetailsAndSaysSoInTheAuditLog() {
        runBlocking {
            val customer = repository.addCustomer(
                shopId = shopId,
                actorUserId = userId,
                name = "  Memory Chikafu  ",
                phone = " 0771 000 000 ",
                notes = "   "
            )

            assertEquals("Memory Chikafu", customer.name)
            assertEquals("0771 000 000", customer.phone)
            assertNull(customer.notes)
            assertTrue(db.ledgerDao().auditLogs(shopId).any { it.action == "CUSTOMER_ADDED" })
            assertEquals(1, db.ledgerDao().syncQueue(shopId).size)
        }
    }

    @Test
    fun refusesACustomerWithNoName() {
        runBlocking {
            val failure = assertThrows(IllegalArgumentException::class.java) {
                runBlocking { repository.addCustomer(shopId, userId, "   ", "", null) }
            }

            assertTrue("Was: ${failure.message}", failure.message.orEmpty().contains("name"))
            assertTrue(db.ledgerDao().customers(shopId).isEmpty())
        }
    }

    @Test
    fun theBalanceCountsOneCurrencyOnly() {
        runBlocking {
            addCustomer()
            insertCreditSale("sale-usd", totalMinor = 500, createdAt = now)
            insertCreditSale("sale-zig", totalMinor = 900, createdAt = now, currency = CurrencyCode.ZIG)

            val usd = repository.position(shopId, customerId, CurrencyCode.USD)
            val zig = repository.position(shopId, customerId, CurrencyCode.ZIG)

            assertEquals(500L, usd.balance.minor)
            assertEquals(CurrencyCode.USD, usd.balance.currency)
            assertEquals(900L, zig.balance.minor)
            assertEquals(CurrencyCode.ZIG, zig.balance.currency)
        }
    }

    @Test
    fun whatWasPaidOnTheSaleIsNotOwedAgain() {
        runBlocking {
            addCustomer()
            insertCreditSale("sale-1", totalMinor = 1000, createdAt = now)
            insertCashPaidOnSale("sale-1", amountMinor = 400)

            val position = repository.position(shopId, customerId, CurrencyCode.USD)

            assertEquals(600L, position.balance.minor)
        }
    }

    @Test
    fun aRepaymentClearsTheOldestSaleFirst() {
        runBlocking {
            addCustomer()
            insertCreditSale("older", totalMinor = 1000, createdAt = now)
            insertCreditSale("newer", totalMinor = 500, createdAt = now + day)

            repository.recordPayment(
                shopId = shopId,
                actorUserId = userId,
                customerId = customerId,
                amount = money(1000),
                method = PaymentMethod.CASH,
                note = "Paid after harvest"
            )

            val position = repository.position(shopId, customerId, CurrencyCode.USD)

            assertEquals(500L, position.balance.minor)
            assertEquals(now + day, position.oldestUnpaidSaleMillis)
            assertEquals(1, db.ledgerDao().debtPayments(shopId).size)
            assertTrue(db.ledgerDao().auditLogs(shopId).any { it.action == "DEBT_REPAYMENT" })
        }
    }

    @Test
    fun refusesToRecordMoreThanIsOwed() {
        runBlocking {
            addCustomer()
            insertCreditSale("sale-1", totalMinor = 500, createdAt = now)

            val failure = assertThrows(IllegalStateException::class.java) {
                runBlocking {
                    repository.recordPayment(
                        shopId = shopId,
                        actorUserId = userId,
                        customerId = customerId,
                        amount = money(600),
                        method = PaymentMethod.CASH,
                        note = null
                    )
                }
            }

            assertTrue("Was: ${failure.message}", failure.message.orEmpty().contains("balance owed"))
            assertTrue(db.ledgerDao().debtPayments(shopId).isEmpty())
        }
    }

    @Test
    fun theOwnerOverrideRecordsTheExcessAndLeavesAMark() {
        runBlocking {
            addCustomer()
            insertCreditSale("sale-1", totalMinor = 500, createdAt = now)

            val payment = repository.recordPayment(
                shopId = shopId,
                actorUserId = userId,
                customerId = customerId,
                amount = money(600),
                method = PaymentMethod.CASH,
                note = "Extra for the trouble",
                allowOverpayment = true
            )

            assertTrue("Was: ${payment.note}", payment.note.orEmpty().contains("override"))
            assertTrue("Was: ${payment.note}", payment.note.orEmpty().contains("Extra for the trouble"))
            assertEquals(1, db.ledgerDao().debtPayments(shopId).size)
        }
    }

    @Test
    fun refusesAPaymentOfNothing() {
        runBlocking {
            addCustomer()

            val failure = assertThrows(IllegalArgumentException::class.java) {
                runBlocking {
                    repository.recordPayment(
                        shopId = shopId,
                        actorUserId = userId,
                        customerId = customerId,
                        amount = money(0),
                        method = PaymentMethod.CASH,
                        note = null
                    )
                }
            }

            assertTrue("Was: ${failure.message}", failure.message.orEmpty().contains("greater than zero"))
        }
    }

    @Test
    fun fourteenDaysIsNotYetOverdueButFifteenIs() {
        runBlocking {
            addCustomer()
            insertCreditSale("sale-1", totalMinor = 500, createdAt = now)

            now += 14 * day
            assertFalse(repository.position(shopId, customerId, CurrencyCode.USD).isOverdue)

            now += day
            assertTrue(repository.position(shopId, customerId, CurrencyCode.USD).isOverdue)
        }
    }

    @Test
    fun aCustomerWhoNoLongerExistsIsRefused() {
        runBlocking {
            insertCreditSale("sale-1", totalMinor = 500, createdAt = now)

            assertThrows(IllegalStateException::class.java) {
                runBlocking { repository.position(shopId, "ghost", CurrencyCode.USD) }
            }
        }
    }
}
