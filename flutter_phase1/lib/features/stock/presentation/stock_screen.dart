import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:intl/intl.dart';

import '../../../app/theme.dart';
import '../../../core/database/app_database.dart';
import '../../../core/database/database_providers.dart';
import '../../../core/money/money.dart';
import 'category_manager_sheet.dart';
import 'product_detail_sheet.dart';
import 'product_form_sheet.dart';
import 'shop_setup_card.dart';

class StockScreen extends ConsumerStatefulWidget {
  const StockScreen({super.key});

  @override
  ConsumerState<StockScreen> createState() => _StockScreenState();
}

class _StockScreenState extends ConsumerState<StockScreen> {
  final _searchController = TextEditingController();
  bool _showMovementsTab = false;

  @override
  void dispose() {
    _searchController.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final activeShopAsync = ref.watch(activeShopProvider);

    return Scaffold(
      appBar: AppBar(
        title: const Text(
          'Stock & Products',
          style: TextStyle(fontWeight: FontWeight.w800),
        ),
        actions: [
          if (activeShopAsync.valueOrNull != null)
            IconButton(
              tooltip: 'Manage categories',
              onPressed: () => showCategoryManagerSheet(
                context,
                shopId: activeShopAsync.valueOrNull!.id,
              ),
              icon: const Icon(Icons.category_outlined),
            ),
        ],
      ),
      floatingActionButton: activeShopAsync.valueOrNull != null && !_showMovementsTab
          ? FloatingActionButton.extended(
              onPressed: () => showProductFormSheet(
                context,
                shopId: activeShopAsync.valueOrNull!.id,
              ),
              backgroundColor: AppTheme.primaryEmerald,
              foregroundColor: Colors.white,
              icon: const Icon(Icons.add),
              label: const Text('Add Product'),
            )
          : null,
      body: activeShopAsync.when(
        loading: () => const Center(child: CircularProgressIndicator()),
        error: (err, _) => Center(child: Text('Database error: $err')),
        data: (shop) {
          if (shop == null) {
            return ListView(
              padding: const EdgeInsets.all(16),
              children: const [ShopSetupCard()],
            );
          }

          return Column(
            children: [
              Padding(
                padding: const EdgeInsets.fromLTRB(16, 4, 16, 10),
                child: SegmentedButton<bool>(
                  segments: const [
                    ButtonSegment(
                      value: false,
                      icon: Icon(Icons.inventory_2_outlined),
                      label: Text('Products'),
                    ),
                    ButtonSegment(
                      value: true,
                      icon: Icon(Icons.history),
                      label: Text('Movements'),
                    ),
                  ],
                  selected: {_showMovementsTab},
                  onSelectionChanged: (sel) =>
                      setState(() => _showMovementsTab = sel.first),
                ),
              ),
              Expanded(
                child: _showMovementsTab
                    ? const _MovementsHistoryList()
                    : _ProductsInventoryView(
                        shop: shop,
                        searchController: _searchController,
                      ),
              ),
            ],
          );
        },
      ),
    );
  }
}

class _ProductsInventoryView extends ConsumerWidget {
  const _ProductsInventoryView({
    required this.shop,
    required this.searchController,
  });

  final Shop shop;
  final TextEditingController searchController;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final productsAsync = ref.watch(shopProductsProvider);
    final categoriesAsync = ref.watch(shopCategoriesProvider);
    final lowStockAsync = ref.watch(lowStockProductsProvider);
    final searchQuery = ref.watch(stockSearchQueryProvider).trim().toLowerCase();
    final selectedCategoryId = ref.watch(selectedCategoryFilterProvider);
    final selectedCurrency = ref.watch(selectedStockCurrencyFilterProvider);
    final lowOnly = ref.watch(showLowStockOnlyProvider);
    final showArchived = ref.watch(showArchivedProductsProvider);

