import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';

import '../../../app/router.dart';

class MoreScreen extends StatelessWidget {
  const MoreScreen({super.key});

  @override
  Widget build(BuildContext context) {
    final items = <(String, String, IconData, VoidCallback?)>[
      (
        'Expenses',
        'Planned: Stage 5 (Stock purchases vs operating expenses)',
        Icons.receipt_long_outlined,
        null,
      ),
      (
        'Customers',
        'Planned: Stage 4 (Customer registry & ledgers)',
        Icons.people_outline,
        () => context.go(AppRoutes.debts),
      ),
      (
        'Cash Management',
        'Planned: Stage 6 (Opening & closing reconciliation)',
        Icons.account_balance_wallet_outlined,
        null,
      ),
      (
        'Transaction History',
        'Planned: Stage 3 (Voids & reversals audit log)',
        Icons.history,
        null,
      ),
      (
        'Backup & Synchronisation',
        'Planned: Stage 7 (Supabase sync queue & JSON backup)',
        Icons.sync_outlined,
        null,
      ),
      (
        'Authentication / Shop Setup',
        'Phase 1 route stub',
        Icons.lock_outline,
        () => context.push(AppRoutes.auth),
      ),
    ];

    return Scaffold(
      appBar: AppBar(title: const Text('More')),
      body: ListView.separated(
        padding: const EdgeInsets.all(16),
        itemCount: items.length,
        separatorBuilder: (_, __) => const SizedBox(height: 8),
        itemBuilder: (context, index) {
          final item = items[index];
          return Card(
            child: ListTile(
              leading: Icon(item.$3),
              title: Text(item.$1),
              subtitle: Text(item.$2),
              trailing: item.$4 != null
                  ? const Icon(Icons.chevron_right)
                  : null,
              onTap: item.$4,
            ),
          );
        },
      ),
    );
  }
}
