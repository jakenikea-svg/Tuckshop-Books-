import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:intl/intl.dart';

import '../../../app/router.dart';
import '../../../app/theme.dart';
import '../../../core/database/daos/customer_dao.dart';
import '../../../core/database/database_providers.dart';
import '../../../core/money/money.dart';
import '../../stock/presentation/shop_setup_card.dart';
import 'customer_form_sheet.dart';
import 'repayment_sheet.dart';

class DebtsScreen extends ConsumerStatefulWidget {
  const DebtsScreen({super.key});

  @override
  ConsumerState<DebtsScreen> createState() => _DebtsScreenState();
}

class _DebtsScreenState extends ConsumerState<DebtsScreen> {
  final _searchController = TextEditingController();

  @override
  void dispose() {
    _searchController.dispose();
    super.dispose();
  }

  Future<void> _openRepay(
    BuildContext context,
    String shopId,
    String userId,
    CustomerCreditAccount account,
  ) async {
    final receipt = await showRepaymentSheet(
      context,
      shopId: shopId,
      userId: userId,
      account: account,
    );
    if (receipt != null && context.mounted) {
      await showRepaymentConfirmationDialog(context, receipt);
    }
  }

  @override
  Widget build(BuildContext context) {
    final activeShopAsync = ref.watch(activeShopProvider);
    final user = ref.watch(primaryUserProvider).valueOrNull;

    return Scaffold(
      appBar: AppBar(
        title: const Text(
          'Credit Book',
          style: TextStyle(fontWeight: FontWeight.w800),
        ),
      ),
      floatingActionButton:
          activeShopAsync.valueOrNull != null && user != null
              ? FloatingActionButton.extended(
                  onPressed: () => showCustomerFormSheet(
                    context,
                    shopId: activeShopAsync.valueOrNull!.id,
                    userId: user.id,
                  ),
                  backgroundColor: AppTheme.primaryEmerald,
                  foregroundColor: Colors.white,
                  icon: const Icon(Icons.person_add_alt_1),
                  label: const Text('Add Customer'),
                )
              : null,
      body: activeShopAsync.when(
        loading: () => const Center(child: CircularProgressIndicator()),
        error: (err, _) => Center(child: Text('Database error: $err')),
        data: (shop) {
          if (shop == null || user == null) {
            return ListView(
              padding: const EdgeInsets.all(16),
              children: const [ShopSetupCard()],
            );
          }

          final snapshot = ref.watch(creditBookSnapshotProvider);
          final query = ref.watch(debtSearchQueryProvider).trim().toLowerCase();
          final statusFilter = ref.watch(debtStatusFilterProvider);
          final currencyFilter = ref.watch(debtCurrencyFilterProvider);
          final dateFilter = ref.watch(debtDateFilterProvider);
          final showInactive = ref.watch(showInactiveCustomersProvider);
          final now = DateTime.now().toUtc();

          final filtered = snapshot.accounts.where((a) {
            if (!showInactive && !a.customer.isActive) return false;
            if (query.isNotEmpty) {
              final hay =
                  '${a.customer.name} ${a.customer.phone} ${a.customer.address ?? ''} ${a.customer.notes ?? ''}'
                      .toLowerCase();
              if (!hay.contains(query)) return false;
            }
            if (currencyFilter != null) {
              final ledger = a.ledgerFor(currencyFilter);
              if (statusFilter == 'OWING' && !ledger.hasDebt) return false;
              if (statusFilter == 'OVERDUE' && !ledger.hasOverdue) return false;
              if (statusFilter == 'SETTLED' && ledger.hasDebt) return false;
            } else {
              if (statusFilter == 'OWING' && !a.hasAnyDebt) return false;
              if (statusFilter == 'OVERDUE' && !a.hasAnyOverdue) return false;
              if (statusFilter == 'SETTLED' && a.hasAnyDebt) return false;
            }
            if (dateFilter != 'ALL') {
              final days = dateFilter == '7D' ? 7 : 30;
              final cutoff = now.subtract(Duration(days: days));
              final hasRecentSale = [
                ...a.usd.sales,
                ...a.zig.sales,
              ].any((s) => s.sale.createdAt.toUtc().isAfter(cutoff));
              if (!hasRecentSale) return false;
            }
            return true;
          }).toList();

          return ListView(
            padding: const EdgeInsets.fromLTRB(16, 4, 16, 96),
            children: [
              // Strictly separate USD and ZiG outstanding totals (never combined)
              Row(
                children: [
                  Expanded(
                    child: _CurrencyDebtSummaryCard(
                      totals: snapshot.usdTotals,
                      bg: AppTheme.primaryEmerald,
                      accentLight: AppTheme.emeraldBright,
                    ),
                  ),
                  const SizedBox(width: 10),
                  Expanded(
                    child: _CurrencyDebtSummaryCard(
                      totals: snapshot.zigTotals,
                      bg: AppTheme.zigHeroStart,
                      accentLight: AppTheme.zigTint,
                    ),
                  ),
                ],
              ),
              const SizedBox(height: 14),
              TextField(
                controller: _searchController,
                onChanged: (v) =>
                    ref.read(debtSearchQueryProvider.notifier).state = v,
                decoration: InputDecoration(
                  hintText: 'Search customers by name or phone...',
                  prefixIcon: const Icon(Icons.search),
                  suffixIcon: query.isNotEmpty
                      ? IconButton(
                          tooltip: 'Clear search',
                          onPressed: () {
                            _searchController.clear();
                            ref.read(debtSearchQueryProvider.notifier).state =
                                '';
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
                    for (final (key, label) in const [
                      ('ALL', 'All'),
                      ('OWING', 'Owing'),
                      ('OVERDUE', 'Overdue'),
                      ('SETTLED', 'Settled'),
                    ])
                      Padding(
                        padding: const EdgeInsets.only(right: 8),
                        child: ChoiceChip(
                          label: Text(label),
                          selected: statusFilter == key,
                          onSelected: (_) => ref
                              .read(debtStatusFilterProvider.notifier)
                              .state = key,
                        ),
                      ),
                    FilterChip(
                      label: const Text('USD'),
                      selected: currencyFilter == CurrencyCode.usd,
                      onSelected: (v) => ref
                          .read(debtCurrencyFilterProvider.notifier)
                          .state = v ? CurrencyCode.usd : null,
                    ),
                    const SizedBox(width: 8),
                    FilterChip(
                      label: const Text('ZiG'),
                      selected: currencyFilter == CurrencyCode.zig,
                      onSelected: (v) => ref
                          .read(debtCurrencyFilterProvider.notifier)
                          .state = v ? CurrencyCode.zig : null,
                    ),
                    const SizedBox(width: 8),
                    FilterChip(
                      label: const Text('7 days'),
                      selected: dateFilter == '7D',
                      onSelected: (v) => ref
                          .read(debtDateFilterProvider.notifier)
                          .state = v ? '7D' : 'ALL',
                    ),
                    const SizedBox(width: 8),
                    FilterChip(
                      label: const Text('30 days'),
                      selected: dateFilter == '30D',
                      onSelected: (v) => ref
                          .read(debtDateFilterProvider.notifier)
                          .state = v ? '30D' : 'ALL',
                    ),
                    const SizedBox(width: 8),
                    FilterChip(
                      label: const Text('Show inactive'),
                      selected: showInactive,
                      onSelected: (v) => ref
                          .read(showInactiveCustomersProvider.notifier)
                          .state = v,
                    ),
                  ],
                ),
              ),
              const SizedBox(height: 14),
              if (filtered.isEmpty)
                Card(
                  child: Padding(
                    padding: const EdgeInsets.all(24),
                    child: Column(
                      children: [
                        const Icon(
                          Icons.credit_score_outlined,
                          size: 40,
                          color: AppTheme.primaryEmerald,
                        ),
                        const SizedBox(height: 10),
                        Text(
                          snapshot.accounts.isEmpty
                              ? 'No customers yet'
                              : 'No matching customers',
                          style: Theme.of(context)
                              .textTheme
                              .titleMedium
                              ?.copyWith(fontWeight: FontWeight.w700),
                        ),
                        const SizedBox(height: 6),
                        Text(
                          snapshot.accounts.isEmpty
                              ? 'Tap Add Customer to track credit sales, partial repayments, and WhatsApp reminders offline.'
                              : 'Try clearing your search or status filter.',
                          textAlign: TextAlign.center,
                          style: Theme.of(context).textTheme.bodySmall,
                        ),
                      ],
                    ),
                  ),
                )
              else
                ...filtered.map(
                  (account) => Padding(
                    padding: const EdgeInsets.only(bottom: 10),
                    child: _CustomerAccountCard(
                      account: account,
                      onTap: () => context.push(
                        AppRoutes.customerAccountPath(account.customer.id),
                      ),
                      onRepay: account.hasAnyDebt
                          ? () => _openRepay(
                                context,
                                shop.id,
                                user.id,
                                account,
                              )
                          : null,
                    ),
                  ),
                ),
            ],
          );
        },
      ),
    );
  }
}

class _CurrencyDebtSummaryCard extends StatelessWidget {
  const _CurrencyDebtSummaryCard({
    required this.totals,
    required this.bg,
    required this.accentLight,
  });

