# Tuckshop Books 2.0 Rewrite — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: use `superpowers:executing-plans` (or
> `superpowers:subagent-driven-development`) to implement this plan task by task.
> Steps use checkbox (`- [ ]`) syntax for tracking. A task is done only when its box
> is ticked **and** the CI run for its commit is green — this repo cannot compile
> locally.

**Goal:** replace `app/` with a rewritten 2.0 that reaches parity with 1.1.0, on a new
package (`zw.tuckshopbooks`), a `Money` value type, per-screen state holders, and a
design system of its own.

**Design:** [`../designs/2026-12-27-app-rewrite-v2.md`](../designs/2026-12-27-app-rewrite-v2.md)
(approved 2026-12-27).

**Specs that outrank this plan:** [`docs/money-rules.md`](../../money-rules.md),
[`docs/data-model.md`](../../data-model.md), [`docs/architecture.md`](../../architecture.md).

**Hard rules:** never commit to `main`; no production code without a failing test
first; no completion claim without a fresh CI run; `money/` imports no Android.

## Environment reality

There is no JDK, Android SDK or Gradle in the authoring sandbox. Every verification is
`gh workflow run android-tests.yml` (≈3–4 min) or the automatic push run. Failures are
read through check-run **annotations**, never logs — the log blob store is unreachable
here. Practical consequences:

- Keep each commit small enough that a compile error is obvious from ~6 lines of
  annotation.
- Prefer mechanical changes (package moves, file splits) in their own commits, so a red
  run has one plausible cause.
- Never claim a screen "looks right". Only behaviour is verified, by tests.

## File structure (target)

```
app/src/main/java/zw/tuckshopbooks/
  TuckshopApp.kt              Application, container wiring
  MainActivity.kt             single activity, sets content
  money/                      Money.kt, CurrencyCode.kt, MoneyMath.kt, LedgerEngine.kt
  data/                       entities/, dao/, db/, repository/, backup/, prefs/
  designsystem/               Tokens.kt, Type.kt, components/*.kt
  feature/home|sell|stock|stockcount|debts|ledger|expenses|cash|reports|
          history|backup|settings|setup|lock/   Screen.kt + State.kt (+ Holder.kt)
  app/                        TuckshopNavHost.kt, Routes.kt, LockGate.kt, Container.kt
app/src/test/java/zw/tuckshopbooks/
  money/*, data/*, feature/*, architecture/*
```

## Phase 0 — scaffold

### Task 0.1 — package move `com.example` → `zw.tuckshopbooks` — **done**

- [x] `git mv app/src/main/java/com/example app/src/main/java/zw/tuckshopbooks` (mkdir parents)
- [x] rewrite `package`/`import com.example` → `zw.tuckshopbooks` in every `.kt` (main, test, androidTest)
- [x] `namespace = "zw.tuckshopbooks"` in `app/build.gradle.kts`; **leave `applicationId` alone** so 1.1.0 installs can upgrade in place
- [x] update README "repository layout" and `docs/plans/2026-12-26-app-hardening.md` references
- [x] CI green on `b255532` (run 52099648356), 34 tests, nothing but paths changed
- [x] commit `refactor: move to zw.tuckshopbooks`

### Task 0.2 — architecture tests (the boundary is only real if CI enforces it)

- [x] detector tested with fixtures: `SourceRulesTest` (forbidden import found, other
      packages ignored, `androidx` not mistaken for `android`, line limit enforced)
- [x] live rules: `ArchitectureRulesTest` — money/ imports no `android.*`/`androidx.*`,
      designsystem/ imports no `data`, feature/ imports no DAOs or Room, no file over 400
      lines except the twelve 1.1.0 files in `legacyOversizedFiles`
- [x] the legacy list cannot rot: a listed file that disappears fails the build until the
      entry is removed
- [x] CI green on `6120ade` (run 52100445230) — 40 tests
- Deviation from the plan, stated out loud: the red-first version would have left CI red
  for the whole rewrite. The detector is TDD'd against fixtures; the tree rules apply to
  new packages only and fail on any new violation immediately.

### Task 0.3 — design tokens — **mostly done, typography deferred**

- [x] red first: `TokensTest` written against placeholder values, CI run 52107339748
      failed on assertion mismatches (not a compile error), then green on 52107553396
