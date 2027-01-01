# App Hardening Implementation Plan (2026-12-26)

**Scope ruling:** The shipping target is the native Kotlin/Compose app in `app/`.
The Flutter tree in `archive/flutter_phase1/` is left untouched in this plan (it cannot
compile without generated Drift code and needs its own decision — see
`README.md` § "Two codebases"). Rationale: `app/` is the only tree that builds,
runs and has an executable test suite. Cost if wrong: hardening effort lands on
a codebase that gets archived. Mitigation: every change here is behaviour the
Flutter tree would need too, and the plan file records it.

Source of truth for scope: the review delivered before this plan (P0/P1 items).

## Environment constraint (recorded honestly)

This sandbox has **no JDK, no Gradle, no Kotlin compiler, and no network access
to Maven/Google repositories**. Therefore:

- Tests are written before implementation (TDD order) but **cannot be executed
  here**. No green-suite claim is made anywhere in this plan's output.
- Verification performed here is static only (delimiter balance, symbol
  existence, call-site consistency, arithmetic cross-check) plus the CI
  workflow added in Task 9, which runs `./gradlew :app:testDebugUnitTest` on
  push.

## File structure

| File | Responsibility |
| --- | --- |
| `app/src/main/java/com/example/data/prefs/PinAttemptPolicy.kt` | **new** pure lockout arithmetic (no Android deps) |
| `app/src/main/java/com/example/data/prefs/AppPreferences.kt` | PIN storage: PBKDF2 hashing, legacy migration, attempt/lockout state |
| `app/src/main/java/com/example/ui/state/TuckshopViewModel.kt` | lock-screen state, PIN disable requiring current PIN, suspend CSV/backup inspection |
| `app/src/main/java/com/example/ui/screens/PinLockScreen.kt` | renders lock message from VM instead of local-only error |
| `app/src/main/java/com/example/ui/screens/SettingsScreen.kt` | disabling the PIN requires the current PIN |
| `app/src/main/java/com/example/MainActivity.kt` | wire lock message into `PinLockScreen` |
| `app/src/main/java/com/example/data/repository/TuckshopRepository.kt` | cash change on checkout, estimated-sale reversal rule, backup preview, off-main JSON |
| `app/src/main/java/com/example/ui/screens/SellScreen.kt` | show change due instead of rejecting tender above total |
| `app/src/main/java/com/example/ui/screens/ReportsScreen.kt` | CSV generation moved into a coroutine |
| `app/src/main/java/com/example/ui/screens/BackupSyncScreen.kt` | restore preview + confirmation + pre-restore safety copy |
| `app/src/main/java/com/example/data/local/TuckshopDatabase.kt` | `exportSchema = true` (baseline for migrations) |
| `app/build.gradle.kts` | KSP `room.schemaLocation` so the baseline is emitted |
| `app/src/test/java/com/example/*` | new/extended tests |
| `.github/workflows/android-tests.yml` | **new** CI: unit tests on push/PR |
| `README.md`, `.gitignore`, `app/schemas/README.md` | docs + secret hygiene |

## Tasks

### Task 1 — PIN lockout arithmetic (pure)
- [x] Write failing test `PinAttemptPolicyTest`: ≤4 failures ⇒ no lockout; 5 ⇒ 30s; 6 ⇒ 60s; 7 ⇒ 120s; 8 ⇒ 240s; ≥9 ⇒ capped at 5 min; remaining-millis never negative.
- [x] Implement `PinAttemptPolicy`.
- [x] Run tests (blocked in sandbox — CI).

### Task 2 — PIN storage hardening
- [x] Write failing test `AppPreferencesTest`: correct PIN unlocks; wrong PIN decrements remaining attempts; 5th failure locks out; legacy SHA-256 hash still verifies **and** is upgraded in place; disabling requires the current PIN.
- [x] Implement PBKDF2 (`pbkdf2-sha256-v2:<iterations>`, SHA-1 fallback for API 24–25), algorithm/iteration stamping, attempt counters, `attemptPin`, `disablePin(pin)`.
- [x] Keep the `AppPreferences(context)` signature valid (default DataStore arg) so `TuckshopRepositoryTest` still compiles.

### Task 3 — Wire lock UX
- [x] VM: `unlockWithPin` → Unit + `lockMessage` StateFlow; `disablePinWithPin`; remove unauthenticated `disablePin()`.
- [x] `PinLockScreen(shopName, message, onSubmit)`; `MainActivity` collects `lockMessage`.
- [x] `SettingsScreen`: turning the lock off opens a current-PIN dialog.

