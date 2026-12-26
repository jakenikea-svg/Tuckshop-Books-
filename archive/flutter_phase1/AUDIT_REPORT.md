# Tuckshop Books — Project Audit & Integration Review

> **Status note (2026-12-26):** this report describes an older tree. The Drift
> schema is now `schemaVersion => 4` with 22 tables (not 2 / 20), and the
> column lists in §3 are stale. The shipping Android app remains `app/`
> (Kotlin/Room) — see the root `README.md`. Treat this document as history, not
> as current state. This file now lives in `archive/flutter_phase1/`.

**Audit Scope:** Full inspection of both codebases in this workspace:
- `/app/` — Live native Android app (**Kotlin + Jetpack Compose + Room**)
- `/flutter_phase1/` — Parallel Flutter codebase (**Dart + Drift + Riverpod + GoRouter**)

**Rule Followed:** No new features were added during this audit. Only real, verified defects were fixed, and unverified or unbuilt work is explicitly marked as such.

---

## 1. Environment & Verification Limits

| Check | Result | Notes |
| --- | --- | --- |
| Android build (`compile_applet`) | **PASSED** | `Build succeeded - the applet is compiled` (Kotlin/Compose app `/app/`). |
| Android unit & Robolectric tests (`./gradlew :app:testDebugUnitTest`) | **PASSED** | `BUILD SUCCESSFUL in 19s` (`ExampleUnitTest`, `ExampleRobolectricTest`, `FinancialEngineTest`). |
| Flutter / Dart SDK (`flutter`, `dart`) | **UNAVAILABLE** | `NO_FLUTTER_DART` in container; cannot run `build_runner`, `flutter analyze`, `flutter test`, or build a Flutter APK. |
| Android Emulator / ADB / Real Device | **UNAVAILABLE** | No runtime UI screenshots or on-device APK verification could be performed. |
| Live Supabase instance | **UNAVAILABLE** | SQL schema and RLS policies could not be executed or integration-tested. |
| Node / Next.js Web Dashboard | **NOT PRESENT** | No `web_dashboard/` directory exists in the workspace. |

---

## 2. Completed & Verified (`/app/` Native Android)

The native Kotlin/Compose/Room Android app compiles cleanly and passes its unit and Robolectric tests.

- **Crisp Fintech Emerald Redesign Applied:**
  - Theme & tokens: `app/src/main/java/com/example/ui/theme/Color.kt`, `Theme.kt`
  - Shared components: `app/src/main/java/com/example/ui/components/CommonComponents.kt`
  - Navigation (`Home, Sell, Stock, Debts, More` bottom nav + adaptive `NavigationRail` at `>= 600.dp`): `app/src/main/java/com/example/ui/navigation/AppNavigation.kt`
  - Redesigned screens: `HomeScreen.kt`, `SellScreen.kt`, `StockScreen.kt`, `MoreScreen.kt`, `ReportsScreen.kt`, `DebtsScreen.kt`, `TransactionHistoryScreen.kt`
- **Financial Engine & Tests:**
  - `FinancialEngineTest` passed inside `./gradlew :app:testDebugUnitTest`.
- **Separate Ledgers:**
  - USD and ZiG balances remain strictly separated in the redesigned `HomeScreen.kt` single-currency switcher and `CurrencyBadge`/`CurrencySegmentedToggle` components.
- **Offline Storage:**
  - Runs fully offline via Room + DataStore with manual SAF JSON/CSV backup. Cloud sync is **not** enabled (Firebase setup was declined).
- **Pre-existing Working Screens (old visual style retained, not modified):**
  - `BackupSyncScreen.kt`, `CashManagementScreen.kt`, `CustomerLedgerScreen.kt`, `ExpensesScreen.kt`, `PinLockScreen.kt`, `SettingsScreen.kt`, `SetupWizardScreen.kt`, `StockCountScreen.kt`

---

## 3. Written but Unverified (`/flutter_phase1/` Flutter Codebase)

These files exist and were statically inspected, but have **not** been compiled, analyzed, or test-run because the Flutter/Dart SDK is unavailable in this environment:

