<div align="center">

<img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" alt="Tuckshop Books" width="112" />

# Tuckshop Books

**Offline-first bookkeeping for Zimbabwean tuckshops — USD and ZiG, never mixed.**

> **2.0 rewrite in progress.** The published release remains 1.1.0; this branch
> is not at feature parity. See [ROADMAP.md](ROADMAP.md) and [docs/plans/](docs/plans/)
> for status and verification.

[![Android unit tests](https://github.com/jakenikea-svg/Tuckshop-Books-/actions/workflows/android-tests.yml/badge.svg)](https://github.com/jakenikea-svg/Tuckshop-Books-/actions/workflows/android-tests.yml)
[![Latest release](https://img.shields.io/github/v/release/jakenikea-svg/Tuckshop-Books-?label=release)](https://github.com/jakenikea-svg/Tuckshop-Books-/releases)
![Platform](https://img.shields.io/badge/platform-Android%207.0%2B-3ddc84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.4-7f52ff?logo=kotlin&logoColor=white)
![Offline first](https://img.shields.io/badge/offline--first-no%20account%20needed-2ea043)

[Motivation](#motivation) · [Features](#features) · [Screens](#screens) · [Quick start](#quick-start) · [How the money works](#how-the-money-works) · [Architecture](#architecture) · [Testing](#testing) · [Releasing](#releasing) · [Roadmap](ROADMAP.md) · [Contributing](CONTRIBUTING.md) · [Security](SECURITY.md)

</div>

<img src="app/src/main/res/drawable/img_shop_welcome.jpg" alt="Tuckshop illustration used in the app's setup wizard" width="100%" />

<p align="center"><sub>Artwork bundled in the app — the setup wizard asks for opening cash, currency and stock before the first sale.</sub></p>

---

## Motivation

Most small tuckshops in Zimbabwe run on a notebook, a memory and a calculator. That
makes it hard to know what actually sold today, who still owes money, which shelf is
empty, and whether the cash tin matches the books. Tuckshop Books replaces the
notebook without asking the owner to understand accounting, buy a data bundle, or
trust a cloud account with their takings.

Two constraints drive almost every design decision:

1. **Two currencies circulate side by side.** A shop may sell bread in USD and soap
   in ZiG on the same afternoon. Mixing them produces meaningless profit figures, so
   the app keeps strictly separate ledgers and never converts or sums them.
2. **The phone is the only computer.** Everything works with the radio off, and the
   entire book is one file the owner can carry away as a backup.

## Features

| Area | What the app does |
| --- | --- |
| **Selling** | Quick-pick basket, per-item quantity, discounts, split payment across cash and mobile money, **change calculation** when a customer hands over a bigger note, part-cash-part-credit checkout |
| **End-of-day counting** | Switch to *Stock Count* mode, enter what is physically on the shelf, and the app derives estimated sales (opening + restocked − closing − wastage), allocates the takings per currency and records credit against a named customer |
| **Credit book** | Per-customer USD and ZiG balances, running statement, FIFO repayment allocation, 14-day overdue flag, WhatsApp reminder text you review before sending |
| **Stock** | Per-product cost/selling price, low-stock thresholds, restock/damage/expiry/correction movements with a full audit trail, archived products that keep their history |
| **Expenses** | Categorised spending, with stock purchases kept out of operating expenses so profit is not double-counted |
| **Cash control** | Four tills (USD cash, USD mobile, ZiG cash, ZiG mobile): opening balance, expected closing, counted closing, variance, and a fresh session opened automatically |
| **Reports** | Today / 7 days / 30 days / all time, per currency: sales, COGS, gross and net profit, credit issued, debt repaid, expenses, CSV export |
| **Reversals** | Void a sale without deleting it — stock, revenue and reports adjust, history stays |
| **Backup** | One-tap JSON export, restore with a preview and a safety copy taken first |
| **Lock** | Optional 4-digit PIN with hashed storage, escalating lockout and re-lock after backgrounding |

Deliberately **not** in the app: accounts, logins, cloud sync, ads, analytics, and any
network permission at all. The Android manifest declares **no permissions** and the
app makes **no network requests**.

### At a glance

| | |
| --- | --- |
| Latest release | [v1.1.0](https://github.com/jakenikea-svg/Tuckshop-Books-/releases/tag/v1.1.0) — see [CHANGELOG.md](CHANGELOG.md) |
| Platform | Android 7.0+ (`minSdk 24`, `targetSdk 37`) |
| Stack | Kotlin 2.4 · Jetpack Compose (Material 3) · Room · DataStore · Moshi |
| Local database | SQLite via Room, schema version 1, integer minor units |
| Currencies | USD and ZiG, separate ledgers, never summed |
| Timezone | Africa/Harare for all day boundaries and timestamps |
| Storage | On-device only; JSON backup file is the portability story |
| Tests | 34 unit + Robolectric tests across 5 suites, green on CI |
| Licence | **None granted yet** — see [Licence](#licence) |

## Screens

The app is a five-tab shell (Home · Sell · Stock · Debts · More) with deeper screens
pushed on top of it.

| Screen | Purpose |
| --- | --- |
| **Home** | Today's numbers per currency, debt at a glance, stock health, shortcuts to sell/count/expenses/cash |
| **Sell** | Basket, discounts, cash/mobile/credit checkout with change due, quick-add customer |
| **Stock** | Product catalogue, low-stock badges, restock and wastage, archive/restore |
| **Stock Count** | End-of-day counting grid and the reconciliation sheet that turns counts into sales |
| **Debts** | Customers sorted by money owed, per-currency balances, overdue flags |
| **Customer ledger** | One customer's statement with running balance and repayment entry |
| **Reports** | Range and currency filters, profit breakdown, CSV export |
| **Expenses** | Categorised spending entry with optional receipt reference |
| **Cash** | The four tills, expected vs counted, variance history |
| **Transaction history** | All sales, newest first, with reversal |
| **Backup & sync** | JSON export, guarded restore, sync-queue view |
| **Settings** | Shop profile, default currency, PIN lock, database info |
| **Setup wizard** | Owner, shop, opening cash and starter catalogue on first run |
| **PIN lock** | Keypad unlock with attempt feedback and lockout |

Screenshots of the running app are not committed yet — see
[Contributing](CONTRIBUTING.md#if-you-want-to-help) for how to add them.

## Quick start

Requirements: **JDK 17+** and the **Android SDK** (`compileSdk 37`). No API keys, no
backend, no emulator required for tests.

```bash
git clone https://github.com/jakenikea-svg/Tuckshop-Books-.git
cd Tuckshop-Books-

./gradlew :app:testDebugUnitTest     # unit + Robolectric tests (no device needed)
./gradlew :app:assembleDebug         # debug APK  -> app/build/outputs/apk/debug/
./gradlew :app:installDebug          # onto a connected device/emulator
```

Release build (needs an upload keystore; see [Releasing](#releasing)):

```bash
KEYSTORE_PATH=/path/to/upload.jks STORE_PASSWORD=… KEY_PASSWORD=… \
  ./gradlew :app:assembleRelease
```

Run a single test class:

```bash
./gradlew :app:testDebugUnitTest --tests "zw.tuckshopbooks.FinancialEngineTest"
```

Optional `.env` (copy `.env.example`) exists only for the AI Studio wrapper; nothing in
the app requires it.

## Repository layout

```
app/                          The Android app — build this
  src/main/java/zw/tuckshopbooks/
    data/local/               Room entities, DAO, database
    data/model/               Enums: CurrencyCode, PaymentMethod, SaleMode, categories
    data/prefs/               DataStore preferences, PIN hashing + lockout policy
    data/repository/          TuckshopRepository (all writes) · FinancialEngine (pure maths)
    ui/state/                 TuckshopViewModel — one combined state flow
    ui/screens/               One file per screen
    ui/navigation/            Tab scaffold
    ui/theme/                 Material 3, colour and type scale
  schemas/                    Room schema export (migration baseline)
  src/test/                   Unit + Robolectric tests
docs/
  architecture.md             Layers, state flow, threading, decisions
  money-rules.md              Every formula, and why it is what it is
  data-model.md               Tables, columns, invariants
  plans/                      Implementation plans and their verification records
  spec/                       Original product specification (partially stale)
archive/flutter_phase1/       Archived Dart prototype — reference only
.github/                      CI, issue/PR templates
```

## How the money works

Full detail in [`docs/money-rules.md`](docs/money-rules.md); the short version:

- **Money is stored as integer minor units** (`Long` cents / ZiG cents). No `Double`
  ever touches a monetary value; parsing uses `BigDecimal` and rounds half-up.
- **USD and ZiG are separate ledgers.** Every query, aggregate and report takes a
  currency; there is no conversion rate anywhere in the code.
- **Gross profit** = sales − cost of goods sold (from `sale_items.costPriceMinor`,
  so editing a product price never rewrites history).
- **Net profit** = gross profit − operating expenses. Stock purchases are tracked
  separately and are *not* deducted, because their cost already flows through COGS.
- **Debt repayments are receipts, not sales.** They move cash and reduce a balance.
- **Overdue** = FIFO repayment allocation, then 14 days past the oldest unpaid sale.
- **Reversed sales** are excluded from revenue, COGS, credit and cash receipts.

## Architecture

```
Compose UI ── TuckshopViewModel (StateFlow "ShopBundle")
                   │  user actions
                   ▼
            TuckshopRepository  ── one Room transaction per mutation
                   │                + audit log row + sync-queue row
                   ▼
              Room / SQLite        FinancialEngine (pure, no Android imports)
```

- **Single write path.** Nothing writes to the database outside `TuckshopRepository`,
  so the audit trail cannot be bypassed.
- **One state object.** The ViewModel combines DAO flows into `ShopBundle`; screens
  are stateless functions of it.
- **FinancialEngine is pure and unit-tested** — profit, COGS, debt and cash maths
  live in one file that no Android code can sneak into.
- **Append-only history.** Sales are reversed, never deleted; audit logs record who
  did what.

More in [`docs/architecture.md`](docs/architecture.md) and
[`docs/data-model.md`](docs/data-model.md).

## Testing

```bash
./gradlew :app:testDebugUnitTest
```

| Suite | Covers |
| --- | --- |
| `FinancialEngineTest` | currency isolation, COGS, profit split, FIFO overdue, cash reconciliation, CSV escaping |
| `TuckshopRepositoryTest` | checkout validation, cash change, stock rules, reversal rules, backup preview/restore (in-memory Room) |
| `AppPreferencesTest` | PBKDF2 PIN hashing, lockout escalation, legacy-hash upgrade, disable-requires-PIN |
| `PinAttemptPolicyTest` | lockout arithmetic (pure JVM) |
| `DatabaseSchemaTest` | expected tables exist, foreign keys enforced, money columns are integers |

CI ([`.github/workflows/android-tests.yml`](.github/workflows/android-tests.yml)) runs
the suite on every push and pull request and uploads the reports. Tests are written
before the fix or feature they cover — see
[CONTRIBUTING.md](CONTRIBUTING.md#tests-come-first).

## Releasing

1. Land the work on `main` with a green CI run.
2. Bump `versionCode` and `versionName` in [`app/build.gradle.kts`](app/build.gradle.kts).
3. Add a [`CHANGELOG.md`](CHANGELOG.md) entry — including what was *not* verified.
4. Tag and publish:

   ```bash
   git tag -a v1.1.1 -m "Tuckshop Books 1.1.1"
   git push origin v1.1.1
   gh release create v1.1.1 --verify-tag --title "v1.1.1" --notes-file NOTES.md
   ```

   The [`Release APK`](.github/workflows/release-apk.yml) workflow then builds a
   debug APK on the runner and attaches it (plus a `.sha256`) to the release
   automatically. It is a debug build signed with the standard public debug key —
   installable, but not the upload-key-signed build you would ship to Play. For an
   existing release, run the workflow manually:

   ```bash
   gh workflow run release-apk.yml -f tag=v1.1.0
   ```

## Roadmap

Shipped and next up are tracked in [`ROADMAP.md`](ROADMAP.md) — headline gaps today:
cloud sync (the queue is recorded but nothing drains it), paging for very large
ledgers, database encryption, and a signed release build. The current release
already includes a CI-built debug APK.

## Contributing

Bug reports, fixes and translation help are welcome. Start with
[`CONTRIBUTING.md`](CONTRIBUTING.md) (setup, money invariants, test-first rule) and
the [Code of Conduct](CODE_OF_CONDUCT.md). Security issues: please follow
[`SECURITY.md`](SECURITY.md) instead of opening a public issue.

## Licence

**No licence has been granted.** The source is public for reference, but all rights
are reserved — you may not redistribute or ship it without the owner's permission.
If you would like to use it, open an issue and ask; adding a licence is a one-file
change once the owner decides which one.

## Credits

Built with [Jetpack Compose](https://developer.android.com/jetpack/compose),
[Room](https://developer.android.com/training/data-storage/room) and
[DataStore](https://developer.android.com/topic/libraries/architecture/datastore).
Typefaces bundled in the app: Space Grotesk, Plus Jakarta Sans and JetBrains Mono
(see `app/src/main/res/font/`). Product specification in
[`docs/spec/`](docs/spec/), archived Flutter prototype in
[`archive/`](archive/).
