# Agent instructions

This file is for AI coding agents (and the humans reviewing their work). Read it
before touching the repository.

## Skills in use

The workflow here follows **[superpowers](https://github.com/obra/superpowers)**
(`obra/superpowers`, MIT, pinned at `522986dabe61efd8bee711a6ffe30df679cf6195`,
release v7.1.0). Read the skill before the kind of work it covers; the ones this
project actually uses are:

| Skill | When it applies here |
| --- | --- |
| `using-superpowers` | first message of any session — check for a skill before answering |
| `brainstorming` | any new feature, redesign or rewrite: approaches → design doc → approval, *before* code |
| `writing-plans` | turning an approved design into an executable plan with verification per step |
| `test-driven-development` | every behaviour change: failing test first, watched to fail for the right reason |
| `systematic-debugging` | any bug — find the root cause before changing a line |
| `executing-plans` | running a plan end to end, keeping a ledger of rulings |
| `requesting-code-review` / `receiving-code-review` | before and after review |
| `verification-before-completion` | before claiming anything is done, fixed or green |
| `finishing-a-development-branch` | at the end of a branch: suite green, clean tree, deliberate cleanup |

Their order is the order of work: brainstorm → design doc → plan → TDD → verify →
finish. Skipping a step is a decision to state out loud, not a shortcut to take
quietly.

## Project rules that override any default

1. **Never commit to `main`.** Work happens on a branch; `main` receives merged,
   CI-verified work only.
2. **No completion claim without fresh command output.** If a test suite, build or
   install was not run, say so in plain words — see the "known gaps" style used in
   `CHANGELOG.md` and the `v1.1.0` release notes.
3. **Tests before code.** A `@Test` method must return `Unit`; an expression body
   ending in `assertThrows(...)` makes JUnit 4 reject the whole class, which is how
   12 tests silently stopped running in 1.1.0's first CI run.
4. **Money rules are load-bearing.** `docs/money-rules.md` is the specification;
   `FinancialEngine` is the only place those formulas may live, and it must stay
   free of Android imports.
5. **USD and ZiG never mix.** No conversion, no summing, no "combined" total.
6. **Append-only history.** Sales are reversed, never edited or deleted; audit logs
   and stock movements are never rewritten.
7. **No invented facts in docs or release notes** — no fake screenshots, metrics,
   version numbers, or "verified" claims.

## Environment limits (know these before planning)

- Run `python3 tools/preflight.py` **before every push**. It catches, in under a second,
  the two mistakes that cost this project five CI runs: an import of a project symbol that
  does not exist, and the same `fun` declared twice inside one class. It cannot catch a
  *missing* import, so read the diff for names a scripted edit may have orphaned.
- The authoring sandbox has **no JDK, no Android SDK, no Gradle cache** and cannot
  reach `dl.google.com`, so nothing can be compiled, tested or installed locally.
  The only real verification available is GitHub Actions
  (`.github/workflows/android-tests.yml`, ~3–4 minutes per run) and the
  `Release APK` workflow.
- Sideloading onto a physical device is therefore untested territory: say so rather
  than implying a device check happened.

## Where things are

| Path | What |
| --- | --- |
| `app/` | the shipping Android app (Kotlin, Compose, Room) |
| `docs/money-rules.md`, `docs/data-model.md`, `docs/architecture.md` | the specification the code must match |
| `docs/plans/` | plans and their verification records |
| `ROADMAP.md`, `CONTRIBUTING.md`, `SECURITY.md` | public-facing process |
| `archive/flutter_phase1/` | archived Dart prototype — reference only, never build it |
