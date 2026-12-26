import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../app/router.dart';
import '../../../core/config/env_config.dart';
import '../../../core/sync/sync_status.dart';
import '../../../shared/widgets/phase_placeholder_card.dart';

class HomeScreen extends ConsumerWidget {
  const HomeScreen({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final syncStatus = ref.watch(syncStatusProvider);

    return Scaffold(
      appBar: AppBar(
        title: const Text('Tuckshop Books'),
        actions: [
          IconButton(
            tooltip: 'More',
            icon: const Icon(Icons.menu),
            onPressed: () => context.push(AppRoutes.more),
          ),
        ],
      ),
      body: ListView(
        padding: const EdgeInsets.all(16),
        children: [
          Chip(
            avatar: Icon(
              EnvConfig.isSupabaseConfigured
                  ? Icons.cloud_queue
                  : Icons.cloud_off,
              size: 18,
            ),
            label: Text('Status: ${syncStatus.label}'),
          ),
          const SizedBox(height: 12),
          const PhasePlaceholderCard(
            icon: Icons.home_outlined,
            title: 'Home Dashboard',
            phaseLabel: 'Phase 1 Shell Ready • Metrics in Week 6',
            summary:
                'Separate USD and ZiG daily sales, cash receipts, mobile money, credit issued, debt repayments, expenses, gross profit, and net profit will render here once Stages 2–6 are built.',
          ),
          const SizedBox(height: 12),
          const PhasePlaceholderCard(
            icon: Icons.storage_outlined,
            title: 'Database & Sync Foundation',
            phaseLabel: 'Drift SQLite (15 tables) + Supabase Hook',
            summary:
                'Schema version 1 enforces foreign keys, UUID primary keys, integer minor-unit money columns, and shop_id isolation across all shop-owned tables.',
          ),
        ],
      ),
    );
  }
}
