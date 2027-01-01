package zw.tuckshopbooks.data.repository

import androidx.room.withTransaction
import zw.tuckshopbooks.data.db.LedgerDatabase
import zw.tuckshopbooks.data.db.entity.AuditLogEntity
import zw.tuckshopbooks.data.db.entity.CustomerEntity
import zw.tuckshopbooks.data.db.entity.DebtPaymentEntity
import zw.tuckshopbooks.data.db.entity.SyncQueueEntity
import zw.tuckshopbooks.data.model.PaymentMethod
import zw.tuckshopbooks.data.model.SaleStatus
import zw.tuckshopbooks.money.CreditMath
import zw.tuckshopbooks.money.CreditPosition
import zw.tuckshopbooks.money.CreditSale
import zw.tuckshopbooks.money.CurrencyCode
import zw.tuckshopbooks.money.Money
import zw.tuckshopbooks.money.Repayment

/**
 * The credit book: who owes what, in which currency, and how old the debt is.
 *
 * All arithmetic is [CreditMath]'s. This class only decides which rows are that customer's
 * and in that currency — a USD balance never sees a ZiG sale, so the two ledgers cannot be
 * summed by accident even here.
 */
class CreditRepository(
    private val db: LedgerDatabase,
    private val clock: () -> Long = System::currentTimeMillis
) {

    private val dao get() = db.ledgerDao()

    suspend fun addCustomer(
        shopId: String,
        actorUserId: String,
        name: String,
        phone: String,
        notes: String?
    ): CustomerEntity = db.withTransaction {
        require(name.isNotBlank()) { "Customer name cannot be empty." }

        val now = clock()
        val customer = CustomerEntity(
            shopId = shopId,
            name = name.trim(),
            phone = phone.trim(),
            notes = notes?.trim()?.ifBlank { null },
            createdAt = now
        )
        dao.insertCustomer(customer)

        dao.insertAuditLog(
            AuditLogEntity(
                shopId = shopId,
                userId = actorUserId,
                action = "CUSTOMER_ADDED",
                entityType = "customers",
                entityId = customer.id,
                details = "Registered customer ${customer.name}",
                createdAt = now
            )
        )
        dao.insertSyncQueue(
            SyncQueueEntity(
                shopId = shopId,
                entityType = "customers",
                entityId = customer.id,
                operation = "INSERT",
                payloadSummary = "Customer ${customer.name}",
                createdAt = now
            )
        )

        customer
    }

    suspend fun position(
        shopId: String,
        customerId: String,
        currency: CurrencyCode
    ): CreditPosition = positionFor(shopId, customerId, currency)

    suspend fun recordPayment(
        shopId: String,
        actorUserId: String,
        customerId: String,
        amount: Money,
        method: PaymentMethod,
        note: String?,
        allowOverpayment: Boolean = false
    ): DebtPaymentEntity = db.withTransaction {
        require(amount.minor > 0L) { "Payment amount must be greater than zero." }

        val position = positionFor(shopId, customerId, amount.currency)
        val overpaying = amount.minor > position.balance.minor
        if (overpaying && !allowOverpayment) {
            throw IllegalStateException(
                "Payment of ${amount.format()} exceeds the balance owed " +
                    "(${position.balance.format()}). Enable the owner override to record it anyway."
            )
        }

        val now = clock()
        val overrideMark = if (overpaying) "(owner overpayment override)" else null
        val cleanNote = listOfNotNull(note?.trim()?.ifBlank { null }, overrideMark)
            .joinToString(" • ")
            .ifBlank { null }

        val payment = DebtPaymentEntity(
            shopId = shopId,
            customerId = customerId,
            amountMinor = amount.minor,
            currency = amount.currency.code,
            paymentMethod = method.name,
            note = cleanNote,
            createdAt = now
        )
        dao.insertDebtPayment(payment)

        dao.insertAuditLog(
            AuditLogEntity(
                shopId = shopId,
                userId = actorUserId,
                action = "DEBT_REPAYMENT",
                entityType = "debt_payments",
                entityId = payment.id,
                details = "Debt repayment ${amount.format()} via ${method.label}" +
                    (overrideMark?.let { " $it" } ?: ""),
                createdAt = now
            )
        )
        dao.insertSyncQueue(
            SyncQueueEntity(
                shopId = shopId,
                entityType = "debt_payments",
                entityId = payment.id,
                operation = "INSERT",
                payloadSummary = "Repayment ${amount.format()}",
                createdAt = now
            )
        )

        payment
    }

    private suspend fun positionFor(
        shopId: String,
        customerId: String,
        currency: CurrencyCode
    ): CreditPosition {
        dao.customerById(customerId)
            ?: throw IllegalStateException(
                "That customer no longer exists. Refresh the debts screen and try again."
            )

        val paidBySale = dao.shopPayments(shopId)
            .filter { it.currency == currency.code }
            .groupBy { it.saleId }
            .mapValues { (_, rows) -> rows.sumOf { it.amountMinor } }

        val sales = dao.sales(shopId)
            .filter { sale ->
                sale.customerId == customerId &&
                    sale.currency == currency.code &&
                    sale.status == SaleStatus.COMPLETED.name
            }
            .map { sale ->
                CreditSale(
                    id = sale.id,
                    total = Money.of(sale.totalMinor, currency),
                    paidOnSale = Money.of(paidBySale[sale.id] ?: 0L, currency),
                    createdAtMillis = sale.createdAt
                )
            }

        val repayments = dao.debtPayments(shopId)
            .filter { it.customerId == customerId && it.currency == currency.code }
            .map { Repayment(Money.of(it.amountMinor, currency), it.createdAt) }

        return CreditMath.position(sales, repayments, clock())
    }
}
