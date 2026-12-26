import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:intl/intl.dart';

import '../../../app/theme.dart';
import '../../../core/database/daos/customer_dao.dart';
import '../../../core/database/database_providers.dart';
import '../../../core/money/money.dart';

Future<RepaymentReceipt?> showRepaymentSheet(
  BuildContext context, {
  required String shopId,
  required String userId,
  required CustomerCreditAccount account,
  CurrencyCode? initialCurrency,
  String? saleId,
  String? saleNumber,
}) {
  return showModalBottomSheet<RepaymentReceipt>(
    context: context,
    isScrollControlled: true,
    useSafeArea: true,
    showDragHandle: true,
    builder: (_) => _RepaymentSheet(
      shopId: shopId,
      userId: userId,
      account: account,
      initialCurrency: initialCurrency,
      saleId: saleId,
      saleNumber: saleNumber,
    ),
  );
}

class _RepaymentSheet extends ConsumerStatefulWidget {
  const _RepaymentSheet({
    required this.shopId,
    required this.userId,
    required this.account,
    this.initialCurrency,
    this.saleId,
    this.saleNumber,
  });

  final String shopId;
  final String userId;
  final CustomerCreditAccount account;
  final CurrencyCode? initialCurrency;
  final String? saleId;
  final String? saleNumber;

  @override
  ConsumerState<_RepaymentSheet> createState() => _RepaymentSheetState();
}

class _RepaymentSheetState extends ConsumerState<_RepaymentSheet> {
  late CurrencyCode _currency;
  final _cashController = TextEditingController();
  final _mobileController = TextEditingController();
  final _noteController = TextEditingController();
  bool _submitting = false;
  String? _error;

  @override
  void initState() {
    super.initState();
    if (widget.initialCurrency != null) {
      _currency = widget.initialCurrency!;
    } else if (widget.account.usd.hasDebt) {
      _currency = CurrencyCode.usd;
    } else if (widget.account.zig.hasDebt) {
      _currency = CurrencyCode.zig;
    } else {
      _currency = CurrencyCode.usd;
    }
  }

  @override
  void dispose() {
    _cashController.dispose();
    _mobileController.dispose();
    _noteController.dispose();
    super.dispose();
  }

  int get _outstandingMinor {
    final ledger = widget.account.ledgerFor(_currency);
    if (widget.saleId != null) {
      final entry = ledger.sales
          .where((s) => s.sale.id == widget.saleId)
          .firstOrNull;
      return entry?.remainingMinor ?? 0;
    }
    return ledger.outstandingMinor;
  }

  int get _cashMinor => MoneyUtils.parseToMinor(_cashController.text) ?? 0;
  int get _mobileMinor => MoneyUtils.parseToMinor(_mobileController.text) ?? 0;
  int get _totalRepaidMinor => _cashMinor + _mobileMinor;

  void _fillFullCash() {
    setState(() {
      _cashController.text = MoneyUtils.toPlainInput(_outstandingMinor);
      _mobileController.text = '';
      _error = null;
    });
  }

  void _fillFullMobile() {
    setState(() {
      _cashController.text = '';
      _mobileController.text = MoneyUtils.toPlainInput(_outstandingMinor);
      _error = null;
    });
  }

