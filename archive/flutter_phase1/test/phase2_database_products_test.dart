import 'dart:io';

import 'package:drift/native.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:path/path.dart' as p;
import 'package:tuckshop_books/core/database/app_database.dart';
import 'package:tuckshop_books/core/money/money.dart';

void main() {
  late AppDatabase db;
  late Shop shop;

  setUp(() async {
    db = AppDatabase(NativeDatabase.memory());
    shop = await db.shopDao.createShopWithOpeningBalances(
      ownerName: 'Tendai Moyo',
      phone: '+263771234567',
      shopName: 'Mbare Corner Tuckshop',
      defaultCurrency: 'USD',
      openingUsdCashMinor: 5000,
      openingUsdMobileMinor: 0,
      openingZigCashMinor: 10000,
      openingZigMobileMinor: 0,
    );
  });

  tearDown(() async {
    await db.close();
  });

  test('seeds USD & ZiG currency types and default categories offline',
      () async {
    final currencies = await db.productDao.watchCurrencyTypes().first;
    expect(currencies.map((c) => c.code), containsAll(['USD', 'ZIG']));

    final categories = await db.productDao.watchCategories(shop.id).first;
    expect(categories, isNotEmpty);
    expect(
      categories.map((c) => c.name),
      containsAll(['Beverages', 'Bread & Bakery', 'Groceries']),
    );

    final health = await db.runIntegrityCheck();
    expect(health.isHealthy, isTrue);
  });

  test('adds USD & ZiG products with UUIDs, integer minor units, and opening stock',
      () async {
    final bread = await db.productDao.addProduct(
      shopId: shop.id,
      name: 'White Bread Loaf',
      category: 'Bread & Bakery',
      unit: ProductUnit.loaves.code,
      currency: CurrencyCode.usd,
      costPriceMinor: 85,
      sellingPriceMinor: 100,
      openingQuantity: 20,
      lowStockLevel: 5,
    );
    final juice = await db.productDao.addProduct(
      shopId: shop.id,
      name: 'Orange Juice 500ml',
      category: 'Beverages',
      unit: ProductUnit.bottles.code,
      currency: CurrencyCode.zig,
      costPriceMinor: 1500,
      sellingPriceMinor: 2000,
      openingQuantity: 12,
      lowStockLevel: 4,
    );

    expect(bread.id, isNot(equals(juice.id)));
    expect(bread.shopId, equals(shop.id));
    expect(bread.currency, equals('USD'));
    expect(juice.currency, equals('ZIG'));
    expect(bread.costPrice, equals(85));
    expect(bread.sellingPrice, equals(100));
    expect(bread.quantity, equals(20));
    expect(bread.createdAt.isUtc, isTrue);
    expect(bread.categoryId, isNotNull);

    final breadMovements =
        await db.productDao.watchStockMovementsForProduct(bread.id).first;
    expect(breadMovements, hasLength(1));
    expect(breadMovements.first.movementType, equals('OPENING'));
    expect(breadMovements.first.quantityChange, equals(20));
  });

  test('edits product details without silently changing stock quantity or history',
      () async {
    final item = await db.productDao.addProduct(
      shopId: shop.id,
      name: 'Sugar 2kg',
      category: 'Groceries',
      unit: ProductUnit.kilograms.code,
      currency: CurrencyCode.usd,
      costPriceMinor: 180,
      sellingPriceMinor: 230,
      openingQuantity: 15,
      lowStockLevel: 3,
    );

    final updated = await db.productDao.updateProduct(
      existing: item,
      name: 'Brown Sugar 2kg',
      category: 'Groceries',
      categoryId: item.categoryId,
      unit: ProductUnit.packets.code,
      currency: CurrencyCode.usd,
      costPriceMinor: 190,
      sellingPriceMinor: 250,
      lowStockLevel: 5,
    );

    expect(updated.name, equals('Brown Sugar 2kg'));
    expect(updated.unit, equals('packets'));
    expect(updated.costPrice, equals(190));
    expect(updated.sellingPrice, equals(250));
    expect(updated.lowStockLevel, equals(5));
    expect(updated.quantity, equals(15));
    expect(updated.version, equals(2));

    final movements =
        await db.productDao.watchStockMovementsForProduct(item.id).first;
    expect(movements, hasLength(1));
  });

  test('safely deactivates and restores a product while preserving history',
      () async {
    final item = await db.productDao.addProduct(
      shopId: shop.id,
      name: 'Salt 500g',
      category: 'Groceries',
      unit: ProductUnit.packets.code,
      currency: CurrencyCode.usd,
      costPriceMinor: 30,
      sellingPriceMinor: 50,
      openingQuantity: 10,
      lowStockLevel: 2,
    );

    await db.productDao.deactivateProduct(item);
    final archived = await db.productDao.watchProductById(item.id).first;
    expect(archived, isNotNull);
    expect(archived!.isActive, isFalse);

    final activeOnly = await db.productDao
        .watchProducts(shop.id, includeInactive: false)
        .first;
    expect(activeOnly.any((p) => p.id == item.id), isFalse);

    final movements =
        await db.productDao.watchStockMovementsForProduct(item.id).first;
    expect(movements, hasLength(1));

    await db.productDao.restoreProduct(archived);
    final restored = await db.productDao.watchProductById(item.id).first;
    expect(restored!.isActive, isTrue);
  });

  test('records stock additions, reductions, wastage, and calculates exact ledger balance',
      () async {
    final soda = await db.productDao.addProduct(
      shopId: shop.id,
      name: 'Cola 500ml',
      category: 'Beverages',
      unit: ProductUnit.bottles.code,
      currency: CurrencyCode.usd,
      costPriceMinor: 60,
      sellingPriceMinor: 100,
      openingQuantity: 10,
      lowStockLevel: 6,
    );

    // Addition (+15 -> 25)
    await db.productDao.recordStockAddition(
      product: soda,
      quantity: 15,
      reason: 'Wholesaler crate delivery',
    );
    // Reduction (-5 -> 20)
    await db.productDao.recordStockReduction(
      product: soda,
      quantity: 5,
      reason: 'Count correction',
    );
    // Wastage: damaged (-2 -> 18) & expired (-13 -> 5, triggers low stock!)
    await db.productDao.recordWastage(
      product: soda,
      wastageType: StockMovementType.damaged,
      quantity: 2,
      reason: 'Dropped crate',
    );
    await db.productDao.recordWastage(
      product: soda,
      wastageType: StockMovementType.expired,
      quantity: 13,
      reason: 'Past expiry date',
    );

    final check = await db.productDao.reconcileStockBalance(soda.id);
    expect(check.cachedQuantity, equals(5));
    expect(check.ledgerBalance, equals(5));
    expect(check.isConsistent, isTrue);

    final lowStock = await db.productDao.watchLowStockProducts(shop.id).first;
    expect(lowStock.map((p) => p.id), contains(soda.id));

    // Reject reduction below zero when allowNegativeStock is false
    final current = await db.productDao.watchProductById(soda.id).first;
    expect(
      () => db.productDao.recordStockReduction(
        product: current!,
        quantity: 6,
        reason: 'Too large reduction',
      ),
      throwsA(isA<StateError>()),
    );

    final movements =
        await db.productDao.watchStockMovementsForProduct(soda.id).first;
    expect(movements, hasLength(5));
  });

  test('keeps USD and ZiG product ledgers strictly separated', () async {
    await db.productDao.addProduct(
      shopId: shop.id,
      name: 'Maize Meal 10kg (USD)',
      category: 'Groceries',
      unit: ProductUnit.kilograms.code,
      currency: CurrencyCode.usd,
      costPriceMinor: 600,
      sellingPriceMinor: 750,
      openingQuantity: 4,
      lowStockLevel: 2,
    );
    await db.productDao.addProduct(
      shopId: shop.id,
      name: 'Cooking Oil 2L (ZiG)',
      category: 'Groceries',
      unit: ProductUnit.bottles.code,
      currency: CurrencyCode.zig,
      costPriceMinor: 4500,
      sellingPriceMinor: 5200,
      openingQuantity: 3,
      lowStockLevel: 1,
    );

    final all = await db.productDao.watchProducts(shop.id).first;
    final usdCostTotal = all
        .where((p) => p.currency == 'USD')
        .fold<int>(0, (sum, p) => sum + p.quantity * p.costPrice);
    final zigCostTotal = all
        .where((p) => p.currency == 'ZIG')
        .fold<int>(0, (sum, p) => sum + p.quantity * p.costPrice);

    expect(usdCostTotal, equals(2400)); // US$24.00
    expect(zigCostTotal, equals(13500)); // ZiG 135.00
    expect(MoneyUtils.format(usdCostTotal, CurrencyCode.usd), r'US$24.00');
    expect(MoneyUtils.format(zigCostTotal, CurrencyCode.zig), 'ZiG 135.00');
  });

  test('manages categories safely without duplicates or data loss', () async {
    final created = await db.productDao.addCategory(
      shopId: shop.id,
      name: 'Frozen Foods',
    );
    expect(
      () => db.productDao.addCategory(
        shopId: shop.id,
        name: 'frozen foods',
      ),
      throwsA(isA<ArgumentError>()),
    );

    final product = await db.productDao.addProduct(
      shopId: shop.id,
      name: 'Chicken Cuts 1kg',
      category: created.name,
      categoryId: created.id,
      unit: ProductUnit.kilograms.code,
      currency: CurrencyCode.usd,
      costPriceMinor: 350,
      sellingPriceMinor: 450,
      openingQuantity: 6,
      lowStockLevel: 2,
    );

    await db.productDao.renameCategory(
      existing: created,
      newName: 'Chilled & Frozen',
    );
    final updatedProduct =
        await db.productDao.watchProductById(product.id).first;
    expect(updatedProduct!.category, equals('Chilled & Frozen'));

    await db.productDao.toggleCategoryActive(created);
    final activeCategories = await db.productDao.watchCategories(shop.id).first;
    expect(activeCategories.any((c) => c.id == created.id), isFalse);
  });

  test('rejects invalid prices and zero-delta stock movements', () async {
    expect(
      () => db.productDao.addProduct(
        shopId: shop.id,
        name: 'Bad Price Item',
        category: 'General',
        unit: ProductUnit.pieces.code,
        currency: CurrencyCode.usd,
        costPriceMinor: -10,
        sellingPriceMinor: 50,
        openingQuantity: 1,
        lowStockLevel: 1,
      ),
      throwsA(isA<ArgumentError>()),
    );
    final item = await db.productDao.addProduct(
      shopId: shop.id,
      name: 'Water 500ml',
      category: 'Beverages',
      unit: ProductUnit.bottles.code,
      currency: CurrencyCode.usd,
      costPriceMinor: 25,
      sellingPriceMinor: 50,
      openingQuantity: 10,
      lowStockLevel: 3,
    );
    expect(
      () => db.productDao.recordStockMovement(
        product: item,
        type: StockMovementType.adjustment,
        signedQuantityDelta: 0,
        reason: 'No-op',
      ),
      throwsA(isA<ArgumentError>()),
    );
  });

  test('persists products and stock movements across database close and reopen',
      () async {
    final tempDir = await Directory.systemTemp.createTemp('tuckshop_phase2_');
    final dbFile = File(p.join(tempDir.path, 'tuckshop_test.sqlite'));
    try {
      // Session 1: write shop, product, and restock movement
      final session1 = AppDatabase(NativeDatabase(dbFile));
      final s1Shop = await session1.shopDao.createShopWithOpeningBalances(
        ownerName: 'Rudo Ncube',
        phone: '+263781112222',
        shopName: 'Chitungwiza Mart',
        defaultCurrency: 'USD',
        openingUsdCashMinor: 0,
        openingUsdMobileMinor: 0,
        openingZigCashMinor: 0,
        openingZigMobileMinor: 0,
      );
      final p1 = await session1.productDao.addProduct(
        shopId: s1Shop.id,
        name: 'Chips Packet',
        category: 'Snacks & Sweets',
        unit: ProductUnit.packets.code,
        currency: CurrencyCode.usd,
        costPriceMinor: 40,
        sellingPriceMinor: 60,
        openingQuantity: 8,
        lowStockLevel: 3,
      );
      await session1.productDao.recordStockAddition(
        product: p1,
        quantity: 7,
        reason: 'Morning restock',
      );
      await session1.close();

      // Session 2: reopen same SQLite file and confirm data survived
      final session2 = AppDatabase(NativeDatabase(dbFile));
      final reopenedShop = await session2.shopDao.watchActiveShop().first;
      expect(reopenedShop?.name, equals('Chitungwiza Mart'));

      final reopenedProduct =
          await session2.productDao.watchProductById(p1.id).first;
      expect(reopenedProduct, isNotNull);
      expect(reopenedProduct!.name, equals('Chips Packet'));
      expect(reopenedProduct.quantity, equals(15));

      final balanceCheck =
          await session2.productDao.reconcileStockBalance(p1.id);
      expect(balanceCheck.isConsistent, isTrue);
      expect(balanceCheck.ledgerBalance, equals(15));

      final health = await session2.runIntegrityCheck();
      expect(health.isHealthy, isTrue);
      await session2.close();
    } finally {
      if (await tempDir.exists()) {
        await tempDir.delete(recursive: true);
      }
    }
  });
}
