# Tuckshop Books 2.0 — rewrite design

Status: **awaiting approval.** Written before any code, per the brainstorming
workflow in [`AGENTS.md`](../../AGENTS.md).

## What was decided (and by whom)

| Decision | Choice | Made by |
| --- | --- | --- |
| Where the rewrite lands | replace `app/` in place, on this branch | you |
| Feature scope at the end | full parity with 1.1.0, nothing dropped | you |
| How far the UI changes | new visual identity, same five destinations and task order | you |
| Verification | GitHub Actions only — no JDK/SDK/emulator in the authoring sandbox | the environment |

## Goal

A 2.0.0 that looks and reads like a different app while doing exactly what 1.1.0
does: USD and ZiG ledgers that never mix, selling with change and split payment,
end-of-day stock counts, a credit book with FIFO overdue, expenses, four tills,
reports, JSON backup, PIN lock.

"Different app" means: new package and layering, a `Money` type instead of `Long`
plus loose helpers, one state holder per screen instead of one 681-line ViewModel,
a design system with its own tokens and components instead of ad-hoc Material
defaults, and Compose UI tests that 1.1.0 never had.

## Non-goals

Cloud sync (no server story, and the queue needs a payload column), paging,
database encryption, currency conversion, iOS, ads/analytics. All stay in
[`ROADMAP.md`](../../ROADMAP.md) as future work.

## Shape of the code

One Gradle module (`:app`) — more modules would multiply CI minutes and every
verification here is a CI run. Boundaries are enforced by package layout plus tests
that fail when an import crosses a line.

```
app/src/main/java/zw/tuckshopbooks/
  money/          Money, CurrencyCode, MoneyMath, LedgerEngine      — pure Kotlin, no Android
  data/           entities, DAOs, database, repositories, backup    — Room, no Compose
  designsystem/   tokens (colour, type, shape, space), components   — Compose, no data
  feature/<name>/ one folder per screen: <Name>State, <Name>Actions, <Name>Screen
  app/            MainActivity, navigation shell, container (manual DI), lock gate
```

Rules the tests enforce:

- `money/` imports no `android.*`, no Compose, no Room.
- `designsystem/` imports no `data.*`.
- `feature/*` never touches DAOs directly — only repository interfaces.
- No file over ~400 lines; the 1.1.0 outliers (1,206-line repository, 990-line sell
  screen) are explicitly split in the plan.

## Money: the one thing worth changing structurally

```kotlin
@JvmInline value class Money private constructor(val minor: Long, val currency: CurrencyCode) {
    companion object {
        fun of(minor: Long, currency: CurrencyCode): Money
        fun parse(input: String, currency: CurrencyCode): Money?   // BigDecimal, HALF_UP, once
    }
    operator fun plus(other: Money): Money   // throws on currency mismatch
    operator fun minus(other: Money): Money  // ditto
    operator fun times(quantity: Int): Money
}
```

Adding dollars to ZiG becomes `IllegalArgumentException` at the call site rather
than a number nobody notices. Formatting stays in one place and keeps the 1.1.0
output exactly (`US$10.50`, `ZiG 100.00`, `-US$2.25`).

`docs/money-rules.md` is the specification. Every formula in it gets a test before
the function exists; the 34 existing tests are the seed, not the ceiling.

## Data: congruent schema, JSON as the upgrade path

The table and column design in [`docs/data-model.md`](../../data-model.md) has been
verified against the app and is not the problem. The rewrite keeps it congruent —
same tables, columns, indices, foreign keys — but in new code, and **ships as
database file `tuckshop_books_v2.db`, schema version 1**.

Upgrading from 1.1.0 is therefore: export JSON in 1.1.0 → install 2.0 → import.
That path is unit-testable on the JVM (and is the only upgrade path that *can* be
verified here), so `backupVersion: 1` import stays supported forever, while 2.0
exports `backupVersion: 2`.

Rejected alternative: keep the same file name and rely on Room's identity hash
matching. It probably would, but "probably" plus no device to test on is how books
get lost.

## Design system (proposal — this is the part you might want to change)

Grounded in the artwork already in the APK (the awning in
`img_shop_welcome.jpg` is green and terracotta), not in generic Material defaults.

