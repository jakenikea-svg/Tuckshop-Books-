import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../app/theme.dart';
import '../../../core/database/app_database.dart';
import '../../../core/database/database_providers.dart';
import '../../../core/money/money.dart';

Future<Product?> showProductFormSheet(
  BuildContext context, {
  required String shopId,
  Product? existing,
}) {
  return showModalBottomSheet<Product>(
    context: context,
    isScrollControlled: true,
    useSafeArea: true,
    showDragHandle: true,
    builder: (_) => _ProductFormSheet(
      shopId: shopId,
      existing: existing,
    ),
  );
}

class _ProductFormSheet extends ConsumerStatefulWidget {
  const _ProductFormSheet({
    required this.shopId,
    this.existing,
  });

  final String shopId;
  final Product? existing;

  @override
  ConsumerState<_ProductFormSheet> createState() => _ProductFormSheetState();
}

class _ProductFormSheetState extends ConsumerState<_ProductFormSheet> {
  final _formKey = GlobalKey<FormState>();
  late final TextEditingController _nameController;
  late final TextEditingController _costController;
  late final TextEditingController _sellController;
  late final TextEditingController _openingController;
  late final TextEditingController _lowStockController;

  late CurrencyCode _currency;
  late String _unitCode;
  String? _selectedCategoryId;
  String? _selectedCategoryName;
  bool _submitting = false;
  String? _error;

  bool get _isEditing => widget.existing != null;

  @override
  void initState() {
    super.initState();
    final p = widget.existing;
    _nameController = TextEditingController(text: p?.name ?? '');
    _costController = TextEditingController(
      text: p != null ? MoneyUtils.toPlainInput(p.costPrice) : '',
    );
    _sellController = TextEditingController(
      text: p != null ? MoneyUtils.toPlainInput(p.sellingPrice) : '',
    );
    _openingController = TextEditingController(text: '0');
    _lowStockController = TextEditingController(
      text: (p?.lowStockLevel ?? 5).toString(),
    );
    _currency = p != null ? CurrencyCode.fromCode(p.currency) : CurrencyCode.usd;
    _unitCode = p?.unit ?? ProductUnit.pieces.code;
    _selectedCategoryId = p?.categoryId;
    _selectedCategoryName = p?.category;
  }

  @override
  void dispose() {
    _nameController.dispose();
    _costController.dispose();
    _sellController.dispose();
    _openingController.dispose();
    _lowStockController.dispose();
    super.dispose();
  }

