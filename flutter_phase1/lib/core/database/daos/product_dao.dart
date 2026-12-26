import 'dart:convert';

import 'package:drift/drift.dart';
import 'package:uuid/uuid.dart';

import '../../money/money.dart';
import '../app_database.dart';
import '../tables.dart';

part 'product_dao.g.dart';

/// Handles currency metadata, product categories, products (soft-deactivate only),
/// price updates (without altering past sales), and immutable audited stock movements
/// inside atomic Drift transactions.
@DriftAccessor(
  tables: [
    CurrencyTypes,
    Categories,
    Products,
    StockMovements,
    AuditLogs,
    SyncQueue,
    Users,
  ],
)
class ProductDao extends DatabaseAccessor<AppDatabase> with _$ProductDaoMixin {
  ProductDao(super.db);

  static const _uuid = Uuid();

  /// Watches active currency definitions (`USD` and `ZIG`).
  Stream<List<CurrencyType>> watchCurrencyTypes() {
    return (select(currencyTypes)
          ..where((c) => c.isActive.equals(true))
          ..orderBy([(c) => OrderingTerm.asc(c.sortOrder)]))
        .watch();
  }

  /// Watches categories for a shop.
  Stream<List<Category>> watchCategories(
    String shopId, {
    bool includeInactive = false,
  }) {
    final query = select(categories)..where((c) => c.shopId.equals(shopId));
    if (!includeInactive) {
      query.where((c) => c.isActive.equals(true));
    }
    query.orderBy([
      (c) => OrderingTerm.asc(c.sortOrder),
      (c) => OrderingTerm.asc(c.name),
    ]);
    return query.watch();
  }

  /// Watches all products for a shop (active first, then alphabetical).
  Stream<List<Product>> watchProducts(
    String shopId, {
    bool includeInactive = true,
  }) {
    final query = select(products)..where((p) => p.shopId.equals(shopId));
    if (!includeInactive) {
      query.where((p) => p.isActive.equals(true));
    }
    query.orderBy([
      (p) => OrderingTerm.desc(p.isActive),
      (p) => OrderingTerm.asc(p.name),
    ]);
    return query.watch();
  }

  Stream<Product?> watchProductById(String productId) {
    return (select(products)..where((p) => p.id.equals(productId)))
        .watchSingleOrNull();
  }

  /// Watches active products whose balance is at or below their threshold.
  Stream<List<Product>> watchLowStockProducts(String shopId) {
    return (select(products)
          ..where(
            (p) =>
                p.shopId.equals(shopId) &
                p.isActive.equals(true) &
                p.quantity.isSmallerOrEqual(p.lowStockLevel),
          )
          ..orderBy([
            (p) => OrderingTerm.asc(p.quantity),
            (p) => OrderingTerm.asc(p.name),
          ]))
        .watch();
  }

  Stream<List<StockMovement>> watchStockMovements(String shopId) {
    return (select(stockMovements)
          ..where((m) => m.shopId.equals(shopId))
          ..orderBy([(m) => OrderingTerm.desc(m.createdAt)])
          ..limit(300))
        .watch();
  }

  Stream<List<StockMovement>> watchStockMovementsForProduct(String productId) {
    return (select(stockMovements)
          ..where((m) => m.productId.equals(productId))
          ..orderBy([(m) => OrderingTerm.desc(m.createdAt)]))
        .watch();
  }

  /// Calculates the authoritative stock balance directly from immutable movements.
  Future<int> computeStockBalance(String productId) async {
    final row = await customSelect(
      'SELECT COALESCE(SUM(quantity_change), 0) AS total FROM stock_movements WHERE product_id = ?',
      variables: [Variable.withString(productId)],
    ).getSingle();
    return row.read<int>('total');
  }

  /// Verifies that cached `products.quantity` matches the immutable movement ledger.
  Future<StockBalanceCheck> reconcileStockBalance(String productId) async {
    final product = await (select(products)
          ..where((p) => p.id.equals(productId)))
        .getSingle();
    final ledgerBalance = await computeStockBalance(productId);
    return StockBalanceCheck(
      productId: productId,
      cachedQuantity: product.quantity,
      ledgerBalance: ledgerBalance,
    );
  }