### Task 4 — Cash change on checkout
- [x] Failing test: tender 500 for a 120 sale ⇒ sale total 120, payments sum 120, stock −1, no credit; mobile above total still rejected.
- [x] Repository: cap applied cash, allow tender above total, keep `SaleEntity` return type.
- [x] SellScreen: "Change to give" banner, block only mobile-above-total.

### Task 5 — Estimated-sale reversal
- [x] Failing test: reversing a stock-count estimate leaves `product.quantity` at the counted closing figure; second reversal throws.
- [x] Repository: skip stock restore for `isEstimate`, no silent no-op.

### Task 6 — Backup restore safety
- [x] Failing test: `inspectBackupJson` reports counts without mutating; unsupported version still rejected.
- [x] Repository: `BackupPreview`, parse before the destructive transaction, JSON work off the main dispatcher.
- [x] Screen: preview dialog → pre-restore safety copy to internal storage → restore.

### Task 7 — Off-main work
- [x] `generateSalesCsv` becomes `suspend` + `Dispatchers.Default`; `ReportsScreen` launches it.
- [x] Backup export/read/write on `Dispatchers.IO`.

### Task 8 — Room schema baseline
- [x] `exportSchema = true`, `ksp { arg("room.schemaLocation", ...) }`, `app/schemas/README.md`.
- [x] Failing test `DatabaseSchemaTest`: all 15 tables exist; `PRAGMA foreign_keys` = 1; FK violation rejected.

### Task 9 — DX
- [x] Root `README.md` (canonical app, build/test, known gaps).
- [x] `.gitignore`: `*.jks`, `*.keystore`, `key.properties`.
- [x] CI workflow running the unit tests.
- [x] Delete template test cruft (`ExampleUnitTest`, `ExampleRobolectricTest`).
- [x] Date-stamp the stale `archive/flutter_phase1/AUDIT_REPORT.md` status.

## Execution record

Two rulings were made while executing (per *executing-plans*: rulings, not stalls):

1. **`reconcileStockCountSession` keeps its strict cash ≤ estimate check.** Only
   `recordIndividualSale` gained change handling. In stock-count mode the owner
   types the *total* money collected for the day, so an amount above the estimate
   means the counts are wrong — there is no "change" concept for an aggregate.
   Cost if wrong: a busy owner still cannot record more cash than the estimate
   and must adjust counts first (visible error, no data loss).
2. **Refusals over silent no-ops.** `reverseSale` now throws for an already
   reversed sale instead of returning quietly, matching the repository's existing
   `require`/`throw` style so the UI can surface a message.

### Verification evidence (and its limits)

This sandbox has **no JDK, Gradle, Android SDK, or Maven access**, so
`./gradlew :app:testDebugUnitTest` could **not** be run. Nothing below claims a
green Kotlin test run. What was actually executed:

| Check | Command | Result |
| --- | --- | --- |
| Kotlin structure (delimiters, literals, smart quotes, tabs, package decl) across all 38 `app/src/**/*.kt` | local checker | 38/38 clean |
| Internal import + symbol resolution; every `dao.*`, `repository.*`, `viewModel.*`, `preferences.*` call resolves; no stale references to removed APIs | local checker | no problems |
| Independent Python mirror of the new lockout + tender/change arithmetic vs the numbers asserted in the Kotlin tests | local script | all expectations match — **this caught a real defect**: `changeDueMinor` was negative for credit sales, fixed with `coerceAtLeast(0)` in the repository |
| Workflow YAML structure | local script | name/on/jobs/steps present, no tabs |

**Outcome:** the first CI run was **red**, and it found what static checking
could not: one of the new tests was expression-bodied and returned
`assertThrows()`'s value instead of `Unit`, so JUnit 4 rejected the whole
`TuckshopRepositoryTest` class (`InvalidTestClassError`) and its 12 tests never
ran. Fixed, and the suite is now green — 34 tests across five suites
(https://github.com/jakenikea-svg/Tuckshop-Books-/actions/runs/51969371445).

Reading the CI failure needed GitHub *annotations* rather than logs, because the
Actions log blob store is unreachable from this environment; the workflow now
emits compiler/test errors as annotations for that reason.

## Deliberately out of scope (recorded, not secrets)

- Package rename away from `com.example` — done in 2.0: `zw.tuckshopbooks`, verified by CI on 38 files.
- `sync_queue` payload column (schema change — lands after the Task 8 baseline exists).
- Pagination/date-bounded ledger queries (larger refactor, needs profiling).
- Anything in `archive/flutter_phase1/` (archived in this release).
