package zw.tuckshopbooks.data.repository

import zw.tuckshopbooks.data.db.LedgerDatabase
import zw.tuckshopbooks.data.db.entity.CashSessionEntity
import zw.tuckshopbooks.data.model.PaymentMethod
import zw.tuckshopbooks.money.CurrencyCode
import zw.tuckshopbooks.money.Money
import zw.tuckshopbooks.money.TillBalance
import zw.tuckshopbooks.money.TillMovements

/**
 * Placeholder — the tests state the contract; this returns values that fail them.
 */
class CashRepository(
    private val db: LedgerDatabase,
    private val clock: () -> Long = System::currentTimeMillis
) {

    suspend fun openSession(
        shopId: String,
        actorUserId: String,
        currency: CurrencyCode,
        account: PaymentMethod,
        opening: Money
    ): CashSessionEntity = CashSessionEntity(
        shopId = shopId,
        currency = currency.code,
        paymentAccount = account.name,
        openingBalanceMinor = 0,
        expectedClosingMinor = 0,
        openedAt = clock()
    )

    suspend fun movements(shopId: String, session: CashSessionEntity): TillMovements =
        TillMovements(
            opening = Money.zero(CurrencyCode.USD),
            saleReceipts = Money.zero(CurrencyCode.USD),
            debtReceipts = Money.zero(CurrencyCode.USD),
            expensePayments = Money.zero(CurrencyCode.USD)
        )

    suspend fun balance(shopId: String, session: CashSessionEntity, counted: Money?): TillBalance =
        TillBalance(Money.zero(CurrencyCode.USD), counted, null)

    suspend fun closeSession(
        shopId: String,
        actorUserId: String,
        sessionId: String,
        counted: Money
    ): CashSessionEntity = CashSessionEntity(
        shopId = shopId,
        currency = counted.currency.code,
        paymentAccount = PaymentMethod.CASH.name,
        openingBalanceMinor = 0,
        expectedClosingMinor = 0,
        actualClosingMinor = counted.minor,
        status = "CLOSED",
        openedAt = clock()
    )
}