- [x] `designsystem/Tokens.kt`: palette (storefront green `0xFF0F5132`, terracotta
      `0xFFB4532A`, maize `0xFFF4B942`, ink `0xFF141A17`, paper `0xFFFAF7F0`, ledger red
      `0xFFA3232B`), dark neutrals `0xFF0E1512`/`0xFF16211C`, spacing `4/8/16/24`, radii
      `12/20`, touch target `56.dp`
- [x] red first: `SchemeTest` (light = paper/ink + green actions; dark = maize primary,
      lifted surfaces), CI run 52107794997 failed with `AssertionError`, then green on
      52108014002 with `designsystem/Schemes.kt`
- [x] design doc updated with the dark neutral values it had left open
- [ ] **deferred to Phase 3:** `Type.kt` (the three bundled fonts, tabular money style)
      and the `TuckshopTheme` composable. `FontFamily(Font(R.font.…))` needs Android
      resources, so it is tested beside the components that use it, not here.

### Task 0.4 — shell

- [ ] `Routes.kt` + `TuckshopNavHost.kt` with the five tabs (Home · Sell · Stock · Debts · More) and routes for every screen in the parity list
- [ ] each `feature/<x>/<X>Screen.kt` starts as a typed placeholder taking `(state, actions)`
- [ ] Robolectric Compose test: shell renders five tabs with the same labels as 1.1.0
- [ ] old `ui/` still used by `MainActivity` until Phase 4, so the app keeps working
- [ ] commit `feat(app): new shell beside the old one`

## Phase 1 — money core

### Task 1.1 — `Money` — **done**

- [x] `MoneyTest` written first: formatting identical to 1.1.0 (`US$10.50`, `ZiG 100.00`,
      `-US$2.25`, `US$1,234,567.89`), parsing of `12.5` / `$12.50` / `1,250` / `ZiG 10`,
      half-up rounding, garbage and negatives rejected, arithmetic, ordering
- [x] first red run (52109408144) failed to **compile** — unresolved `isZero`,
      `isNegative`, `unaryMinus`, `compareTo` — which proves nothing about behaviour, so
      the placeholder was given the full API returning wrong answers
- [x] second red run (52109589037) failed on `AssertionError`s — the right reason
- [x] green (52109853649, `5027d69`): `money/Money.kt` + `money/CurrencyCode.kt`
- [x] my own expectation was wrong and is corrected in the green commit: `1.005` rounds to
      **101** cents, not 100
- [x] decided (stated in the code) to use a `data class`, not a `value class`: Kotlin inline
      classes hold one property, `Money` needs the amount and the currency

### Task 1.2 — engine port — **done (all groups)**

- [x] **Checkout maths** (§3): red 52113157583 → green 52113388305 (`d78d24b`,
      `money/SaleMath.kt`) — change on an over-tender, split cash/mobile, credit
      remainder, discount bounds, ZiG line refused in a USD basket
- [x] **Stock-count estimates** (§4): red 52113678558 → green 52113911095 (`cbd292f`,
      `money/StockCountMath.kt`) — clamped at zero, per-currency totals
- [x] **Profit and COGS** (§5): same runs, `money/ProfitMath.kt` — snapshotted cost,
      stock purchases reported but not deducted, estimated sales shown separately
- [x] **Debt and FIFO overdue** (§6): red 52114709800 → green 52114982844 (`79ac5ea`,
      `money/CreditMath.kt`) — repayments pooled and spent oldest-first, 14-day boundary
      tested on both sides, cross-currency ledger refused
- [x] **Cash reconciliation** (§7): same runs, `money/TillMath.kt` — expected closing,
      signed variance, per-till currency guard
- [x] **Reversal stock rules** (§8): same runs, `money/ReversalMath.kt` — individual gives
      units back, estimated deliberately changes nothing (the 1.1.0 phantom-stock bug)
- [ ] delete `data/repository/FinancialEngine.kt` once the repository no longer calls it
      (Phase 2), and remove its entry from `legacyOversizedFiles`

