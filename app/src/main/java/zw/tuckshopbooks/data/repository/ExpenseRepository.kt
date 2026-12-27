package zw.tuckshopbooks.data.repository

import zw.tuckshopbooks.data.db.LedgerDatabase
import zw.tuckshopbooks.data.db.entity.ExpenseEntity
import zw.tuckshopbooks.data.model.ExpenseCategory
import zw.tuckshopbooks.data.model.PaymentMethod
import zw.tuckshopbooks.money.Money

/**
 * Placeholder — the tests state the contract; this returns values that fail them.
 */
class ExpenseRepository(
    private val db: LedgerDatabase,
    private val clock: () -> Long = System::currentTimeMillis
) {

    suspend fun addExpense(
        shopId: String,
        actorUserId: String,
        category: ExpenseCategory,
        description: String,
        amount: Money,
        method: PaymentMethod,
        receiptUri: String? = null
    ): ExpenseEntity = ExpenseEntity(
        shopId = shopId,
        category = category.name,
        description = description,
        amountMinor = 0,
        currency = amount.currency.code,
        paymentMethod = method.name,
        receiptUri = receiptUri,
        createdAt = clock()
    )
}