  Future<void> _promptQuickCategory() async {
    final controller = TextEditingController();
    final name = await showDialog<String>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: const Text('New Category'),
        content: TextField(
          controller: controller,
          autofocus: true,
          textCapitalization: TextCapitalization.words,
          decoration: const InputDecoration(
            labelText: 'Category name',
            hintText: 'e.g. Cooking Oil',
          ),
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(ctx),
            child: const Text('Cancel'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(ctx, controller.text.trim()),
            child: const Text('Create'),
          ),
        ],
      ),
    );
    controller.dispose();
    if (name == null || name.isEmpty) return;

    try {
      final created = await ref.read(productDaoProvider).addCategory(
            shopId: widget.shopId,
            name: name,
          );
      setState(() {
        _selectedCategoryId = created.id;
        _selectedCategoryName = created.name;
        _error = null;
      });
    } catch (e) {
      setState(() => _error = e.toString());
    }
  }

  Future<void> _save() async {
    if (!_formKey.currentState!.validate()) return;

    final costMinor = MoneyUtils.parseToMinor(_costController.text);
    final sellMinor = MoneyUtils.parseToMinor(_sellController.text);
    final lowStock = int.tryParse(_lowStockController.text.trim());
    final openingQty = _isEditing
        ? 0
        : (int.tryParse(_openingController.text.trim()) ?? -1);

    if (costMinor == null || sellMinor == null) {
      setState(() => _error = 'Enter valid non-negative prices.');
      return;
    }
    if (lowStock == null || lowStock < 0) {
      setState(() => _error = 'Enter a valid low-stock threshold.');
      return;
    }
    if (!_isEditing && openingQty < 0) {
      setState(() => _error = 'Opening stock must be zero or positive.');
      return;
    }
    final categoryName = (_selectedCategoryName ?? '').trim();
    if (categoryName.isEmpty) {
      setState(() => _error = 'Select or create a category.');
      return;
    }

    setState(() {
      _submitting = true;
      _error = null;
    });

    try {
      final dao = ref.read(productDaoProvider);
      final saved = _isEditing
          ? await dao.updateProduct(
              existing: widget.existing!,
              name: _nameController.text,
              category: categoryName,
              categoryId: _selectedCategoryId,
              unit: _unitCode,
              currency: _currency,
              costPriceMinor: costMinor,
              sellingPriceMinor: sellMinor,
              lowStockLevel: lowStock,
            )
          : await dao.addProduct(
              shopId: widget.shopId,
              name: _nameController.text,
              category: categoryName,
              categoryId: _selectedCategoryId,
              unit: _unitCode,
              currency: _currency,
              costPriceMinor: costMinor,
              sellingPriceMinor: sellMinor,
              openingQuantity: openingQty,
              lowStockLevel: lowStock,
            );
      if (mounted) Navigator.pop(context, saved);
    } catch (e) {
      setState(() => _error = e.toString().replaceFirst('Bad state: ', ''));
    } finally {
      if (mounted) setState(() => _submitting = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final categoriesAsync = ref.watch(shopCategoriesProvider);
    final viewInsets = MediaQuery.viewInsetsOf(context).bottom;
    final costMinor = MoneyUtils.parseToMinor(_costController.text) ?? 0;
    final sellMinor = MoneyUtils.parseToMinor(_sellController.text) ?? 0;
    final profitMinor = sellMinor - costMinor;
    final marginPct = sellMinor > 0
        ? ((profitMinor * 100) / sellMinor).toStringAsFixed(0)
        : '0';

    final unitItems = ProductUnit.values.toList();
    final hasCurrentUnit = unitItems.any((u) => u.code == _unitCode);

    return SingleChildScrollView(
      padding: EdgeInsets.fromLTRB(20, 0, 20, 24 + viewInsets),
      child: Form(
        key: _formKey,
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          mainAxisSize: MainAxisSize.min,
          children: [
            Text(
              _isEditing ? 'Edit Product' : 'Add Product',
              style: Theme.of(context)
                  .textTheme
                  .titleLarge
                  ?.copyWith(fontWeight: FontWeight.w700),
            ),
            const SizedBox(height: 16),
            TextFormField(
              controller: _nameController,
              textCapitalization: TextCapitalization.words,
              decoration: const InputDecoration(
                labelText: 'Product name',
                hintText: 'e.g. Lobels Bread White',
                prefixIcon: Icon(Icons.inventory_2_outlined),
              ),
              validator: (v) =>
                  (v == null || v.trim().isEmpty) ? 'Enter product name.' : null,
            ),
            const SizedBox(height: 12),
            categoriesAsync.when(
              data: (categories) {
                if (_selectedCategoryId == null &&
                    _selectedCategoryName == null &&
                    categories.isNotEmpty) {
                  _selectedCategoryId = categories.first.id;
                  _selectedCategoryName = categories.first.name;
                }
                final matchedId = categories.any((c) => c.id == _selectedCategoryId)
                    ? _selectedCategoryId
                    : null;

                return Row(
                  children: [
                    Expanded(
                      child: DropdownButtonFormField<String>(
                        value: matchedId,
                        decoration: const InputDecoration(
                          labelText: 'Category',
                          prefixIcon: Icon(Icons.category_outlined),
                        ),
                        items: categories
                            .map(
                              (c) => DropdownMenuItem(
                                value: c.id,
                                child: Text(c.name),
                              ),
                            )
                            .toList(),
                        onChanged: (id) {
                          if (id == null) return;
                          final found = categories.firstWhere((c) => c.id == id);
                          setState(() {
                            _selectedCategoryId = found.id;
                            _selectedCategoryName = found.name;
                          });
                        },
                      ),
                    ),
                    const SizedBox(width: 8),
                    IconButton.filledTonal(
                      tooltip: 'Add category',
                      onPressed: _promptQuickCategory,
                      icon: const Icon(Icons.add),
                    ),
                  ],
                );
              },
              loading: () => const LinearProgressIndicator(),
              error: (_, __) => const Text('Could not load categories.'),
            ),
            const SizedBox(height: 12),
            DropdownButtonFormField<String>(
              value: hasCurrentUnit ? _unitCode : null,
              decoration: const InputDecoration(
                labelText: 'Unit',
                prefixIcon: Icon(Icons.straighten_outlined),
              ),
              items: unitItems
                  .map(
                    (u) => DropdownMenuItem(
                      value: u.code,
                      child: Text('${u.label} (${u.code})'),
                    ),
                  )
                  .toList(),
              onChanged: (v) {
                if (v != null) setState(() => _unitCode = v);
              },
            ),
            const SizedBox(height: 14),
            Text(
              'Currency ledger (USD and ZiG stay separate)',
              style: Theme.of(context).textTheme.labelLarge,
            ),
            const SizedBox(height: 8),
            SegmentedButton<CurrencyCode>(
              segments: const [
                ButtonSegment(
                  value: CurrencyCode.usd,
                  label: Text('USD (US\$)'),
                ),
                ButtonSegment(
                  value: CurrencyCode.zig,
                  label: Text('ZiG'),
                ),
              ],
              selected: {_currency},
              onSelectionChanged: (sel) {
                setState(() => _currency = sel.first);
              },
            ),
            const SizedBox(height: 14),
            Row(
              children: [
                Expanded(
                  child: TextFormField(
                    controller: _costController,
                    keyboardType:
                        const TextInputType.numberWithOptions(decimal: true),
                    onChanged: (_) => setState(() {}),
                    decoration: InputDecoration(
                      labelText: 'Buying price',
                      prefixText: _currency.symbol,
                    ),
                    validator: (v) => MoneyUtils.parseToMinor(v ?? '') == null
                        ? 'Invalid price'
                        : null,
                  ),
                ),
                const SizedBox(width: 12),
                Expanded(
                  child: TextFormField(
                    controller: _sellController,
                    keyboardType:
                        const TextInputType.numberWithOptions(decimal: true),
                    onChanged: (_) => setState(() {}),
                    decoration: InputDecoration(
                      labelText: 'Selling price',
                      prefixText: _currency.symbol,
                    ),
                    validator: (v) => MoneyUtils.parseToMinor(v ?? '') == null
                        ? 'Invalid price'
                        : null,
                  ),
                ),
              ],
            ),
            const SizedBox(height: 10),
            Container(
              padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 10),
              decoration: BoxDecoration(
                color: (profitMinor >= 0
                        ? AppTheme.emeraldContainer
                        : AppTheme.dangerRed.withValues(alpha: 0.12))
                    .withValues(alpha: 0.6),
                borderRadius: BorderRadius.circular(12),
              ),
              child: Row(
                mainAxisAlignment: MainAxisAlignment.spaceBetween,
                children: [
                  Text(
                    'Unit profit (${_currency.code})',
                    style: Theme.of(context).textTheme.bodySmall?.copyWith(
                          fontWeight: FontWeight.w600,
                        ),
                  ),
                  Text(
                    '${MoneyUtils.format(profitMinor, _currency, showPlus: true)}  ($marginPct%)',
                    style: TextStyle(
                      fontWeight: FontWeight.w700,
                      color: profitMinor >= 0
                          ? AppTheme.positiveGreen
                          : AppTheme.dangerRed,
                    ),
                  ),
                ],
              ),
            ),
            const SizedBox(height: 12),
            Row(
              children: [
                if (!_isEditing) ...[
                  Expanded(
                    child: TextFormField(
                      controller: _openingController,
                      keyboardType: TextInputType.number,
                      inputFormatters: [FilteringTextInputFormatter.digitsOnly],
                      decoration: const InputDecoration(
                        labelText: 'Opening stock',
                      ),
                    ),
                  ),
                  const SizedBox(width: 12),
                ],
                Expanded(
                  child: TextFormField(
                    controller: _lowStockController,
                    keyboardType: TextInputType.number,
                    inputFormatters: [FilteringTextInputFormatter.digitsOnly],
                    decoration: const InputDecoration(
                      labelText: 'Low-stock alert at',
                    ),
                  ),
                ),
              ],
            ),
            if (_isEditing) ...[
              const SizedBox(height: 8),
              Text(
                'Current stock: ${widget.existing!.quantity} ${widget.existing!.unit}. To change stock levels, use Add Stock, Reduce Stock, or Wastage so the movement history stays audited.',
                style: Theme.of(context).textTheme.bodySmall,
              ),
            ],
            if (_error != null) ...[
              const SizedBox(height: 10),
              Text(
                _error!,
                style: const TextStyle(color: AppTheme.dangerRed, fontSize: 13),
              ),
            ],
            const SizedBox(height: 18),
            FilledButton.icon(
              onPressed: _submitting ? null : _save,
              icon: _submitting
                  ? const SizedBox(
                      width: 18,
                      height: 18,
                      child: CircularProgressIndicator(
                        strokeWidth: 2,
                        color: Colors.white,
                      ),
                    )
                  : Icon(_isEditing ? Icons.save_outlined : Icons.add),
              label: Text(_isEditing ? 'Save Changes' : 'Save Product'),
            ),
          ],
        ),
      ),
    );
  }
}
