import 'dart:convert';

import 'package:drift/drift.dart';
import 'package:uuid/uuid.dart';

import '../../money/money.dart';
import '../app_database.dart';
import '../tables.dart';

part 'sales_dao.g.dart';

class CartLineInput {
  const CartLineInput({
    required this.productId,
    required this.quantity,
  });

  final String productId;
  final int quantity;
}

class SalePaymentInput {
  const SalePaymentInput({
    required this.cashPaidMinor,
    required this.mobilePaidMinor,
    this.discountMinor = 0,
    this.customerId,
    this.allowStockOverride = false,
  });

  final int cashPaidMinor;
  final int mobilePaidMinor;
  final int discountMinor;
  final String? customerId;
  final bool allowStockOverride;
}

class SaleWithDetails {
  const SaleWithDetails({
    required this.sale,
    required this.items,
    required this.payments,
  });

  final Sale sale;
  final List<SaleItem> items;
  final List<Payment> payments;

  int get paidMinor => payments.fold(0, (sum, p) => sum + p.amount);
  int get creditMinor => (sale.total - paidMinor).clamp(0, sale.total);
}

/// Phase 3: Atomic sales, mixed payments, credit linkage, stock deduction,
/// duplicate-prevention idempotency, and audit-safe reversals.
@DriftAccessor(
  tables: [
    Sales,
    SaleItems,
    Payments,
    Products,
    StockSessions,
    StockMovements,
    Customers,
    DebtPayments,
    AuditLogs,
    SyncQueue,
  ],
)
class SalesDao extends DatabaseAccessor<AppDatabase> with _$SalesDaoMixin {
  SalesDao(super.db);

  static const _uuid = Uuid();

  Stream<List<Sale>> watchSales(String shopId) {
    return (select(sales)
          ..where((t) => t.shopId.equals(shopId))
          ..orderBy([(t) => OrderingTerm.desc(t.createdAt)]))
        .watch();
  }

  Stream<List<Payment>> watchPayments(String shopId) {
    return (select(payments)..where((t) => t.shopId.equals(shopId))).watch();
  }

  Stream<List<SaleItem>> watchAllSaleItems() => select(saleItems).watch();

  Stream<List<Customer>> watchCustomers(String shopId) {
    return (select(customers)
          ..where((t) => t.shopId.equals(shopId) & t.isActive.equals(true))
          ..orderBy([(t) => OrderingTerm.asc(t.name)]))
        .watch();
  }

  Stream<List<DebtPayment>> watchDebtPayments(String shopId) {
    return (select(debtPayments)
          ..where((t) => t.shopId.equals(shopId))
          ..orderBy([(t) => OrderingTerm.desc(t.createdAt)]))
        .watch();
  }

  Future<Customer> addCustomer({
    required String shopId,
    required String userId,
    required String name,
    required String phone,
    String? notes,
  }) async {
    final trimmed = name.trim();
    if (trimmed.isEmpty) {
      throw ArgumentError('Customer name is required.');
    }
    final id = _uuid.v4();
    final companion = CustomersCompanion.insert(
      id: id,
      shopId: shopId,
      name: trimmed,
      phone: phone.trim(),
      notes: Value(notes?.trim()),
    );
    await transaction(() async {
      await into(customers).insert(companion);
      await _logAudit(shopId, userId, 'CREATE_CUSTOMER', 'customer', id, {
        'name': trimmed,
        'phone': phone.trim(),
      });
      await _enqueueSync(shopId, 'customer', id, 'INSERT', {
        'id': id,
        'shop_id': shopId,
        'name': trimmed,
        'phone': phone.trim(),
      });
    });
    return (select(customers)..where((t) => t.id.equals(id))).getSingle();
  }

