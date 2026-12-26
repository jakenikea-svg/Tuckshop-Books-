# Contributing to Tuckshop Books

Thanks for being here. This is a small, opinionated codebase: one Android module,
one database, one write path. The rules below exist because the code moves money
for people whose whole business is in it.

By taking part you agree to the [Code of Conduct](CODE_OF_CONDUCT.md).

## Quick start

Requirements: **JDK 17+** (CI uses 21) and the **Android SDK** with
`compileSdk 37`. No API keys, no backend, no emulator needed for tests.

```bash
git clone https://github.com/jakenikea-svg/Tuckshop-Books-.git
cd Tuckshop-Books-
./gradlew :app:testDebugUnitTest     # fast, no device required
./gradlew :app:assembleDebug         # APK in app/build/outputs/apk/debug/
```

`local.properties` is git-ignored; Android Studio creates it with
`sdk.dir=/path/to/Android/Sdk`. `KEYSTORE_PATH`, `STORE_PASSWORD` and
`KEY_PASSWORD` are only needed for release builds (see the README).

## Read these first

| Document | Why |
| --- | --- |
| [`docs/money-rules.md`](docs/money-rules.md) | the formulas you must not break |
| [`docs/architecture.md`](docs/architecture.md) | layers, the single write path, threading |
| [`docs/data-model.md`](docs/data-model.md) | tables, invariants, what is append-only |

## Tests come first

Write the failing test before the fix, and watch it fail for the right reason.
This repository was hardened under exactly that rule and the one CI run that
skipped it shipped a defect: an expression-bodied `@Test` that returned
`assertThrows(...)`'s value instead of `Unit`, so JUnit 4 rejected the whole class
and twelve tests silently never ran.

- Unit tests live in `app/src/test/java/com/example/`, JVM-only where possible,
  Robolectric when Room or `Context` is involved.
- `FinancialEngineTest` covers pure maths. If you touch profit, debt, cash or
  change, add a case there first.
- `TuckshopRepositoryTest` covers the write path against an in-memory Room
  database.
- **A `@Test` method must return `Unit`.** Use a block body, never
  `= runBlocking { ... }` when the last expression is not `Unit`.
- Run the suite before opening a pull request: `./gradlew :app:testDebugUnitTest`.
  CI runs the same command on every push and pull request.

## Money rules

Non-negotiable while the code is what it is:

1. **No `Double` or `Float` for money.** `Long` minor units in storage,
   `BigDecimal` when parsing, rounding half-up exactly once.
2. **Never convert or sum USD and ZiG.** A function that needs money takes a
   `CurrencyCode`; if it does not, it is a bug.
3. **One write path.** All database writes go through `TuckshopRepository`, inside
   a transaction, and add an `audit_logs` row plus a `sync_queue` row.
4. **History is append-only.** Reverse a sale; never edit or delete one.
5. **Validate before destroying.** Restores parse and validate the whole payload
   before the destructive transaction opens, and write a safety copy first.
6. **Snapshots beat lookups.** A sale stores the price and cost it was sold at, so
   later edits never rewrite past profit.

If a change needs a new record-breaking rule, add it to `docs/money-rules.md` in the
same pull request as the code.

## Schema changes

`version = 1` ships as-is. The first change needs:

1. a bump of `TuckshopDatabase`'s `version`,
2. a `Migration` with a test that opens the old schema and the new one,
3. the exported `app/schemas/<version>.json` committed (see
   [`app/schemas/README.md`](app/schemas/README.md)),
4. a migration note in `CHANGELOG.md` — owners must know what happens to their books.

## Code style

- Kotlin, 4-space indent, trailing commas, named arguments for anything with more
  than two parameters of the same type.
- Compose: stateless screens that take `ShopBundle` + callbacks; no DAO calls from
  UI code.
- Error messages are written for a shop owner ("Not enough stock: Bread (2 left,
  need 3)"), never for a stack trace reader.
- No new dependency without a reason in the pull request. The app is offline on
  purpose; adding anything that needs `INTERNET` is a design change, not a detail.
- Keep user-facing strings in Kotlin for now; there is no `strings.xml` migration
  yet, and inventing one in a feature pull request makes review harder.

## Commits and branches

- `main` is the shipping branch; `main` must stay green.
- Branch per change: `feat/…`, `fix/…`, `docs/…`, `chore/…`.
- Commit messages: `type(scope): imperative summary` — e.g.
  `fix(checkout): book only the owed amount when cash tendered exceeds the total`.
- Keep refactors separate from behaviour changes. "Organise the tree" and "fix the
  reversal" are two pull requests.

## Pull request checklist

- [ ] Tests written first, and the suite passes locally.
- [ ] `CHANGELOG.md` has an entry under `Unreleased` (or the next version).
- [ ] `docs/money-rules.md` / `docs/data-model.md` updated if a rule or a column changed.
- [ ] No secrets, keystores or `local.properties` in the diff (`.gitignore` covers
      the common ones; check `git status` before pushing).
- [ ] Anything you could **not** verify is stated plainly in the description. "Not
      tested on a device" is acceptable; claiming a build you did not run is not.
- [ ] Screenshots or a short recording for UI changes.

## If you want to help

Good first contributions, in order of usefulness:

1. **Screenshots.** Install the app, run the setup wizard, and capture Home, Sell,
   Stock Count, Debts (customer ledger), Reports and Cash at a phone width. Add them
   as `docs/screenshots/<screen>.png` and reference them from the README. Use real
   data you are happy to publish — not a real customer's name or phone number.
2. **Honest build verification.** Install the APK attached to the latest release
   (built by CI, debug-signed) on a real low-end device and report what breaks —
   Android 24–29 are under-represented, and screen sizes below 5" have never been
   tested.
3. **Translation groundwork.** Extract user-facing strings, add a `Shona` /
   `Ndebele` locale, and keep the numbers formatted with the existing money
   helpers.
4. **Bug reports with numbers.** The shop's currency, the products involved, and
   what the app showed versus what you expected. That is enough to reproduce
   almost anything in `FinancialEngine`.

## Reporting a problem

Security issues: [`SECURITY.md`](SECURITY.md), privately. Everything else: an
issue using the templates in `.github/ISSUE_TEMPLATE/`. Please do not paste a real
backup JSON file into an issue — it contains a shop's full ledger.