    return productsAsync.when(
      loading: () => const Center(child: CircularProgressIndicator()),
      error: (err, _) => Center(child: Text('Error loading products: $err')),
      data: (allProducts) {
        final activeProducts = allProducts.where((p) => p.isActive).toList();
        final lowStockList = lowStockAsync.valueOrNull ?? const <Product>[];
        final outCount = activeProducts.where((p) => p.quantity <= 0).length;

        // Strictly separate USD and ZiG stock cost valuations (never summed).
        final usdStockValue = activeProducts
            .where((p) => p.currency == CurrencyCode.usd.code && p.quantity > 0)
            .fold<int>(0, (sum, p) => sum + (p.quantity * p.costPrice));
        final zigStockValue = activeProducts
            .where((p) => p.currency == CurrencyCode.zig.code && p.quantity > 0)
            .fold<int>(0, (sum, p) => sum + (p.quantity * p.costPrice));

        final filtered = allProducts.where((p) {
          if (!showArchived && !p.isActive) return false;
          if (selectedCategoryId != null && p.categoryId != selectedCategoryId) {
            return false;
          }
          if (selectedCurrency != null && p.currency != selectedCurrency.code) {
            return false;
          }
          if (lowOnly && !(p.isActive && p.quantity <= p.lowStockLevel)) {
            return false;
          }
          if (searchQuery.isNotEmpty) {
            final hay = '${p.name} ${p.category} ${p.unit}'.toLowerCase();
            if (!hay.contains(searchQuery)) return false;
          }
          return true;
        }).toList();

        return ListView(
          padding: const EdgeInsets.fromLTRB(16, 0, 16, 96),
          children: [
            // Separate USD & ZiG valuation cards
            Row(
              children: [
                Expanded(
                  child: _SummaryMiniCard(
                    label: 'USD Stock Cost',
                    value: MoneyUtils.format(usdStockValue, CurrencyCode.usd),
                    accent: AppTheme.primaryEmerald,
                  ),
                ),
                const SizedBox(width: 10),
                Expanded(
                  child: _SummaryMiniCard(
                    label: 'ZiG Stock Cost',
                    value: MoneyUtils.format(zigStockValue, CurrencyCode.zig),
                    accent: AppTheme.zigAmber,
                  ),
                ),
              ],
            ),
            const SizedBox(height: 10),
            Row(
              children: [
                Expanded(
                  child: _SummaryMiniCard(
                    label: 'Active Items',
                    value: '${activeProducts.length}',
                  ),
                ),
                const SizedBox(width: 10),
                Expanded(
                  child: _SummaryMiniCard(
                    label: 'Low Stock',
                    value: '${lowStockList.length}',
                    accent: lowStockList.isNotEmpty
                        ? AppTheme.warningAmber
                        : AppTheme.positiveGreen,
                  ),
                ),
                const SizedBox(width: 10),
                Expanded(
                  child: _SummaryMiniCard(
                    label: 'Out',
                    value: '$outCount',
                    accent: outCount > 0 ? AppTheme.dangerRed : null,
                  ),
                ),
              ],
            ),
            if (lowStockList.isNotEmpty && !lowOnly) ...[
              const SizedBox(height: 12),
              Material(
                color: AppTheme.zigTint,
                borderRadius: BorderRadius.circular(14),
                child: InkWell(
                  borderRadius: BorderRadius.circular(14),
                  onTap: () =>
                      ref.read(showLowStockOnlyProvider.notifier).state = true,
                  child: Padding(
                    padding: const EdgeInsets.symmetric(
                      horizontal: 14,
                      vertical: 12,
                    ),
                    child: Row(
                      children: [
                        const Icon(
                          Icons.warning_amber_rounded,
                          color: AppTheme.zigAmberText,
                        ),
                        const SizedBox(width: 10),
                        Expanded(
                          child: Text(
                            '${lowStockList.length} product(s) at or below low-stock alert. Tap to review.',
                            style: const TextStyle(
                              color: AppTheme.zigAmberText,
                              fontWeight: FontWeight.w600,
                              fontSize: 13,
                            ),
                          ),
                        ),
                        const Icon(
                          Icons.chevron_right,
                          color: AppTheme.zigAmberText,
                        ),
                      ],
                    ),
                  ),
                ),
              ),
            ],
            const SizedBox(height: 14),
            TextField(
              controller: searchController,
              onChanged: (v) =>
                  ref.read(stockSearchQueryProvider.notifier).state = v,
              decoration: InputDecoration(
                hintText: 'Search products, categories, or units...',
                prefixIcon: const Icon(Icons.search),
                suffixIcon: searchQuery.isNotEmpty
                    ? IconButton(
                        tooltip: 'Clear search',
                        onPressed: () {
                          searchController.clear();
                          ref.read(stockSearchQueryProvider.notifier).state = '';
                        },
                        icon: const Icon(Icons.close),
                      )
                    : null,
              ),
            ),
            const SizedBox(height: 10),
            SingleChildScrollView(
              scrollDirection: Axis.horizontal,
              child: Row(
                children: [
                  FilterChip(
                    label: const Text('All'),
                    selected: selectedCurrency == null,
                    onSelected: (_) => ref
                        .read(selectedStockCurrencyFilterProvider.notifier)
                        .state = null,
                  ),
                  const SizedBox(width: 8),
                  FilterChip(
                    label: const Text('USD'),
                    selected: selectedCurrency == CurrencyCode.usd,
                    onSelected: (_) => ref
                        .read(selectedStockCurrencyFilterProvider.notifier)
                        .state = CurrencyCode.usd,
                  ),
                  const SizedBox(width: 8),
                  FilterChip(
                    label: const Text('ZiG'),
                    selected: selectedCurrency == CurrencyCode.zig,
                    onSelected: (_) => ref
                        .read(selectedStockCurrencyFilterProvider.notifier)
                        .state = CurrencyCode.zig,
                  ),
                  const SizedBox(width: 8),
                  FilterChip(
                    label: const Text('Low stock'),
                    selected: lowOnly,
                    onSelected: (v) =>
                        ref.read(showLowStockOnlyProvider.notifier).state = v,
                  ),
                  const SizedBox(width: 8),
                  FilterChip(
                    label: const Text('Show inactive'),
                    selected: showArchived,
                    onSelected: (v) => ref
                        .read(showArchivedProductsProvider.notifier)
                        .state = v,
                  ),
                ],
              ),
            ),
            const SizedBox(height: 8),
            categoriesAsync.when(
              data: (categories) => SingleChildScrollView(
                scrollDirection: Axis.horizontal,
                child: Row(
                  children: [
                    ChoiceChip(
                      label: const Text('All categories'),
                      selected: selectedCategoryId == null,
                      onSelected: (_) => ref
                          .read(selectedCategoryFilterProvider.notifier)
                          .state = null,
                    ),
                    ...categories.map(
                      (c) => Padding(
                        padding: const EdgeInsets.only(left: 8),
                        child: ChoiceChip(
                          label: Text(c.name),
                          selected: selectedCategoryId == c.id,
                          onSelected: (_) => ref
                              .read(selectedCategoryFilterProvider.notifier)
                              .state = c.id,
                        ),
                      ),
                    ),
                  ],
                ),
              ),
              loading: () => const SizedBox.shrink(),
              error: (_, __) => const SizedBox.shrink(),
            ),
            const SizedBox(height: 14),
            if (filtered.isEmpty)
              Card(
                child: Padding(
                  padding: const EdgeInsets.all(24),
                  child: Column(
                    children: [
                      const Icon(
                        Icons.inventory_2_outlined,
                        size: 40,
                        color: AppTheme.primaryEmerald,
                      ),
                      const SizedBox(height: 10),
                      Text(
                        allProducts.isEmpty
                            ? 'No products yet'
                            : 'No products match your filters',
                        style: Theme.of(context)
                            .textTheme
                            .titleMedium
                            ?.copyWith(fontWeight: FontWeight.w700),
                      ),
                      const SizedBox(height: 6),
                      Text(
                        allProducts.isEmpty
                            ? 'Tap Add Product to record your real stock items with separate USD and ZiG pricing.'
                            : 'Try clearing your search or category filter.',
                        textAlign: TextAlign.center,
                        style: Theme.of(context).textTheme.bodySmall,
                      ),
                    ],
                  ),
                ),
              )
            else
              ...filtered.map((p) => Padding(
                    padding: const EdgeInsets.only(bottom: 10),
                    child: _ProductCard(product: p),
                  )),
          ],
        );
      },
    );
  }
}

