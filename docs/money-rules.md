# Money rules

Every formula the app uses to turn rows into money. If code and this document
disagree, the code is wrong and this document is the bug report.

All amounts are **integer minor units** (`Long`): 1050 = `US$10.50` = `ZiG 10.50`.
`FinancialEngine` is the only place these rules may live and it has no Android
imports, so each rule below is unit-testable on the JVM.

## 1. Currency isolation

`CurrencyCode` is `USD` or `ZIG`. Every query, aggregate and report takes a
currency and filters on it. There is **no exchange rate anywhere in the app** —
USD and ZiG figures are never added, converted or compared.

- A sale has exactly one currency; mixing a ZiG product into a USD basket is
  rejected (`IllegalArgumentException`, tested in `TuckshopRepositoryTest`).
- One receipt may split across two *payment methods* of the same currency, never
  across two currencies.

## 2. Parsing and formatting

| Function | Rule |
| --- | --- |
| `parseMoneyToMinor("12.5")` | strips `,`, `$`, `ZiG`, then `BigDecimal × 100`, `HALF_UP`, `longValueExact` → `1250` |
| `parseMoneyToMinor("-5.00")` | `null` unless `allowNegative` (form inputs must be non-negative) |
| `formatMoney(1050, USD)` | `US$10.50` — two decimals, thousands separator |
| `formatMoney(-225, USD)` | `-US$2.25` (sign first, then symbol) |
| `formatMoney(10000, ZIG)` | `ZiG 100.00` |
| `formatMinorPlain(1050)` | `10.50` — prefill for text fields |

## 3. A sale

```
subtotal        = Σ (product.sellingPriceMinor × quantity)      // live DB price, snapshotted into sale_items
discount        = 0 ≤ discount ≤ subtotal                       // otherwise rejected
total           = subtotal − discount

appliedCash     = min(cashTendered, total − mobilePaid)         // only what is owed is booked
mobilePaid      ≤ total                                          // no change can be given through mobile money
changeDue       = max(0, cashTendered + mobilePaid − total)      // handed back, never booked
creditPortion   = total − appliedCash − mobilePaid               // becomes customer debt, needs a customer
```

`changeDue` is never stored as revenue, cash received, or debt; it appears only in
the confirmation UI and the audit-log summary. Credit sales require a customer,
and unallocated debt is never auto-assigned to anyone.

**Sale numbers** are `S-####` for individual sales and `E-####` for estimated
(end-of-day) sales, derived from the shop's sale count.

## 4. End-of-day stock count

```
estimatedSold   = max(0, openingQuantity + restockedQuantity − closingQuantity − wastedQuantity)
estimatedTotal  = Σ (countedProduct.sellingPriceMinor × estimatedSold)   // per currency
```

Then, per currency:

```
paidNow = cashCollected + mobileCollected
paidNow ≤ estimatedTotal                     // in count mode these are totals of money received:
                                             // exceeding the estimate means the counts are wrong
credit  = estimatedTotal − paidNow            // must be allocated to a named customer
```

Reconciliation writes an `isEstimate = true` sale per currency, sets each
`products.quantity` to the physically counted closing quantity, and records
`SALE` / `DAMAGED` stock movements.

## 5. Profit (per currency, per date range)

```
totalSales        = Σ total of COMPLETED sales in range
estimatedSales    = Σ of those that are isEstimate = true        // shown separately
cogs              = Σ (sale_items.costPriceMinor × quantity)      // only items of sales in range
grossProfit       = totalSales − cogs
operatingExpenses = Σ expenses whose category is an operating expense
stockPurchases    = Σ expenses categorised as STOCK_PURCHASE
netProfit         = grossProfit − operatingExpenses
```

- **Stock purchases are excluded** from operating expenses: their cost already
  reaches profit through COGS. Counting them twice would make a profitable shop
  look loss-making.
- **COGS uses the snapshotted `sale_items.costPriceMinor`**, so editing a product's
  cost later never rewrites past profit.
- **Reversed sales** are excluded from sales, COGS, credit and receipts.

Expense categories and their treatment:

| Category | Operating expense? |
| --- | --- |
| Rent, Transport, Electricity, Wages, Repairs, Other | yes |
| Stock Purchases | no — becomes COGS when the goods sell |

## 6. Customer debt

Per customer, per currency, over `COMPLETED` sales:

```
unpaid(sale)   = max(0, sale.total − Σ payments for that sale)
balance        = max(0, Σ unpaid(sale) − Σ debtPayments(customer, currency))
```

- A repayment larger than the balance is refused unless the owner explicitly
  overrides it (the override is appended to the note and the audit log).
- **Overdue** is decided by allocating repayments **FIFO** against the oldest unpaid
  sales first; the customer is overdue when money is still outstanding against a
  sale older than **14 days**. This stops a customer who cleared an old balance and
  bought again yesterday from being marked overdue.
- Balances are shown in a per-currency ledger with a running balance, newest first.

## 7. Cash reconciliation

Four tills, each `(currency, payment method)`: USD cash, USD mobile, ZiG cash,
ZiG mobile. For the open session of a till:

```
expectedClosing = openingBalance + saleReceipts + debtReceipts − expensePayments
variance        = actualCounted − expectedClosing          // positive = surplus
```

- `saleReceipts` counts only `payments` of the till's method against `COMPLETED`
  sales recorded after the session opened.
- Closing a till writes `differenceMinor`, marks the session `CLOSED`, and opens a
  fresh session carrying the counted cash forward as its opening balance.
- The last closed variance stays visible after the new session opens.

## 8. Reversals

| Sale type | Stock effect of reversal |
| --- | --- |
| Individual | The sold quantity goes back to `products.quantity` (it was deducted at checkout) |
| Estimated (stock count) | **No stock change** — `products.quantity` already equals the physical count, so restoring units would invent stock |

Both cases mark the sale `REVERSED` with a reason and timestamp, keep the rows, and
are excluded from every aggregate. Reversing an already-reversed sale throws rather
than silently doing nothing.

## 9. Rounding, time and display

- Rounding happens once, when parsing user input (`HALF_UP`). No intermediate
  floating-point arithmetic exists to accumulate drift.
- Day boundaries use `Africa/Harare` (`startOfTodayHarareMillis`), not the device
  timezone, so "today" means the shop's today.
- Range filters: `TODAY` = since shop-local midnight, `WEEK` = 6 days back,
  `MONTH` = 29 days back, `ALL` = epoch 0. Each filter is inclusive of today.
