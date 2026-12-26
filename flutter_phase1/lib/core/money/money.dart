import 'package:intl/intl.dart';

/// Supported separate currency ledgers (MVP spec §6.1).
/// Never add USD and ZiG values together.
enum CurrencyCode {
  usd('USD', r'US$', 'US Dollar (USD)'),
  zig('ZIG', 'ZiG ', 'Zimbabwe Gold (ZiG)');

  const CurrencyCode(this.code, this.symbol, this.label);

  final String code;
  final String symbol;
  final String label;

  static CurrencyCode fromCode(String raw) {
    return CurrencyCode.values.firstWhere(
      (c) => c.code.toUpperCase() == raw.toUpperCase(),
      orElse: () => CurrencyCode.usd,
    );
  }
}

/// Pure integer minor-unit money helpers (no floating-point storage/math).
class MoneyUtils {
  const MoneyUtils._();

  static final NumberFormat _thousands = NumberFormat('#,##0', 'en_US');

  /// Formats integer minor units (e.g. 1050 -> "US$10.50" or "ZiG 10.50").
  static String format(
    int minorUnits,
    CurrencyCode currency, {
    bool showPlus = false,
  }) {
    final sign = minorUnits < 0
        ? '-'
        : (showPlus && minorUnits > 0 ? '+' : '');
    final abs = minorUnits.abs();
    final major = abs ~/ 100;
    final cents = (abs % 100).toString().padLeft(2, '0');
    return '$sign${currency.symbol}${_thousands.format(major)}.$cents';
  }

  /// Plain decimal string for text field prefill (e.g. 1050 -> "10.50").
  static String toPlainInput(int minorUnits) {
    final abs = minorUnits.abs();
    final major = abs ~/ 100;
    final cents = (abs % 100).toString().padLeft(2, '0');
    final sign = minorUnits < 0 ? '-' : '';
    return '$sign$major.$cents';
  }

  /// Safely parses decimal user input into integer minor units using string
  /// arithmetic (avoids binary floating-point rounding drift).
  /// Returns null when invalid or negative (unless [allowNegative] is true).
  static int? parseToMinor(String input, {bool allowNegative = false}) {
    var cleaned = input
        .trim()
        .replaceAll(',', '')
        .replaceAll(r'$', '')
        .replaceAll(RegExp(r'zig', caseSensitive: false), '')
        .trim();
    if (cleaned.isEmpty) return null;

    var negative = false;
    if (cleaned.startsWith('-')) {
      if (!allowNegative) return null;
      negative = true;
      cleaned = cleaned.substring(1).trim();
    } else if (cleaned.startsWith('+')) {
      cleaned = cleaned.substring(1).trim();
    }

    final match = RegExp(r'^(\d+)(?:\.(\d+))?$').firstMatch(cleaned);
    if (match == null) return null;

    final majorPart = int.tryParse(match.group(1)!);
    if (majorPart == null) return null;

    final fracRaw = match.group(2) ?? '';
    final paddedFrac = fracRaw.padRight(3, '0');
    var cents = int.parse(paddedFrac.substring(0, 2));
    final thirdDigit = int.parse(paddedFrac[2]);
    if (thirdDigit >= 5) {
      cents += 1;
    }

    final total = majorPart * 100 + cents;
    return negative ? -total : total;
  }
}

/// Stock movement audit types (aligned with `stock_movements.movement_type` CHECK constraint).
enum StockMovementType {
  opening('OPENING', 'Opening Stock', false),
  restock('RESTOCK', 'Restock', false),
  sale('SALE', 'Sale', true),
  damaged('DAMAGED', 'Damaged Goods', true),
  expired('EXPIRED', 'Expired Goods', true),
  spilled('SPILLED', 'Spilled Goods', true),
  spoiled('SPOILED', 'Spoiled Goods', true),
  adjustment('ADJUSTMENT', 'Stock Adjustment', false),
  customerReturn('RETURN', 'Customer Return', false),
  reversal('REVERSAL', 'Sale Reversal', false),
  transferOut('TRANSFER_OUT', 'Branch Transfer Out', true),
  transferIn('TRANSFER_IN', 'Branch Transfer In', false);

  const StockMovementType(this.code, this.label, this.isOutflow);

  final String code;
  final String label;
  final bool isOutflow;

  bool get isWastage =>
      this == StockMovementType.damaged ||
      this == StockMovementType.expired ||
      this == StockMovementType.spilled ||
      this == StockMovementType.spoiled;

  static const List<StockMovementType> wastageTypes = [
    StockMovementType.damaged,
    StockMovementType.expired,
    StockMovementType.spilled,
    StockMovementType.spoiled,
  ];

  static StockMovementType fromCode(String raw) {
    return StockMovementType.values.firstWhere(
      (t) => t.code.toUpperCase() == raw.toUpperCase(),
      orElse: () => StockMovementType.adjustment,
    );
  }
}

/// Standard retail units tailored for Zimbabwean tuckshops.
enum ProductUnit {
  pieces('pcs', 'Pieces'),
  bottles('bottles', 'Bottles'),
  packets('packets', 'Packets'),
  kilograms('kg', 'Kilograms'),
  grams('g', 'Grams'),
  litres('L', 'Litres'),
  millilitres('ml', 'Millilitres'),
  cans('cans', 'Cans'),
  loaves('loaves', 'Loaves'),
  boxes('boxes', 'Boxes'),
  sachets('sachets', 'Sachets'),
  trays('trays', 'Trays');

  const ProductUnit(this.code, this.label);

  final String code;
  final String label;

  static String labelFor(String raw) {
    final normalized = raw.trim().toLowerCase();
    for (final unit in ProductUnit.values) {
      if (unit.code.toLowerCase() == normalized ||
          unit.label.toLowerCase() == normalized) {
        return unit.label;
      }
    }
    return raw;
  }
}

