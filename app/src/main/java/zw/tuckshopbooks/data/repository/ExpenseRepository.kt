package zw.tuckshopbooks.data.repository

import androidx.room.withTransaction
import zw.tuckshopbooks.data.db.LedgerDatabase
import zw.tuckshopbooks.data.db.entity.AuditLogEntity
import zw.tuckshopbooks.data.db.entity.ExpenseEntity
import zw.tuckshopbooks.data.db.entity.SyncQueueEntity
import zw.tuckshopbooks.data.model.ExpenseCategory
import zw.tuckshopbooks.data.model.PaymentMethod
import zw.tuckshopbooks.money.Money

/**
 * Money leaving the shop: rent, wages, a kombi fare, stock bought at the wholesaler.
 *
 * Stock purchases are recorded here and reported as purchases rather than quietly deducted
 * from profit — `docs/money-rules.md` §5 explains why that distinction matters to an owner
 * who restocks on Monday and sells the stock over three weeks.
 */
class ExpenseRepository(
    private val db: LedgerDatabase,
    private val clock: () -> Long = System::currentTimeMillis
) {

    private val dao get() = db.ledgerDao()

    suspend fun addExpense(
        shopId: String,
        actorUserId: String,
        category: ExpenseCategory,
        description: String,
        amount: Money,
        method: PaymentMethod,
        receiptUri: String? = null
    ): ExpenseEntity = db.withTransaction {
        require(amount.minor > 0L) { "Expense amount must be greater than zero." }

        val now = clock()
        val expense = ExpenseEntity(
            shopId = shopId,
            category = category.name,
            description = description.trim().ifBlank { category.label },
            amountMinor = amount.minor,
            currency = amount.currency.code,
            paymentMethod = method.name,
            receiptUri = receiptUri?.trim()?.ifBlank { null },
            createdAt = now
        )
        dao.insertExpense(expense)

        dao.insertAuditLog(
            AuditLogEntity(
                shopId = shopId,
                userId = actorUserId,
                action = "EXPENSE_ADDED",
                entityType = "expenses",
                entityId = expense.id,
                details = "${category.label}: ${amount.format()} (${expense.description})",
                createdAt = now
            )
        )
        dao.insertSyncQueue(
            SyncQueueEntity(
                shopId = shopId,
                entityType = "expenses",
                entityId = expense.id,
                operation = "INSERT",
                payloadSummary = "${category.label} ${amount.format()}",
                createdAt = now
            )
        )

        expense
    }
}
