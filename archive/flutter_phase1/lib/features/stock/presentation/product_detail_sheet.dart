import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:intl/intl.dart';

import '../../../app/theme.dart';
import '../../../core/database/app_database.dart';
import '../../../core/database/database_providers.dart';
import '../../../core/money/money.dart';
import 'product_form_sheet.dart';
import 'stock_movement_sheet.dart';

Future<void> showProductDetailSheet(
  BuildContext context, {
  required String productId,
}) {
  return showModalBottomSheet<void>(
    context: context,
    isScrollControlled: true,
    useSafeArea: true,
    showDragHandle: true,
    builder: (_) => _ProductDetailSheet(productId: productId),
  );
}

class _ProductDetailSheet extends ConsumerWidget {
  const _ProductDetailSheet({required this.productId});

  final String productId;

  Future<void> _confirmToggleActive(
    BuildContext context,
    WidgetRef ref,
    Product product,
  ) async {
    final deactivating = product.isActive;
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: Text(deactivating ? 'Deactivate Product?' : 'Restore Product?'),
        content: Text(
          deactivating
              ? '${product.name} will be hidden from active lists, but all stock movement history and past sales will remain preserved.'
              : '${product.name} will return to active stock lists.',
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(ctx, false),
            child: const Text('Cancel'),
          ),
          FilledButton(
            style: deactivating
                ? FilledButton.styleFrom(backgroundColor: AppTheme.dangerRed)
                : null,
            onPressed: () => Navigator.pop(ctx, true),
            child: Text(deactivating ? 'Deactivate' : 'Restore'),
          ),
        ],
      ),
    );
    if (confirmed == true) {
      await ref.read(productDaoProvider).toggleArchiveProduct(product);
    }
  }

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final productAsync = ref.watch(productByIdProvider(productId));
    final movementsAsync = ref.watch(productMovementsProvider(productId));
    final dateFmt = DateFormat('dd MMM, HH:mm');

    return ConstrainedBox(
      constraints: BoxConstraints(
        maxHeight: MediaQuery.sizeOf(context).height * 0.88,
      ),
      child: productAsync.when(
        loading: () => const Padding(
          padding: EdgeInsets.all(32),
          child: Center(child: CircularProgressIndicator()),
        ),
        error: (err, _) => Padding(
          padding: const EdgeInsets.all(24),
          child: Text('Error loading product: $err'),
        ),
        data: (product) {
          if (product == null) {
            return const Padding(
              padding: EdgeInsets.all(24),
              child: Text('Product not found.'),
            );
          }

          final currency = CurrencyCode.fromCode(product.currency);
          final profit = product.sellingPrice - product.costPrice;
          final marginPct = product.sellingPrice > 0
              ? ((profit * 100) / product.sellingPrice).toStringAsFixed(0)
              : '0';
          final stockCostValue =
              product.quantity > 0 ? product.quantity * product.costPrice : 0;
          final isLow =
              product.isActive && product.quantity <= product.lowStockLevel;
          final isOut = product.isActive && product.quantity <= 0;

          return ListView(
            padding: const EdgeInsets.fromLTRB(20, 0, 20, 28),
            children: [
              Row(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          product.name,
                          style: Theme.of(context)
                              .textTheme
                              .headlineSmall
                              ?.copyWith(fontWeight: FontWeight.w800),
                        ),
                        const SizedBox(height: 6),
                        Wrap(
                          spacing: 8,
                          runSpacing: 6,
                          children: [
                            _PillTag(
                              label: currency.code,
                              bg: currency == CurrencyCode.usd
                                  ? AppTheme.emeraldContainer
                                  : AppTheme.zigTint,
                              fg: currency == CurrencyCode.usd
                                  ? AppTheme.primaryEmerald
                                  : AppTheme.zigAmberText,
                            ),
                            _PillTag(
                              label: product.category,
                              bg: Theme.of(context)
                                  .colorScheme
                                  .surfaceContainerHighest,
                              fg: Theme.of(context).colorScheme.onSurfaceVariant,
                            ),
                            _PillTag(
                              label: ProductUnit.labelFor(product.unit),
                              bg: Theme.of(context)
                                  .colorScheme
                                  .surfaceContainerHighest,
                              fg: Theme.of(context).colorScheme.onSurfaceVariant,
                            ),
                            if (!product.isActive)
                              const _PillTag(
                                label: 'Inactive',
                                bg: Color(0xFFFEE2E2),
                                fg: AppTheme.dangerRed,
                              )
                            else if (isOut)
                              const _PillTag(
                                label: 'Out of stock',
                                bg: Color(0xFFFEE2E2),
                                fg: AppTheme.dangerRed,
                              )
                            else if (isLow)
                              const _PillTag(
                                label: 'Low stock',
                                bg: AppTheme.zigTint,
                                fg: AppTheme.zigAmberText,
                              ),
                          ],
                        ),
                      ],
                    ),
                  ),
                ],
              ),
              const SizedBox(height: 16),
              Row(
                children: [
                  Expanded(
                    child: _StatTile(
                      label: 'On Hand',
                      value: '${product.quantity} ${product.unit}',
                      accent: isOut
                          ? AppTheme.dangerRed
                          : (isLow ? AppTheme.warningAmber : AppTheme.positiveGreen),
                    ),
                  ),
                  const SizedBox(width: 10),
                  Expanded(
                    child: _StatTile(
                      label: 'Low Alert At',
                      value: '${product.lowStockLevel} ${product.unit}',
                    ),
                  ),
                ],
              ),
              const SizedBox(height: 10),
              Row(
                children: [
                  Expanded(
                    child: _StatTile(
                      label: 'Buying Price',
                      value: MoneyUtils.format(product.costPrice, currency),
                    ),
                  ),
                  const SizedBox(width: 10),
                  Expanded(
                    child: _StatTile(
                      label: 'Selling Price',
                      value: MoneyUtils.format(product.sellingPrice, currency),
                    ),
                  ),
                ],
              ),
              const SizedBox(height: 10),
              Row(
                children: [
                  Expanded(
                    child: _StatTile(
                      label: 'Unit Profit',
                      value:
                          '${MoneyUtils.format(profit, currency, showPlus: true)} ($marginPct%)',
                      accent: profit >= 0
                          ? AppTheme.positiveGreen
                          : AppTheme.dangerRed,
                    ),
                  ),
                  const SizedBox(width: 10),
                  Expanded(
                    child: _StatTile(
                      label: 'Stock Cost Value',
                      value: MoneyUtils.format(stockCostValue, currency),
                    ),
                  ),
                ],
              ),
              const SizedBox(height: 18),
              Wrap(
                spacing: 8,
                runSpacing: 8,
                children: [
                  FilledButton.icon(
                    onPressed: () => showStockMovementSheet(
                      context,
                      product: product,
                      initialMode: StockActionMode.addition,
                    ),
                    icon: const Icon(Icons.add_box_outlined),
                    label: const Text('Add Stock'),
                  ),
                  OutlinedButton.icon(
                    onPressed: () => showStockMovementSheet(
                      context,
                      product: product,
                      initialMode: StockActionMode.reduction,
                    ),
                    icon: const Icon(Icons.indeterminate_check_box_outlined),
                    label: const Text('Reduce'),
                  ),
                  OutlinedButton.icon(
                    onPressed: () => showStockMovementSheet(
                      context,
                      product: product,
                      initialMode: StockActionMode.wastage,
                    ),
                    icon: const Icon(Icons.delete_sweep_outlined),
                    label: const Text('Wastage'),
                  ),
                  OutlinedButton.icon(
                    onPressed: () => showProductFormSheet(
                      context,
                      shopId: product.shopId,
                      existing: product,
                    ),
                    icon: const Icon(Icons.edit_outlined),
                    label: const Text('Edit'),
                  ),
                  OutlinedButton.icon(
                    onPressed: () => _confirmToggleActive(context, ref, product),
                    icon: Icon(
                      product.isActive
                          ? Icons.archive_outlined
                          : Icons.unarchive_outlined,
                    ),
                    label: Text(product.isActive ? 'Deactivate' : 'Restore'),
                  ),
                ],
              ),
              const SizedBox(height: 22),
              Text(
                'Stock Movement History',
                style: Theme.of(context)
                    .textTheme
                    .titleMedium
                    ?.copyWith(fontWeight: FontWeight.w700),
              ),
              const SizedBox(height: 10),
              movementsAsync.when(
                loading: () => const Center(child: CircularProgressIndicator()),
                error: (err, _) => Text('Error loading movements: $err'),
                data: (movements) {
                  if (movements.isEmpty) {
                    return const Card(
                      child: Padding(
                        padding: EdgeInsets.all(16),
                        child: Text('No stock movements recorded yet.'),
                      ),
                    );
                  }
                  final ledgerSum = movements.fold<int>(
                    0,
                    (sum, m) => sum + m.quantityChange,
                  );
                  return Column(
                    crossAxisAlignment: CrossAxisAlignment.stretch,
                    children: [
                      Text(
                        'Calculated ledger balance: $ledgerSum ${product.unit}'
                        '${ledgerSum == product.quantity ? ' (matches on-hand)' : ' (check variance)'}',
                        style: Theme.of(context).textTheme.bodySmall?.copyWith(
                              color: ledgerSum == product.quantity
                                  ? AppTheme.positiveGreen
                                  : AppTheme.dangerRed,
                              fontWeight: FontWeight.w600,
                            ),
                      ),
                      const SizedBox(height: 8),
                      ...movements.map((m) {
                        final type = StockMovementType.fromCode(m.movementType);
                        final isPositive = m.quantityChange > 0;
                        return Padding(
                          padding: const EdgeInsets.only(bottom: 8),
                          child: Card(
                            child: ListTile(
                              leading: CircleAvatar(
                                backgroundColor: (isPositive
                                        ? AppTheme.emeraldContainer
                                        : AppTheme.dangerRed
                                            .withValues(alpha: 0.12)),
                                child: Icon(
                                  isPositive
                                      ? Icons.arrow_downward
                                      : Icons.arrow_upward,
                                  color: isPositive
                                      ? AppTheme.positiveGreen
                                      : AppTheme.dangerRed,
                                  size: 18,
                                ),
                              ),
                              title: Text(
                                type.label,
                                style: const TextStyle(
                                  fontWeight: FontWeight.w600,
                                ),
                              ),
                              subtitle: Text(() {
                                final local = m.createdAt.toLocal();
                                final hours = local.timeZoneOffset.inHours;
                                final sign = hours >= 0 ? '+' : '';
                                return '${m.reason}\n${dateFmt.format(local)} (UTC$sign$hours)';
                              }()),
                              isThreeLine: true,
                              trailing: Text(
                                '${isPositive ? '+' : ''}${m.quantityChange}',
                                style: TextStyle(
                                  fontSize: 16,
                                  fontWeight: FontWeight.w800,
                                  color: isPositive
                                      ? AppTheme.positiveGreen
                                      : AppTheme.dangerRed,
                                ),
                              ),
                            ),
                          ),
                        );
                      }),
                    ],
                  );
                },
              ),
            ],
          );
        },
      ),
    );
  }
}

class _PillTag extends StatelessWidget {
  const _PillTag({required this.label, required this.bg, required this.fg});

  final String label;
  final Color bg;
  final Color fg;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
      decoration: BoxDecoration(
        color: bg,
        borderRadius: BorderRadius.circular(999),
      ),
      child: Text(
        label,
        style: TextStyle(
          color: fg,
          fontSize: 12,
          fontWeight: FontWeight.w700,
        ),
      ),
    );
  }
}

class _StatTile extends StatelessWidget {
  const _StatTile({required this.label, required this.value, this.accent});

  final String label;
  final String value;
  final Color? accent;

  @override
  Widget build(BuildContext context) {
    return Card(
      child: Padding(
        padding: const EdgeInsets.all(12),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(label, style: Theme.of(context).textTheme.labelSmall),
            const SizedBox(height: 4),
            Text(
              value,
              style: Theme.of(context).textTheme.titleMedium?.copyWith(
                    fontWeight: FontWeight.w700,
                    color: accent,
                  ),
            ),
          ],
        ),
      ),
    );
  }
}
