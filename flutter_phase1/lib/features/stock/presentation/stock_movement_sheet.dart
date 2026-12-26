import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../app/theme.dart';
import '../../../core/database/app_database.dart';
import '../../../core/database/database_providers.dart';
import '../../../core/money/money.dart';

enum StockActionMode {
  addition('Add Stock', Icons.add_box_outlined),
  reduction('Reduce Stock', Icons.indeterminate_check_box_outlined),
  wastage('Wastage', Icons.delete_sweep_outlined),
  opening('Opening Stock', Icons.flag_outlined);

  const StockActionMode(this.label, this.icon);
  final String label;
  final IconData icon;
}

Future<bool?> showStockMovementSheet(
  BuildContext context, {
  required Product product,
  StockActionMode initialMode = StockActionMode.addition,
}) {
  return showModalBottomSheet<bool>(
    context: context,
    isScrollControlled: true,
    useSafeArea: true,
    showDragHandle: true,
    builder: (_) => _StockMovementSheet(
      product: product,
      initialMode: initialMode,
    ),
  );
}

class _StockMovementSheet extends ConsumerStatefulWidget {
  const _StockMovementSheet({
    required this.product,
    required this.initialMode,
  });

  final Product product;
  final StockActionMode initialMode;

  @override
  ConsumerState<_StockMovementSheet> createState() =>
      _StockMovementSheetState();
}

class _StockMovementSheetState extends ConsumerState<_StockMovementSheet> {
  late StockActionMode _mode = widget.initialMode;
  StockMovementType _wastageType = StockMovementType.damaged;
  final _qtyController = TextEditingController();
  final _reasonController = TextEditingController();
  bool _submitting = false;
  String? _error;

  @override
  void dispose() {
    _qtyController.dispose();
    _reasonController.dispose();
    super.dispose();
  }

  int get _parsedQty => int.tryParse(_qtyController.text.trim()) ?? 0;

  int get _delta {
    final qty = _parsedQty;
    if (qty <= 0) return 0;
    return switch (_mode) {
      StockActionMode.addition || StockActionMode.opening => qty,
      StockActionMode.reduction || StockActionMode.wastage => -qty,
    };
  }

