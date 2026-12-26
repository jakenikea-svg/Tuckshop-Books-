import 'dart:convert';

import 'package:drift/drift.dart';
import 'package:uuid/uuid.dart';

import '../../money/money.dart';
import '../app_database.dart';
import '../tables.dart';

part 'expense_dao.g.dart';

/// Phase 5: Operating expenses vs inventory (stock) purchases.
/// Stock purchases increase inventory and are NOT counted as immediate operating expenses.
@DriftAccessor(tables: [Expenses, AuditLogs, SyncQueue])
class ExpenseDao extends DatabaseAccessor<AppDatabase> with _$ExpenseDaoMixin {
  ExpenseDao(super.db);

  static const _uuid = Uuid();

  static const List<String> operatingCategories = [
    'Rent',
    'Electricity',
    'Water',
    'Transport',
    'Salaries',
    'Repairs',
    'Other Operating',
  ];

  static const String stockPurchaseCategory = 'Stock Purchase';

  Stream<List<Expense>> watchExpenses(String shopId) {
    return (select(expenses)
          ..where((t) => t.shopId.equals(shopId))
          ..orderBy([(t) => OrderingTerm.desc(t.createdAt)]))
        .watch();
  }

  Future<Expense> recordExpense({
    required String shopId,
    required String userId,
    required String category,
    required String description,
    required int amountMinor,
    required CurrencyCode currency,
    required String paymentMethod, // CASH or MOBILE_MONEY
    bool isInventoryPurchase = false,
    String? branchId,
    String? notes,
  }) async {
    if (amountMinor <= 0) {
      throw ArgumentError('Expense amount must be positive.');
    }
    if (paymentMethod != 'CASH' && paymentMethod != 'MOBILE_MONEY') {
      throw ArgumentError('Invalid payment method.');
    }
    final isStock = isInventoryPurchase || category == stockPurchaseCategory;
    final id = _uuid.v4();

    await transaction(() async {
      await into(expenses).insert(
        ExpensesCompanion.insert(
          id: id,
          shopId: shopId,
          branchId: Value(branchId),
          category: category,
          description: description.trim().isEmpty ? category : description.trim(),
          amount: amountMinor,
          currency: currency.code,
          paymentMethod: paymentMethod,
          isInventoryPurchase: Value(isStock),
          notes: Value(notes?.trim()),
        ),
      );
      await into(auditLogs).insert(
        AuditLogsCompanion.insert(
          id: _uuid.v4(),
          shopId: shopId,
          branchId: Value(branchId),
          userId: userId,
          action: isStock ? 'RECORD_INVENTORY_PURCHASE' : 'RECORD_EXPENSE',
          entityType: 'expense',
          entityId: id,
          newValuesJson: Value(
            jsonEncode({
              'category': category,
              'amount_minor': amountMinor,
              'currency': currency.code,
              'is_inventory_purchase': isStock,
            }),
          ),
        ),
      );
      await into(syncQueue).insert(
        SyncQueueCompanion.insert(
          id: _uuid.v4(),
          shopId: shopId,
          entityType: 'expense',
          entityId: id,
          operation: 'INSERT',
          payloadJson: jsonEncode({
            'id': id,
            'category': category,
            'amount': amountMinor,
            'currency': currency.code,
            'is_inventory_purchase': isStock,
          }),
        ),
      );
    });

    return (select(expenses)..where((t) => t.id.equals(id))).getSingle();
  }
}
