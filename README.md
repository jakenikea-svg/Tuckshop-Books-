# Tuckshop Books

Offline-first bookkeeping for Zimbabwean tuckshops: dual-currency (USD and ZiG)
sales, a credit ledger for customer debts, stock control, expenses, cash
reconciliation and manual backups. No cloud account is required to use it.

---

## Which app is the app?

The repository contains two implementations. **`app/` is the shipping target.**

| Path | Stack | Status |
| --- | --- | --- |
| `app/` | Kotlin + Jetpack Compose + Room + DataStore | **Canonical.** Builds, runs, has an executable unit-test suite. |
| `archive/flutter_phase1/` | Dart + Flutter + Drift + Riverpod | **Archived.** Prototype only; does not compile from a clean clone and its screens are mostly placeholders. See [`archive/README.md`](archive/README.md). |

This is a deliberate, recorded decision — see
[`docs/plans/2026-12-26-app-hardening.md`](docs/plans/2026-12-26-app-hardening.md).
The product specification lives in
[`docs/spec/tuckshop-books-mvp-spec.md`](docs/spec/tuckshop-books-mvp-spec.md). It
prescribes the Flutter stack; where it disagrees with the shipped Kotlin app, the
Kotlin app wins and that part of the spec is stale (its business rules still
stand).

## Building and testing

Requirements: JDK 17+, Android SDK (compileSdk 37).

```bash
# Unit tests (JVM + Robolectric, no emulator needed)
./gradlew :app:testDebugUnitTest

# Debug APK
./gradlew :app:assembleDebug

# Release APK — requires an upload keystore
KEYSTORE_PATH=/path/to/upload.jks \
STORE_PASSWORD=… KEY_PASSWORD=… \
./gradlew :app:assembleRelease
```

Signing reads `KEYSTORE_PATH`, `STORE_PASSWORD` and `KEY_PASSWORD` from the
environment and falls back to `${rootDir}/my-upload-key.jks`. Never commit a
keystore or `key.properties` — see `.gitignore`.

Secrets are read from `.env` (copy `.env.example`). Nothing in the app requires
a key to run offline.

## Repository layout

```
app/                    The Android app (build this)
archive/flutter_phase1/ Archived Dart prototype — reference only
docs/
  plans/                Implementation plans and their verification records
  spec/                 Product specification (partially stale)
.github/workflows/      CI: unit tests on every push/PR
gradle/, gradlew        Gradle wrapper + version catalog
metadata.json           AI Studio project metadata (kept at root for the platform)
.env.example            Secrets template (no key is required to run offline)
```

## Architecture in one screen

```
app/src/main/java/com/example/
├── data/
│   ├── local/        Room entities, DAO, database (money = integer minor units)
│   ├── model/        enums: CurrencyCode, PaymentMethod, SaleMode, categories
│   ├── prefs/        DataStore preferences + PIN hashing/lockout policy
│   └── repository/   TuckshopRepository (all writes, audit trail), FinancialEngine (pure maths)
├── ui/
│   ├── state/        TuckshopViewModel — one combined StateFlow ("ShopBundle")
│   ├── screens/      Home, Sell, Stock, Debts, Reports, Expenses, Cash, Backup, Settings…
│   ├── navigation/   bottom-tab scaffold
│   └── theme/        Material 3 + typography
└── res/              icons, fonts, backup rules
```

Rules the code depends on:

- **Money is always `Long` minor units.** Never `Double`, never mixed currencies.
- **Every mutation** goes through `TuckshopRepository` inside a Room transaction,
  writes an audit-log row and enqueues a sync-queue row.
- **FinancialEngine is pure** — no Android imports, fully unit-testable. It is the
  only place profit, COGS, debt and reconciliation maths may live.
- **Append-only history**: sales are voided (`REVERSED`), never deleted.

## Tests

| Suite | Covers |
| --- | --- |
| `FinancialEngineTest` | currency isolation, COGS, profit split, overdue FIFO, cash reconciliation, CSV escaping |
| `TuckshopRepositoryTest` | checkout validation, cash change, stock rules, reversal rules, backup preview/restore |
| `AppPreferencesTest` | PIN hashing, lockout escalation, legacy-hash upgrade, disable-requires-PIN |
| `PinAttemptPolicyTest` | lockout arithmetic (pure JVM) |
| `DatabaseSchemaTest` | expected tables exist, foreign keys enforced, money columns are integers |
| `ExampleInstrumentedTest` | package sanity on a device (`./gradlew :app:connectedDebugAndroidTest`) |

CI runs the unit tests on every push and pull request
([`.github/workflows/android-tests.yml`](.github/workflows/android-tests.yml)).

## Known gaps (deliberately not hidden)

1. **No migrations yet.** Version 1 is the only schema. `app/schemas/` now has
   the export configured; commit the generated `1.json` baseline on the first
   build and add migrations per `app/schemas/README.md`.
2. **Cloud sync is not implemented.** `sync_queue` rows record *what* changed
   (summary only, no payload) and nothing drains them. Backup + restore is the
   only disaster-recovery path today.
3. **No paging.** The ViewModel loads the full ledger for the active shop and
   aggregates on the UI thread. Fine for a new shop, slow after a year of trading.
4. **The PIN protects against shoulder-surfing, not forensics.** Data is stored
   unencrypted in the app's private storage (SQLCipher is not used), and
   `android:allowBackup="true"` means Android may include the database in cloud
   backup. Decide and document whether that is acceptable per deployment.
5. **Package name is still `com.example`** while `applicationId` is
   `com.aistudio.tuckshopbooks.tzmpkq`. Cosmetic, but rename both before any
   public release.
6. **`archive/flutter_phase1/` is unverified.** Treat it as design reference, not code.