  /// Records a completed sale in ONE atomic SQLite transaction.
  ///
  /// Guarantees:
  /// - Idempotency key prevents accidental duplicate submission/deduction.
  /// - Single currency enforced (USD or ZiG; never mixed in one sale).
  /// - Unpaid balance automatically requires a registered customer (credit debt).
  /// - Historical snapshots saved on SaleItems (never mutated by future price edits).
  /// - Throws StateError (rolling back everything) on insufficient stock unless
  ///   [SalePaymentInput.allowStockOverride] is explicitly true.
  Future<Sale> recordSale({
    required String shopId,
    required String userId,
    required CurrencyCode currency,
    required List<CartLineInput> cartLines,
    required SalePaymentInput payment,
    required String idempotencyKey,
    String? branchId,
    DateTime? dueDate,
  }) async {
    if (cartLines.isEmpty) {
      throw ArgumentError('Add at least one product to the sale.');
    }

    return transaction(() async {
      // 1. Duplicate prevention check
      final existing = await (select(sales)
            ..where((t) => t.idempotencyKey.equals(idempotencyKey)))
          .getSingleOrNull();
      if (existing != null) return existing;

      // 2. Ensure INDIVIDUAL mode session is open (prevents double counting with Stock Count mode)
      final openSession = await (select(stockSessions)
            ..where((t) => t.shopId.equals(shopId) & t.status.equals('OPEN'))
            ..limit(1))
          .getSingleOrNull();
      if (openSession == null) {
        throw StateError('No open trading session found. Set up or open a session first.');
      }
      if (openSession.mode == 'COUNT') {
        throw StateError(
          'Individual sales are paused while an End-of-Day Stock Count session is open.',
        );
      }

      // 3. Load and validate all products & single currency
      final loadedLines = <({Product product, int qty, int lineTotal})>[];
      var subtotalMinor = 0;

      for (final line in cartLines) {
        if (line.quantity <= 0) {
          throw ArgumentError('Sale quantities must be positive.');
        }
        final prod = await (select(products)
              ..where((t) => t.id.equals(line.productId) & t.shopId.equals(shopId)))
            .getSingleOrNull();
        if (prod == null || !prod.isActive) {
          throw StateError('Product not found or inactive.');
        }
        if (prod.currency != currency.code) {
          throw StateError(
            'Cannot mix USD and ZiG items in one sale (${prod.name} is ${prod.currency}).',
          );
        }
        if (!payment.allowStockOverride && prod.quantity < line.quantity) {
          throw StateError(
            'Insufficient stock for ${prod.name}. Available: ${prod.quantity}, requested: ${line.quantity}.',
          );
        }
        final lineTotal = prod.sellingPrice * line.quantity;
        subtotalMinor += lineTotal;
        loadedLines.add((product: prod, qty: line.quantity, lineTotal: lineTotal));
      }

      if (payment.discountMinor < 0 || payment.discountMinor > subtotalMinor) {
        throw ArgumentError('Discount must be between 0 and subtotal.');
      }
      if (payment.cashPaidMinor < 0 || payment.mobilePaidMinor < 0) {
        throw ArgumentError('Payment amounts cannot be negative.');
      }

      final totalMinor = subtotalMinor - payment.discountMinor;
      final paidMinor = payment.cashPaidMinor + payment.mobilePaidMinor;
      if (paidMinor > totalMinor) {
        throw ArgumentError('Cash + Mobile exceeds the sale total.');
      }
      final creditMinor = totalMinor - paidMinor;

      if (creditMinor > 0 && (payment.customerId == null || payment.customerId!.isEmpty)) {
        throw StateError('Select a customer for credit or partial-payment sales.');
      }

      // 4. Generate receipt number & persist Sale header
      final saleId = _uuid.v4();
      final countExpr = sales.id.count();
      final countRow = await (selectOnly(sales)
            ..addColumns([countExpr])
            ..where(sales.shopId.equals(shopId)))
          .getSingle();
      final nextNumber = (countRow.read(countExpr) ?? 0) + 1;
      final saleNumber = 'SL-${nextNumber.toString().padLeft(4, '0')}';

      await into(sales).insert(
        SalesCompanion.insert(
          id: saleId,
          shopId: shopId,
          branchId: Value(branchId),
          sessionId: openSession.id,
          cashierUserId: Value(userId),
          saleNumber: saleNumber,
          idempotencyKey: Value(idempotencyKey),
          saleMode: 'INDIVIDUAL',
          customerId: Value(payment.customerId),
          currency: currency.code,
          subtotal: subtotalMinor,
          discount: Value(payment.discountMinor),
          total: totalMinor,
          status: 'COMPLETED',
          dueDate: Value(dueDate?.toUtc()),
          isEstimate: const Value(false),
        ),
      );

      // 5. Persist historical snapshot items, deduct stock & write stock movements
      for (final l in loadedLines) {
        final itemId = _uuid.v4();
        await into(saleItems).insert(
          SaleItemsCompanion.insert(
            id: itemId,
            saleId: saleId,
            productId: l.product.id,
            productName: l.product.name,
            quantity: l.qty,
            costPrice: l.product.costPrice,
            sellingPrice: l.product.sellingPrice,
            lineTotal: l.lineTotal,
          ),
        );

        await (update(products)..where((t) => t.id.equals(l.product.id))).write(
          ProductsCompanion(
            quantity: Value(l.product.quantity - l.qty),
            version: Value(l.product.version + 1),
          ),
        );

        final moveReason = payment.allowStockOverride && l.product.quantity < l.qty
            ? 'Sale $saleNumber (stock override)'
            : 'Sale $saleNumber';
        await into(stockMovements).insert(
          StockMovementsCompanion.insert(
            id: _uuid.v4(),
            shopId: shopId,
            branchId: Value(branchId),
            productId: l.product.id,
            movementType: 'SALE',
            quantityChange: -l.qty,
            referenceId: Value(saleId),
            reason: moveReason,
          ),
        );
      }

      // 6. Record Cash and Mobile Money payments separately
      if (payment.cashPaidMinor > 0) {
        await into(payments).insert(
          PaymentsCompanion.insert(
            id: _uuid.v4(),
            shopId: shopId,
            saleId: saleId,
            amount: payment.cashPaidMinor,
            currency: currency.code,
            paymentMethod: 'CASH',
          ),
        );
      }
      if (payment.mobilePaidMinor > 0) {
        await into(payments).insert(
          PaymentsCompanion.insert(
            id: _uuid.v4(),
            shopId: shopId,
            saleId: saleId,
            amount: payment.mobilePaidMinor,
            currency: currency.code,
            paymentMethod: 'MOBILE_MONEY',
          ),
        );
      }

      await _logAudit(shopId, userId, 'COMPLETE_SALE', 'sale', saleId, {
        'sale_number': saleNumber,
        'currency': currency.code,
        'total_minor': totalMinor,
        'cash_minor': payment.cashPaidMinor,
        'mobile_minor': payment.mobilePaidMinor,
        'credit_minor': creditMinor,
      });
      await _enqueueSync(shopId, 'sale', saleId, 'INSERT', {
        'id': saleId,
        'idempotency_key': idempotencyKey,
        'sale_number': saleNumber,
        'currency': currency.code,
        'total': totalMinor,
      });

      return (select(sales)..where((t) => t.id.equals(saleId))).getSingle();
    });
  }

