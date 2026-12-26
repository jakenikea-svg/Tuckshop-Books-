# Tuckshop Books — Flutter Phase 1 Foundation

> **Note:** This folder was scaffolded inside a native Android (Kotlin/Compose) AI Studio environment where Flutter and Dart are **not** installed. Run the commands below on a machine with the Flutter SDK installed to generate Drift's `.g.dart` code, run tests, and build the Android APK.

## What Is Included

- **Modular folder structure** matching MVP spec §15 (`lib/app/`, `lib/core/`, `lib/features/`, `lib/shared/`).
- **Drift SQLite database** (`lib/core/database/tables.dart`, `app_database.dart`) with all 15 relational tables, UUID text PKs, integer minor-unit money columns, `CHECK` constraints, indexes, `PRAGMA foreign_keys = ON`, and `MigrationStrategy`. (No `sqflite`.)
- **Supabase integration hook** (`lib/core/config/env_config.dart`, `lib/core/supabase/supabase_config.dart`, `schema_reference.sql`) reading credentials strictly via `--dart-define` (never hardcoded, never exposing `service_role`).
- **Riverpod state management** (`ProviderScope`, `appDatabaseProvider`, `supabaseClientProvider`, `appRouterProvider`, `syncStatusProvider`).
- **GoRouter navigation** with `StatefulShellRoute.indexedStack` for the 5 main tabs (**Home**, **Sell**, **Debts**, **Stock**, **Reports**) plus **More** and **Auth**.
- **Material 3 responsive theme** (`NavigationBar` on phones `< 600dp`, `NavigationRail` on wider screens `>= 600dp`).
- **No mock business data** — all screens honestly show Phase 1 shell cards indicating which roadmap stage implements them.

## How to Run & Build an APK (Local Flutter SDK)

1. Navigate into `flutter_phase1/`:
   ```sh
   cd flutter_phase1
   ```
2. Install packages:
   ```sh
   flutter pub get
   ```
3. Generate Drift database code (`lib/core/database/app_database.g.dart`):
   ```sh
   dart run build_runner build --delete-conflicting-outputs
   ```
4. Analyze and run tests:
   ```sh
   flutter analyze
   flutter test
   ```
5. Run on an Android device or emulator (offline mode — no Supabase keys needed):
   ```sh
   flutter run
   ```
   Or with Supabase configured:
   ```sh
   flutter run \
     --dart-define=SUPABASE_URL=https://YOUR_PROJECT_REF.supabase.co \
     --dart-define=SUPABASE_ANON_KEY=YOUR_PUBLIC_ANON_KEY
   ```
6. Build an Android APK:
   ```sh
   flutter build apk --release \
     --dart-define=SUPABASE_URL=https://YOUR_PROJECT_REF.supabase.co \
     --dart-define=SUPABASE_ANON_KEY=YOUR_PUBLIC_ANON_KEY
   ```
   Output: `build/app/outputs/flutter-apk/app-release.apk`