  Future<void> _submit() async {
    final qty = _parsedQty;
    if (qty <= 0) {
      setState(() => _error = 'Enter a whole number greater than zero.');
      return;
    }

    final nextQty = widget.product.quantity + _delta;
    if (nextQty < 0) {
      setState(
        () => _error =
            'Cannot reduce below zero. Available: ${widget.product.quantity} ${widget.product.unit}.',
      );
      return;
    }

    setState(() {
      _submitting = true;
      _error = null;
    });

    try {
      final dao = ref.read(productDaoProvider);
      final reason = _reasonController.text.trim();
      switch (_mode) {
        case StockActionMode.addition:
          await dao.recordStockAddition(
            product: widget.product,
            quantity: qty,
            reason: reason.isEmpty ? 'Stock restock' : reason,
          );
        case StockActionMode.reduction:
          await dao.recordStockReduction(
            product: widget.product,
            quantity: qty,
            reason: reason.isEmpty ? 'Manual stock reduction' : reason,
          );
        case StockActionMode.wastage:
          await dao.recordWastage(
            product: widget.product,
            wastageType: _wastageType,
            quantity: qty,
            reason: reason,
          );
        case StockActionMode.opening:
          await dao.recordStockMovement(
            product: widget.product,
            type: StockMovementType.opening,
            signedQuantityDelta: qty,
            reason: reason.isEmpty ? 'Opening stock adjustment' : reason,
          );
      }
      if (mounted) Navigator.pop(context, true);
    } catch (e) {
      setState(() => _error = e.toString().replaceFirst('Bad state: ', ''));
    } finally {
      if (mounted) setState(() => _submitting = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final viewInsets = MediaQuery.viewInsetsOf(context).bottom;
    final currentQty = widget.product.quantity;
    final projectedQty = currentQty + _delta;
    final isNegative = projectedQty < 0;
    final accentColor = switch (_mode) {
      StockActionMode.addition || StockActionMode.opening =>
        AppTheme.positiveGreen,
      StockActionMode.reduction => AppTheme.warningAmber,
      StockActionMode.wastage => AppTheme.dangerRed,
    };

    return SingleChildScrollView(
      padding: EdgeInsets.fromLTRB(20, 0, 20, 24 + viewInsets),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        mainAxisSize: MainAxisSize.min,
        children: [
          Text(
            widget.product.name,
            style: Theme.of(context)
                .textTheme
                .titleLarge
                ?.copyWith(fontWeight: FontWeight.w700),
          ),
          const SizedBox(height: 4),
          Text(
            'Every change is logged in Stock Movements (never silently overwritten).',
            style: Theme.of(context).textTheme.bodySmall,
          ),
          const SizedBox(height: 16),
          Wrap(
            spacing: 8,
            runSpacing: 8,
            children: StockActionMode.values.map((m) {
              return ChoiceChip(
                selected: _mode == m,
                avatar: Icon(m.icon, size: 18),
                label: Text(m.label),
                onSelected: (_) => setState(() {
                  _mode = m;
                  _error = null;
                }),
              );
            }).toList(),
          ),
          if (_mode == StockActionMode.wastage) ...[
            const SizedBox(height: 14),
            Text(
              'Wastage reason type',
              style: Theme.of(context).textTheme.labelLarge,
            ),
            const SizedBox(height: 8),
            Wrap(
              spacing: 8,
              runSpacing: 8,
              children: StockMovementType.wastageTypes.map((wt) {
                return ChoiceChip(
                  selected: _wastageType == wt,
                  label: Text(wt.label.replaceAll(' Goods', '')),
                  onSelected: (_) => setState(() => _wastageType = wt),
                );
              }).toList(),
            ),
          ],
          const SizedBox(height: 16),
          TextField(
            controller: _qtyController,
            keyboardType: TextInputType.number,
            inputFormatters: [FilteringTextInputFormatter.digitsOnly],
            onChanged: (_) => setState(() => _error = null),
            decoration: InputDecoration(
              labelText: 'Quantity (${widget.product.unit})',
              prefixIcon: const Icon(Icons.numbers),
            ),
          ),
          const SizedBox(height: 12),
          TextField(
            controller: _reasonController,
            textCapitalization: TextCapitalization.sentences,
            decoration: InputDecoration(
              labelText: 'Reason / note',
              hintText: switch (_mode) {
                StockActionMode.addition => 'e.g. Delivery from wholesaler',
                StockActionMode.reduction => 'e.g. Staff consumption / count fix',
                StockActionMode.wastage => 'e.g. Broken bottle in crate',
                StockActionMode.opening => 'e.g. Initial shelf count',
              },
              prefixIcon: const Icon(Icons.notes_outlined),
            ),
          ),
          const SizedBox(height: 16),
          Container(
            padding: const EdgeInsets.all(14),
            decoration: BoxDecoration(
              color: Theme.of(context).colorScheme.surfaceContainerHighest
                  .withValues(alpha: 0.45),
              borderRadius: BorderRadius.circular(14),
              border: Border.all(
                color: isNegative
                    ? AppTheme.dangerRed
                    : accentColor.withValues(alpha: 0.35),
              ),
            ),
            child: Row(
              mainAxisAlignment: MainAxisAlignment.spaceBetween,
              children: [
                Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      'Before',
                      style: Theme.of(context).textTheme.labelSmall,
                    ),
                    Text(
                      '$currentQty ${widget.product.unit}',
                      style: Theme.of(context)
                          .textTheme
                          .titleMedium
                          ?.copyWith(fontWeight: FontWeight.w600),
                    ),
                  ],
                ),
                Icon(Icons.arrow_forward, color: accentColor),
                Column(
                  crossAxisAlignment: CrossAxisAlignment.end,
                  children: [
                    Text(
                      'After',
                      style: Theme.of(context).textTheme.labelSmall,
                    ),
                    Text(
                      '$projectedQty ${widget.product.unit}',
                      style: Theme.of(context).textTheme.titleMedium?.copyWith(
                            fontWeight: FontWeight.w700,
                            color: isNegative ? AppTheme.dangerRed : accentColor,
                          ),
                    ),
                  ],
                ),
              ],
            ),
          ),
          if (_error != null) ...[
            const SizedBox(height: 10),
            Text(
              _error!,
              style: const TextStyle(color: AppTheme.dangerRed, fontSize: 13),
            ),
          ],
          const SizedBox(height: 18),
          FilledButton.icon(
            onPressed: _submitting ? null : _submit,
            style: FilledButton.styleFrom(backgroundColor: accentColor),
            icon: _submitting
                ? const SizedBox(
                    width: 18,
                    height: 18,
                    child: CircularProgressIndicator(
                      strokeWidth: 2,
                      color: Colors.white,
                    ),
                  )
                : Icon(_mode.icon),
            label: Text('Record ${_mode.label}'),
          ),
        ],
      ),
    );
  }
}
