package zw.tuckshopbooks.data.repository

import zw.tuckshopbooks.data.db.LedgerDatabase
import zw.tuckshopbooks.data.db.entity.CustomerEntity
import zw.tuckshopbooks.data.db.entity.DebtPaymentEntity
import zw.tuckshopbooks.data.model.PaymentMethod
import zw.tuckshopbooks.money.CreditPosition
import zw.tuckshopbooks.money.CurrencyCode
import zw.tuckshopbooks.money.Money

/**
 * Placeholder — the tests state the contract; this returns values that fail them.
 */
class CreditRepository(
    private val db: LedgerDatabase,
    private val clock: () -> Long = System::currentTimeMillis
) {

    suspend fun addCustomer(
        shopId: String,
        actorUserId: String,
        name: String,
        phone: String,
        notes: String?
    ): CustomerEntity = CustomerEntity(shopId = shopId, name = name, phone = phone, notes = notes)

    suspend fun position(
        shopId: String,
        customerId: String,
        currency: CurrencyCode
    ): CreditPosition = CreditPosition(Money.zero(currency), null, false)

    suspend fun recordPayment(
        shopId: String,
        actorUserId: String,
        customerId: String,
        amount: Money,
        method: PaymentMethod,
        note: String?,
        allowOverpayment: Boolean = false
    ): DebtPaymentEntity = DebtPaymentEntity(
        shopId = shopId,
        customerId = customerId,
        amountMinor = 0,
        currency = amount.currency.code,
        paymentMethod = method.name,
        note = note,
        createdAt = clock()
    )
}