  Future<void> _submit() async {
    final rawCash = _cashController.text.trim();
    final rawMobile = _mobileController.text.trim();
    final cashMinor = rawCash.isEmpty ? 0 : MoneyUtils.parseToMinor(rawCash);
    final mobileMinor =
        rawMobile.isEmpty ? 0 : MoneyUtils.parseToMinor(rawMobile);

    if (cashMinor == null || mobileMinor == null) {
      setState(() => _error = 'Enter valid non-negative payment amounts.');
      return;
    }
    final total = cashMinor + mobileMinor;
    if (total <= 0) {
      setState(() => _error = 'Enter a cash or mobile money repayment amount.');
      return;
    }
    if (total > _outstandingMinor) {
      setState(
        () => _error =
            'Repayment cannot exceed outstanding balance (${MoneyUtils.format(_outstandingMinor, _currency)}).',
      );
      return;
    }

    setState(() {
      _submitting = true;
      _error = null;
    });

    try {
      final receipt = await ref.read(customerDaoProvider).recordRepayment(
            shopId: widget.shopId,
            userId: widget.userId,
            customerId: widget.account.customer.id,
            currency: _currency,
            cashPaidMinor: cashMinor,
            mobilePaidMinor: mobileMinor,
            saleId: widget.saleId,
            note: _noteController.text,
          );
      if (mounted) {
        Navigator.pop(context, receipt);
      }
    } catch (e) {
      setState(() => _error = e.toString().replaceFirst('Bad state: ', ''));
    } finally {
      if (mounted) setState(() => _submitting = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final viewInsets = MediaQuery.viewInsetsOf(context).bottom;
    final originalDebt = _outstandingMinor;
    final totalPay = _totalRepaidMinor;
    final remaining = originalDebt - totalPay;
    final exceeds = totalPay > originalDebt;

    return SingleChildScrollView(
      padding: EdgeInsets.fromLTRB(20, 0, 20, 24 + viewInsets),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        mainAxisSize: MainAxisSize.min,
        children: [
          Text(
            'Record Repayment',
            style: Theme.of(context)
                .textTheme
                .titleLarge
                ?.copyWith(fontWeight: FontWeight.w800),
          ),
          const SizedBox(height: 4),
          Text(
            widget.saleNumber != null
                ? '${widget.account.customer.name} • Sale ${widget.saleNumber}'
                : widget.account.customer.name,
            style: Theme.of(context).textTheme.bodyMedium,
          ),
          const SizedBox(height: 14),
          if (widget.saleId == null) ...[
            SegmentedButton<CurrencyCode>(
              segments: [
                ButtonSegment(
                  value: CurrencyCode.usd,
                  label: Text(
                    'USD (${MoneyUtils.format(widget.account.usd.outstandingMinor, CurrencyCode.usd)})',
                  ),
                ),
                ButtonSegment(
                  value: CurrencyCode.zig,
                  label: Text(
                    'ZiG (${MoneyUtils.format(widget.account.zig.outstandingMinor, CurrencyCode.zig)})',
                  ),
                ),
              ],
              selected: {_currency},
              onSelectionChanged: (sel) {
                setState(() {
                  _currency = sel.first;
                  _cashController.clear();
                  _mobileController.clear();
                  _error = null;
                });
              },
            ),
            const SizedBox(height: 14),
          ],
          Container(
            padding: const EdgeInsets.all(14),
            decoration: BoxDecoration(
              color: Theme.of(context)
                  .colorScheme
                  .surfaceContainerHighest
                  .withValues(alpha: 0.45),
              borderRadius: BorderRadius.circular(14),
              border: Border.all(
                color: exceeds
                    ? AppTheme.dangerRed
                    : AppTheme.primaryEmerald.withValues(alpha: 0.3),
              ),
            ),
            child: Column(
              children: [
                _SummaryRow(
                  label: 'Original debt (${_currency.code})',
                  value: MoneyUtils.format(originalDebt, _currency),
                ),
                const SizedBox(height: 6),
                _SummaryRow(
                  label: totalPay > 0 && _cashMinor > 0 && _mobileMinor > 0
                      ? 'Repayment (Cash + Mobile)'
                      : 'Repayment',
                  value: '- ${MoneyUtils.format(totalPay, _currency)}',
                  valueColor: AppTheme.positiveGreen,
                ),
                const Divider(height: 18),
                _SummaryRow(
                  label: 'Remaining balance',
                  value: MoneyUtils.format(remaining, _currency),
                  bold: true,
                  valueColor: exceeds
                      ? AppTheme.dangerRed
                      : (remaining == 0
                          ? AppTheme.positiveGreen
                          : AppTheme.warningAmber),
                ),
              ],
            ),
          ),
          const SizedBox(height: 12),
          Wrap(
            spacing: 8,
            runSpacing: 8,
            children: [
              ActionChip(
                avatar: const Icon(Icons.payments_outlined, size: 18),
                label: const Text('Pay full in Cash'),
                onPressed: originalDebt > 0 ? _fillFullCash : null,
              ),
              ActionChip(
                avatar: const Icon(Icons.phone_android_outlined, size: 18),
                label: const Text('Pay full Mobile'),
                onPressed: originalDebt > 0 ? _fillFullMobile : null,
              ),
            ],
          ),
          const SizedBox(height: 14),
          Row(
            children: [
              Expanded(
                child: TextField(
                  controller: _cashController,
                  keyboardType:
                      const TextInputType.numberWithOptions(decimal: true),
                  onChanged: (_) => setState(() => _error = null),
                  decoration: InputDecoration(
                    labelText: 'Cash amount',
                    prefixText: _currency.symbol,
                    prefixIcon: const Icon(Icons.payments_outlined),
                  ),
                ),
              ),
              const SizedBox(width: 12),
              Expanded(
                child: TextField(
                  controller: _mobileController,
                  keyboardType:
                      const TextInputType.numberWithOptions(decimal: true),
                  onChanged: (_) => setState(() => _error = null),
                  decoration: InputDecoration(
                    labelText: 'Mobile money',
                    prefixText: _currency.symbol,
                    prefixIcon: const Icon(Icons.phone_android_outlined),
                  ),
                ),
              ),
            ],
          ),
          const SizedBox(height: 12),
          TextField(
            controller: _noteController,
            textCapitalization: TextCapitalization.sentences,
            decoration: const InputDecoration(
              labelText: 'Note / EcoCash ref (optional)',
              prefixIcon: Icon(Icons.notes_outlined),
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
            onPressed: (_submitting || originalDebt <= 0) ? null : _submit,
            icon: _submitting
                ? const SizedBox(
                    width: 18,
                    height: 18,
                    child: CircularProgressIndicator(
                      strokeWidth: 2,
                      color: Colors.white,
                    ),
                  )
                : const Icon(Icons.check_circle_outline),
            label: Text(
              totalPay > 0
                  ? 'Save ${MoneyUtils.format(totalPay, _currency)} Repayment'
                  : 'Save Repayment',
            ),
          ),
        ],
      ),
    );
  }
}

class _SummaryRow extends StatelessWidget {
  const _SummaryRow({
    required this.label,
    required this.value,
    this.valueColor,
    this.bold = false,
  });

  final String label;
  final String value;
  final Color? valueColor;
  final bool bold;

  @override
  Widget build(BuildContext context) {
    return Row(
      mainAxisAlignment: MainAxisAlignment.spaceBetween,
      children: [
        Text(
          label,
          style: TextStyle(
            fontWeight: bold ? FontWeight.w700 : FontWeight.w500,
          ),
        ),
        Text(
          value,
          style: TextStyle(
            fontWeight: bold ? FontWeight.w800 : FontWeight.w700,
            fontSize: bold ? 16 : 14,
            color: valueColor,
          ),
        ),
      ],
    );
  }
}

/// Shows immediate confirmation details after recording a repayment.
Future<void> showRepaymentConfirmationDialog(
  BuildContext context,
  RepaymentReceipt receipt,
) {
  final dateFmt = DateFormat('dd MMM yyyy, HH:mm');
  return showDialog<void>(
    context: context,
    builder: (ctx) => AlertDialog(
      icon: const Icon(
        Icons.verified_outlined,
        color: AppTheme.positiveGreen,
        size: 36,
      ),
      title: const Text('Repayment Recorded'),
      content: Column(
        mainAxisSize: MainAxisSize.min,
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Text(
            '${receipt.customerName} • ${receipt.receiptNumber}',
            textAlign: TextAlign.center,
            style: const TextStyle(fontWeight: FontWeight.w700),
          ),
          const SizedBox(height: 4),
          Text(
            dateFmt.format(receipt.createdAt.toLocal()),
            textAlign: TextAlign.center,
            style: Theme.of(ctx).textTheme.bodySmall,
          ),
          const Divider(height: 22),
          _SummaryRow(
            label: 'Original debt',
            value: MoneyUtils.format(receipt.originalDebtMinor, receipt.currency),
          ),
          const SizedBox(height: 6),
          if (receipt.cashPaidMinor > 0) ...[
            _SummaryRow(
              label: 'Paid (Cash)',
              value: MoneyUtils.format(receipt.cashPaidMinor, receipt.currency),
              valueColor: AppTheme.positiveGreen,
            ),
            const SizedBox(height: 4),
          ],
          if (receipt.mobilePaidMinor > 0) ...[
            _SummaryRow(
              label: 'Paid (Mobile)',
              value: MoneyUtils.format(receipt.mobilePaidMinor, receipt.currency),
              valueColor: AppTheme.mobileBlue,
            ),
            const SizedBox(height: 4),
          ],
          _SummaryRow(
            label: 'Total repaid',
            value: MoneyUtils.format(receipt.totalRepaidMinor, receipt.currency),
            valueColor: AppTheme.positiveGreen,
            bold: true,
          ),
          const Divider(height: 18),
          _SummaryRow(
            label: 'Remaining balance',
            value:
                MoneyUtils.format(receipt.remainingBalanceMinor, receipt.currency),
            valueColor: receipt.isSettled
                ? AppTheme.positiveGreen
                : AppTheme.warningAmber,
            bold: true,
          ),
        ],
      ),
      actions: [
        FilledButton(
          onPressed: () => Navigator.pop(ctx),
          child: const Text('Done'),
        ),
      ],
    ),
  );
}
