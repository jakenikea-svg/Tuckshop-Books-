## What changed

<!-- One paragraph. Lead with the behaviour that is different for a shop owner. -->

## Why

<!-- The problem, or the issue this closes: Closes #123 -->

## How it was verified

<!-- Be literal. Paste the command and its result, or say what you did not run. -->

- [ ] `./gradlew :app:testDebugUnitTest` — result:
- [ ] Manual check on a device/emulator — screens:
- [ ] Not verified (say what, and why):

## Money and data rules

- [ ] No `Double`/`Float` for money; amounts stay `Long` minor units.
- [ ] USD and ZiG still never convert or sum together.
- [ ] Database writes still go through `TuckshopRepository`, in a transaction, with
      an `audit_logs` row and a `sync_queue` row.
- [ ] History stays append-only (reversals, not edits or deletes).
- [ ] No new permission, network call, or dependency that needs one.

## Docs

- [ ] `CHANGELOG.md` updated.
- [ ] `docs/money-rules.md` / `docs/data-model.md` / `docs/architecture.md` updated
      if a rule, column or seam changed.
- [ ] `app/schemas/<version>.json` committed with a tested `Migration`, if the schema
      changed.
- [ ] Screenshots attached for UI changes.

## Reviewer notes

<!-- Anything you are unsure about, deliberately left out, or want a second pair of
eyes on. Mentioning a known limitation here is better than a surprise later. -->
