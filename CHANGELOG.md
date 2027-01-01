# Changelog

All notable changes to Tuckshop Books are recorded here. Format loosely follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/); the project uses
`MAJOR.MINOR.PATCH` and `versionCode` in `app/build.gradle.kts`.

## [Unreleased]

The 2.0 rewrite is in progress. The published release remains 1.1.0; this section
tracks the current branch and is updated as features land.

### Added

- `docs/` documentation set: [`README.md`](docs/README.md) (index),
  [`architecture.md`](docs/architecture.md) (layers, write path, threading, storage,
  decisions and their cost), [`money-rules.md`](docs/money-rules.md) (every formula,
  with the reasoning), [`data-model.md`](docs/data-model.md) (tables, relationships,
  invariants).
- [`ROADMAP.md`](ROADMAP.md) — shipped/next/later/not-planned, including the gaps the
  1.1.0 release notes admitted to.
- [`CONTRIBUTING.md`](CONTRIBUTING.md), [`SECURITY.md`](SECURITY.md) (explicit threat
  model, including what the PIN does *not* protect),
  [`CODE_OF_CONDUCT.md`](CODE_OF_CONDUCT.md).
- GitHub issue forms for bugs and feature requests, a pull-request template with a
  "how it was verified" checklist, and `.editorconfig`.
- [`docs/repository-settings.md`](docs/repository-settings.md) — the canonical About
  description, topics, social preview and security switches. Repository metadata cannot
  be written by the release automation (the API returns 403), so the values live in the
  repository ready to paste, together with
  [`docs/assets/social-preview.jpg`](docs/assets/social-preview.jpg) (1280×640, a plain
  crop of the app's own illustration).

- `.github/workflows/release-apk.yml` — builds a debug APK on the CI runner
  (generating the standard public debug keystore, since the real one stays
  git-ignored) and attaches it to the release with a `.sha256` checksum. Runs on
  `release: published` and on demand for an existing tag.

### Changed

- `README.md` rewritten: motivation, feature and screen tables, verified build/test
  commands, repository layout, architecture summary, release procedure, licence
  status. Uses only artwork already bundled in the app; no screenshots exist yet and
  the README says so.
- Corrected the 1.1.0 entry: 21 new tests, 34 in total across five suites (the
  earlier wording said 19).

### Fixed

- Check for existing 2.0 books before reading the legacy database, returning
  `AlreadyImported` even when the old database is closed or unavailable.

## [1.1.0] — 2026-12-26

Security, data-safety and developer-experience hardening of the shipping Android
app. No new bookkeeping features; no database schema change (`version = 1` is
unchanged, so upgrading in place loses nothing).

### Security

- **PIN is now actually resistant to guessing.** Replaced single-round salted
  SHA-256 with PBKDF2 (SHA-256, SHA-1 fallback on API 24–25), 120,000 iterations,
  per-PIN random salt, algorithm and iteration count stamped in storage. PINs set
  by earlier builds keep working and are upgraded transparently on the next
  successful unlock.
- **Lockout after repeated failures.** Four free attempts, then a persisted
  escalation of 30s → 60s → 120s → 240s → 5 minutes. Counters survive a
  force-quit, and the correct PIN is refused while a lockout is running.
- **Disabling the lock requires the current PIN.** Previously a single tap in
  Settings removed it; now anyone holding the unlocked phone must prove they know
  the PIN.
- **Re-lock after backgrounding.** The app locks again after 60 seconds away, with
  a grace window so document pickers and share sheets do not trigger it.

### Fixed

- **Cash change at checkout.** Tender above the sale total is accepted: only the
  amount owed is booked as cash/revenue, the remainder is shown as change. Mobile
  money above the total is still rejected (change cannot be returned through it).
- **Reversing an estimated stock-count sale no longer inflates stock.** Those
  sales set quantity to the physical count, so restoring the estimated quantity
  added phantom units. Stock now stays as counted, with an audit note.
- **Reversing the same sale twice is rejected** instead of silently doing nothing.
- **Backup restore can no longer wipe books by accident.** Choosing a file now
  shows a preview (shop name, export date, sale/customer/product counts) and asks
  for confirmation; a safety copy of the current books is written to app storage
  first, and the restore is cancelled if that copy cannot be written. Backup files
  are validated *before* the destructive transaction opens, and malformed files
  produce one clear message instead of raw parser output.
- **CSV export and backup JSON no longer run on the main thread**, so large
  exports cannot freeze the UI.

### Added

- `PinAttemptPolicy` — pure, unit-tested lockout arithmetic.
- Tests: `PinAttemptPolicyTest`, `AppPreferencesTest`, `DatabaseSchemaTest`, plus
  six cases in `TuckshopRepositoryTest` (change handling, reversal rules, backup
  preview). 21 new tests; 34 in total across five suites.
- `DatabaseSchemaTest` guards the shipped schema: expected tables exist, foreign
  keys are enforced, money columns are integers.
- Room `exportSchema = true` with a KSP `schemaLocation` and `app/schemas/README.md`
  — the migration baseline and the recipe for the first schema change.
- CI workflow running the unit tests on every push and pull request.
- Root `README.md` (canonical app, build/test commands, known gaps) and
  `docs/plans/` with the plan and its verification record.

### Changed

- Repository layout: the parallel Dart prototype moved to
  `archive/flutter_phase1/`, and the product specification to
  `docs/spec/tuckshop-books-mvp-spec.md`.
- `.gitignore` now covers `*.jks`, `*.keystore` and `key.properties` — the release
  keystore default path sits inside this repository.
- Removed the template tests (`ExampleUnitTest`, `ExampleRobolectricTest`).

### Verification

- **Unit tests: green on CI** — `./gradlew :app:testDebugUnitTest`, 34 tests
  (12 of them in `TuckshopRepositoryTest`) across five suites, on the code commit
  `32ab932`; the tagged commit adds this changelog
  and the plan note only, no code. Run: (https://github.com/jakenikea-svg/Tuckshop-Books-/actions/runs/51969371445).
- The first CI run caught a defect the static checks could not: an
  expression-bodied test returned `assertThrows()`'s value instead of `Unit`, so
  JUnit 4 rejected the whole `TuckshopRepositoryTest` class
  (`InvalidTestClassError`) and its 12 tests never ran. Fixed before this tag;
  that class now runs.
- Before CI existed, the authoring environment had no JDK/Android SDK, so
  verification was static: structural checks on all 38 Kotlin files, import and
  symbol resolution, and an independent mirror of the new lockout and change
  arithmetic — which caught a negative-"change" bug on credit sales before commit.

### Known gaps at this release

- **No APK is attached.** Nothing was compiled in the authoring environment; build
  with `./gradlew :app:assembleRelease` (see `README.md` for signing env vars).
- `app/schemas/1.json` still has to be committed from the first successful build.
- Cloud sync remains unimplemented (`sync_queue` rows are written, nothing drains
  them); backup/restore is still the only disaster-recovery path.

## [1.0.0] — 2026-12-24

- Initial MVP: offline-first Room database, dual-currency (USD/ZiG) sales with
  individual and end-of-day stock-count modes, credit ledger with per-customer
  statements, expenses, cash reconciliation, reports with CSV export, manual JSON
  backup/restore, audit log, optional PIN lock.
