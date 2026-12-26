import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:tuckshop_books/app/app.dart';
import 'package:tuckshop_books/core/config/env_config.dart';

void main() {
  test('EnvConfig defaults to unconfigured when dart-defines are omitted', () {
    expect(EnvConfig.isSupabaseConfigured, isFalse);
  });

  testWidgets('App shell renders all five main navigation sections',
      (tester) async {
    await tester.pumpWidget(
      const ProviderScope(
        child: TuckshopBooksApp(),
      ),
    );
    await tester.pumpAndSettle();

    expect(find.text('Home'), findsOneWidget);
    expect(find.text('Sell'), findsOneWidget);
    expect(find.text('Stock'), findsOneWidget);
    expect(find.text('Debts'), findsOneWidget);
    expect(find.text('More'), findsOneWidget);
  });
}
