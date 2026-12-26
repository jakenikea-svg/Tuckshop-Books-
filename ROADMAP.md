# Roadmap

What is shipped, what is being worked on, and what is deliberately not planned.
Items are ordered by what would help a real tuckshop owner soonest, not by how
interesting they are to build. Nothing here is a promise or a date.

Shipped work is recorded in [`CHANGELOG.md`](CHANGELOG.md); the reasoning behind
current behaviour lives in [`docs/`](docs/README.md).

## Shipped

| Version | Theme | Highlights |
| --- | --- | --- |
| **1.0.0** | Complete offline bookkeeping | Dual-currency selling with discounts and split payment, end-of-day stock count mode, customer credit ledger with FIFO overdue, stock movements, expenses, four-till cash reconciliation, reports with CSV export, sale reversal, JSON backup/restore, PIN lock, setup wizard |
| **1.1.0** | Security and data safety | PBKDF2 PIN with escalating persisted lockout, re-lock after backgrounding, change calculation at checkout, safe reversal of estimated sales, guarded restore (preview + safety copy + validation before the destructive transaction), CSV/JSON work moved off the main thread, Room schema export, CI unit tests |

## Next

Gaps that are small enough to be the next thing a contributor picks up:

1. **A signed release build, not just the debug APK.** The
   [`Release APK`](.github/workflows/release-apk.yml) workflow now builds
   `:app:assembleDebug` on the runner and attaches it to the release, which closes the
   "can I actually install it?" gap for a shop owner. What is still missing is a build
   signed with the upload key (keystore in repository secrets) so the artifact can be
   updated in place and eventually published to Play.
2. **Commit the first `app/schemas/1.json`.** `exportSchema = true` is already on,
   but the JSON only appears on a machine that has run a build. Without it,
   `DatabaseSchemaTest` still passes but the first migration has nothing to be
   verified against. Recipe in [`app/schemas/README.md`](app/schemas/README.md).
3. **Decide on `allowBackup`.** The manifest sets `android:allowBackup="true"`, so
   Android's own cloud backup can copy the unencrypted database off the device. For
   a book that may hold customer debts, either turn it off (and rely on the JSON
   export) or document the trade-off. This is a product decision, not a code
   cleanup.
4. **Screenshots in the README.** The app is finished enough to show. Capture the
   six key screens on a real device and add them under `docs/screenshots/` — see
   [`CONTRIBUTING.md`](CONTRIBUTING.md#if-you-want-to-help).
5. **A licence.** The repository currently grants none; anyone who wants to use or
   fork it has to ask. Picking one is a single file plus a README line.

## Later

Bigger items, each needing a design note before code:

- **Cloud sync that actually drains `sync_queue`.** The queue records *that*
  something changed and a human-readable summary, not the row payload, so sync
  needs a schema change (a payload column or a change-log table), an upload path,
  conflict resolution (last-writer-wins is wrong for money), and a story for shops
  that are offline for a week. Also the first thing in this app that would need the
  `INTERNET` permission — which is currently deliberately absent.
- **Paging for large ledgers.** Aggregates are computed in memory from the loaded
  `ShopBundle`. Fine for a shop's first year of trading; a greengrocer with three
  years of daily sales will want summary tables or SQL aggregates.
- **Database encryption at rest.** SQLCipher (or equivalent) on top of Room, with a
  key derived from the owner's PIN and a documented recovery story — otherwise a
  forgotten PIN means a lost shop.
- **Multi-shop and multi-device owners.** The schema already carries `shopId`
  everywhere; the UI assumes exactly one shop per install.
- **Instrumented UI tests.** `androidTest/` has the dependencies wired but no tests;
  screen flows are currently verified only by the Robolectric-level repository
  tests and manual use.
- **Stock count history and shrinkage reporting.** Counts are recorded; there is no
  screen showing "this product shrinks 6% every month", which is the number an
  owner would act on.
- **Printing / sharing a daily summary as an image**, for owners who do not use
  WhatsApp text.

## Not planned

- **Currency conversion.** USD and ZiG ledgers stay separate on purpose. A rate
  field would silently change historical profit, and there is no authoritative
  rate to hard-code.
- **Accounts, cloud-only storage, subscriptions, ads, analytics.** The pitch is an
  app that works with the radio off and does not want your data.
- **Resurrecting the Flutter prototype.** `archive/flutter_phase1/` is kept for
  reference; new work lands in `app/` (Kotlin + Compose + Room).
- **Editing or deleting completed sales.** Corrections happen through reversal plus
  a new sale, so the audit trail stays intact.

## How to influence this list

Open an issue describing the shop, the task and what the owner does today instead.
Concrete stories ("on Fridays I count 40 lines by hand") move items up faster than
feature votes. Security issues go to [`SECURITY.md`](SECURITY.md) instead of the
public tracker.
