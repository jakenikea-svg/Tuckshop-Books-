import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../app/theme.dart';
import '../../../core/database/database_providers.dart';
import '../../../core/money/money.dart';

/// Clean offline first-launch shop setup card so users immediately create a real
/// shop row in Drift (no hardcoded/demo shop data is ever injected).
class ShopSetupCard extends ConsumerStatefulWidget {
  const ShopSetupCard({super.key});

  @override
  ConsumerState<ShopSetupCard> createState() => _ShopSetupCardState();
}

class _ShopSetupCardState extends ConsumerState<ShopSetupCard> {
  final _formKey = GlobalKey<FormState>();
  final _ownerController = TextEditingController();
  final _shopController = TextEditingController();
  final _phoneController = TextEditingController();
  CurrencyCode _defaultCurrency = CurrencyCode.usd;
  bool _saving = false;
  String? _error;

  @override
  void dispose() {
    _ownerController.dispose();
    _shopController.dispose();
    _phoneController.dispose();
    super.dispose();
  }

  Future<void> _submit() async {
    if (!_formKey.currentState!.validate()) return;
    setState(() {
      _saving = true;
      _error = null;
    });
    try {
      await ref.read(shopDaoProvider).createShopWithOpeningBalances(
            ownerName: _ownerController.text,
            phone: _phoneController.text,
            shopName: _shopController.text,
            defaultCurrency: _defaultCurrency.code,
            openingUsdCashMinor: 0,
            openingUsdMobileMinor: 0,
            openingZigCashMinor: 0,
            openingZigMobileMinor: 0,
          );
    } catch (e) {
      setState(() => _error = e.toString());
    } finally {
      if (mounted) setState(() => _saving = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    return Card(
      child: Padding(
        padding: const EdgeInsets.all(20),
        child: Form(
          key: _formKey,
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Row(
                children: [
                  Container(
                    padding: const EdgeInsets.all(10),
                    decoration: BoxDecoration(
                      color: AppTheme.emeraldContainer,
                      borderRadius: BorderRadius.circular(14),
                    ),
                    child: const Icon(
                      Icons.storefront_outlined,
                      color: AppTheme.primaryEmerald,
                    ),
                  ),
                  const SizedBox(width: 12),
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          'Set up your tuckshop',
                          style: Theme.of(context)
                              .textTheme
                              .titleMedium
                              ?.copyWith(fontWeight: FontWeight.w700),
                        ),
                        Text(
                          'Saved offline on this phone using Drift SQLite.',
                          style: Theme.of(context).textTheme.bodySmall,
                        ),
                      ],
                    ),
                  ),
                ],
              ),
              const SizedBox(height: 16),
              TextFormField(
                controller: _shopController,
                textCapitalization: TextCapitalization.words,
                decoration: const InputDecoration(
                  labelText: 'Shop name',
                  hintText: 'e.g. Mbare Corner Tuckshop',
                ),
                validator: (v) =>
                    (v == null || v.trim().isEmpty) ? 'Enter shop name.' : null,
              ),
              const SizedBox(height: 12),
              TextFormField(
                controller: _ownerController,
                textCapitalization: TextCapitalization.words,
                decoration: const InputDecoration(
                  labelText: 'Owner full name',
                ),
                validator: (v) => (v == null || v.trim().isEmpty)
                    ? 'Enter owner name.'
                    : null,
              ),
              const SizedBox(height: 12),
              TextFormField(
                controller: _phoneController,
                keyboardType: TextInputType.phone,
                decoration: const InputDecoration(
                  labelText: 'Phone number',
                  hintText: '+263 7...',
                ),
                validator: (v) => (v == null || v.trim().isEmpty)
                    ? 'Enter phone number.'
                    : null,
              ),
              const SizedBox(height: 12),
              SegmentedButton<CurrencyCode>(
                segments: const [
                  ButtonSegment(
                    value: CurrencyCode.usd,
                    label: Text('Default: USD'),
                  ),
                  ButtonSegment(
                    value: CurrencyCode.zig,
                    label: Text('Default: ZiG'),
                  ),
                ],
                selected: {_defaultCurrency},
                onSelectionChanged: (sel) =>
                    setState(() => _defaultCurrency = sel.first),
              ),
              if (_error != null) ...[
                const SizedBox(height: 10),
                Text(
                  _error!,
                  style: const TextStyle(color: AppTheme.dangerRed),
                ),
              ],
              const SizedBox(height: 16),
              FilledButton.icon(
                onPressed: _saving ? null : _submit,
                icon: _saving
                    ? const SizedBox(
                        width: 18,
                        height: 18,
                        child: CircularProgressIndicator(
                          strokeWidth: 2,
                          color: Colors.white,
                        ),
                      )
                    : const Icon(Icons.check_circle_outline),
                label: const Text('Create Shop & Start'),
              ),
            ],
          ),
        ),
      ),
    );
  }
}