  Future<String> _primaryUserId() async {
    final user = await (select(users)..limit(1)).getSingleOrNull();
    if (user == null) {
      throw StateError('Complete shop owner setup before modifying products.');
    }
    return user.id;
  }

  /// Ensures a category row exists for [name] in [shopId], creating one if missing.
  Future<Category> _resolveOrCreateCategory({
    required String shopId,
    required String name,
    String? iconKey,
    required DateTime now,
  }) async {
    final cleanName = name.trim();
    if (cleanName.isEmpty) {
      throw ArgumentError('Category name cannot be empty.');
    }

    final existing = await customSelect(
      'SELECT id FROM categories WHERE shop_id = ? AND LOWER(name) = LOWER(?) LIMIT 1',
      variables: [Variable.withString(shopId), Variable.withString(cleanName)],
    ).getSingleOrNull();

    if (existing != null) {
      final id = existing.read<String>('id');
      final cat = await (select(categories)..where((c) => c.id.equals(id)))
          .getSingle();
      if (!cat.isActive) {
        await (update(categories)..where((c) => c.id.equals(id))).write(
          CategoriesCompanion(
            isActive: const Value(true),
            updatedAt: Value(now),
          ),
        );
        return (select(categories)..where((c) => c.id.equals(id))).getSingle();
      }
      return cat;
    }

    final categoryId = _uuid.v4();
    await into(categories).insert(
      CategoriesCompanion.insert(
        id: categoryId,
        shopId: shopId,
        name: cleanName,
        iconKey: Value(iconKey),
        createdAt: Value(now),
        updatedAt: Value(now),
      ),
    );
    return (select(categories)..where((c) => c.id.equals(categoryId)))
        .getSingle();
  }

  Future<Category> addCategory({
    required String shopId,
    required String name,
    String? iconKey,
  }) {
    return transaction(() async {
      final cleanName = name.trim();
      if (cleanName.isEmpty) {
        throw ArgumentError('Category name is required.');
      }
      final existing = await customSelect(
        'SELECT id, is_active FROM categories WHERE shop_id = ? AND LOWER(name) = LOWER(?) LIMIT 1',
        variables: [Variable.withString(shopId), Variable.withString(cleanName)],
      ).getSingleOrNull();
      if (existing != null && existing.read<int>('is_active') == 1) {
        throw ArgumentError('Category "$cleanName" already exists.');
      }

      final now = DateTime.now().toUtc();
      final userId = await _primaryUserId();
      final category = await _resolveOrCreateCategory(
        shopId: shopId,
        name: cleanName,
        iconKey: iconKey,
        now: now,
      );

      final payload = jsonEncode({'name': category.name, 'shopId': shopId});
      await into(auditLogs).insert(
        AuditLogsCompanion.insert(
          id: _uuid.v4(),
          shopId: shopId,
          userId: userId,
          action: 'CATEGORY_ADDED',
          entityType: 'categories',
          entityId: category.id,
          newValuesJson: Value(payload),
          createdAt: Value(now),
        ),
      );
      await into(syncQueue).insert(
        SyncQueueCompanion.insert(
          id: _uuid.v4(),
          shopId: shopId,
          entityType: 'categories',
          entityId: category.id,
          operation: 'INSERT',
          payloadJson: payload,
          createdAt: Value(now),
        ),
      );
      return category;
    });
  }

