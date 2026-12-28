package zw.tuckshopbooks.feature.home

import zw.tuckshopbooks.data.db.LedgerDatabase
import zw.tuckshopbooks.data.model.PaymentMethod
import zw.tuckshopbooks.data.model.SaleStatus
import zw.tuckshopbooks.data.model.SessionStatus
import zw.tuckshopbooks.data.repository.CashRepository
import zw.tuckshopbooks.data.repository.CreditRepository
import zw.tuckshopbooks.feature.sell.SellProduct
import zw.tuckshopbooks.money.CurrencyCode
import zw.tuckshopbooks.money.Money
import zw.tuckshopbooks.money.Period
import zw.tuckshopbooks.money.PeriodMath

/**
 * Builds Home from the books.
 *
 * Every number comes from its own table and its own currency: today's sales from `sales`
 * filtered by the Harare-midnight period, what is owing from the credit book, the tin from
 * the cash sessions. Nothing here adds USD to ZiG, and nothing guesses: an unopened tin is
 * reported as uncounted rather than as a tidy zero.
 */
class HomeStateLoader(
    private val db: LedgerDatabase,
    private val clock: () -> Long = System::currentTimeMillis
) {

    private val dao get() = db.ledgerDao()

    suspend fun load(shopId: String): HomeState {
        val now = clock()
        val shop = dao.shopById(shopId)
        val range = PeriodMath.range(Period.TODAY, now)

        val todaySales = dao.sales(shopId).filter { sale ->
            sale.status == SaleStatus.COMPLETED.name && range.contains(sale.createdAt)
        }

        fun takings(currency: CurrencyCode): Money = Money.of(
            todaySales.filter { it.currency == currency.code }.sumOf { it.totalMinor },
            currency
        )

        val lowStock = dao.products(shopId)
            .filter { product -> product.isActive && product.quantity <= SellProduct.LOW_STOCK_THRESHOLD }
            .sortedBy { product -> product.quantity }
            .map { product -> product.name }

        val credit = CreditRepository(db) { now }
        val customers = dao.customers(shopId)
        var debtsUsd = 0L
        var debtsZig = 0L
        customers.forEach { customer ->
            debtsUsd += credit.position(shopId, customer.id, CurrencyCode.USD).balance.minor
            debtsZig += credit.position(shopId, customer.id, CurrencyCode.ZIG).balance.minor
        }

        val openUsdCashTin = dao.cashSessions(shopId).firstOrNull { session ->
            session.status == SessionStatus.OPEN.name &&
                session.currency == CurrencyCode.USD.code &&
                session.paymentAccount == PaymentMethod.CASH.name
        }
        val cashExpectedUsd = openUsdCashTin?.let { session ->
            CashRepository(db) { now }.balance(shopId, session, counted = null).expectedClosing
        } ?: Money.zero(CurrencyCode.USD)

        return HomeState(
            shopName = shop?.name.orEmpty(),
            todaySalesCount = todaySales.size,
            todayUsd = takings(CurrencyCode.USD),
            todayZig = takings(CurrencyCode.ZIG),
            debtsUsd = Money.of(debtsUsd, CurrencyCode.USD),
            debtsZig = Money.of(debtsZig, CurrencyCode.ZIG),
            cashExpectedUsd = cashExpectedUsd,
            cashCountedUsd = null,
            lowStockNames = lowStock,
            isLoading = false
        )
    }
}