  final CurrencyDebtTotals totals;
  final Color bg;
  final Color accentLight;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.all(14),
      decoration: BoxDecoration(
        color: bg,
        borderRadius: BorderRadius.circular(18),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(
            '${totals.currency.code} Outstanding',
            style: TextStyle(
              color: accentLight,
              fontSize: 12,
              fontWeight: FontWeight.w700,
            ),
          ),
          const SizedBox(height: 6),
          Text(
            MoneyUtils.format(totals.outstandingMinor, totals.currency),
            maxLines: 1,
            overflow: TextOverflow.ellipsis,
            style: const TextStyle(
              color: Colors.white,
              fontSize: 20,
              fontWeight: FontWeight.w800,
            ),
          ),
          const SizedBox(height: 4),
          Text(
            '${totals.customersOwingCount} owing • ${totals.overdueCustomersCount} overdue',
            style: TextStyle(
              color: Colors.white.withValues(alpha: 0.85),
              fontSize: 11,
            ),
          ),
        ],
      ),
    );
  }
}

class _CustomerAccountCard extends StatelessWidget {
  const _CustomerAccountCard({
    required this.account,
    required this.onTap,
    this.onRepay,
  });

  final CustomerCreditAccount account;
  final VoidCallback onTap;
  final VoidCallback? onRepay;

