# Archive

Code kept for reference only. Nothing here is built, tested, released or
supported.

## `flutter_phase1/`

A Dart/Flutter prototype of the same product (Drift + Riverpod + GoRouter),
written in parallel with the shipping Kotlin app in `app/`. It is archived
because:

- It cannot compile from a clean clone — the generated Drift `*.g.dart` files
  are not committed.
- Most screens are placeholder cards rather than working features.
- Maintaining two implementations of the same money rules (COGS, dual-currency
  ledgers, credit, cash reconciliation) guaranteed divergence.

It still contains useful design work: the Supabase RLS schema
(`flutter_phase1/lib/core/supabase/schema_reference.sql`), the Drift table
dictionary, and `AUDIT_REPORT.md` (history — the numbers in it are stale).

If the project ever returns to Flutter, start a new branch from this tree and
bring the business rules over from `app/.../FinancialEngine.kt` and
`TuckshopRepository.kt`, which are the tested ones. Do not resurrect it beside
the Kotlin app.
