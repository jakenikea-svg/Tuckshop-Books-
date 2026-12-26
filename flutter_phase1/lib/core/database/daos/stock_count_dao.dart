import 'dart:convert';

import 'package:drift/drift.dart';
import 'package:uuid/uuid.dart';

import '../../money/money.dart';
import '../app_database.dart';
import '../tables.dart';

part 'stock_count_dao.g.dart';

/// Phase 5: Stock counting, reconciliation, wastage, and single-mode lock
/// preventing double counting between Individual sales and Stock Count modes.
@DriftAccessor(
  tables: [
    Products,
    StockSessions,
    StockCounts,
    StockMovements,
    Sales,
    SaleItems,
    Payments,
    AuditLogs,
    SyncQueue,
  ],
)
class StockCountDao extends DatabaseAccessor<AppDatabase>
    with _$StockCountDaoMixin {
  StockCountDao(super.db);

  static const _uuid = Uuid();

  /// Formula required by spec:
  /// Estimated quantity sold = Opening + Restocked - Actual Closing - Wastage.
  static int calculateEstimatedSold({
    required int opening,
    required int restocked,
    required int closing,
    required int wastage,
  }) {
    final result = opening + restocked - closing - wastage;
    return result < 0 ? 0 : result;
  }

  Stream<StockSession?> watchOpenSession(String shopId) {
    return (select(stockSessions)
          ..where((t) => t.shopId.equals(shopId) & t.status.equals('OPEN'))
          ..limit(1))
        .watchSingleOrNull();
  }

  Stream<List<StockCount>> watchCountsForSession(String sessionId) {
    return (select(stockCounts)..where((t) => t.sessionId.equals(sessionId)))
        .watch();
  }

  /// Starts a new Stock Count session, closing any active Individual session
  /// so sales cannot be double-counted.
  Future<StockSession> startStockCountSession({
    required String shopId,
    required String userId,
    String? branchId,
  }) async {
    return transaction(() async {
      await (update(stockSessions)
            ..where((t) => t.shopId.equals(shopId) & t.status.equals('OPEN')))
          .write(
        StockSessionsCompanion(
          status: const Value('CLOSED'),
          closedAt: Value(DateTime.now().toUtc()),
        ),
      );

      final sessionId = _uuid.v4();
      await into(stockSessions).insert(
        StockSessionsCompanion.insert(
          id: sessionId,
          shopId: shopId,
          branchId: Value(branchId),
          mode: 'COUNT',
          status: 'OPEN',
        ),
      );

      final activeProducts = await (select(products)
            ..where((t) => t.shopId.equals(shopId) & t.isActive.equals(true)))
          .get();

      for (final p in activeProducts) {
        await into(stockCounts).insert(
          StockCountsCompanion.insert(
            id: _uuid.v4(),
            shopId: shopId,
            sessionId: sessionId,
            productId: p.id,
            openingQuantity: p.quantity,
            closingQuantity: Value(p.quantity),
          ),
        );
      }

      await _audit(shopId, userId, 'START_STOCK_COUNT', 'stock_session', sessionId, {
        'products_snapshotted': activeProducts.length,
      });

      return (select(stockSessions)..where((t) => t.id.equals(sessionId)))
          .getSingle();
    });
  }

  /// Saves incomplete counts safely so owners can pause and continue later.
  Future<void> saveDraftCountLine({
    required String countId,
    required int restockedQty,
    required int wastedQty,
    required int closingQty,
  }) async {
    final existing = await (select(stockCounts)..where((t) => t.id.equals(countId)))
        .getSingleOrNull();
    if (existing == null || existing.isConfirmed) return;

    final estimatedSold = calculateEstimatedSold(
      opening: existing.openingQuantity,
      restocked: restockedQty,
      closing: closingQty,
      wastage: wastedQty,
    );
    final diff = closingQty - (existing.openingQuantity + restockedQty - wastedQty);

    await (update(stockCounts)..where((t) => t.id.equals(countId))).write(
      StockCountsCompanion(
        restockedQuantity: Value(restockedQty),
        wastedQuantity: Value(wastedQty),
        closingQuantity: Value(closingQty),
        estimatedSold: Value(estimatedSold),
        stockDifference: Value(diff),
      ),
    );
  }

  /// Explicitly confirms a stock count reconciliation, updates product stock,
  /// writes movement audit rows, and re-opens an INDIVIDUAL session.
  /// Payment breakdown is NEVER invented — caller supplies confirmed amounts.
  Future<void> confirmAndReconcileSession({
    required String shopId,
    required String userId,
    required String sessionId,
    required int usdCashMinor,
    required int usdMobileMinor,
    required int zigCashMinor,
    required int zigMobileMinor,
    String? usdCustomerId,
    String? zigCustomerId,
    bool createEstimatedSales = false,
  }) async {
    await transaction(() async {
      final session = await (select(stockSessions)
            ..where((t) => t.id.equals(sessionId) & t.shopId.equals(shopId)))
          .getSingleOrNull();
      if (session == null || session.status == 'CLOSED') {
        throw StateError('Stock count session already closed.');
      }

      final lines = await (select(stockCounts)
            ..where((t) => t.sessionId.equals(sessionId)))
          .get();

      for (final line in lines) {
        if (line.isConfirmed) continue; // duplicate adjustment guard
        final closing = line.closingQuantity ?? line.openingQuantity;
        final prod = await (select(products)..where((t) => t.id.equals(line.productId)))
            .getSingleOrNull();
        if (prod == null) continue;

        final delta = closing - prod.quantity;
        if (delta != 0) {
          await (update(products)..where((t) => t.id.equals(prod.id))).write(
            ProductsCompanion(
              quantity: Value(closing),
              version: Value(prod.version + 1),
            ),
          );
          await into(stockMovements).insert(
            StockMovementsCompanion.insert(
              id: _uuid.v4(),
              shopId: shopId,
              branchId: Value(session.branchId),
              productId: prod.id,
              movementType: 'ADJUSTMENT',
              quantityChange: delta,
              referenceId: Value(sessionId),
              reason: delta < 0
                  ? 'Stock count reconciliation (shortage/sold: $delta)'
                  : 'Stock count reconciliation (excess: +$delta)',
            ),
          );
        }

        await (update(stockCounts)..where((t) => t.id.equals(line.id))).write(
          const StockCountsCompanion(isConfirmed: Value(true)),
        );
      }

      if (createEstimatedSales) {
        await _createEstimatedSaleIfNeeded(
          shopId: shopId,
          userId: userId,
          session: session,
          lines: lines,
          currency: CurrencyCode.usd,
          cashMinor: usdCashMinor,
          mobileMinor: usdMobileMinor,
          customerId: usdCustomerId,
        );
        await _createEstimatedSaleIfNeeded(
          shopId: shopId,
          userId: userId,
          session: session,
          lines: lines,
          currency: CurrencyCode.zig,
          cashMinor: zigCashMinor,
          mobileMinor: zigMobileMinor,
          customerId: zigCustomerId,
        );
      }

      await (update(stockSessions)..where((t) => t.id.equals(sessionId))).write(
        StockSessionsCompanion(
          status: const Value('CLOSED'),
          closedAt: Value(DateTime.now().toUtc()),
        ),
      );

      // Re-open Individual trading session automatically.
      await into(stockSessions).insert(
        StockSessionsCompanion.insert(
          id: _uuid.v4(),
          shopId: shopId,
          branchId: Value(session.branchId),
          mode: 'INDIVIDUAL',
          status: 'OPEN',
        ),
      );

      await _audit(shopId, userId, 'CONFIRM_STOCK_COUNT', 'stock_session', sessionId, {
        'created_estimated_sales': createEstimatedSales,
        'lines_count': lines.length,
      });
    });
  }

  /// Phase 5 Wastage recording (EXPIRED, DAMAGED, SPILLED, SPOILED).
  Future<void> recordWastage({
    required String shopId,
    required String userId,
    required String productId,
    required int quantityWasted,
    required String wastageType, // EXPIRED, DAMAGED, SPILLED, SPOILED
    required String notes,
  }) async {
    if (quantityWasted <= 0) {
      throw ArgumentError('Wastage quantity must be positive.');
    }
    const allowed = {'EXPIRED', 'DAMAGED', 'SPILLED', 'SPOILED'};
    final type = allowed.contains(wastageType.toUpperCase())
        ? wastageType.toUpperCase()
        : 'DAMAGED';

    await transaction(() async {
      final prod = await (select(products)
            ..where((t) => t.id.equals(productId) & t.shopId.equals(shopId)))
          .getSingleOrNull();
      if (prod == null) throw StateError('Product not found.');

      final newQty = (prod.quantity - quantityWasted).clamp(0, prod.quantity);
      final delta = newQty - prod.quantity;

      await (update(products)..where((t) => t.id.equals(prod.id))).write(
        ProductsCompanion(
          quantity: Value(newQty),
          version: Value(prod.version + 1),
        ),
      );

      final moveId = _uuid.v4();
      await into(stockMovements).insert(
        StockMovementsCompanion.insert(
          id: moveId,
          shopId: shopId,
          branchId: Value(prod.branchId),
          productId: prod.id,
          movementType: type,
          quantityChange: delta,
          reason: notes.trim().isEmpty ? type : '$type: ${notes.trim()}',
        ),
      );

      await _audit(shopId, userId, 'RECORD_WASTAGE', 'stock_movement', moveId, {
        'product_id': productId,
        'type': type,
        'quantity_wasted': quantityWasted,
      });
    });
  }

  Future<void> _createEstimatedSaleIfNeeded({
    required String shopId,
    required String userId,
    required StockSession session,
    required List<StockCount> lines,
    required CurrencyCode currency,
    required int cashMinor,
    required int mobileMinor,
    String? customerId,
  }) async {
    final matchedItems = <({Product product, int qty, int total})>[];
    var estTotal = 0;

    for (final line in lines) {
      if (line.estimatedSold <= 0) continue;
      final prod = await (select(products)..where((t) => t.id.equals(line.productId)))
          .getSingleOrNull();
      if (prod == null || prod.currency != currency.code) continue;
      final lineTotal = prod.sellingPrice * line.estimatedSold;
      estTotal += lineTotal;
      matchedItems.add((product: prod, qty: line.estimatedSold, total: lineTotal));
    }

    if (estTotal <= 0) return;

    final paid = cashMinor + mobileMinor;
    if (paid > estTotal) {
      throw ArgumentError('${currency.code} payment exceeds estimated sales total.');
    }
    final credit = estTotal - paid;
    if (credit > 0 && (customerId == null || customerId.isEmpty)) {
      throw StateError('Select a customer for unpaid ${currency.code} credit balance.');
    }

    final saleId = _uuid.v4();
    await into(sales).insert(
      SalesCompanion.insert(
        id: saleId,
        shopId: shopId,
        branchId: Value(session.branchId),
        sessionId: session.id,
        cashierUserId: Value(userId),
        saleNumber: 'EST-${session.id.substring(0, 6).toUpperCase()}-${currency.code}',
        idempotencyKey: Value('est_${session.id}_${currency.code}'),
        saleMode: 'COUNT',
        customerId: Value(credit > 0 ? customerId : null),
        currency: currency.code,
        subtotal: estTotal,
        total: estTotal,
        status: 'COMPLETED',
        isEstimate: const Value(true),
      ),
    );

    for (final m in matchedItems) {
      await into(saleItems).insert(
        SaleItemsCompanion.insert(
          id: _uuid.v4(),
          saleId: saleId,
          productId: m.product.id,
          productName: m.product.name,
          quantity: m.qty,
          costPrice: m.product.costPrice,
          sellingPrice: m.product.sellingPrice,
          lineTotal: m.total,
        ),
      );
    }

    if (cashMinor > 0) {
      await into(payments).insert(
        PaymentsCompanion.insert(
          id: _uuid.v4(),
          shopId: shopId,
          saleId: saleId,
          amount: cashMinor,
          currency: currency.code,
          paymentMethod: 'CASH',
        ),
      );
    }
    if (mobileMinor > 0) {
      await into(payments).insert(
        PaymentsCompanion.insert(
          id: _uuid.v4(),
          shopId: shopId,
          saleId: saleId,
          amount: mobileMinor,
          currency: currency.code,
          paymentMethod: 'MOBILE_MONEY',
        ),
      );
    }
  }

  Future<void> _audit(
    String shopId,
    String userId,
    String action,
    String entityType,
    String entityId,
    Map<String, Object?> payload,
  ) {
    return into(auditLogs).insert(
      AuditLogsCompanion.insert(
        id: _uuid.v4(),
        shopId: shopId,
        userId: userId,
        action: action,
        entityType: entityType,
        entityId: entityId,
        newValuesJson: Value(jsonEncode(payload)),
      ),
    );
  }
}
