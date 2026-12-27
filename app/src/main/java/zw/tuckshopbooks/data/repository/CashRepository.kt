package zw.tuckshopbooks.data.repository

import androidx.room.withTransaction
import zw.tuckshopbooks.data.MoneyMapping
import zw.tuckshopbooks.data.db.LedgerDatabase
import zw.tuckshopbooks.data.db.entity.AuditLogEntity
import zw.tuckshopbooks.data.db.entity.CashSessionEntity
import zw.tuckshopbooks.data.db.entity.SyncQueueEntity
import zw.tuckshopbooks.data.model.PaymentMethod
import zw.tuckshopbooks.data.model.SessionStatus
import zw.tuckshopbooks.money.CurrencyCode
import zw.tuckshopbooks.money.Money
import zw.tuckshopbooks.money.TillBalance
import zw.tuckshopbooks.money.TillMath
import zw.tuckshopbooks.money.TillMovements

/**
 * The cash tin — one per currency and payment account, because a ZiG tin and a USD tin are
 * reconciled separately and must never be added together.
 *
 * The arithmetic is [TillMath]'s. This class decides which rows belong to the open session:
 * payments and debt repayments since it opened, minus the expenses paid out of it.
 */
class CashRepository(
    private val db: LedgerDatabase,
    private val clock: () -> Long = System::currentTimeMillis
) {

    private val dao get() = db.ledgerDao()

    suspend fun openSession(
        shopId: String,
        actorUserId: String,
        currency: CurrencyCode,
        account: PaymentMethod,
        opening: Money
    ): CashSessionEntity = db.withTransaction {
        require(opening.currency == currency) {
            "An opening balance in ${opening.currency.code} cannot open a ${currency.code} till."
        }
        require(!opening.isNegative) { "Opening balance cannot be negative." }

        val now = clock()
        val existing = dao.cashSessions(shopId).firstOrNull { session ->
            session.currency == currency.code &&
                session.paymentAccount == account.name &&
                session.status == SessionStatus.OPEN.name
        }

        if (existing != null) {
            val updated = existing.copy(
                openingBalanceMinor = opening.minor,
                expectedClosingMinor = opening.minor
            )
            dao.updateCashSession(updated)
            updated
        } else {
            val created = CashSessionEntity(
                shopId = shopId,
                currency = currency.code,
                paymentAccount = account.name,
                openingBalanceMinor = opening.minor,
                expectedClosingMinor = opening.minor,
                status = SessionStatus.OPEN.name,
                openedAt = now
            )
            dao.insertCashSession(created)
            created
        }
    }

    suspend fun movements(shopId: String, session: CashSessionEntity): TillMovements {
        val currency = MoneyMapping.currencyOf(session.currency)

        fun String.isThisTill() = equals(session.paymentAccount, ignoreCase = true)

        val saleReceipts = dao.shopPayments(shopId)
            .filter {
                it.currency == session.currency &&
                    it.paymentMethod.isThisTill() &&
                    it.createdAt >= session.openedAt
            }
            .sumOf { it.amountMinor }

        val debtReceipts = dao.debtPayments(shopId)
            .filter {
                it.currency == session.currency &&
                    it.paymentMethod.isThisTill() &&
                    it.createdAt >= session.openedAt
            }
            .sumOf { it.amountMinor }

        val expensePayments = dao.expenses(shopId)
            .filter {
                it.currency == session.currency &&
                    it.paymentMethod.isThisTill() &&
                    it.createdAt >= session.openedAt
            }
            .sumOf { it.amountMinor }

        return TillMovements(
            opening = Money.of(session.openingBalanceMinor, currency),
            saleReceipts = Money.of(saleReceipts, currency),
            debtReceipts = Money.of(debtReceipts, currency),
            expensePayments = Money.of(expensePayments, currency)
        )
    }

    suspend fun balance(
        shopId: String,
        session: CashSessionEntity,
        counted: Money?
    ): TillBalance = TillMath.balance(movements(shopId, session).copy(counted = counted))

    /**
     * Closes the session with the money actually counted, then opens the next one carrying
     * that count forward — the cash that stayed in the tin is tomorrow's opening balance.
     */
    suspend fun closeSession(
        shopId: String,
        actorUserId: String,
        sessionId: String,
        counted: Money
    ): CashSessionEntity = db.withTransaction {
        val now = clock()
        val session = dao.cashSessionById(sessionId)
            ?: throw IllegalStateException(
                "That till no longer exists. Open a new session from the cash screen."
            )
        // `check`, not `require`: this is the state of the books, not a bad argument, and the
        // screen shows an IllegalStateException as "someone already closed this till".
        check(session.status == SessionStatus.OPEN.name) { "This till is already closed." }

        val balance = balance(shopId, session, counted)
        val closed = session.copy(
            expectedClosingMinor = balance.expectedClosing.minor,
            actualClosingMinor = counted.minor,
            differenceMinor = balance.variance?.minor,
            status = SessionStatus.CLOSED.name,
            closedAt = now
        )
        dao.updateCashSession(closed)

        dao.insertCashSession(
            CashSessionEntity(
                shopId = shopId,
                currency = session.currency,
                paymentAccount = session.paymentAccount,
                openingBalanceMinor = counted.minor,
                expectedClosingMinor = counted.minor,
                status = SessionStatus.OPEN.name,
                openedAt = now + 1
            )
        )

        dao.insertAuditLog(
            AuditLogEntity(
                shopId = shopId,
                userId = actorUserId,
                action = "CASH_RECONCILED",
                entityType = "cash_sessions",
                entityId = closed.id,
                details = "${session.currency} ${session.paymentAccount}: expected " +
                    "${balance.expectedClosing.format()}, counted ${counted.format()}, " +
                    "variance ${balance.variance?.format() ?: "—"}",
                createdAt = now
            )
        )
        dao.insertSyncQueue(
            SyncQueueEntity(
                shopId = shopId,
                entityType = "cash_sessions",
                entityId = closed.id,
                operation = "UPDATE",
                payloadSummary = "Till closed ${session.currency} ${session.paymentAccount}",
                createdAt = now
            )
        )

        closed
    }
}