  Future<void> renameCategory({
    required Category existing,
    required String newName,
  }) {
    return transaction(() async {
      final cleanName = newName.trim();
      if (cleanName.isEmpty) {
        throw ArgumentError('Category name is required.');
      }
      final duplicate = await customSelect(
        'SELECT id FROM categories WHERE shop_id = ? AND LOWER(name) = LOWER(?) AND id <> ? LIMIT 1',
        variables: [
          Variable.withString(existing.shopId),
          Variable.withString(cleanName),
          Variable.withString(existing.id),
        ],
      ).getSingleOrNull();
      if (duplicate != null) {
        throw ArgumentError('Category "$cleanName" already exists.');
      }

      final now = DateTime.now().toUtc();
      final userId = await _primaryUserId();

      await (update(categories)..where((c) => c.id.equals(existing.id))).write(
        CategoriesCompanion(
          name: Value(cleanName),
          updatedAt: Value(now),
        ),
      );
      // Keep denormalized display name aligned on linked products.
      await (update(products)..where((p) => p.categoryId.equals(existing.id)))
          .write(
        ProductsCompanion(
          category: Value(cleanName),
          updatedAt: Value(now),
        ),
      );

      final payload = jsonEncode({'name': cleanName});
      await into(auditLogs).insert(
        AuditLogsCompanion.insert(
          id: _uuid.v4(),
          shopId: existing.shopId,
          userId: userId,
          action: 'CATEGORY_UPDATED',
          entityType: 'categories',
          entityId: existing.id,
          oldValuesJson: Value(jsonEncode({'name': existing.name})),
          newValuesJson: Value(payload),
          createdAt: Value(now),
        ),
      );
      await into(syncQueue).insert(
        SyncQueueCompanion.insert(
          id: _uuid.v4(),
          shopId: existing.shopId,
          entityType: 'categories',
          entityId: existing.id,
          operation: 'UPDATE',
          payloadJson: payload,
          createdAt: Value(now),
        ),
      );
    });
  }

  Future<void> toggleCategoryActive(Category category) {
    return transaction(() async {
      final now = DateTime.now().toUtc();
      final userId = await _primaryUserId();
      final nextActive = !category.isActive;

      await (update(categories)..where((c) => c.id.equals(category.id))).write(
        CategoriesCompanion(
          isActive: Value(nextActive),
          updatedAt: Value(now),
        ),
      );

      final payload = jsonEncode({'isActive': nextActive});
      await into(auditLogs).insert(
        AuditLogsCompanion.insert(
          id: _uuid.v4(),
          shopId: category.shopId,
          userId: userId,
          action: nextActive ? 'CATEGORY_RESTORED' : 'CATEGORY_DEACTIVATED',
          entityType: 'categories',
          entityId: category.id,
          newValuesJson: Value(payload),
          createdAt: Value(now),
        ),
      );
      await into(syncQueue).insert(
        SyncQueueCompanion.insert(
          id: _uuid.v4(),
          shopId: category.shopId,
          entityType: 'categories',
          entityId: category.id,
          operation: 'UPDATE',
          payloadJson: payload,
          createdAt: Value(now),
        ),
      );
    });
  }

