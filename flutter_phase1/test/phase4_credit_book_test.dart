import 'dart:io';

import 'package:drift/native.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:path/path.dart' as p;
import 'package:tuckshop_books/core/database/app_database.dart';
import 'package:tuckshop_books/core/database/daos/sales_dao.dart';
import 'package:tuckshop_books/core/money/money.dart';
import 'package:tuckshop_books/core/whatsapp/whatsapp_reminder.dart';

void main() {
  late AppDatabase db;
  late Shop shop;
  late User owner;
  late Product usdSugar;
  late Product zigOil;

  setUp(() async {
    db = AppDatabase(NativeDatabase.memory());
    shop = await db.shopDao.createShopWithOpeningBalances(
      ownerName: 'Tendai Moyo',
      phone: '+263771234567',
      shopName: 'Mbare Corner Tuckshop',
      defaultCurrency: 'USD',
      openingUsdCashMinor: 5000,
      openingUsdMobileMinor: 0,
      openingZigCashMinor: 20000,
      openingZigMobileMinor: 0,
    );
    owner = (await db.shopDao.watchPrimaryUser().first)!;

    usdSugar = await db.productDao.addProduct(
      shopId: shop.id,
      name: 'Sugar 2kg',
      category: 'Groceries',
      unit: ProductUnit.packets.code,
      currency: CurrencyCode.usd,
      costPriceMinor: 150,
      sellingPriceMinor: 200, // US$2.00 each
      openingQuantity: 100,
      lowStockLevel: 5,
    );
    zigOil = await db.productDao.addProduct(
      shopId: shop.id,
      name: 'Cooking Oil 2L',
      category: 'Groceries',
      unit: ProductUnit.bottles.code,
      currency: CurrencyCode.zig,
      costPriceMinor: 4000,
      sellingPriceMinor: 5000, // ZiG 50.00 each
      openingQuantity: 50,
      lowStockLevel: 5,
    );
  });

  tearDown(() async {
    await db.close();
  });

  test('adds, edits, and safely deactivates customers while preserving history',
      () async {
    final customer = await db.customerDao.addCustomer(
      shopId: shop.id,
      userId: owner.id,
      name: 'Tatenda Moyo',
      phone: '0771 234 567',
      address: 'House 14, Glen View',
      notes: 'Pays Fridays',
    );
    expect(customer.createdAt.isUtc, isTrue);

    final updated = await db.customerDao.updateCustomer(
      existing: customer,
      userId: owner.id,
      name: 'Tatenda M. Moyo',
      phone: '+263771234567',
      address: 'House 18, Glen View 3',
      notes: 'Prefers EcoCash',
    );
    expect(updated.name, equals('Tatenda M. Moyo'));
    expect(updated.address, equals('House 18, Glen View 3'));
    expect(updated.version, equals(2));

    // Give customer a credit sale before deactivating
    await db.salesDao.recordSale(
      shopId: shop.id,
      userId: owner.id,
      currency: CurrencyCode.usd,
      cartLines: [CartLineInput(productId: usdSugar.id, quantity: 3)],
      payment: SalePaymentInput(
        cashPaidMinor: 0,
        mobilePaidMinor: 0,
        customerId: customer.id,
      ),
      idempotencyKey: 'sale_deact_1',
    );

    await db.customerDao.deactivateCustomer(customer: updated, userId: owner.id);
    final activeOnly = await db.customerDao
        .watchCustomers(shop.id, includeInactive: false)
        .first;
    expect(activeOnly.any((c) => c.id == customer.id), isFalse);

    final snapshot = await db.customerDao.loadCreditBook(shop.id);
    final account =
        snapshot.accounts.firstWhere((a) => a.customer.id == customer.id);
    expect(account.usd.outstandingMinor, equals(600));
    expect(account.usd.sales, hasLength(1));
  });

  test('example scenario: \$20 debt with \$8 cash repayment leaves \$12',
      () async {
    final customer = await db.customerDao.addCustomer(
      shopId: shop.id,
      userId: owner.id,
      name: 'Rudo Ncube',
      phone: '0772000111',
    );

    // 10 units @ US$2.00 = US$20.00 credit sale
    final sale = await db.salesDao.recordSale(
      shopId: shop.id,
      userId: owner.id,
      currency: CurrencyCode.usd,
      cartLines: [CartLineInput(productId: usdSugar.id, quantity: 10)],
      payment: SalePaymentInput(
        cashPaidMinor: 0,
        mobilePaidMinor: 0,
        customerId: customer.id,
      ),
      idempotencyKey: 'sale_20_usd',
    );

    final receipt = await db.customerDao.recordRepayment(
      shopId: shop.id,
      userId: owner.id,
      customerId: customer.id,
      currency: CurrencyCode.usd,
      cashPaidMinor: 800,
      mobilePaidMinor: 0,
      saleId: sale.id,
      note: 'Partial cash repayment',
    );

    expect(receipt.originalDebtMinor, equals(2000));
    expect(receipt.totalRepaidMinor, equals(800));
    expect(receipt.remainingBalanceMinor, equals(1200));
    expect(receipt.receiptNumber, startsWith('RP-'));

    final snapshot = await db.customerDao.loadCreditBook(shop.id);
    final account =
        snapshot.accounts.firstWhere((a) => a.customer.id == customer.id);
    expect(account.usd.totalCreditIssuedMinor, equals(2000));
    expect(account.usd.totalRepaymentsMinor, equals(800));
    expect(account.usd.outstandingMinor, equals(1200));
    expect(account.usd.unpaidTransactionCount, equals(1));
    expect(account.usd.lastPaymentDate, isNotNull);
  });

  test('supports full, mixed repayments, overpayment guard, and non-destructive reversal',
      () async {
    final customer = await db.customerDao.addCustomer(
      shopId: shop.id,
      userId: owner.id,
      name: 'Farai Dube',
      phone: '0783444555',
    );

    // US$10.00 sale, US$2.00 paid cash at checkout => US$8.00 debt
    final sale = await db.salesDao.recordSale(
      shopId: shop.id,
      userId: owner.id,
      currency: CurrencyCode.usd,
      cartLines: [CartLineInput(productId: usdSugar.id, quantity: 5)],
      payment: SalePaymentInput(
        cashPaidMinor: 200,
        mobilePaidMinor: 0,
        customerId: customer.id,
      ),
      idempotencyKey: 'sale_mixed_1',
    );

    // Mixed repayment: US$3.00 cash + US$2.00 mobile = US$5.00 => US$3.00 left
    final mixed = await db.customerDao.recordRepayment(
      shopId: shop.id,
      userId: owner.id,
      customerId: customer.id,
      currency: CurrencyCode.usd,
      cashPaidMinor: 300,
      mobilePaidMinor: 200,
      saleId: sale.id,
      note: 'Cash + EcoCash',
    );
    expect(mixed.isMixed, isTrue);
    expect(mixed.remainingBalanceMinor, equals(300));

    // Overpayment blocked (trying to pay US$4.00 when US$3.00 owed)
    expect(
      () => db.customerDao.recordRepayment(
        shopId: shop.id,
        userId: owner.id,
        customerId: customer.id,
        currency: CurrencyCode.usd,
        cashPaidMinor: 400,
        mobilePaidMinor: 0,
        saleId: sale.id,
      ),
      throwsA(isA<StateError>()),
    );

    // Reverse mixed repayment -> restores full US$8.00 balance while keeping row
    await db.customerDao.reverseRepayment(
      shopId: shop.id,
      userId: owner.id,
      groupKey: mixed.groupId,
      reason: 'Wrong customer selected',
    );
    var snapshot = await db.customerDao.loadCreditBook(shop.id);
    var account =
        snapshot.accounts.firstWhere((a) => a.customer.id == customer.id);
    expect(account.usd.outstandingMinor, equals(800));
    expect(account.usd.repayments.single.isReversed, isTrue);

    // Full repayment clears debt
    final full = await db.customerDao.recordRepayment(
      shopId: shop.id,
      userId: owner.id,
      customerId: customer.id,
      currency: CurrencyCode.usd,
      cashPaidMinor: 0,
      mobilePaidMinor: 800,
      saleId: sale.id,
    );
    expect(full.isSettled, isTrue);
    snapshot = await db.customerDao.loadCreditBook(shop.id);
    account =
        snapshot.accounts.firstWhere((a) => a.customer.id == customer.id);
    expect(account.usd.outstandingMinor, equals(0));
    expect(account.usd.unpaidTransactionCount, equals(0));
  });

  test('tracks multiple debts, overdue status, and FIFO unlinked repayments',
      () async {
    final customer = await db.customerDao.addCustomer(
      shopId: shop.id,
      userId: owner.id,
      name: 'Nyasha Chirwa',
      phone: '0712555666',
    );

    // Debt 1: US$4.00, due yesterday (overdue!)
    await db.salesDao.recordSale(
      shopId: shop.id,
      userId: owner.id,
      currency: CurrencyCode.usd,
      cartLines: [CartLineInput(productId: usdSugar.id, quantity: 2)],
      payment: SalePaymentInput(
        cashPaidMinor: 0,
        mobilePaidMinor: 0,
        customerId: customer.id,
      ),
      idempotencyKey: 'multi_1',
      dueDate: DateTime.now().toUtc().subtract(const Duration(days: 1)),
    );
    // Debt 2: US$6.00, due next week
    await db.salesDao.recordSale(
      shopId: shop.id,
      userId: owner.id,
      currency: CurrencyCode.usd,
      cartLines: [CartLineInput(productId: usdSugar.id, quantity: 3)],
      payment: SalePaymentInput(
        cashPaidMinor: 0,
        mobilePaidMinor: 0,
        customerId: customer.id,
      ),
      idempotencyKey: 'multi_2',
      dueDate: DateTime.now().toUtc().add(const Duration(days: 7)),
    );

    // Unlinked US$5.00 payment clears Debt 1 (US$4.00) and US$1.00 of Debt 2
    await db.customerDao.recordRepayment(
      shopId: shop.id,
      userId: owner.id,
      customerId: customer.id,
      currency: CurrencyCode.usd,
      cashPaidMinor: 500,
      mobilePaidMinor: 0,
    );

    final snapshot = await db.customerDao.loadCreditBook(shop.id);
    final account =
        snapshot.accounts.firstWhere((a) => a.customer.id == customer.id);
    expect(account.usd.totalCreditIssuedMinor, equals(1000));
    expect(account.usd.totalRepaymentsMinor, equals(500));
    expect(account.usd.outstandingMinor, equals(500));
    expect(account.usd.unpaidTransactionCount, equals(1));
    expect(account.usd.overdueTransactionCount, equals(0));
  });

  test('keeps USD and ZiG debts strictly separated', () async {
    final customer = await db.customerDao.addCustomer(
      shopId: shop.id,
      userId: owner.id,
      name: 'Blessing Sibanda',
      phone: '0779888777',
    );

    await db.salesDao.recordSale(
      shopId: shop.id,
      userId: owner.id,
      currency: CurrencyCode.usd,
      cartLines: [CartLineInput(productId: usdSugar.id, quantity: 4)], // US$8.00
      payment: SalePaymentInput(
        cashPaidMinor: 0,
        mobilePaidMinor: 0,
        customerId: customer.id,
      ),
      idempotencyKey: 'sep_usd',
    );
    await db.salesDao.recordSale(
      shopId: shop.id,
      userId: owner.id,
      currency: CurrencyCode.zig,
      cartLines: [CartLineInput(productId: zigOil.id, quantity: 2)], // ZiG 100.00
      payment: SalePaymentInput(
        cashPaidMinor: 0,
        mobilePaidMinor: 0,
        customerId: customer.id,
      ),
      idempotencyKey: 'sep_zig',
    );

    final snapshot = await db.customerDao.loadCreditBook(shop.id);
    expect(snapshot.usdTotals.outstandingMinor, equals(800));
    expect(snapshot.zigTotals.outstandingMinor, equals(10000));
  });

  test('generates WhatsApp reminder message and normalized wa.me share URI',
      () {
    expect(
      WhatsAppReminderHelper.normalizePhone('0771 234 567'),
      equals('263771234567'),
    );
    expect(
      WhatsAppReminderHelper.normalizePhone('+263-78-555-9999'),
      equals('263785559999'),
    );
    expect(WhatsAppReminderHelper.normalizePhone('abc'), isNull);

    final msg = WhatsAppReminderHelper.buildMessage(
      shopName: 'Mbare Corner Tuckshop',
      customerName: 'Rudo',
      currency: CurrencyCode.usd,
      outstandingMinor: 1200,
      unpaidCount: 1,
      overdueCount: 1,
    );
    expect(msg, contains(r'US$12.00'));
    expect(msg, contains('USD'));
    expect(msg, contains('Mbare Corner Tuckshop'));
    expect(msg, contains('overdue'));

    final uri = WhatsAppReminderHelper.buildShareUri(
      rawPhone: '0771 234 567',
      message: msg,
    );
    expect(uri.scheme, equals('https'));
    expect(uri.host, equals('wa.me'));
    expect(uri.path, equals('/263771234567'));
    expect(uri.queryParameters['text'], equals(msg));
  });

  test('persists customers, debts, and repayments across database reopen',
      () async {
    final tempDir = await Directory.systemTemp.createTemp('tuckshop_phase4_');
    final dbFile = File(p.join(tempDir.path, 'tuckshop_phase4.sqlite'));
    try {
      final s1 = AppDatabase(NativeDatabase(dbFile));
      final s1Shop = await s1.shopDao.createShopWithOpeningBalances(
        ownerName: 'Owner',
        phone: '+263771000111',
        shopName: 'Avondale Tuckshop',
        defaultCurrency: 'USD',
        openingUsdCashMinor: 0,
        openingUsdMobileMinor: 0,
        openingZigCashMinor: 0,
        openingZigMobileMinor: 0,
      );
      final s1User = (await s1.shopDao.watchPrimaryUser().first)!;
      final item = await s1.productDao.addProduct(
        shopId: s1Shop.id,
        name: 'Flour 2kg',
        category: 'Groceries',
        unit: ProductUnit.packets.code,
        currency: CurrencyCode.usd,
        costPriceMinor: 200,
        sellingPriceMinor: 250,
        openingQuantity: 20,
        lowStockLevel: 4,
      );
      final cust = await s1.customerDao.addCustomer(
        shopId: s1Shop.id,
        userId: s1User.id,
        name: 'Chipo Banda',
        phone: '0773111222',
      );
      final sale = await s1.salesDao.recordSale(
        shopId: s1Shop.id,
        userId: s1User.id,
        currency: CurrencyCode.usd,
        cartLines: [CartLineInput(productId: item.id, quantity: 4)], // US$10.00
        payment: SalePaymentInput(
          cashPaidMinor: 0,
          mobilePaidMinor: 0,
          customerId: cust.id,
        ),
        idempotencyKey: 'persist_credit_1',
      );
      await s1.customerDao.recordRepayment(
        shopId: s1Shop.id,
        userId: s1User.id,
        customerId: cust.id,
        currency: CurrencyCode.usd,
        cashPaidMinor: 300,
        mobilePaidMinor: 200,
        saleId: sale.id,
      );
      await s1.close();

      final s2 = AppDatabase(NativeDatabase(dbFile));
      final snap = await s2.customerDao.loadCreditBook(s1Shop.id);
      final account =
          snap.accounts.firstWhere((a) => a.customer.id == cust.id);
      expect(account.usd.outstandingMinor, equals(500));
      expect(account.usd.totalRepaymentsMinor, equals(500));
      expect(account.usd.repayments.single.isMixed, isTrue);

      final health = await s2.runIntegrityCheck();
      expect(health.isHealthy, isTrue);
      await s2.close();
    } finally {
      if (await tempDir.exists()) {
        await tempDir.delete(recursive: true);
      }
    }
  });
}
