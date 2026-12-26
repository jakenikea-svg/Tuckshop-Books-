import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:intl/intl.dart';

import '../../../app/theme.dart';
import '../../../core/database/daos/customer_dao.dart';
import '../../../core/database/database_providers.dart';
import '../../../core/money/money.dart';
import 'customer_form_sheet.dart';
import 'repayment_sheet.dart';
import 'whatsapp_reminder_sheet.dart';

class CustomerAccountScreen extends ConsumerStatefulWidget {
  const CustomerAccountScreen({super.key, required this.customerId});

  final String customerId;

  @override
  ConsumerState<CustomerAccountScreen> createState() =>
      _CustomerAccountScreenState();
}

class _CustomerAccountScreenState extends ConsumerState<CustomerAccountScreen> {
  CurrencyCode _selectedCurrency = CurrencyCode.usd;
  bool _showRepayments = false;

  Future<void> _confirmToggleActive(
    BuildContext context,
    String userId,
    CustomerCreditAccount account,
  ) async {
    final c = account.customer;
    final deactivating = c.isActive;
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        title:
            Text(deactivating ? 'Deactivate Customer?' : 'Restore Customer?'),
        content: Text(
          deactivating
              ? '${c.name} will be hidden from active lists, but all credit sales and repayment history will remain preserved.'
              : '${c.name} will return to the active customer list.',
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
      await ref.read(customerDaoProvider).toggleCustomerActive(
            customer: c,
            userId: userId,
          );
    }
  }