  Future<Product> addProduct({
    required String shopId,
    required String name,
    required String category,
    String? categoryId,
    required String unit,
    required CurrencyCode currency,
    required int costPriceMinor,
    required int sellingPriceMinor,
    required int openingQuantity,
    required int lowStockLevel,
    String? branchId,
  }) {
    final cleanName = name.trim();
    final cleanCategory = category.trim();
    final cleanUnit = unit.trim();

    if (cleanName.isEmpty) {
      throw ArgumentError('Product name is required.');
    }
    if (cleanCategory.isEmpty) {
      throw ArgumentError('Product category is required.');
    }
    if (cleanUnit.isEmpty) {
      throw ArgumentError('Product unit is required.');
    }
    if (costPriceMinor < 0) {
      throw ArgumentError('Buying price cannot be negative.');
    }
    if (sellingPriceMinor < 0) {
      throw ArgumentError('Selling price cannot be negative.');
    }
    if (openingQuantity < 0) {
      throw ArgumentError('Opening stock cannot be negative.');
    }
    if (lowStockLevel < 0) {
      throw ArgumentError('Low-stock threshold cannot be negative.');
    }

    return transaction(() async {
      final productId = _uuid.v4();
      final now = DateTime.now().toUtc();
      final userId = await _primaryUserId();

      final resolvedCategory = categoryId != null
          ? await (select(categories)..where((c) => c.id.equals(categoryId)))
              .getSingle()
          : await _resolveOrCreateCategory(
              shopId: shopId,
              name: cleanCategory,
              now: now,
            );

      await into(products).insert(
        ProductsCompanion.insert(
          id: productId,
          shopId: shopId,
          branchId: Value(branchId),
          categoryId: Value(resolvedCategory.id),
          name: cleanName,
          category: resolvedCategory.name,
          unit: cleanUnit,
          currency: currency.code,
          costPrice: costPriceMinor,
          sellingPrice: sellingPriceMinor,
          quantity: Value(openingQuantity),
          lowStockLevel: Value(lowStockLevel),
          createdAt: Value(now),
          updatedAt: Value(now),
        ),
      );

      if (openingQuantity > 0) {
        await into(stockMovements).insert(
          StockMovementsCompanion.insert(
            id: _uuid.v4(),
            shopId: shopId,
            branchId: Value(branchId),
            productId: productId,
            movementType: StockMovementType.opening.code,
            quantityChange: openingQuantity,
            reason: 'Opening stock',
            createdAt: Value(now),
          ),
        );
      }

      final payload = jsonEncode({
        'name': cleanName,
        'categoryId': resolvedCategory.id,
        'category': resolvedCategory.name,
        'unit': cleanUnit,
        'currency': currency.code,
        'sellingPrice': sellingPriceMinor,
        'costPrice': costPriceMinor,
        'openingQuantity': openingQuantity,
        'lowStockLevel': lowStockLevel,
      });

      await into(auditLogs).insert(
        AuditLogsCompanion.insert(
          id: _uuid.v4(),
          shopId: shopId,
          branchId: Value(branchId),
          userId: userId,
          action: 'PRODUCT_ADDED',
          entityType: 'products',
          entityId: productId,
          newValuesJson: Value(payload),
          createdAt: Value(now),
        ),
      );
      await into(syncQueue).insert(
        SyncQueueCompanion.insert(
          id: _uuid.v4(),
          shopId: shopId,
          entityType: 'products',
          entityId: productId,
          operation: 'INSERT',
          payloadJson: payload,
          createdAt: Value(now),
        ),
      );

      return (select(products)..where((p) => p.id.equals(productId)))
          .getSingle();
    });
  }

  /// Updates product details/prices WITHOUT altering stock quantity or past
  /// stock/sale history. Stock adjustments must go through [recordStockMovement].
  Future<Product> updateProduct({
    required Product existing,
    required String name,
    required String category,
    String? categoryId,
    required String unit,
    required CurrencyCode currency,
    required int costPriceMinor,
    required int sellingPriceMinor,
    required int lowStockLevel,
  }) {
    final cleanName = name.trim();
    final cleanCategory = category.trim();
    final cleanUnit = unit.trim();

    if (cleanName.isEmpty) {
      throw ArgumentError('Product name is required.');
    }
    if (cleanCategory.isEmpty) {
      throw ArgumentError('Product category is required.');
    }
    if (cleanUnit.isEmpty) {
      throw ArgumentError('Product unit is required.');
    }
    if (costPriceMinor < 0 || sellingPriceMinor < 0 || lowStockLevel < 0) {
      throw ArgumentError('Prices and thresholds cannot be negative.');
    }

    return transaction(() async {
      final now = DateTime.now().toUtc();
      final userId = await _primaryUserId();

      final resolvedCategory = categoryId != null
          ? await (select(categories)..where((c) => c.id.equals(categoryId)))
              .getSingle()
          : await _resolveOrCreateCategory(
              shopId: existing.shopId,
              name: cleanCategory,
              now: now,
            );

      await (update(products)..where((p) => p.id.equals(existing.id))).write(
        ProductsCompanion(
          categoryId: Value(resolvedCategory.id),
          name: Value(cleanName),
          category: Value(resolvedCategory.name),
          unit: Value(cleanUnit),
          currency: Value(currency.code),
          costPrice: Value(costPriceMinor),
          sellingPrice: Value(sellingPriceMinor),
          lowStockLevel: Value(lowStockLevel),
          version: Value(existing.version + 1),
          updatedAt: Value(now),
        ),
      );

      final oldJson = jsonEncode({
        'name': existing.name,
        'category': existing.category,
        'unit': existing.unit,
        'currency': existing.currency,
        'costPrice': existing.costPrice,
        'sellingPrice': existing.sellingPrice,
        'lowStockLevel': existing.lowStockLevel,
      });
      final newJson = jsonEncode({
        'name': cleanName,
        'categoryId': resolvedCategory.id,
        'category': resolvedCategory.name,
        'unit': cleanUnit,
        'currency': currency.code,
        'costPrice': costPriceMinor,
        'sellingPrice': sellingPriceMinor,
        'lowStockLevel': lowStockLevel,
        'version': existing.version + 1,
      });

      await into(auditLogs).insert(
        AuditLogsCompanion.insert(
          id: _uuid.v4(),
          shopId: existing.shopId,
          branchId: Value(existing.branchId),
          userId: userId,
          action: 'PRODUCT_UPDATED',
          entityType: 'products',
          entityId: existing.id,
          oldValuesJson: Value(oldJson),
          newValuesJson: Value(newJson),
          createdAt: Value(now),
        ),
      );
      await into(syncQueue).insert(
        SyncQueueCompanion.insert(
          id: _uuid.v4(),
          shopId: existing.shopId,
          entityType: 'products',
          entityId: existing.id,
          operation: 'UPDATE',
          payloadJson: newJson,
          createdAt: Value(now),
        ),
      );

      return (select(products)..where((p) => p.id.equals(existing.id)))
          .getSingle();
    });
  }

