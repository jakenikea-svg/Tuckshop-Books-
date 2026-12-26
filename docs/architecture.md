# Architecture

A single-module Android app, offline by construction. This document explains how a
tap becomes a row, and why the seams are where they are.

## Layers

```
ui/screens        @Composable, stateless: render ShopBundle + emit callbacks
ui/state          TuckshopViewModel: one StateFlow<ShopBundle>, all user intents
data/repository   TuckshopRepository: the only write path; FinancialEngine: pure maths
data/local        Room entities, DAO, database (plus schema export)
data/prefs        DataStore preferences, PIN hashing and lockout policy
data/model        Enums shared by every layer
```

Dependencies point downward only. `FinancialEngine` imports nothing from Android or
from the UI, which is why the money rules can be tested on the JVM at full speed.

## From tap to row

```
Compose callback → viewModel.completeSale(...)
                 → repository.recordIndividualSale(...)  [inside db.withTransaction]
                       validate → insert sale → insert items → insert payments
                                → deduct stock + insert movements
                                → insert audit_log + sync_queue row
                 → AppEvent.SaleCompleted emitted → UI shows the receipt
```

Every mutation follows that shape, and each one:

1. runs in a single `withTransaction` (all or nothing),
2. re-reads the entities it depends on **inside** the transaction (never trusts the
   UI's copy of a price, quantity or balance),
3. validates with `require`/`throw` and a message written for a shop owner, not a
   developer,
4. writes an `audit_logs` row and a `sync_queue` row.

## State

`TuckshopViewModel.bundle` combines the DAO flows (user + shop + preferences, then
products/customers/session/sales/items, payments/debts/expenses/movements/cash, and
counts/audit/queue) into one immutable `ShopBundle`. Screens never query the
database; they receive a snapshot and call back up.

Consequences worth knowing:

- Aggregates are computed from the in-memory bundle inside `remember(...)`, so a
  screen recomputes only when its inputs change. That is simple and fast for a shop's
  first year of trading; it does not scale to millions of rows (see
  [`ROADMAP.md`](../ROADMAP.md)).
- `SharingStarted.WhileSubscribed(5000)` keeps the pipe warm across configuration
  changes.

## Error handling

The repository throws; the ViewModel catches with `runCatching` and converts failures
into `AppEvent.Message(text, isError)`, which the scaffold shows in a snackbar. The
message text is user-facing ("Not enough stock: Bread (2 left, need 3). Reduce
quantity or enable owner stock override."), and validation failures are normal
outcomes, not crashes. Nothing swallows an error silently — reversals used to, and
that was fixed in 1.1.0.

## Threading

- Room suspend DAOs and `withTransaction` take themselves off the main thread.
- Deliberately off-main: CSV generation, backup JSON encode/decode, and backup file
  reads/writes (`Dispatchers.Default` / `IO`).
- Still on the UI thread by design (small work): seasonal aggregates over the loaded
  bundle. This is the first thing to move if a large ledger ever stutters.

## Local storage

| Store | Contents | Why |
| --- | --- | --- |
| Room (`tuckshop_books.db`) | All financial data | Transactions, queries, schema |
| DataStore (`tuckshop_prefs`) | Active shop id, PIN salt/hash/algorithm, failure counters | Small, atomic, no schema |
| Files dir | `pre_restore_backups/*.json` | Safety copy written before a restore replaces data |
| SAF (user-chosen) | Exported/imported JSON backups | Owner's own storage, survives uninstall |

## Backup format

Versioned JSON (`backupVersion: 1`) containing the shop, user, products, customers,
sessions, counts, sales, items, payments, debt payments, expenses, stock movements,
cash sessions and audit logs. Parsing and validation happen **before** the destructive
transaction opens, so a corrupt or newer file can never cost the owner their books.
The whole payload is the shop, so restore is a full replace, not a merge.

## Security decisions

- The PIN is a **convenience lock**, not disk encryption: it stops a curious customer
  or a borrowed phone, not forensic extraction. Hashing is PBKDF2 with per-PIN salt,
  failures escalate into a persisted lockout, and disabling the lock requires the PIN.
  See [`SECURITY.md`](../SECURITY.md).
- No network permission is declared, so the app cannot phone home even by accident.
  That is also why sync is a deliberate future project rather than a toggle.

## Decisions and their cost

| Decision | Alternative | Cost we accepted |
| --- | --- | --- |
| Kotlin + Room (not the archived Flutter/Drift prototype) | One cross-platform codebase | Android only; the prototype stays archived |
| Full ledger in memory per shop | Paged queries from day one | Simple code now; needs paging for very large shops |
| Money as `Long` minor units | `BigDecimal` everywhere | Manual formatting/parsing (covered by tests) |
| Append-only sales with reversals | Editable/deletable sales | More rows and a reason string per reversal |
| `sync_queue` writes without a payload | Full outbox with payloads | Sync needs a schema change before it can be built |
