package zw.tuckshopbooks

import zw.tuckshopbooks.data.local.CashSessionEntity
import zw.tuckshopbooks.data.local.CustomerEntity
import zw.tuckshopbooks.data.local.DebtPaymentEntity
import zw.tuckshopbooks.data.local.ExpenseEntity
import zw.tuckshopbooks.data.local.PaymentEntity
import zw.tuckshopbooks.data.local.SaleEntity
import zw.tuckshopbooks.data.local.SaleItemEntity
import zw.tuckshopbooks.data.model.CurrencyCode
import zw.tuckshopbooks.data.model.ExpenseCategory
import zw.tuckshopbooks.data.model.PaymentMethod
import zw.tuckshopbooks.data.model.SaleStatus
import zw.tuckshopbooks.data.repository.FinancialEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FinancialEngineTest {

    @Test
    fun parseAndFormatMoneyMinorUnits() {
        assertEquals(1050L, FinancialEngine.parseMoneyToMinor("10.50"))
        assertEquals(100000L, FinancialEngine.parseMoneyToMinor("1,000"))
        assertNull(FinancialEngine.parseMoneyToMinor("-5.00"))
        assertEquals("US$10.50", FinancialEngine.formatMoney(1050L, CurrencyCode.USD))
        assertEquals("ZiG 100.00", FinancialEngine.formatMoney(10000L, CurrencyCode.ZIG))
        assertEquals("-US$2.25", FinancialEngine.formatMoney(-225L, CurrencyCode.USD))
    }

    @Test
    fun estimatedStockCountSoldFormula() {
        // Spec §3.3B: Bread 50 opening + 0 restocked - 20 closing - 0 wastage = 30 sold
        assertEquals(30, FinancialEngine.calculateEstimatedSold(50, 0, 20, 0))
        // With restock and wastage: 50 + 10 - 20 - 5 = 35
        assertEquals(35, FinancialEngine.calculateEstimatedSold(50, 10, 20, 5))
        // Cannot go negative
        assertEquals(0, FinancialEngine.calculateEstimatedSold(10, 0, 15, 0))
    }

    @Test
    fun separateCurrencyAndProfitWithStockPurchaseDistinction() {
        val now = 1_700_000_000_000L
        val usdSale = SaleEntity(
            id = "s1", shopId = "shop", sessionId = "sess", saleNumber = "S-0001",
            saleMode = "INDIVIDUAL", customerId = "c1", currency = "USD",
            subtotalMinor = 1000L, totalMinor = 1000L, createdAt = now
        )
        val zigSale = SaleEntity(
            id = "s2", shopId = "shop", sessionId = "sess", saleNumber = "S-0002",
            saleMode = "INDIVIDUAL", customerId = null, currency = "ZIG",
            subtotalMinor = 50000L, totalMinor = 50000L, createdAt = now
        )
        val reversedSale = SaleEntity(
            id = "s3", shopId = "shop", sessionId = "sess", saleNumber = "S-0003",
            saleMode = "INDIVIDUAL", customerId = "c1", currency = "USD",
            subtotalMinor = 2000L, totalMinor = 2000L, status = SaleStatus.REVERSED.name, createdAt = now
        )
        val saleItems = listOf(
            SaleItemEntity(saleId = "s1", productId = "p1", productName = "Bread", quantity = 10, costPriceMinor = 70L, sellingPriceMinor = 100L, lineTotalMinor = 1000L),
            SaleItemEntity(saleId = "s3", productId = "p1", productName = "Bread", quantity = 20, costPriceMinor = 70L, sellingPriceMinor = 100L, lineTotalMinor = 2000L)
        )
        // Mixed partial credit: $10 sale paid $3 cash, $7 debt left
        val payments = listOf(
            PaymentEntity(shopId = "shop", saleId = "s1", amountMinor = 300L, currency = "USD", paymentMethod = PaymentMethod.CASH.name, createdAt = now),
            PaymentEntity(shopId = "shop", saleId = "s2", amountMinor = 50000L, currency = "ZIG", paymentMethod = PaymentMethod.MOBILE_MONEY.name, createdAt = now)
        )
        // Repayment of $2 against old debt (receipt, not new sale!)
        val debtPayments = listOf(
            DebtPaymentEntity(shopId = "shop", customerId = "c1", amountMinor = 200L, currency = "USD", paymentMethod = PaymentMethod.MOBILE_MONEY.name, createdAt = now)
        )
        // Stock purchase ($50) must NOT reduce operating profit; Rent ($1) MUST
        val expenses = listOf(
            ExpenseEntity(shopId = "shop", category = ExpenseCategory.STOCK_PURCHASE.name, description = "Wholesale", amountMinor = 5000L, currency = "USD", paymentMethod = PaymentMethod.CASH.name, createdAt = now),
            ExpenseEntity(shopId = "shop", category = ExpenseCategory.TRANSPORT.name, description = "Kombi", amountMinor = 100L, currency = "USD", paymentMethod = PaymentMethod.CASH.name, createdAt = now)
        )

        val usd = FinancialEngine.computeCurrencySummary(CurrencyCode.USD, listOf(usdSale, zigSale, reversedSale), saleItems, payments, debtPayments, expenses, 0L)
        assertEquals(1000L, usd.totalSalesMinor) // excludes ZiG and reversed sale
        assertEquals(700L, usd.cogsMinor)
        assertEquals(300L, usd.grossProfitMinor) // $10 - $7 = $3
        assertEquals(100L, usd.operatingExpensesMinor) // excludes $50 stock purchase
        assertEquals(5000L, usd.stockPurchasesMinor)
        assertEquals(200L, usd.netProfitMinor) // $3 - $1 = $2
        assertEquals(300L, usd.cashReceivedMinor)
        assertEquals(200L, usd.mobileMoneyMinor) // from debt repayment
        assertEquals(700L, usd.creditIssuedMinor)
        assertEquals(500L, usd.totalOutstandingDebtMinor) // $7 - $2 = $5

        val zig = FinancialEngine.computeCurrencySummary(CurrencyCode.ZIG, listOf(usdSale, zigSale, reversedSale), saleItems, payments, debtPayments, expenses, 0L)
        assertEquals(50000L, zig.totalSalesMinor)
        assertEquals(0L, zig.totalOutstandingDebtMinor)
    }

    @Test
    fun customerLedgerAndWhatsAppMessage() {
        val customer = CustomerEntity(id = "c1", shopId = "shop", name = "John", phone = "0771234567")
        val sale = SaleEntity(id = "s1", shopId = "shop", sessionId = "sess", saleNumber = "S-0001", saleMode = "INDIVIDUAL", customerId = "c1", currency = "USD", subtotalMinor = 800L, totalMinor = 800L, createdAt = 2000L)
        val dp = DebtPaymentEntity(id = "d1", shopId = "shop", customerId = "c1", amountMinor = 300L, currency = "USD", paymentMethod = "CASH", createdAt = 3000L)
        val ledger = FinancialEngine.buildCustomerLedger("c1", CurrencyCode.USD, listOf(sale), emptyList(), listOf(dp))
        assertEquals(2, ledger.size)
        assertEquals(500L, ledger.first().runningBalanceMinor) // newest first

        val msg = FinancialEngine.buildWhatsAppReminderMessage(customer.name, "Moyo Shop", 1000L, 0L)
        assertEquals("Hello John, your outstanding Moyo Shop tuckshop balance is US$10.00. Please arrange payment when convenient. Thank you.", msg)
        assertEquals("263771234567", FinancialEngine.normalizeZimbabwePhoneForWhatsApp(customer.phone))
    }

    @Test
    fun cashReconciliationFormula() {
        val now = 1_700_000_000_000L
        val session = CashSessionEntity(id = "cs1", shopId = "shop", currency = "USD", paymentAccount = "CASH", openingBalanceMinor = 2000L, expectedClosingMinor = 2000L, openedAt = now - 1000)
        val sale = SaleEntity(id = "s1", shopId = "shop", sessionId = "sess", saleNumber = "S-1", saleMode = "INDIVIDUAL", currency = "USD", subtotalMinor = 1500L, totalMinor = 1500L, createdAt = now)
        val pay = PaymentEntity(shopId = "shop", saleId = "s1", amountMinor = 1500L, currency = "USD", paymentMethod = "CASH", createdAt = now)
        val dp = DebtPaymentEntity(shopId = "shop", customerId = "c1", amountMinor = 500L, currency = "USD", paymentMethod = "CASH", createdAt = now)
        val exp = ExpenseEntity(shopId = "shop", category = "TRANSPORT", description = "Fuel", amountMinor = 400L, currency = "USD", paymentMethod = "CASH", createdAt = now)

        val summary = FinancialEngine.computeCashAccountSummary(
            CurrencyCode.USD, PaymentMethod.CASH, listOf(session), listOf(sale), listOf(pay), listOf(dp), listOf(exp)
        )
        // 20 + 15 + 5 - 4 = $36.00
        assertEquals(3600L, summary.expectedClosingMinor)
    }

    @Test
    fun lastClosedVariancePersistsAfterNewOpenSession() {
        val now = 1_700_000_000_000L
        val closed = CashSessionEntity(
            id = "cs_closed", shopId = "shop", currency = "USD", paymentAccount = "CASH",
            openingBalanceMinor = 2000L, expectedClosingMinor = 3600L, actualClosingMinor = 3450L,
            differenceMinor = -150L, status = "CLOSED", openedAt = now - 5000, closedAt = now - 100
        )
        val freshOpen = CashSessionEntity(
            id = "cs_open", shopId = "shop", currency = "USD", paymentAccount = "CASH",
            openingBalanceMinor = 3450L, expectedClosingMinor = 3450L, actualClosingMinor = null,
            differenceMinor = null, status = "OPEN", openedAt = now
        )
        val summary = FinancialEngine.computeCashAccountSummary(
            CurrencyCode.USD, PaymentMethod.CASH, listOf(closed, freshOpen),
            emptyList(), emptyList(), emptyList(), emptyList()
        )
        assertEquals(3450L, summary.openingBalanceMinor)
        assertEquals(-150L, summary.lastClosedVarianceMinor)
        assertEquals(now - 100, summary.lastClosedAt)
    }

    @Test
    fun fifoOverdueAndPerCustomerDebtIsolation() {
        val dayMs = 86_400_000L
        val now = 1_700_000_000_000L
        val custA = CustomerEntity(id = "cA", shopId = "shop", name = "Amai", phone = "0771")
        val custB = CustomerEntity(id = "cB", shopId = "shop", name = "Baba", phone = "0772")

        // Amai had an old 30-day USD sale ($5) and repaid $5, then bought $3 today -> NOT overdue
        val oldSaleA = SaleEntity(id = "sa1", shopId = "shop", sessionId = "s", saleNumber = "S-1", saleMode = "INDIVIDUAL", customerId = "cA", currency = "USD", subtotalMinor = 500L, totalMinor = 500L, createdAt = now - 30 * dayMs)
        val newSaleA = SaleEntity(id = "sa2", shopId = "shop", sessionId = "s", saleNumber = "S-2", saleMode = "INDIVIDUAL", customerId = "cA", currency = "USD", subtotalMinor = 300L, totalMinor = 300L, createdAt = now - 1 * dayMs)
        val repayA = DebtPaymentEntity(shopId = "shop", customerId = "cA", amountMinor = 500L, currency = "USD", paymentMethod = "CASH", createdAt = now - 10 * dayMs)

        // Baba owes $10 USD (overdue) and ZiG 5.00; Amai overpaid ZiG 9.00 -> ZiG total must still be ZiG 5.00
        val oldSaleB = SaleEntity(id = "sb1", shopId = "shop", sessionId = "s", saleNumber = "S-3", saleMode = "INDIVIDUAL", customerId = "cB", currency = "USD", subtotalMinor = 1000L, totalMinor = 1000L, createdAt = now - 20 * dayMs)
        val overpayA = DebtPaymentEntity(shopId = "shop", customerId = "cA", amountMinor = 900L, currency = "ZIG", paymentMethod = "CASH", createdAt = now - 1 * dayMs)
        val zigSaleB = SaleEntity(id = "sb2", shopId = "shop", sessionId = "s", saleNumber = "S-4", saleMode = "INDIVIDUAL", customerId = "cB", currency = "ZIG", subtotalMinor = 500L, totalMinor = 500L, createdAt = now - 2 * dayMs)

        val sales = listOf(oldSaleA, newSaleA, oldSaleB, zigSaleB)
        val dps = listOf(repayA, overpayA)

        val debts = FinancialEngine.computeCustomerDebts(listOf(custA, custB), sales, emptyList(), dps, nowMillis = now)
        val debtA = debts.first { it.customer.id == "cA" }
        val debtB = debts.first { it.customer.id == "cB" }

        assertEquals(300L, debtA.usdBalanceMinor)
        assertEquals(false, debtA.usdOverdue)
        assertEquals(false, debtA.isOverdue)

        assertEquals(1000L, debtB.usdBalanceMinor)
        assertEquals(true, debtB.usdOverdue)
        assertEquals(false, debtB.zigOverdue)

        val zigSummary = FinancialEngine.computeCurrencySummary(CurrencyCode.ZIG, sales, emptyList(), emptyList(), dps, emptyList(), 0L)
        assertEquals(500L, zigSummary.totalOutstandingDebtMinor)
    }

    @Test
    fun whatsAppCopyAndCsvEscaping() {
        val settled = FinancialEngine.buildWhatsAppReminderMessage("John", "Moyo Corner Tuckshop", 0L, 0L)
        assertEquals("Hello John, thank you! Your Moyo Corner Tuckshop account is currently settled with no outstanding balance.", settled)

        val noDoubleWord = FinancialEngine.buildWhatsAppReminderMessage("John", "Moyo Corner Tuckshop", 500L, 0L)
        assertEquals("Hello John, your outstanding Moyo Corner Tuckshop balance is US$5.00. Please arrange payment when convenient. Thank you.", noDoubleWord)

        val cust = CustomerEntity(id = "c1", shopId = "shop", name = "Amai \"T\", Jr\nShop", phone = "0771")
        val sale = SaleEntity(id = "s1", shopId = "shop", sessionId = "s", saleNumber = "S-1", saleMode = "INDIVIDUAL", customerId = "c1", currency = "USD", subtotalMinor = 100L, totalMinor = 100L, createdAt = 1_700_000_000_000L)
        val csv = FinancialEngine.generateSalesReportCsv(CurrencyCode.USD, listOf(sale), emptyList(), listOf(cust), 0L)
        assertEquals(true, csv.contains("\"Amai \"\"T\"\", Jr Shop\""))
    }
}