  /// Adds stock (`RESTOCK`) with a positive quantity.
  Future<StockMovement> recordStockAddition({
    required Product product,
    required int quantity,
    String reason = 'Stock restock',
    String? referenceId,
  }) {
    if (quantity <= 0) {
      throw ArgumentError('Stock addition quantity must be greater than zero.');
    }
    return recordStockMovement(
      product: product,
      type: StockMovementType.restock,
      signedQuantityDelta: quantity,
      reason: reason,
      referenceId: referenceId,
    );
  }

  /// Records a manual stock reduction (`ADJUSTMENT` outflow).
  Future<StockMovement> recordStockReduction({
    required Product product,
    required int quantity,
    String reason = 'Manual stock reduction',
    String? referenceId,
    bool allowNegativeStock = false,
  }) {
    if (quantity <= 0) {
      throw ArgumentError('Stock reduction quantity must be greater than zero.');
    }
    return recordStockMovement(
      product: product,
      type: StockMovementType.adjustment,
      signedQuantityDelta: -quantity,
      reason: reason,
      referenceId: referenceId,
      allowNegativeStock: allowNegativeStock,
    );
  }

  /// Records wastage (`DAMAGED`, `EXPIRED`, `SPILLED`, or `SPOILED`).
  Future<StockMovement> recordWastage({
    required Product product,
    required StockMovementType wastageType,
    required int quantity,
    String reason = '',
    String? referenceId,
    bool allowNegativeStock = false,
  }) {
    if (!wastageType.isWastage) {
      throw ArgumentError(
        'Invalid wastage type "${wastageType.code}". Use DAMAGED, EXPIRED, SPILLED, or SPOILED.',
      );
    }
    if (quantity <= 0) {
      throw ArgumentError('Wastage quantity must be greater than zero.');
    }
    return recordStockMovement(
      product: product,
      type: wastageType,
      signedQuantityDelta: -quantity,
      reason: reason.trim().isEmpty ? wastageType.label : reason.trim(),
      referenceId: referenceId,
      allowNegativeStock: allowNegativeStock,
    );
  }

