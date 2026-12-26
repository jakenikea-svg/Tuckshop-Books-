import 'package:flutter/material.dart';

import '../../../core/config/env_config.dart';
import '../../../shared/widgets/phase_placeholder_card.dart';

class AuthPlaceholderScreen extends StatelessWidget {
  const AuthPlaceholderScreen({super.key});

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Sign In / Shop Setup')),
      body: ListView(
        padding: const EdgeInsets.all(16),
        children: [
          PhasePlaceholderCard(
            icon: Icons.verified_user_outlined,
            title: 'Supabase Authentication Hook',
            phaseLabel: EnvConfig.isSupabaseConfigured
                ? 'Configured via --dart-define'
                : 'Not configured yet (offline mode)',
            summary:
                'Sign-in, registration, and the shop setup wizard are implemented in Stage 2. Pass SUPABASE_URL and SUPABASE_ANON_KEY via --dart-define to connect Supabase Auth without embedding secrets.',
          ),
        ],
      ),
    );
  }
}