- **UI Shell & Theme:** `lib/app/theme.dart`, `lib/shared/widgets/app_shell.dart`, `lib/app/router.dart` (`Home, Sell, Stock, Debts, More` tab order; `Reports` on root navigator).
- **Drift Database v2 (`lib/core/database/`):**
  - `tables.dart` (20 tables: `Users`, `Shops`, `Branches`, `BranchMembers`, `Products`, `Customers`, `StockSessions`, `Sales`, `SaleItems`, `Payments`, `DebtPayments`, `Expenses`, `StockMovements`, `StockCounts`, `StockTransfers`, `StockTransferItems`, `CashSessions`, `SubscriptionStates`, `AuditLogs`, `SyncQueue`)
  - `app_database.dart` (`schemaVersion => 2`, non-destructive `onUpgrade` for `from < 2`, `PRAGMA foreign_keys = ON`, unique index `idx_sales_idempotency`, `runIntegrityCheck()`)
  - 6 DAOs: `shop_dao.dart`, `product_dao.dart`, `sales_dao.dart`, `stock_count_dao.dart`, `expense_dao.dart`, `multi_shop_dao.dart`
  - `database_providers.dart`
- **Core Logic:**
  - `lib/core/money/money.dart` (`CurrencyCode`, integer minor-unit `MoneyUtils`, `StockMovementType`)
  - `lib/core/analytics/financial_engine.dart` (Gross/Net profit, COGS, stock-purchase exclusion, debt-repayment exclusion, reversed-sales exclusion, WAC valuation, cash reconciliation, CSV export, USD/ZiG separation)
  - `lib/core/sync/sync_service.dart` (offline queue contract, backoff calculation, conflict marker, sanitized diagnostics)
  - `lib/core/supabase/schema_reference.sql` (13 PostgreSQL tables + `is_shop_member` / `has_shop_role` + RLS policies)
- **Tests:**
  - `test/phase1_foundation_test.dart` (updated assertions for `More`, not yet executed).

---

## 4. Incomplete, Placeholder & Missing Features

- **Flutter Presentation Layer (Stubs Only):**
  - These 6 screens still import `shared/widgets/phase_placeholder_card.dart` and are **not** wired to Drift DAOs, Riverpod streams, or `FinancialEngine`:
    - `lib/features/dashboard/presentation/home_screen.dart`
    - `lib/features/sales/presentation/sell_screen.dart`
    - `lib/features/debts/presentation/debts_screen.dart`
    - `lib/features/stock/presentation/stock_screen.dart`
    - `lib/features/reports/presentation/reports_screen.dart`
    - `lib/features/authentication/presentation/auth_placeholder_screen.dart`
  - `lib/features/more/presentation/more_screen.dart` renders static placeholder rows with `onTap: null` for Expenses, Cash Management, Transaction History, and Backup & Synchronisation, and has no navigation entry to `Reports`.
- **Supabase Live Sync (`lib/core/sync/sync_service.dart`):**
  - `runManualSync()` is a queue-checking stub that returns a pending count message; live Supabase upload/download and conflict resolution are **not** wired.
- **Unbuilt Roadmap Phases:**
  - **Phase 8–9:** Release signing config, Play/launch documentation, and live billing integration are not present for Flutter.
  - **Phase 12:** Next.js / TypeScript / Tailwind web dashboard (`web_dashboard/`) does not exist.
  - **Phase 15:** Barcode scanning, PDF receipts, Bluetooth/network thermal printing, suppliers, POs, GRNs, and CSV/Excel import are not implemented.
  - **Phase 16:** External EcoCash / OneMoney / InnBucks / card / WhatsApp API integrations and webhooks are not implemented.
- **No Dart Unit Tests for Core Logic:**
  - `FinancialEngine`, `MoneyUtils`, `SalesDao`, `StockCountDao`, `ExpenseDao`, and `MultiShopDao` have no executed Dart/Drift unit tests yet.

---

## 5. Critical Bugs Fixed During Audit

1. **Flutter Tab/Branch Mismatch (`lib/app/router.dart`):** Branch order was `[Home, Sell, Debts, Stock, Reports]` while `app_shell.dart` displayed `[Home, Sell, Stock, Debts, More]`. Reordered branches to match `AppShell` and moved `Reports` to `_rootNavigatorKey`.
2. **Outdated Widget Test (`test/phase1_foundation_test.dart`):** Updated `expect(find.text('Reports'), findsOneWidget)` to `expect(find.text('More'), findsOneWidget)`.
3. **Drift Singularization Bug (`lib/core/database/tables.dart`, `lib/core/database/daos/multi_shop_dao.dart`):** Added `@DataClassName('Branch')` to `class Branches` and replaced `Branche>` references with `Branch>` so generated code uses the valid type name.
4. **Broken Config Reference (`lib/core/sync/sync_service.dart`):** Replaced nonexistent `SupabaseConfig.isConfigured` with `EnvConfig.isSupabaseConfigured` from `../config/env_config.dart`.
5. **Foreign-Key Integrity Bug (`lib/core/database/daos/product_dao.dart`):** `_primaryUserId()` previously fell back to `'owner'` when `users` was empty, which fails `audit_logs.user_id -> users.id` with `PRAGMA foreign_keys = ON`. Now throws `StateError('Complete shop owner setup before modifying products.')`.
6. **Redundant Ternary Cleanup (`lib/core/database/daos/sales_dao.dart`):** Simplified `creditMinor > 0 ? payment.customerId : payment.customerId` to `payment.customerId`.