  /// Appends an immutable audited stock movement and updates cached product quantity.
  Future<StockMovement> recordStockMovement({
    required Product product,
    required StockMovementType type,
    required int signedQuantityDelta,
    required String reason,
    String? referenceId,
    bool allowNegativeStock = false,
  }) {
    if (signedQuantityDelta == 0) {
      throw ArgumentError('Stock movement quantity cannot be zero.');
    }
    if (type.isOutflow && signedQuantityDelta > 0) {
      throw ArgumentError('${type.label} must reduce stock (negative delta).');
    }
    if (!type.isOutflow &&
        type != StockMovementType.adjustment &&
        signedQuantityDelta < 0) {
      throw ArgumentError('${type.label} must increase stock (positive delta).');
    }

    return transaction(() async {
      final latest = await (select(products)
            ..where((p) => p.id.equals(product.id)))
          .getSingle();
      final nextQty = latest.quantity + signedQuantityDelta;

      if (!allowNegativeStock && nextQty < 0) {
        throw StateError(
          'Not enough stock for ${latest.name}. Available: ${latest.quantity} ${latest.unit}.',
        );
      }

      final now = DateTime.now().toUtc();
      final userId = await _primaryUserId();
      final movementId = _uuid.v4();
      final cleanReason = reason.trim().isEmpty ? type.label : reason.trim();

      await into(stockMovements).insert(
        StockMovementsCompanion.insert(
          id: movementId,
          shopId: latest.shopId,
          branchId: Value(latest.branchId),
          productId: latest.id,
          movementType: type.code,
          quantityChange: signedQuantityDelta,
          referenceId: Value(referenceId),
          reason: cleanReason,
          createdAt: Value(now),
        ),
      );

      await (update(products)..where((p) => p.id.equals(latest.id))).write(
        ProductsCompanion(
          quantity: Value(nextQty),
          version: Value(latest.version + 1),
          updatedAt: Value(now),
        ),
      );

      final payload = jsonEncode({
        'productId': latest.id,
        'movementType': type.code,
        'quantityChange': signedQuantityDelta,
        'previousQuantity': latest.quantity,
        'resultingQuantity': nextQty,
        'reason': cleanReason,
      });

      await into(auditLogs).insert(
        AuditLogsCompanion.insert(
          id: _uuid.v4(),
          shopId: latest.shopId,
          branchId: Value(latest.branchId),
          userId: userId,
          action: 'STOCK_${type.code}',
          entityType: 'stock_movements',
          entityId: movementId,
          newValuesJson: Value(payload),
          createdAt: Value(now),
        ),
      );
      await into(syncQueue).insert(
        SyncQueueCompanion.insert(
          id: _uuid.v4(),
          shopId: latest.shopId,
          entityType: 'stock_movements',
          entityId: movementId,
          operation: 'INSERT',
          payloadJson: payload,
          createdAt: Value(now),
        ),
      );

      return (select(stockMovements)..where((m) => m.id.equals(movementId)))
          .getSingle();
    });
  }

  /// Safely deactivates or restores a product without deleting its history.
  Future<void> toggleArchiveProduct(Product product) {
    return transaction(() async {
      final now = DateTime.now().toUtc();
      final userId = await _primaryUserId();
      final nextActive = !product.isActive;

      await (update(products)..where((p) => p.id.equals(product.id))).write(
        ProductsCompanion(
          isActive: Value(nextActive),
          version: Value(product.version + 1),
          updatedAt: Value(now),
        ),
      );

      final payload = jsonEncode({'isActive': nextActive});
      await into(auditLogs).insert(
        AuditLogsCompanion.insert(
          id: _uuid.v4(),
          shopId: product.shopId,
          branchId: Value(product.branchId),
          userId: userId,
          action: nextActive ? 'PRODUCT_RESTORED' : 'PRODUCT_ARCHIVED',
          entityType: 'products',
          entityId: product.id,
          newValuesJson: Value(payload),
          createdAt: Value(now),
        ),
      );
      await into(syncQueue).insert(
        SyncQueueCompanion.insert(
          id: _uuid.v4(),
          shopId: product.shopId,
          entityType: 'products',
          entityId: product.id,
          operation: 'UPDATE',
          payloadJson: payload,
          createdAt: Value(now),
        ),
      );
    });
  }

  Future<void> deactivateProduct(Product product) async {
    if (!product.isActive) return;
    await toggleArchiveProduct(product);
  }

  Future<void> restoreProduct(Product product) async {
    if (product.isActive) return;
    await toggleArchiveProduct(product);
  }
}

class StockBalanceCheck {
  const StockBalanceCheck({
    required this.productId,
    required this.cachedQuantity,
    required this.ledgerBalance,
  });

  final String productId;
  final int cachedQuantity;
  final int ledgerBalance;

  bool get isConsistent => cachedQuantity == ledgerBalance;
}