**Phase 1 complete.** `money/` is 8 files, 49 tests, zero Android imports (the import rule
is enforced, not observed). 1.1.0's `FinancialEngineTest` (8 cases) is superseded by
`MoneyTest` (12), `SaleMathTest` (9), `ProfitMathTest` (8), `StockCountMathTest` (5),
`CreditMathTest` (8), `TillMathTest` (5) and `ReversalMathTest` (4).

## Phase 2 — data layer

### Task 2.1 — schema — **done**

- [x] entities congruent to `docs/data-model.md` in `data/db/entity/` (four files, none over
      ~105 lines), money flat as `Long` + currency code — `Money` begins at the repository
      boundary, because Room cannot persist a two-field type in one column
- [x] `LedgerDatabase`, file `tuckshop_books_v2.db`, version 1, `exportSchema = true`
- [x] `LedgerSchemaTest`: all fifteen tables exist, nothing undocumented is shipped, foreign
      keys enforced on `payments` and `sale_items`, money columns INTEGER, and the
      `sync_queue` payload gap pinned so nobody assumes an outbox exists
- [x] red: registered only `users` first — run 52116235556 → invalid-class fix 52116483716 →
      behavioural red 52116664876's predecessor; green 52116664876 (`8dc6c02`)
- [x] **the JUnit footgun recurred and is now documented in the test itself:** two
      expression-bodied tests ending in `assertThrows` made JUnit reject the whole class
      (`InvalidTestClassError`), exactly the 1.1.0 failure. Fixed with block bodies.
      Follow-up worth adding: an architecture rule that flags expression-bodied `@Test`
      methods containing `assertThrows`, so it cannot happen a third time.

### Task 2.2 — repositories
- [ ] one repository implementation per aggregate (sales, stock, credit, expenses, cash,
      backup, prefs), each writing inside `withTransaction` with an audit row + sync row
- [x] **sales** (`SalesRepository.recordIndividualSale`, `MoneyMapping`) — red came only after
      two compile failures (a `CartLine` redeclaration against 1.1.0, then a wrong import of
      `SaleStatus`); the honest behavioural red is 52119312867, green 52121240242 (`0b04fd0`).
      MoneyMapping refuses unknown currency codes instead of assuming dollars.
- [x] **the JUnit footgun is now a lint rule** — `SourceRules.expressionBodiedTestsWithAssertThrows`
      + `ArchitectureRulesTest` over every test source, with four fixtures. It took four CI runs
      to make the rule correct: `contains assertThrows` was too broad (the last statement decides
      the return type), a trailing newline hid the final statement, and braces inside string
      literals broke the brace counter. All three shapes are fixtures now.
- [x] **stock** (`StockRepository`, `EstimateWriter`) — red 52121636237 → green 52122975909
      (`2f0579c`). Ten cases: movement history, a shelf that cannot go below zero, blank
      reasons falling back to the movement label, a restock during a count moving that count's
      numbers, a count that never invents sales, one `E-####` estimate per currency, unallocated
      credit refused, mobile beyond the total refused, cash change never booked.
      Two of my own test errors surfaced here and were fixed as tests, not as code: I had
      "refused" cash overpayment (which is change) and declared a ZiG cash amount in dollars.
- [x] **credit** (`CreditRepository`) — red 52135336957 → green 52135963852 (`fe10250`).
      One currency per balance, paid-at-the-till subtracted before anything is owed, repayments
      pooled oldest-first, overpayment refused unless the owner overrides (and the override is
      written into the note), fourteen-day overdue edge. One of my fixtures had used a guessed
      customer id instead of the one the database generated; the test now takes the real id.
- [x] **expenses + cash** (`ExpenseRepository`, `CashRepository`) — red 52136275730 → green
      52136897383 (`1cfa075`). Expenses keep their currency and fall back to the category
      label; the till counts only its own currency and account since it opened, mobile money
      never lands in the cash tin, closing records expected/counted/variance and carries the
      count into the next session. Both aggregates landed in one cycle (separate files, both
      placeholders at the red), which is the one departure from "commit per aggregate".
      `require` vs `check` cost a run: a closed till is state, so it is `check`.
- [ ] port `TuckshopRepositoryTest` (12 cases) one aggregate at a time, failing first
- [ ] **remaining:** backup, prefs