  /// Never deletes completed financial transactions — voids/reverses with stock restoration.
  Future<void> reverseSale({
    required String shopId,
    required String userId,
    required String saleId,
    required String reason,
  }) async {
    final trimmed = reason.trim();
    if (trimmed.isEmpty) {
      throw ArgumentError('A reason is required to reverse a sale.');
    }
    await transaction(() async {
      final sale = await (select(sales)
            ..where((t) => t.id.equals(saleId) & t.shopId.equals(shopId)))
          .getSingleOrNull();
      if (sale == null) throw StateError('Sale not found.');
      if (sale.status == 'REVERSED') return; // idempotent

      await (update(sales)..where((t) => t.id.equals(saleId))).write(
        SalesCompanion(
          status: const Value('REVERSED'),
          voidReason: Value(trimmed),
        ),
      );

      final items = await (select(saleItems)..where((t) => t.saleId.equals(saleId))).get();
      for (final item in items) {
        final prod = await (select(products)..where((t) => t.id.equals(item.productId))).getSingleOrNull();
        if (prod != null) {
          await (update(products)..where((t) => t.id.equals(prod.id))).write(
            ProductsCompanion(
              quantity: Value(prod.quantity + item.quantity),
              version: Value(prod.version + 1),
            ),
          );
          await into(stockMovements).insert(
            StockMovementsCompanion.insert(
              id: _uuid.v4(),
              shopId: shopId,
              branchId: Value(sale.branchId),
              productId: prod.id,
              movementType: 'REVERSAL',
              quantityChange: item.quantity,
              referenceId: Value(saleId),
              reason: 'Reversal ${sale.saleNumber}: $trimmed',
            ),
          );
        }
      }

      await _logAudit(shopId, userId, 'REVERSE_SALE', 'sale', saleId, {
        'sale_number': sale.saleNumber,
        'reason': trimmed,
      });
      await _enqueueSync(shopId, 'sale', saleId, 'UPDATE', {
        'id': saleId,
        'status': 'REVERSED',
        'void_reason': trimmed,
      });
    });
  }

  /// Records a customer debt repayment (kept separate from new sales revenue).
  Future<DebtPayment> recordDebtRepayment({
    required String shopId,
    required String userId,
    required String customerId,
    required CurrencyCode currency,
    required String paymentMethod, // CASH or MOBILE_MONEY
    required int amountMinor,
    String? saleId,
    String? note,
  }) async {
    if (amountMinor <= 0) {
      throw ArgumentError('Repayment amount must be positive.');
    }
    if (paymentMethod != 'CASH' && paymentMethod != 'MOBILE_MONEY') {
      throw ArgumentError('Invalid payment method.');
    }
    final id = _uuid.v4();
    await transaction(() async {
      await into(debtPayments).insert(
        DebtPaymentsCompanion.insert(
          id: id,
          shopId: shopId,
          customerId: customerId,
          saleId: Value(saleId),
          amount: amountMinor,
          currency: currency.code,
          paymentMethod: paymentMethod,
          note: Value(note?.trim()),
        ),
      );
      await _logAudit(shopId, userId, 'DEBT_REPAYMENT', 'debt_payment', id, {
        'customer_id': customerId,
        'currency': currency.code,
        'amount_minor': amountMinor,
        'method': paymentMethod,
      });
      await _enqueueSync(shopId, 'debt_payment', id, 'INSERT', {
        'id': id,
        'customer_id': customerId,
        'amount': amountMinor,
        'currency': currency.code,
      });
    });
    return (select(debtPayments)..where((t) => t.id.equals(id))).getSingle();
  }

  Future<void> _logAudit(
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

  Future<void> _enqueueSync(
    String shopId,
    String entityType,
    String entityId,
    String operation,
    Map<String, Object?> payload,
  ) {
    return into(syncQueue).insert(
      SyncQueueCompanion.insert(
        id: _uuid.v4(),
        shopId: shopId,
        entityType: entityType,
        entityId: entityId,
        operation: operation,
        payloadJson: jsonEncode(payload),
      ),
    );
  }
}
