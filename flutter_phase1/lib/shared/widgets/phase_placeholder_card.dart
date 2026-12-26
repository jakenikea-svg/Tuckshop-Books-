import 'package:flutter/material.dart';

/// Honest Phase 1 foundation placeholder card — clearly states which MVP phase
/// implements the screen's business logic instead of rendering fake data.
class PhasePlaceholderCard extends StatelessWidget {
  const PhasePlaceholderCard({
    required this.icon,
    required this.title,
    required this.phaseLabel,
    required this.summary,
    super.key,
  });

  final IconData icon;
  final String title;
  final String phaseLabel;
  final String summary;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return Card(
      child: Padding(
        padding: const EdgeInsets.all(20),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Row(
              children: [
                CircleAvatar(
                  backgroundColor: theme.colorScheme.primaryContainer,
                  foregroundColor: theme.colorScheme.primary,
                  child: Icon(icon),
                ),
                const SizedBox(width: 12),
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(title, style: theme.textTheme.titleMedium),
                      Text(
                        phaseLabel,
                        style: theme.textTheme.labelSmall?.copyWith(
                          color: theme.colorScheme.secondary,
                          fontWeight: FontWeight.w700,
                        ),
                      ),
                    ],
                  ),
                ),
              ],
            ),
            const SizedBox(height: 12),
            Text(summary, style: theme.textTheme.bodyMedium),
          ],
        ),
      ),
    );
  }
}
