import '../money/money.dart';

/// Builds reviewable WhatsApp reminder messages and `https://wa.me/...` share links.
///
/// Safety rule: this helper NEVER sends messages automatically. The UI always
/// shows the generated text so the shop owner explicitly reviews and taps Share.
class WhatsAppReminderHelper {
  const WhatsAppReminderHelper._();

  /// Normalizes Zimbabwean and international phone numbers to digits-only format
  /// required by `wa.me` (e.g. `0771 234 567` -> `263771234567`).
  /// Returns null when the input cannot produce a plausible phone number.
  static String? normalizePhone(String raw) {
    final digits = raw.replaceAll(RegExp(r'\D'), '');
    if (digits.isEmpty) return null;

    if (digits.startsWith('00') && digits.length > 9) {
      return digits.substring(2);
    }
    if (digits.startsWith('263') && digits.length >= 11) {
      return digits;
    }
    if (digits.startsWith('0') && digits.length == 10) {
      return '263${digits.substring(1)}';
    }
    if (digits.length == 9 && digits.startsWith('7')) {
      return '263$digits';
    }
    if (digits.length >= 8 && digits.length <= 15) {
      return digits;
    }
    return null;
  }

  /// Generates a polite reminder for a SINGLE currency ledger (USD or ZiG).
  /// Never combines USD and ZiG into one figure.
  static String buildMessage({
    required String shopName,
    required String customerName,
    required CurrencyCode currency,
    required int outstandingMinor,
    required int unpaidCount,
    int overdueCount = 0,
    String? customNote,
  }) {
    final formattedAmount = MoneyUtils.format(outstandingMinor, currency);
    final txLabel = unpaidCount == 1
        ? '1 unpaid credit sale'
        : '$unpaidCount unpaid credit sales';

    final buffer = StringBuffer()
      ..writeln('Hello $customerName,')
      ..writeln()
      ..writeln(
        'This is a friendly reminder from $shopName regarding your ${currency.code} credit account.',
      )
      ..writeln('Outstanding balance: $formattedAmount ($txLabel).');

    if (overdueCount > 0) {
      final overdueLabel = overdueCount == 1
          ? '1 balance is currently overdue.'
          : '$overdueCount balances are currently overdue.';
      buffer.writeln(overdueLabel);
    }

    final note = customNote?.trim() ?? '';
    if (note.isNotEmpty) {
      buffer
        ..writeln()
        ..writeln(note);
    }

    buffer
      ..writeln()
      ..write('Thank you for your continued support!');

    return buffer.toString();
  }

  /// Builds a WhatsApp share link (`https://wa.me/<phone>?text=<encoded>`).
  /// Throws [ArgumentError] if the phone number is invalid.
  static Uri buildShareUri({
    required String rawPhone,
    required String message,
  }) {
    final normalized = normalizePhone(rawPhone);
    if (normalized == null) {
      throw ArgumentError(
        'Enter a valid phone number (e.g. 0771 234 567 or +263771234567) to share on WhatsApp.',
      );
    }
    return Uri.https(
      'wa.me',
      '/$normalized',
      {'text': message},
    );
  }
}
