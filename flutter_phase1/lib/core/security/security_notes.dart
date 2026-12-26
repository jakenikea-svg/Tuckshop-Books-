/// Security contracts for Tuckshop Books Phase 1.
///
/// Implementation checklist (later phases):
/// 1. Store optional App PIN hashes (salted SHA-256) in FlutterSecureStorage.
/// 2. Never store plain-text passwords or Supabase service_role keys locally.
/// 3. Enforce per-shop Row-Level Security (RLS) on Supabase tables.
/// 4. Record audit_logs entries for voids, reversals, and stock overrides.
class SecurityContracts {
  const SecurityContracts._();
}