class _ProductCard extends StatelessWidget {
  const _ProductCard({required this.product});

  final Product product;

  @override
  Widget build(BuildContext context) {
    final currency = CurrencyCode.fromCode(product.currency);
    final isOut = product.isActive && product.quantity <= 0;
    final isLow = product.isActive && product.quantity <= product.lowStockLevel;
    final statusColor = !product.isActive
        ? Theme.of(context).colorScheme.outline
        : (isOut
            ? AppTheme.dangerRed
            : (isLow ? AppTheme.warningAmber : AppTheme.positiveGreen));

    return Card(
      child: InkWell(
        borderRadius: BorderRadius.circular(18),
        onTap: () => showProductDetailSheet(context, productId: product.id),
        child: Padding(
          padding: const EdgeInsets.all(14),
          child: Row(
            children: [
              Container(
                width: 10,
                height: 44,
                decoration: BoxDecoration(
                  color: statusColor,
                  borderRadius: BorderRadius.circular(999),
                ),
              ),
              const SizedBox(width: 12),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Row(
                      children: [
                        Expanded(
                          child: Text(
                            product.name,
                            style: Theme.of(context)
                                .textTheme
                                .titleMedium
                                ?.copyWith(
                                  fontWeight: FontWeight.w700,
                                  decoration: product.isActive
                                      ? null
                                      : TextDecoration.lineThrough,
                                ),
                          ),
                        ),
                        Container(
                          padding: const EdgeInsets.symmetric(
                            horizontal: 8,
                            vertical: 3,
                          ),
                          decoration: BoxDecoration(
                            color: currency == CurrencyCode.usd
                                ? AppTheme.emeraldContainer
                                : AppTheme.zigTint,
                            borderRadius: BorderRadius.circular(999),
                          ),
                          child: Text(
                            currency.code,
                            style: TextStyle(
                              fontSize: 11,
                              fontWeight: FontWeight.w700,
                              color: currency == CurrencyCode.usd
                                  ? AppTheme.primaryEmerald
                                  : AppTheme.zigAmberText,
                            ),
                          ),
                        ),
                      ],
                    ),
                    const SizedBox(height: 4),
                    Text(
                      '${product.category} • ${product.unit}',
                      style: Theme.of(context).textTheme.bodySmall,
                    ),
                    const SizedBox(height: 6),
                    Row(
                      mainAxisAlignment: MainAxisAlignment.spaceBetween,
                      children: [
                        Text(
                          'Sell ${MoneyUtils.format(product.sellingPrice, currency)}  •  Cost ${MoneyUtils.format(product.costPrice, currency)}',
                          style: const TextStyle(
                            fontSize: 12,
                            fontWeight: FontWeight.w600,
                          ),
                        ),
                        Text(
                          '${product.quantity} ${product.unit}',
                          style: TextStyle(
                            fontSize: 14,
                            fontWeight: FontWeight.w800,
                            color: statusColor,
                          ),
                        ),
                      ],
                    ),
                  ],
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

class _MovementsHistoryList extends ConsumerWidget {
  const _MovementsHistoryList();

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final movementsAsync = ref.watch(stockMovementsProvider);
    final products = ref.watch(shopProductsProvider).valueOrNull ?? const [];
    final productNames = {for (final p in products) p.id: p.name};
    final dateFmt = DateFormat('dd MMM, HH:mm');

    return movementsAsync.when(
      loading: () => const Center(child: CircularProgressIndicator()),
      error: (err, _) => Center(child: Text('Error loading movements: $err')),
      data: (movements) {
        if (movements.isEmpty) {
          return ListView(
            padding: const EdgeInsets.all(24),
            children: const [
              Card(
                child: Padding(
                  padding: EdgeInsets.all(24),
                  child: Center(
                    child: Text(
                      'No stock movements recorded yet. Adding opening stock, restocks, reductions, or wastage creates immutable audit entries here.',
                      textAlign: TextAlign.center,
                    ),
                  ),
                ),
              ),
            ],
          );
        }

        return ListView.separated(
          padding: const EdgeInsets.fromLTRB(16, 4, 16, 28),
          itemCount: movements.length,
          separatorBuilder: (_, __) => const SizedBox(height: 8),
          itemBuilder: (context, index) {
            final m = movements[index];
            final type = StockMovementType.fromCode(m.movementType);
            final isPos = m.quantityChange > 0;
            final productName = productNames[m.productId] ?? 'Unknown product';

            return Card(
              child: ListTile(
                leading: CircleAvatar(
                  backgroundColor: isPos
                      ? AppTheme.emeraldContainer
                      : AppTheme.dangerRed.withValues(alpha: 0.12),
                  child: Icon(
                    isPos ? Icons.add : Icons.remove,
                    color:
                        isPos ? AppTheme.positiveGreen : AppTheme.dangerRed,
                  ),
                ),
                title: Text(
                  '$productName — ${type.label}',
                  style: const TextStyle(fontWeight: FontWeight.w700),
                ),
                subtitle: Text(
                  '${m.reason}\n${dateFmt.format(m.createdAt.toLocal())}',
                ),
                isThreeLine: true,
                trailing: Text(
                  '${isPos ? '+' : ''}${m.quantityChange}',
                  style: TextStyle(
                    fontWeight: FontWeight.w800,
                    fontSize: 16,
                    color: isPos ? AppTheme.positiveGreen : AppTheme.dangerRed,
                  ),
                ),
              ),
            );
          },
        );
      },
    );
  }
}

class _SummaryMiniCard extends StatelessWidget {
  const _SummaryMiniCard({
    required this.label,
    required this.value,
    this.accent,
  });

  final String label;
  final String value;
  final Color? accent;

  @override
  Widget build(BuildContext context) {
    return Card(
      child: Padding(
        padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 10),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(label, style: Theme.of(context).textTheme.labelSmall),
            const SizedBox(height: 4),
            Text(
              value,
              maxLines: 1,
              overflow: TextOverflow.ellipsis,
              style: Theme.of(context).textTheme.titleMedium?.copyWith(
                    fontWeight: FontWeight.w800,
                    color: accent,
                  ),
            ),
          ],
        ),
      ),
    );
  }
}