### Task 2.3 — backup — **done**
- [x] import `backupVersion: 1` (1.1.0 files) and export `backupVersion: 2` —
      `data/backup/{BackupDocument,BackupRepository}.kt`; red 52149499474 → green
      52150313916 (`0154b87`). The safety copy is a callback: the repository hands the caller
      the live export and the caller (which owns the file system) writes it, which is what
      makes "written before anything is deleted" testable.
- [x] tests: v1 file imports (no `syncQueue` key), corrupt and newer-version files refused
      before the destructive transaction, the safety copy verified to hold the old shop at
      the moment it is taken, restore replacing the whole shop
- [x] one fixture bug of mine: the restore test renamed a shop name that seed() had overridden
- [ ] prefs repository (the 1.1.0 `AppPreferences` still stands in for it)

### Task 2.4 — report periods — **done**
- [x] `PeriodMath` in `money/`: TODAY since shop-local midnight, WEEK −6 days, MONTH −29,
      ALL from the epoch; inclusive of today and of its own edges. Red 52151183751 (after a
      flaky infra rerun) → green 52151696957 (`8ff2a35`).
- [x] a test pins that 00:30 in Harare is not treated as the previous day, which a UTC
      implementation gets wrong; Zimbabwe has no DST, so local midnight is unambiguous.
- [x] CI now caches Robolectric's `android-all` jars — the flaky `MavenArtifactFetcher`
      failure wasted three runs.

## Phase 3 — design system components

Each component: failing Compose test (Robolectric) → implementation → commit.
`MoneyText`, `DualLedgerCard`, `AwningHeader`, `CashTinRing`, `PrimaryButton`,
`SecondaryButton`, `DangerButton`, `FormField`, `AmountField`, `EmptyState`,
`VarianceRow`, `SectionCard`.

- [x] `MoneyText`, `AwningHeader`, `EmptyState` — red 52158409720 → green 52158721464
      (`e317bd3`), nine Compose cases. Compose testing under Robolectric works with no extra
      config: `createComposeRule` + `ui-test-junit4` on `testImplementation` and
      `ui-test-manifest` on `debugImplementation` were already in place.
- [x] `PrimaryButton`, `SecondaryButton`, `DangerButton`, `SectionCard`, `VarianceRow` —
      red 52272126402 → green 52272619133 (`25892a0`). Buttons are ≥56 dp; the danger button is
      the only red one because it is the only action an owner cannot simply undo.
- [x] `FormField`, `AmountField` — red 52273050602 → green 52273849992 (`87bfbdb`), after one
      correction: Material 3 draws a text field's `prefix` only when focused or filled, so an
      empty amount field showed no currency. The currency now lives in the label, and the test
      asserts what the screen actually shows.
