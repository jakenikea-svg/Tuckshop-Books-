import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:url_launcher/url_launcher.dart';

import '../../../app/theme.dart';
import '../../../core/database/daos/customer_dao.dart';
import '../../../core/money/money.dart';
import '../../../core/whatsapp/whatsapp_reminder.dart';

Future<void> showWhatsAppReminderSheet(
  BuildContext context, {
  required String shopName,
  required CustomerCreditAccount account,
  CurrencyCode? initialCurrency,
}) {
  return showModalBottomSheet<void>(
    context: context,
    isScrollControlled: true,
    useSafeArea: true,
    showDragHandle: true,
    builder: (_) => _WhatsAppReminderSheet(
      shopName: shopName,
      account: account,
      initialCurrency: initialCurrency,
    ),
  );
}

class _WhatsAppReminderSheet extends StatefulWidget {
  const _WhatsAppReminderSheet({
    required this.shopName,
    required this.account,
    this.initialCurrency,
  });

  final String shopName;
  final CustomerCreditAccount account;
  final CurrencyCode? initialCurrency;

  @override
  State<_WhatsAppReminderSheet> createState() => _WhatsAppReminderSheetState();
}

class _WhatsAppReminderSheetState extends State<_WhatsAppReminderSheet> {
  late CurrencyCode _currency;
  late TextEditingController _messageController;
  String? _statusMessage;
  bool _isError = false;

  @override
  void initState() {
    super.initState();
    _currency = widget.initialCurrency ??
        (widget.account.usd.hasDebt ? CurrencyCode.usd : CurrencyCode.zig);
    _messageController = TextEditingController(text: _compose());
  }

  @override
  void dispose() {
    _messageController.dispose();
    super.dispose();
  }

  String _compose() {
    final ledger = widget.account.ledgerFor(_currency);
    return WhatsAppReminderHelper.buildMessage(
      shopName: widget.shopName,
      customerName: widget.account.customer.name,
      currency: _currency,
      outstandingMinor: ledger.outstandingMinor,
      unpaidCount: ledger.unpaidTransactionCount,
      overdueCount: ledger.overdueTransactionCount,
    );
  }

  Future<void> _openWhatsApp() async {
    try {
      final uri = WhatsAppReminderHelper.buildShareUri(
        rawPhone: widget.account.customer.phone,
        message: _messageController.text.trim(),
      );
      final launched = await launchUrl(
        uri,
        mode: LaunchMode.externalApplication,
      );
      if (!launched && mounted) {
        setState(() {
          _isError = true;
          _statusMessage =
              'Could not open WhatsApp automatically. Use "Copy Link" or "Copy Message" below.';
        });
      }
    } catch (e) {
      setState(() {
        _isError = true;
        _statusMessage = e.toString().replaceFirst('Invalid argument(s): ', '');
      });
    }
  }

  Future<void> _copyText(String text, String confirmation) async {
    await Clipboard.setData(ClipboardData(text: text));
    if (mounted) {
      setState(() {
        _isError = false;
        _statusMessage = confirmation;
      });
    }
  }

  @override
  Widget build(BuildContext context) {
    final viewInsets = MediaQuery.viewInsetsOf(context).bottom;
    final hasBothDebts =
        widget.account.usd.hasDebt && widget.account.zig.hasDebt;

    return SingleChildScrollView(
      padding: EdgeInsets.fromLTRB(20, 0, 20, 24 + viewInsets),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        mainAxisSize: MainAxisSize.min,
        children: [
          Text(
            'WhatsApp Reminder',
            style: Theme.of(context)
                .textTheme
                .titleLarge
                ?.copyWith(fontWeight: FontWeight.w800),
          ),
          const SizedBox(height: 4),
          Text(
            'Review the message before sharing. Nothing is sent automatically.',
            style: Theme.of(context).textTheme.bodySmall,
          ),
          const SizedBox(height: 14),
          if (hasBothDebts) ...[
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
                  _messageController.text = _compose();
                  _statusMessage = null;
                });
              },
            ),
            const SizedBox(height: 12),
          ],
          TextField(
            controller: _messageController,
            maxLines: 7,
            decoration: const InputDecoration(
              labelText: 'Reminder message',
              alignLabelWithHint: true,
            ),
          ),
          if (_statusMessage != null) ...[
            const SizedBox(height: 10),
            Text(
              _statusMessage!,
              style: TextStyle(
                fontSize: 13,
                color: _isError ? AppTheme.dangerRed : AppTheme.positiveGreen,
                fontWeight: FontWeight.w600,
              ),
            ),
          ],
          const SizedBox(height: 16),
          FilledButton.icon(
            onPressed: _openWhatsApp,
            icon: const Icon(Icons.share_outlined),
            label: const Text('Share via WhatsApp'),
          ),
          const SizedBox(height: 10),
          Row(
            children: [
              Expanded(
                child: OutlinedButton.icon(
                  onPressed: () => _copyText(
                    _messageController.text.trim(),
                    'Reminder message copied.',
                  ),
                  icon: const Icon(Icons.copy_outlined),
                  label: const Text('Copy Message'),
                ),
              ),
              const SizedBox(width: 10),
              Expanded(
                child: OutlinedButton.icon(
                  onPressed: () {
                    try {
                      final uri = WhatsAppReminderHelper.buildShareUri(
                        rawPhone: widget.account.customer.phone,
                        message: _messageController.text.trim(),
                      );
                      _copyText(uri.toString(), 'WhatsApp share link copied.');
                    } catch (e) {
                      setState(() {
                        _isError = true;
                        _statusMessage = e
                            .toString()
                            .replaceFirst('Invalid argument(s): ', '');
                      });
                    }
                  },
                  icon: const Icon(Icons.link),
                  label: const Text('Copy Link'),
                ),
              ),
            ],
          ),
        ],
      ),
    );
  }
}
