import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:supabase_flutter/supabase_flutter.dart';

import '../config/env_config.dart';

/// Initializes Supabase only when URL and public anon key are provided via
/// `--dart-define`. The app continues to operate fully offline when absent.
Future<bool> initializeSupabaseIfConfigured() async {
  if (!EnvConfig.isSupabaseConfigured) {
    return false;
  }

  await Supabase.initialize(
    url: EnvConfig.supabaseUrl,
    anonKey: EnvConfig.supabaseAnonKey,
    authOptions: const FlutterAuthClientOptions(
      authFlowType: AuthFlowType.pkce,
    ),
  );
  return true;
}

/// Provides the initialized [SupabaseClient], or null in offline-only mode.
final supabaseClientProvider = Provider<SupabaseClient?>((ref) {
  if (!EnvConfig.isSupabaseConfigured) {
    return null;
  }
  return Supabase.instance.client;
});