  @override
  Widget build(BuildContext context) {
    final c = account.customer;
    final lastPaid = account.lastPaymentDate;
    final dateFmt = DateFormat('dd MMM');
    final statusColor = !c.isActive
        ? Theme.of(context).colorScheme.outline
        : (account.hasAnyOverdue
            ? AppTheme.dangerRed
            : (account.hasAnyDebt
                ? AppTheme.warningAmber
                : AppTheme.positiveGreen));
    final statusLabel = !c.isActive
        ? 'Inactive'
        : (account.hasAnyOverdue
            ? 'Overdue'
            : (account.hasAnyDebt ? 'Owing' : 'Settled'));

    return Card(
      child: InkWell(
        borderRadius: BorderRadius.circular(18),
        onTap: onTap,
        child: Padding(
          padding: const EdgeInsets.all(14),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Row(
                children: [
                  CircleAvatar(
                    backgroundColor: AppTheme.emeraldContainer,
                    child: Text(
                      c.name.isNotEmpty ? c.name[0].toUpperCase() : '?',
                      style: const TextStyle(
                        color: AppTheme.primaryEmerald,
                        fontWeight: FontWeight.w800,
                      ),
                    ),
                  ),
                  const SizedBox(width: 12),
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          c.name,
                          style: Theme.of(context)
                              .textTheme
                              .titleMedium
                              ?.copyWith(
                                fontWeight: FontWeight.w700,
                                decoration: c.isActive
                                    ? null
                                    : TextDecoration.lineThrough,
                              ),
                        ),
                        Text(
                          [
                            c.phone,
                            if (account.totalUnpaidCount > 0)
                              '${account.totalUnpaidCount} unpaid',
                            if (lastPaid != null)
                              'Paid ${dateFmt.format(lastPaid.toLocal())}',
                          ].join(' • '),
                          style: Theme.of(context).textTheme.bodySmall,
                        ),
                      ],
                    ),
                  ),
                  Container(
                    padding:
                        const EdgeInsets.symmetric(horizontal: 10, vertical: 3),
                    decoration: BoxDecoration(
                      color: statusColor.withValues(alpha: 0.12),
                      borderRadius: BorderRadius.circular(999),
                    ),
                    child: Text(
                      statusLabel,
                      style: TextStyle(
                        color: statusColor,
                        fontSize: 11,
                        fontWeight: FontWeight.w700,
                      ),
                    ),
                  ),
                ],
              ),
              const SizedBox(height: 10),
              Row(
                children: [
                  Expanded(
                    child: Wrap(
                      spacing: 8,
                      runSpacing: 6,
                      children: [
                        _BalancePill(
                          label: MoneyUtils.format(
                            account.usd.outstandingMinor,
                            CurrencyCode.usd,
                          ),
                          bg: AppTheme.emeraldContainer,
                          fg: AppTheme.primaryEmerald,
                        ),
                        _BalancePill(
                          label: MoneyUtils.format(
                            account.zig.outstandingMinor,
                            CurrencyCode.zig,
                          ),
                          bg: AppTheme.zigTint,
                          fg: AppTheme.zigAmberText,
                        ),
                      ],
                    ),
                  ),
                  if (onRepay != null)
                    FilledButton(
                      onPressed: onRepay,
                      style: FilledButton.styleFrom(
                        minimumSize: const Size(48, 48),
                        padding: const EdgeInsets.symmetric(horizontal: 14),
                      ),
                      child: const Text('Repay'),
                    ),
                ],
              ),
            ],
          ),
        ),
      ),
    );
  }
}

class _BalancePill extends StatelessWidget {
  const _BalancePill({required this.label, required this.bg, required this.fg});

  final String label;
  final Color bg;
  final Color fg;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 5),
      decoration: BoxDecoration(
        color: bg,
        borderRadius: BorderRadius.circular(999),
      ),
      child: Text(
        label,
        style: TextStyle(
          color: fg,
          fontSize: 12,
          fontWeight: FontWeight.w800,
        ),
      ),
    );
  }
}
