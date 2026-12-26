import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import 'app/app.dart';
import 'core/supabase/supabase_config.dart';
import 'core/sync/sync_status.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();

  // Supabase initializes only when --dart-define credentials are supplied.
  // The app remains fully operational offline using Drift SQLite.
  final supabaseReady = await initializeSupabaseIfConfigured();

  runApp(
    ProviderScope(
      overrides: [
        syncStatusProvider.overrideWith(
          (ref) => supabaseReady ? SyncStatus.pending : SyncStatus.localOnly,
        ),
      ],
      child: const TuckshopBooksApp(),
    ),
  );
}