  Future<void> _reverseRepayment(
    BuildContext context,
    String shopId,
    String userId,
    RepaymentRecord record,
  ) async {
    final controller = TextEditingController();
    final reason = await showDialog<String>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: Text('Reverse ${record.receiptNumber}?'),
        content: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Text(
              'The repayment record will be kept for audit history, and ${MoneyUtils.format(record.totalMinor, record.currency)} will be restored to the customer balance.',
            ),
            const SizedBox(height: 12),
            TextField(
              controller: controller,
              autofocus: true,
              textCapitalization: TextCapitalization.sentences,
              decoration: const InputDecoration(
                labelText: 'Reason for reversal',
                hintText: 'e.g. Entered wrong amount',
              ),
            ),
          ],
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(ctx),
            child: const Text('Cancel'),
          ),
          FilledButton(
            style: FilledButton.styleFrom(backgroundColor: AppTheme.dangerRed),
            onPressed: () => Navigator.pop(ctx, controller.text.trim()),
            child: const Text('Reverse'),
          ),
        ],
      ),
    );
    controller.dispose();
    if (reason == null || reason.isEmpty) return;

    await ref.read(customerDaoProvider).reverseRepayment(
          shopId: shopId,
          userId: userId,
          groupKey: record.groupKey,
          reason: reason,
        );
  }

  Future<void> _openRepayment(
    BuildContext context,
    String shopId,
    String userId,
    CustomerCreditAccount account, {
    CurrencyCode? currency,
    String? saleId,
    String? saleNumber,
  }) async {
    final receipt = await showRepaymentSheet(
      context,
      shopId: shopId,
      userId: userId,
      account: account,
      initialCurrency: currency ?? _selectedCurrency,
      saleId: saleId,
      saleNumber: saleNumber,
    );
    if (receipt != null && context.mounted) {
      await showRepaymentConfirmationDialog(context, receipt);
    }
  }

  @override
  Widget build(BuildContext context) {
    final shop = ref.watch(activeShopProvider).valueOrNull;
    final user = ref.watch(primaryUserProvider).valueOrNull;
    final account = ref.watch(customerCreditAccountProvider(widget.customerId));

    if (account == null || shop == null || user == null) {
      return Scaffold(
        appBar: AppBar(title: const Text('Customer Account')),
        body: const Center(child: Text('Customer record not found.')),
      );
    }

    final c = account.customer;
    final ledger = account.ledgerFor(_selectedCurrency);
    final dateFmt = DateFormat('dd MMM yyyy');
    final dateTimeFmt = DateFormat('dd MMM yyyy, HH:mm');

    return Scaffold(
      appBar: AppBar(
        title: Text(
          c.name,
          style: const TextStyle(fontWeight: FontWeight.w800),
        ),
        actions: [
          IconButton(
            tooltip: 'Edit customer',
            onPressed: () => showCustomerFormSheet(
              context,
              shopId: shop.id,
              userId: user.id,
              existing: c,
            ),
            icon: const Icon(Icons.edit_outlined),
          ),
          IconButton(
            tooltip: c.isActive ? 'Deactivate customer' : 'Restore customer',
            onPressed: () => _confirmToggleActive(context, user.id, account),
            icon: Icon(
              c.isActive ? Icons.archive_outlined : Icons.unarchive_outlined,
            ),
          ),
        ],
      ),
      body: ListView(
        padding: const EdgeInsets.fromLTRB(16, 4, 16, 32),
        children: [
          Card(
            child: Padding(
              padding: const EdgeInsets.all(16),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Row(
                    children: [
                      CircleAvatar(
                        radius: 24,
                        backgroundColor: AppTheme.emeraldContainer,
                        child: Text(
                          c.name.isNotEmpty ? c.name[0].toUpperCase() : '?',
                          style: const TextStyle(
                            color: AppTheme.primaryEmerald,
                            fontWeight: FontWeight.w800,
                            fontSize: 20,
                          ),
                        ),
                      ),
                      const SizedBox(width: 12),
                      Expanded(
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            Text(
                              c.phone,
                              style: Theme.of(context)
                                  .textTheme
                                  .titleMedium
                                  ?.copyWith(fontWeight: FontWeight.w700),
                            ),
                            if ((c.address ?? '').isNotEmpty)
                              Text(
                                c.address!,
                                style: Theme.of(context).textTheme.bodySmall,
                              ),
                          ],
                        ),
                      ),
                      if (!c.isActive)
                        Container(
                          padding: const EdgeInsets.symmetric(
                            horizontal: 10,
                            vertical: 4,
                          ),
                          decoration: BoxDecoration(
                            color: const Color(0xFFFEE2E2),
                            borderRadius: BorderRadius.circular(999),
                          ),
                          child: const Text(
                            'Inactive',
                            style: TextStyle(
                              color: AppTheme.dangerRed,
                              fontSize: 12,
                              fontWeight: FontWeight.w700,
                            ),
                          ),
                        ),
                    ],
                  ),
                  if ((c.notes ?? '').isNotEmpty) ...[
                    const SizedBox(height: 10),
                    Text(
                      c.notes!,
                      style: Theme.of(context).textTheme.bodySmall,
                    ),
                  ],
                  const SizedBox(height: 14),
                  Row(
                    children: [
                      Expanded(
                        child: FilledButton.icon(
                          onPressed: account.hasAnyDebt
                              ? () => _openRepayment(
                                    context,
                                    shop.id,
                                    user.id,
                                    account,
                                  )
                              : null,
                          icon: const Icon(Icons.payments_outlined),
                          label: const Text('Record Payment'),
                        ),
                      ),
                      const SizedBox(width: 10),
                      OutlinedButton.icon(
                        onPressed: account.hasAnyDebt
                            ? () => showWhatsAppReminderSheet(
                                  context,
                                  shopName: shop.name,
                                  account: account,
                                  initialCurrency: ledger.hasDebt
                                      ? _selectedCurrency
                                      : (account.usd.hasDebt
                                          ? CurrencyCode.usd
                                          : CurrencyCode.zig),
                                )
                            : null,
                        icon: const Icon(Icons.share_outlined),
                        label: const Text('Remind'),
                      ),
                    ],
                  ),
                ],
              ),
            ),
          ),
          const SizedBox(height: 14),
          SegmentedButton<CurrencyCode>(
            segments: [
              ButtonSegment(
                value: CurrencyCode.usd,
                label: Text(
                  'USD  ${MoneyUtils.format(account.usd.outstandingMinor, CurrencyCode.usd)}',
                ),
              ),
              ButtonSegment(
                value: CurrencyCode.zig,
                label: Text(
                  'ZiG  ${MoneyUtils.format(account.zig.outstandingMinor, CurrencyCode.zig)}',
                ),
              ),
            ],
            selected: {_selectedCurrency},
            onSelectionChanged: (sel) =>
                setState(() => _selectedCurrency = sel.first),
          ),
          const SizedBox(height: 12),
          Row(
            children: [
              Expanded(
                child: _MetricTile(
                  label: 'Credit Issued',
                  value: MoneyUtils.format(
                    ledger.totalCreditIssuedMinor,
                    _selectedCurrency,
                  ),
                ),
              ),
              const SizedBox(width: 10),
              Expanded(
                child: _MetricTile(
                  label: 'Repaid',
                  value: MoneyUtils.format(
                    ledger.totalRepaymentsMinor,
                    _selectedCurrency,
                  ),
                  accent: AppTheme.positiveGreen,
                ),
              ),
            ],
          ),
          const SizedBox(height: 10),
          Row(
            children: [
              Expanded(
                child: _MetricTile(
                  label: 'Outstanding',
                  value: MoneyUtils.format(
                    ledger.outstandingMinor,
                    _selectedCurrency,
                  ),
                  accent: ledger.hasOverdue
                      ? AppTheme.dangerRed
                      : (ledger.hasDebt
                          ? AppTheme.warningAmber
                          : AppTheme.positiveGreen),
                ),
              ),
              const SizedBox(width: 10),
              Expanded(
                child: _MetricTile(
                  label: 'Unpaid / Overdue',
                  value:
                      '${ledger.unpaidTransactionCount} / ${ledger.overdueTransactionCount}',
                  accent: ledger.hasOverdue ? AppTheme.dangerRed : null,
                ),
              ),
            ],
          ),
          if (ledger.lastPaymentDate != null) ...[
            const SizedBox(height: 8),
            Text(
              'Last ${_selectedCurrency.code} repayment: ${dateFmt.format(ledger.lastPaymentDate!.toLocal())}',
              style: Theme.of(context).textTheme.bodySmall,
            ),
          ],
          const SizedBox(height: 16),
          SegmentedButton<bool>(
            segments: [
              ButtonSegment(
                value: false,
                label: Text('Credit Sales (${ledger.sales.length})'),
              ),
              ButtonSegment(
                value: true,
                label: Text('Repayments (${ledger.repayments.length})'),
              ),
            ],
            selected: {_showRepayments},
            onSelectionChanged: (sel) =>
                setState(() => _showRepayments = sel.first),
          ),
          const SizedBox(height: 12),
          if (!_showRepayments) ...[
            if (ledger.sales.isEmpty)
              Card(
                child: Padding(
                  padding: const EdgeInsets.all(20),
                  child: Text(
                    'No ${_selectedCurrency.code} credit sales for ${c.name}.',
                    textAlign: TextAlign.center,
                  ),
                ),
              )
            else
              ...ledger.sales.map(
                (entry) => Padding(
                  padding: const EdgeInsets.only(bottom: 10),
                  child: _CreditSaleCard(
                    entry: entry,
                    dateFmt: dateTimeFmt,
                    onRepay: entry.isSettled
                        ? null
                        : () => _openRepayment(
                              context,
                              shop.id,
                              user.id,
                              account,
                              currency: entry.currency,
                              saleId: entry.sale.id,
                              saleNumber: entry.sale.saleNumber,
                            ),
                  ),
                ),
              ),
          ] else ...[
            if (ledger.repayments.isEmpty)
              Card(
                child: Padding(
                  padding: const EdgeInsets.all(20),
                  child: Text(
                    'No ${_selectedCurrency.code} repayments recorded yet.',
                    textAlign: TextAlign.center,
                  ),
                ),
              )
            else
              ...ledger.repayments.map(
                (rec) => Padding(
                  padding: const EdgeInsets.only(bottom: 10),
                  child: Card(
                    child: Padding(
                      padding: const EdgeInsets.all(14),
                      child: Row(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          CircleAvatar(
                            backgroundColor: rec.isReversed
                                ? const Color(0xFFFEE2E2)
                                : AppTheme.emeraldContainer,
                            child: Icon(
                              rec.isReversed
                                  ? Icons.undo
                                  : Icons.payments_outlined,
                              color: rec.isReversed
                                  ? AppTheme.dangerRed
                                  : AppTheme.positiveGreen,
                            ),
                          ),
                          const SizedBox(width: 12),
                          Expanded(
                            child: Column(
                              crossAxisAlignment: CrossAxisAlignment.start,
                              children: [
                                Text(
                                  '${rec.receiptNumber} • ${rec.methodLabel}',
                                  style: TextStyle(
                                    fontWeight: FontWeight.w700,
                                    decoration: rec.isReversed
                                        ? TextDecoration.lineThrough
                                        : null,
                                  ),
                                ),
                                const SizedBox(height: 4),
                                Text(
                                  [
                                    dateTimeFmt.format(rec.createdAt.toLocal()),
                                    if (rec.isMixed)
                                      'Cash ${MoneyUtils.format(rec.cashMinor, rec.currency)} + Mobile ${MoneyUtils.format(rec.mobileMinor, rec.currency)}',
                                    if ((rec.note ?? '').isNotEmpty) rec.note!,
                                    if (rec.isReversed)
                                      'REVERSED: ${rec.reversalReason ?? ''}',
                                  ].join('\n'),
                                  style: Theme.of(context).textTheme.bodySmall,
                                ),
                              ],
                            ),
                          ),
                          const SizedBox(width: 8),
                          Column(
                            crossAxisAlignment: CrossAxisAlignment.end,
                            children: [
                              Text(
                                MoneyUtils.format(rec.totalMinor, rec.currency),
                                style: TextStyle(
                                  fontWeight: FontWeight.w800,
                                  color: rec.isReversed
                                      ? AppTheme.dangerRed
                                      : AppTheme.positiveGreen,
                                ),
                              ),
                              if (!rec.isReversed)
                                TextButton(
                                  onPressed: () => _reverseRepayment(
                                    context,
                                    shop.id,
                                    user.id,
                                    rec,
                                  ),
                                  style: TextButton.styleFrom(
                                    minimumSize: const Size(48, 48),
                                  ),
                                  child: const Text(
                                    'Reverse',
                                    style: TextStyle(fontSize: 12),
                                  ),
                                ),
                            ],
                          ),
                        ],
                      ),
                    ),
                  ),
                ),
              ),
          ],
        ],
      ),
    );
  }
}

