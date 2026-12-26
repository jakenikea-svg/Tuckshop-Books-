# Data model

Room database `tuckshop_books.db`, **schema version 1** (no migrations yet — see
[`app/schemas/README.md`](../app/schemas/README.md) before changing anything).
Schema JSON export is enabled, and `DatabaseSchemaTest` asserts the shipped tables,
foreign-key enforcement and integer money columns.

Conventions:

- **Primary keys** are UUID strings, generated on the device, so a future sync needs
  no server-assigned ids.
- **Money** is `Long` minor units. **Timestamps** are epoch millis (UTC), formatted in
  `Africa/Harare`.
- **Enums are stored as strings** (`CASH`, `INDIVIDUAL`, `COMPLETED`…) so the database
  stays readable and an enum rename is a migration, not a crash.
- **Every mutation** also writes an `audit_logs` row and a `sync_queue` row.

## Tables

### `users`
The shop owner on this device. `id`, `fullName`, `phone`, `email?`, `createdAt`.
Single-owner model today; the `users` row is what `audit_logs.userId` points at.

### `shops`
`id`, `ownerId`, `name`, `phone`, `address?`, `defaultCurrency` (`USD`/`ZIG`),
`timezone`, `openingDate`, `createdAt`, `isActive`. One active shop per install.

### `products`
`id`, `shopId`, `name`, `category`, `unit`, `currency`, `costPriceMinor`,
`sellingPriceMinor`, `quantity`, `lowStockLevel`, `isActive`, `version`, `updatedAt`.
Indexed on `shopId`, `category`, `currency`.

- Archived products (`isActive = false`) are hidden from selling but keep their
  history; `version` supports optimistic concurrency on edits.
- `quantity` may go negative only through the explicit owner stock override, and the
  resulting stock movement says so.

### `customers`
`id`, `shopId`, `name`, `phone`, `notes?`, `createdAt`, `isActive`, `version`.
Phone is used to build `wa.me` links after review — the app never sends anything
itself.

### `stock_sessions`
`id`, `shopId`, `mode` (`INDIVIDUAL` / `STOCK_COUNT`), `status` (`OPEN` / `CLOSED`),
`startedAt`, `closedAt?`, `notes?`. Exactly one session is open at a time; sales and
counts hang off it.

### `stock_counts`
`id`, `sessionId` → `stock_sessions` (**FK, cascade delete**), `shopId`, `productId`,
`productName`, `currency`, `costPriceMinor`, `sellingPriceMinor`, `openingQuantity`,
`restockedQuantity`, `wastedQuantity`, `closingQuantity?`, `estimatedSold`.
A snapshot of every product at the moment a counting session opened.

### `sales`
`id`, `shopId`, `sessionId`, `saleNumber` (`S-0001` / `E-0001`), `saleMode`,
`customerId?`, `currency`, `subtotalMinor`, `discountMinor`, `totalMinor`,
`status` (`COMPLETED` / `REVERSED`), `isEstimate`, `voidReason?`, `reversedAt?`,
`createdAt`. Indexed on `shopId`, `sessionId`, `customerId`, `createdAt`, `currency`.

### `sale_items`
`id`, `saleId` → `sales` (**FK, cascade delete**), `productId`, `productName`,
`quantity`, `costPriceMinor`, `sellingPriceMinor`, `lineTotalMinor`.
Price and cost are **snapshotted**, so later edits never rewrite past profit.

### `payments`
`id`, `shopId`, `saleId` → `sales` (**FK, cascade delete**), `amountMinor`,
`currency`, `paymentMethod` (`CASH` / `MOBILE_MONEY`), `createdAt`.
Only money actually applied to the sale is stored — cash change is not a payment row.

### `debt_payments`
`id`, `shopId`, `customerId`, `saleId?`, `amountMinor`, `currency`, `paymentMethod`,
`note?`, `createdAt`. Repayments reduce a balance; they are never revenue.

### `expenses`
`id`, `shopId`, `category`, `description`, `amountMinor`, `currency`, `paymentMethod`,
`receiptUri?`, `createdAt`. The category decides whether it is an operating expense
or a stock purchase (see [`money-rules.md`](money-rules.md#5-profit-per-currency-per-date-range)).

### `stock_movements`
`id`, `shopId`, `productId`, `productName`, `movementType` (`OPENING`, `RESTOCK`,
`SALE`, `DAMAGED`, `EXPIRED`, `ADJUSTMENT`, `RETURN`, `REVERSAL`), `quantityChange`
(signed), `referenceId?` (sale id or session id), `reason`, `createdAt`. This is the
stock audit trail; quantities are also kept on `products` for fast reads.

### `cash_sessions`
`id`, `shopId`, `currency`, `paymentAccount` (`CASH` / `MOBILE_MONEY`),
`openingBalanceMinor`, `expectedClosingMinor`, `actualClosingMinor?`,
`differenceMinor?`, `status` (`OPEN` / `CLOSED`), `openedAt`, `closedAt?`.

### `audit_logs`
`id`, `shopId`, `userId`, `action`, `entityType`, `entityId`, `details`, `createdAt`.
Append-only in practice: no update or delete path exists in the repository.

### `sync_queue`
`id`, `shopId`, `entityType`, `entityId`, `operation`, `payloadSummary`, `status`
(`PENDING` / `SYNCED` / `FAILED`), `retryCount`, `createdAt`.
Records *that* something changed (plus a human-readable summary), **not** the row
payload — see the known gap in the README before building sync on top of it.

## Relationships

```
users 1─1 shops 1─* products
               1─* customers 1─* debt_payments
               1─* stock_sessions 1─* stock_counts
               1─* sales 1─* sale_items
                        1─* payments
               1─* expenses
               1─* stock_movements
               1─* cash_sessions
               1─* audit_logs
               1─* sync_queue
```

Only three relationships are enforced by the database (`stock_counts`,
`sale_items`, `payments` → parent, all cascade delete). The rest are enforced by the
repository, which always scopes writes by `shopId`. Adding the remaining foreign keys
is a schema migration, tracked in [`ROADMAP.md`](../ROADMAP.md).

## Invariants worth protecting

1. `sale_items`, `payments`, `debt_payments` and `audit_logs` are **append-only** —
   provide a correction (reversal, new payment), never an edit.
2. A `sale` never changes currency, and its items always share that currency.
3. Σ `payments.amountMinor` for a sale never exceeds `sales.totalMinor`.
4. `products.quantity` is derivable from `stock_movements`; when they disagree,
   movements win and the product row is the cache.
5. Nothing is deleted when a shop leaves a product behind — products are archived.