- [x] `DualLedgerCard`, `CashTinRing` — red 52277816313 → green 52278233336 (`e33ab5b`).
      **Phase 3 is complete: twelve components, all tested.** The ring's assertions are on the
      sentence it carries for a screen reader ("US$48.00 of US$50.00 expected, short by
      US$2.00"), because decoration is not testable and information is.

## Phase 4 — screens (dependency order)

Per screen: `feature/<x>/<X>State.kt` (+ `Actions`), `<X>Screen.kt`, a Robolectric
Compose test for the state contract, then delete the old screen file. Order: Setup →
Lock → Home → Sell → Stock → StockCount → Debts → Ledger → Expenses → Cash → Reports →
History → Backup → Settings. `MainActivity` switches to `TuckshopNavHost` when Home and
Sell are done; the old `ui/` package is deleted when the last screen moves.

### Phase 4 progress
- [x] **Home** — `feature/home/{HomeState,HomeScreen}.kt`; red 52278534793 → green
      52279342922 (`6c9f15a`). `HomeState` is plain data with two separate currency fields and
      no total, so no USD+ZiG sum can sneak in; the screen is a pure function of it.
      A test caught a real usability bug: the Sell button sat below the fold inside a scrolling
      column and the tap never reached it. It now sits directly under the awning.
- [x] **Sell** — `feature/sell/{SellState,SellScreen}.kt`; red 52280069509 → green
      52280479363 (`4f0122a`). One currency per basket, every total derived, Charge pinned above
      the bottom edge. Test viewport is now a real phone size (411x891 dp): Robolectric's default
      is small enough to fail "displayed" assertions for reasons unrelated to layout.
- [x] **Shell** — `feature/shell/TuckshopShell.kt`; red 52280858325 → green 52281523232
      (`4109300`). Five tabs in 1.1.0's words; content is handed the selected tab, so the shell
      needs no navigation graph. One fixture bug: the fake content echoed the tab labels, so
      "Home" existed twice and the matcher refused the ambiguity.
- [x] **State loaders** — `feature/home/HomeStateLoader.kt`, `feature/sell/SellStateLoader.kt`;
      red 52282326330 → green 52282820983 (`9cc612c`), eight cases against a real Room database.
      Home is built from `sales` (Harare-midnight period), `products` (low stock, lowest first),
      the credit book (per currency) and the open cash session (uncounted, never a fake zero).
      Sell offers active products at the live price and keeps a half-built basket across reloads.
- [x] **Setup** — `feature/setup/{SetupState,SetupScreen}.kt`; red 52284775112 → green
      52285580360 (`9c22a3a`). Owner, shop, optional phone, opening currency, PIN twice, with
      the mismatch message shown only once the first PIN is complete. One test guessed a label
      ("PIN") the screen never shows; fixed as a test.
- [x] **Lock** — `feature/lock/{LockState,LockScreen}.kt`; red 52288185233 → green
      52288634305 (`6f9bdcd`). Masked digit-only PIN field, Unlock waiting for four digits,
      lockout after five failed tries saying so instead of accepting a dead tap. `LockState`
      holds no PIN: verification belongs against the PBKDF2 hash, which is still to be written.
- [x] **PIN hashing + verification** — `data/security/PinHasher`; red 52289254288 → green
      52289649878. PBKDF2-SHA256 at 120,000 iterations with a fresh 16-byte salt per record,
      stored as `pbkdf2-sha256$iterations$salt$hash` so the count can be raised later without
      invalidating PINs already stored. Verification is constant-time; a record that does not
      parse fails closed instead of throwing in a login path.
- [x] **Shell wiring** — `feature/nav/TuckshopNavHost`; red 52290042232 → green 52290913262.
      Tab state, both loaders and the basket are connected: Home shows what its loader returned,
      switching to Sell loads the shelf, a tap adds to the basket (or raises the line), Charge
      reaches the caller, and an unbuilt tab says so instead of showing a blank. The basket sits
      above the screens so switching tabs cannot discard a half-built sale; switching currency
      clears it, because 2.0 has no exchange rate to re-price a USD line into ZiG.
- [x] **One-time import of a 1.1.0 database** — `data/migration/{LegacyShopImporter,LegacyDatabaseReader}`;
      red 52329371974 (did not compile) → 52329778844 (red for the stated reason) → green
      52330306861 (`95df7a9`). The reader writes the live 1.1.0 database out in 1.1.0's own
      backup format rather than mapping entities table by table, so there is one description of
      what 1.1.0 looked like; the import guard is the 2.0 database itself (a flag could drift),
      because `restore` replaces everything and a second run would wipe a week of 2.0 sales. A
      read or parse failure writes nothing and reports `Failed`, leaving 1.1.0 as the app of
      record.
      Two self-inflicted CI failures, both in the test: Room reads are `suspend` and the
      assertions sat outside `runBlocking`; and the sandbox rewound the tree mid-push, which put
      a 100-commit history behind a commit that re-added every file (recovered by resetting to
      the remote tip and re-committing the two new files).
- [x] **Stock + Debts** — `feature/{stock,debts}`; red 52341983587 → 52342566496 (one test
      failed because the default `onSearchChange` was a no-op) → green 52343058337 (`aeb8279`).
      Stock searches as the owner types and calls out anything at or below five; Debts never
      adds two currencies together and does not say "owing for 0 days" on a debt taken today.
- [x] **Expenses, Cash, Reports, History** — red+green in one commit, 52343606999 → 52344097392
      (`a39b437`). The single failure was a phrase used twice on the Cash screen; the body now
      says "Nobody has counted the tin yet", and the test also asserts no US$0.00 was invented.
- [x] **StockCount, Ledger, Backup, Settings** — screens and tests in one commit, green first
      run 52344705862 (`1c40331`). A count cannot be finished until every line has a number;
      the ledger keeps payments as separate lines rather than netting them.
- [x] **Wiring mechanism** — `TuckshopNavHost` now takes `slots` (a screen per tab) and
      `moreLinks` (label + screen behind More), and `feature/shell/MoreScreen` is the list behind
      the fifth tab; green 52360614391 (`150ea0d`). The shell no longer needs to know what any
      screen requires. Recommitted after the sandbox rewound the tree mid-push.
- [ ] **Bind the real screens to loaders** — the mechanism exists; what is left is
      `ShopLoaders(db, shopId)` (stock and stock count from `LedgerDao.products`, expenses from
      `expenses`, history and reports from `sales`, cash from `cashSessions`, settings from
      `shopById` + `primaryUser`) and a `WiredShop` composable that passes them as `slots` and
      `moreLinks`. Debts still needs a customer loop over `CreditRepository.position`; Backup
      needs a document picker; Ledger needs a customer-selection flow first. — they exist and are tested but the
      shell still shows "coming in this rewrite" for them, because each needs a loader (stock
      and history straight from `LedgerDao`, debts from `CreditRepository.position`, reports
      from `PeriodMath`, cash from `CashRepository`, backup from `BackupRepository`). This is
      the last thing between the branch and a 2.0 that can be used.
- [x] **Upgrade path proven** — `data/backup/LegacyBackupCompatibilityTest`; green on its first
      run (52283484987, `8da6474`), no production change needed. It builds `TuckshopBackupPayload`
      from 1.1.0's own entity classes and serialises it with 1.1.0's Moshi setup, so the
      "1.1.0 files import" claim rests on 1.1.0's serializer rather than on a fixture I wrote.
      Stated plainly because it is a characterisation test, not a red-green cycle.
- [x] **Root gate** — `feature/root/TuckshopRoot`; red 52336090723 → green 52336639105
      (`5bbac93`). Three states in order: no shop → Setup, shop with a PIN → Lock, otherwise the
      books. A shop whose PIN predates the hash opens rather than locking its owner out, because
      an unhashed PIN cannot be verified and being locked out of your own shop is the worse
      failure. A failed save keeps Setup on screen with an error; a successful one opens the shop
      directly rather than asking for the PIN that was chosen seconds earlier. The bootstrap,
      loaders and PIN check are parameters, so the routing is tested without Room or a launcher.
- [ ] **Wiring `MainActivity` — deliberately not done yet.** Setup, Lock, the shell and the
      import now all exist, so the remaining work is the composition root: build the 2.0
      database, run `LegacyShopImporter.importOnce` before the first frame, read the PIN hash
      from preferences rather than the "no PIN set" shortcut, and switch the entry point. Until
      that exists, switching `MainActivity` would show an empty Home to a new owner and strand
      a 1.1.0 owner's books, so 1.1.0 remains the app of record.

## What is left before 2.0 can ship

1. **Composition root in Android terms** — build `LedgerDatabase` (file `tuckshop_books_v2.db`),
   run `LegacyShopImporter.importOnce` before the first frame, store the setup PIN via
   `PinHasher.hash` in preferences, feed `Bootstrap` from those, and switch `MainActivity` to
   `TuckshopRoot`. Nothing else can ship before this exists.
2. **Preferences** — the 1.1.0 `AppPreferences` stands in for now; 2.0 needs its own holder for
   the PIN hash, the imported flag and the active shop id.
3. ~~Ten screens~~ — done, see Phase 4. What is left is wiring them into the shell.
4. **Parity walk, docs, release** — Phase 5 below.

## Phase 5 — parity and release

- [ ] walk the 1.1.0 feature list (README "Features") against 2.0, one line each, and fix or record gaps
- [ ] `docs/money-rules.md`, `docs/data-model.md`, `docs/architecture.md` updated to describe 2.0
- [ ] `CHANGELOG.md` 2.0.0 entry including what was not verified
- [ ] `versionCode 3`, `versionName "2.0.0"`, tag `v2.0.0`, release APK via the workflow
- [ ] delete leftover 1.1.0 code paths, re-run architecture tests, green

## Verification per task

1. Write the test, run it, watch it fail for the stated reason.
2. Implement the minimum.
3. Run the suite; green.
4. Commit; push; watch the CI run; read annotations if red.
5. Tick the box only after step 4 is green.