class _CreditSaleCard extends StatelessWidget {
  const _CreditSaleCard({
    required this.entry,
    required this.dateFmt,
    this.onRepay,
  });

  final CreditSaleEntry entry;
  final DateFormat dateFmt;
  final VoidCallback? onRepay;

  @override
  Widget build(BuildContext context) {
    final badgeBg = entry.isSettled
        ? AppTheme.emeraldContainer
        : (entry.isOverdue ? const Color(0xFFFEE2E2) : AppTheme.zigTint);
    final badgeFg = entry.isSettled
        ? AppTheme.positiveGreen
        : (entry.isOverdue ? AppTheme.dangerRed : AppTheme.zigAmberText);
    final badgeText = entry.isSettled
        ? 'Paid'
        : (entry.isOverdue ? 'Overdue' : 'Unpaid');

    return Card(
      child: Padding(
        padding: const EdgeInsets.all(14),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Row(
              children: [
                Expanded(
                  child: Text(
                    entry.sale.saleNumber,
                    style: const TextStyle(
                      fontWeight: FontWeight.w800,
                      fontSize: 16,
                    ),
                  ),
                ),
                Container(
                  padding:
                      const EdgeInsets.symmetric(horizontal: 10, vertical: 3),
                  decoration: BoxDecoration(
                    color: badgeBg,
                    borderRadius: BorderRadius.circular(999),
                  ),
                  child: Text(
                    badgeText,
                    style: TextStyle(
                      color: badgeFg,
                      fontSize: 11,
                      fontWeight: FontWeight.w700,
                    ),
                  ),
                ),
              ],
            ),
            const SizedBox(height: 4),
            Text(
              dateFmt.format(entry.sale.createdAt.toLocal()),
              style: Theme.of(context).textTheme.bodySmall,
            ),
            if (entry.items.isNotEmpty) ...[
              const SizedBox(height: 8),
              ...entry.items.map(
                (i) => Text(
                  '${i.quantity}x ${i.productName} (${MoneyUtils.format(i.lineTotal, entry.currency)})',
                  style: const TextStyle(fontSize: 13),
                ),
              ),
            ],
            const Divider(height: 18),
            Text(
              'Sale total: ${MoneyUtils.format(entry.sale.total, entry.currency)}  •  '
              'Paid at sale: Cash ${MoneyUtils.format(entry.checkoutCashMinor, entry.currency)}, '
              'Mobile ${MoneyUtils.format(entry.checkoutMobileMinor, entry.currency)}',
              style: Theme.of(context).textTheme.bodySmall,
            ),
            const SizedBox(height: 6),
            Row(
              mainAxisAlignment: MainAxisAlignment.spaceBetween,
              children: [
                Text(
                  'Original debt: ${MoneyUtils.format(entry.originalCreditMinor, entry.currency)}  •  Repaid: ${MoneyUtils.format(entry.repaidMinor, entry.currency)}',
                  style: const TextStyle(
                    fontSize: 12,
                    fontWeight: FontWeight.w600,
                  ),
                ),
              ],
            ),
            const SizedBox(height: 6),
            Row(
              mainAxisAlignment: MainAxisAlignment.spaceBetween,
              children: [
                Text(
                  'Remaining: ${MoneyUtils.format(entry.remainingMinor, entry.currency)}',
                  style: TextStyle(
                    fontWeight: FontWeight.w800,
                    color: badgeFg,
                  ),
                ),
                if (onRepay != null)
                  OutlinedButton(
                    onPressed: onRepay,
                    child: const Text('Repay This Debt'),
                  ),
              ],
            ),
          ],
        ),
      ),
    );
  }
}

class _MetricTile extends StatelessWidget {
  const _MetricTile({required this.label, required this.value, this.accent});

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
