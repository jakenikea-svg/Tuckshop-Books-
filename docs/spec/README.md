# Specification

- `tuckshop-books-mvp-spec.md` — the original product/technical specification
  (MVP 1.0): product definition, dual-currency rules, stock-count formulas,
  data model, roadmap phases.

**Status: partially stale.** The spec prescribes Flutter + Drift; the shipping
app is Kotlin + Compose + Room (see the root `README.md`). The *business* rules
in the spec (integer minor units, strict USD/ZiG separation, estimated stock
count formula, append-only financial history) are still authoritative and are
enforced by `FinancialEngine.kt` and its tests. Where the spec's stack and the
shipped stack disagree, the shipped app wins.
