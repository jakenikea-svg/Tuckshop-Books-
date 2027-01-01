# 1.1.0 → 2.0 parity walk

Every row of the README's feature table, checked against what 2.0 actually does. Written before
any release so the answer to "can we ship this over 1.1.0?" comes from evidence rather than from
the number of ticks in the plan.

Statuses: **yes** — the feature works and is tested · **partial** — something works, something
the owner relies on does not · **no** — the screen or the flow does not exist.

| 1.1.0 feature | 2.0 status | What is actually there, and what is missing |
| --- | --- | --- |
| Quick-pick basket, per-item quantity | **yes** | `SellScreen` + `TuckshopNavHost` basket, 242→308 tests across the layer |
| Discounts | **partial** | `SellState.discount` exists and `SaleMath` applies it; no input on the Sell screen |
| Change calculation | **no** | Nothing captures what the customer handed over |
| Split payment (cash + mobile) | **no** | No payment capture at all; `onCharge` is still a callback with no writer behind it |
| Part-cash-part-credit checkout | **no** | Same gap as above; `CreditRepository.issueCredit` exists, unwired |
| **Selling a sale end-to-end** | **no** | **The single largest gap: 2.0 can build a basket and cannot record the sale** |
| Stock count mode | **partial** | `StockCountScreen` counts all lines and refuses a partial finish; no session, no derived sales |
| Estimated sales from a count | **no** | `EstimateWriter` repository exists and is tested; no UI calls it |
| Takings allocated per currency | **partial** | `Money` refuses to mix currencies everywhere; no allocation step exists |
| Credit against a named customer from a count | **no** | Needs the count session flow above |
| Per-customer balances (USD and ZiG) | **yes** | `ShopLoaders.debts` via `CreditRepository.position`, largest first |
| Running statement | **partial** | `LedgerScreen` lists the customer's sales; repayments are not listed |
| FIFO repayment allocation | **yes** | `CreditMath`, tested |
| 14-day overdue flag | **partial** | `CreditPosition.isOverdue` is computed; no screen shows it |
| WhatsApp reminder text | **no** | Not written |
| Stock list, low-stock call-out | **yes** | `ShopLoaders.stock` + `StockScreen` |
| Cost/selling price editing | **no** | Repositories exist; no product editor |
| Restock/damage/expiry movements + audit | **no** | `StockRepository` writes them, tested; no UI |
| Archived products keep history | **partial** | Schema supports it; no archive action |
| Expenses list | **yes** | `ShopLoaders.expenses` + `ExpenseScreen` |
| Adding an expense | **no** | `ExpenseActions.onAddExpense` is a no-op; `ExpenseRepository` is unwired |
| Stock purchases kept out of operating expenses | **partial** | The category exists in the schema; nothing enforces it in the UI |
| Four tills (USD cash/mobile, ZiG cash/mobile) | **partial** | `CashScreen` shows one tin's expected/counted; `CashRepository` covers all four |
| Opening balance, variance, auto-open next session | **partial** | Variance shown; opening/closing and auto-open are not |
| Reports: today / 7 / 30 / all, per currency | **yes** | `ShopLoaders.reports` + `ReportScreen`, both currencies always shown |
| Reports: COGS, gross and net profit, credit issued, debt repaid, expenses | **no** | Only sales counts and totals |
| CSV export | **no** | Not written |
| Reversals (void without deleting) | **no** | `ReversalMath` tested; no UI |
| Backup export / restore with safety copy | **yes** | `BackupRepository` + `BackupScreen` pickers, safety copy on restore |
| Optional PIN, hashed storage, escalating lockout | **yes** | `PinHasher` (PBKDF2 120k), `LockScreen`, five attempts |
| Re-lock after backgrounding | **no** | 1.1.0 did this in `MainActivity`; the 2.0 root does not yet |
| No permissions, no network | **yes** | Unchanged — see the manifest |

## Verdict

**2.0 is not at parity and must not be released over 1.1.0 as it stands.** The money layer, the
schema, the repositories and the backup path are stronger than 1.1.0's, and the debts book,
stock list, reports, expenses list and backup screen work. But an owner cannot **record a sale**,
**add an expense**, **revalue a count into takings**, or **void a mistake**, and those are the
things a tuckshop does every day.

The gap is concentrated in one place: **transaction entry**. Every read path is built and tested;
most write paths have a tested repository and no screen calling it. That is a wiring task, not a
redesign — and it is a bigger task than the fourteen screens already built, because each flow
needs its own confirmation, validation and audit trail.

Order that closes the gap fastest:

1. Charge a sale (cash, change, split payment, part-credit) — unblocks the app's whole purpose.
2. Add an expense.
3. Stock count → estimated sales → credit.
4. Reversal.
5. Re-lock after backgrounding (small, and a security regression otherwise).

Until 1–3 exist, 2.0 is a better foundation than 1.1.0 and a worse product.
