import 'package:flutter/material.dart';

import '../../../shared/widgets/phase_placeholder_card.dart';

class SellScreen extends StatelessWidget {
  const SellScreen({super.key});

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Sell')),
      body: ListView(
        padding: const EdgeInsets.all(16),
        children: const [
          PhasePlaceholderCard(
            icon: Icons.point_of_sale_outlined,
            title: 'Individual Sales & Stock Count',
            phaseLabel: 'Planned: Stages 3 & 5',
            summary:
                'Supports separate USD/ZiG baskets, mixed payments (cash + mobile money), partial credit linked to a customer, and end-of-day stock-count reconciliation without double-counting.',
          ),
        ],
      ),
    );
  }
}