- **Colour.** Ink `#141A17`, paper `#FAF7F0`, storefront green `#0F5132`, awning
  terracotta `#B4532A`, maize `#F4B942`, ledger red `#A3232B`; dark theme is
  tonal, not inverted (surfaces lift with green-tinted neutrals). Colour carries
  meaning only for currency and money direction — never decoration alone.
  Dark surfaces, decided after the design was first approved: background `#0E1512`,
  surface `#16211C`, text `#FAF7F0`, and **maize `#F4B942` becomes the dark primary**
  because `#0F5132` on a dark surface fails contrast for text and icons.
- **Type.** The three typefaces already bundled: Space Grotesk for headings,
  Plus Jakarta Sans for body, JetBrains Mono (tabular figures) for **every**
  amount. `US$1,240.00` lines up in columns because of that, not because of
  alignment tricks.
- **Layout.** 4/8/16/24 spacing scale, radii 12/20, no drop shadows — separation by
  tonal surface and 1dp hairlines. Minimum 56dp touch targets: this is a phone held
  in one hand at a counter.
- **Signature elements.** (1) The *dual ledger* card: USD and ZiG side by side with
  a hairline between them and no combined total, anywhere, ever. (2) A *cash tin*
  ring for reconciliation — expected vs counted as concentric arcs. (3) An awning
  stripe motif derived from the illustration, used only in the home header and the
  setup wizard.
- **What stays the same:** five tabs (Home · Sell · Stock · Debts · More), the same
  task order inside each, the same words ("Stock Count", "Debts", not "Inventory
  Reconcile"). Someone who used 1.1.0 should not have to relearn where anything is.

## Screens to rebuild (parity checklist)

Home · Sell · Stock · Stock Count · Debts · Customer ledger · Expenses · Cash ·
Reports · Transaction history · Backup & sync · Settings · Setup wizard · PIN lock ·
App shell. Each becomes `feature/<name>/` with its own state holder; each gets at
least one Robolectric Compose test asserting the thing that matters (an amount
formats, a disabled button explains itself, a variance shows its sign).

## Testing

| Layer | How |
| --- | --- |
| `money` | plain JUnit, exhaustive: currency separation, rounding, change, credit split, FIFO overdue, cash variance, CSV escaping |
| `data` | Robolectric + in-memory Room, one test per repository rule (port `TuckshopRepositoryTest`) |
| `feature` | Robolectric + `createComposeRule`: state in, screen out, callbacks captured |
| architecture | import-scan tests (no `android.*` in `money/`, no DAO in `feature/`, no file over 400 lines) |
| schema | tables/columns/FKs asserted, as `DatabaseSchemaTest` does today |

CI runs `:app:testDebugUnitTest` on every push. No device, no emulator, no
screenshot verification — that gap is stated in the release notes, not papered over.

## Phases (each ends green, with its own commits)

0. **Scaffold** — package move, module structure, design tokens, empty shell with
   five tabs, DI container, architecture tests. App compiles, nothing works yet.
1. **Money core** — `Money`, `MoneyMath`, `LedgerEngine`, tests ported from
   `FinancialEngineTest`.
2. **Data layer** — entities, DAOs, schema, repositories, backup import/export v1+v2,
   tests ported from `TuckshopRepositoryTest`.
3. **Design system** — components with Compose tests: money text, dual ledger card,
   primary/secondary/destructive buttons, form fields with inline validation,
   empty states, the cash-tin ring.
4. **Screens, in dependency order** — setup wizard → PIN lock → Home → Sell → Stock →
   Stock Count → Debts/ledger → Expenses → Cash → Reports → History → Backup → Settings.
5. **Parity sweep and release** — walk the 1.1.0 feature list against 2.0, update
   docs, `CHANGELOG` 2.0.0, tag, let the APK workflow build it.

Realistic cost: roughly 10–20 CI cycles and many turns of work, because nothing can
be compiled here. Phase 0 is one CI run; phases 1–4 are several each; failures
surface as annotations, which is slow but honest.

## Risks

| Risk | Mitigation |
| --- | --- |
| The rewrite looks worse than 1.1.0 and nobody notices until a device | Robolectric Compose tests on behaviour; design tokens reviewed as code; you are the first to see it running |
| 12k lines replaced by hand-written Compose that never rendered | keep each screen small, test the state contract, ship incrementally per phase |
| Money regressions during the port | port the tests first, watch them fail against the new code, keep `docs/money-rules.md` as the spec |
| Long red branch | `main` keeps the working 1.1.0 APK; merge at parity, not before |

## Open question for you

None blocking — the four decisions above settle the shape. Say **approved** and I
write the implementation plan (`docs/superpowers/plans/`), then start Phase 0
test-first.