---

## 6. Remaining Open Bugs, Gaps & Risks

### High Priority (Fix Before Production)
- **Single-Row Branch Stock Bug (`lib/core/database/daos/multi_shop_dao.dart`):** `approveAndCompleteTransfer()` deducts from a single `products` row (`srcProd.quantity - line.quantity`) while recording both `TRANSFER_OUT` and `TRANSFER_IN` movements, instead of updating separate per-branch product stock records.
- **Missing Drift Codegen Files (`*.g.dart`):** 7 files declare `part '*.g.dart';` (`app_database.dart`, `shop_dao.dart`, `product_dao.dart`, `sales_dao.dart`, `stock_count_dao.dart`, `expense_dao.dart`, `multi_shop_dao.dart`). Flutter will not compile until `build_runner` is executed locally.
- **Missing Sync Queue Enqueues (`lib/core/database/daos/stock_count_dao.dart`):** Contains zero `syncQueue` writes when recording estimated sales or confirmed stock counts, so those mutations will not sync once cloud sync is wired.
- **Schema Parity Gap (`lib/core/supabase/schema_reference.sql` vs `tables.dart`):** Drift v2 defines 20 tables; `users` maps to Supabase `auth.users` and `sync_queue` is device-local, leaving **5 domain tables missing from `schema_reference.sql`**:
  - `stock_sessions`
  - `stock_counts`
  - `stock_transfer_items`
  - `cash_sessions`
  - `subscription_states`
- **No DB-Level Append-Only Triggers (`schema_reference.sql`):** Append-only integrity for `payments`, `debt_payments`, and `audit_logs` relies solely on RLS policies; no `CREATE TRIGGER` guards exist against direct `UPDATE`/`DELETE`.

### Low Priority (Non-Blocking)
- **Kotlin Deprecation Warnings (`/app/`):** `Icons.Filled.TrendingUp`, `Icons.Filled.ReceiptLong`, `Icons.Filled.Chat` (migrate to `AutoMirrored`), and `Modifier.menuAnchor()` in `StockScreen.kt` and `ExpensesScreen.kt`.
- **Inconsistent Visual Styling (`/app/`):** The 8 unmodified screens listed in Section 2 still use pre-redesign layout styling (functional, but visually inconsistent with the 7 redesigned screens).

---

## 7. Security & Architecture Review

- **Secrets Check:** **PASSED** — Workspace grep across `flutter_phase1/` and `app/src/` found zero hardcoded `service_role` keys, API keys, or secrets (matches were only documentation comments warning not to embed them).
- **Database Choice Check:** **PASSED** — Zero `sqflite` references found in `flutter_phase1/`; Drift is used consistently.
- **Dual-Codebase Risk:** `/app/` (Room) and `/flutter_phase1/` (Drift) are completely separate implementations and do not share runtime code or a local database. Pick one as the shipping Android target to avoid drift between business rules.
- **RLS Review:** Policies in `schema_reference.sql` enforce shop membership and role checks using `is_shop_member` / `has_shop_role`, **but remain untested against a real Supabase database**.

---

## 8. Prioritized Next Steps

1. **Generate Drift code and verify Flutter locally** (run in `/flutter_phase1/`):
   ```bash
   flutter pub get
   dart run build_runner build --delete-conflicting-outputs
   flutter analyze
   flutter test
   flutter build apk --release
   ```
2. **Fix branch stock transfer accounting** in `multi_shop_dao.dart` so transfers update distinct source and destination branch inventory records atomically.
3. **Add `syncQueue` writes** in `stock_count_dao.dart` for confirmed stock counts and generated sales.
4. **Bring `schema_reference.sql` to parity** with Drift v2 by adding the 5 missing tables plus `BEFORE UPDATE`/`BEFORE DELETE` append-only triggers on `payments`, `debt_payments`, and `audit_logs`, then run RLS tests against a staging Supabase project.
5. **Wire Flutter UI screens** (`home_screen.dart`, `sell_screen.dart`, `stock_screen.dart`, `debts_screen.dart`, `reports_screen.dart`, `more_screen.dart`) to the DAOs and `FinancialEngine`, and add `Reports` navigation in `more_screen.dart`.
6. **Wire `SyncService.runManualSync()`** to the real Supabase client with retry/conflict tests.
7. **Defer Phases 12, 15, and 16** until the core Flutter app compiles, passes unit/integration tests, and runs on a real Android device.
