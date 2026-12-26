import 'package:flutter/material.dart';

import '../../../shared/widgets/phase_placeholder_card.dart';

class ReportsScreen extends StatelessWidget {
  const ReportsScreen({super.key});

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Reports')),
      body: ListView(
        padding: const EdgeInsets.all(16),
        children: const [
          PhasePlaceholderCard(
            icon: Icons.bar_chart_outlined,
            title: 'Financial Reports & CSV Export',
            phaseLabel: 'Planned: Stage 6',
            summary:
                'Daily, weekly, and monthly sales, expenses, outstanding debts, stock health, and gross/net profit calculated separately for USD and ZiG.',
          ),
        ],
      ),
    );
  }
}
