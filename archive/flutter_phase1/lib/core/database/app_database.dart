import 'dart:io';

import 'package:drift/drift.dart';
import 'package:drift/native.dart';
import 'package:path/path.dart' as p;
import 'package:path_provider/path_provider.dart';

import 'daos/customer_dao.dart';
import 'daos/expense_dao.dart';
import 'daos/multi_shop_dao.dart';
import 'daos/product_dao.dart';
import 'daos/sales_dao.dart';
import 'daos/shop_dao.dart';
import 'daos/stock_count_dao.dart';
import 'tables.dart';

part 'app_database.g.dart';

/// Primary offline-first SQLite database powered by Drift (Schema v3).
///
/// Run code generation before compiling locally:
/// ```sh
/// dart run build_runner build --delete-conflicting-outputs
/// ```
@DriftDatabase(
  tables: [
    Users,
    Shops,
    Branches,
    BranchMembers,
    CurrencyTypes,
    Categories,
    Products,
    Customers,
    StockSessions,
    Sales,
    SaleItems,
    Payments,
    DebtPayments,
    Expenses,
    StockMovements,
    StockCounts,
    StockTransfers,
    StockTransferItems,
    CashSessions,
    SubscriptionStates,
    AuditLogs,
    SyncQueue,
  ],
  daos: [
    ShopDao,
    ProductDao,
    CustomerDao,
    SalesDao,
    StockCountDao,
    ExpenseDao,
    MultiShopDao,
  ],
)
class AppDatabase extends _$AppDatabase {
  AppDatabase([QueryExecutor? executor]) : super(executor ?? _openConnection());

  @override
  int get schemaVersion => 4;

  @override
  MigrationStrategy get migration => MigrationStrategy(
        onCreate: (Migrator m) async {
          await m.createAll();
          await _seedCurrencyTypes();
          await _createIndexes();
        },
        onUpgrade: (Migrator m, int from, int to) async {
          if (from < 2) {
            // Non-destructive v1 -> v2 migration preserving all financial records.
            await m.createTable(branches);
            await m.createTable(branchMembers);
            await m.createTable(stockTransfers);
            await m.createTable(stockTransferItems);
            await m.createTable(subscriptionStates);

            await m.addColumn(products, products.branchId);
            await m.addColumn(stockSessions, stockSessions.branchId);
            await m.addColumn(sales, sales.branchId);
            await m.addColumn(sales, sales.cashierUserId);
            await m.addColumn(sales, sales.idempotencyKey);
            await m.addColumn(sales, sales.voidReason);
            await m.addColumn(debtPayments, debtPayments.note);
            await m.addColumn(expenses, expenses.branchId);
            await m.addColumn(expenses, expenses.isInventoryPurchase);
            await m.addColumn(expenses, expenses.notes);
            await m.addColumn(stockMovements, stockMovements.branchId);
            await m.addColumn(stockCounts, stockCounts.stockDifference);
            await m.addColumn(stockCounts, stockCounts.isConfirmed);
            await m.addColumn(cashSessions, cashSessions.branchId);
            await m.addColumn(cashSessions, cashSessions.cashierUserId);
            await m.addColumn(auditLogs, auditLogs.branchId);
          }

          if (from < 3) {
            // Non-destructive v2 -> v3 migration: CurrencyTypes, Categories,
            // and UTC timestamps / category FK column on Products.
            await m.createTable(currencyTypes);
            await m.createTable(categories);
            await _seedCurrencyTypes();

            await m.addColumn(products, products.categoryId);

            // SQLite forbids non-constant defaults in ALTER TABLE ADD COLUMN,
            // so add with constant 0 and immediately backfill UTC epoch seconds.
            await customStatement(
              'ALTER TABLE products ADD COLUMN created_at INTEGER NOT NULL DEFAULT 0',
            );
            await customStatement(
              'ALTER TABLE products ADD COLUMN updated_at INTEGER NOT NULL DEFAULT 0',
            );
            await customStatement(
              "UPDATE products SET created_at = CAST(strftime('%s','now') AS INTEGER) WHERE created_at = 0",
            );
            await customStatement(
              "UPDATE products SET updated_at = CAST(strftime('%s','now') AS INTEGER) WHERE updated_at = 0",
            );

            await _backfillCategoriesFromProducts();
          }

          if (from < 4) {
            // Non-destructive v3 -> v4 migration: Customer address/updatedAt,
            // credit sale dueDate, and repayment receipt/grouping/reversal fields.
            await m.addColumn(customers, customers.address);
            await customStatement(
              'ALTER TABLE customers ADD COLUMN updated_at INTEGER NOT NULL DEFAULT 0',
            );
            await customStatement(
              "UPDATE customers SET updated_at = CAST(strftime('%s','now') AS INTEGER) WHERE updated_at = 0",
            );

            await m.addColumn(sales, sales.dueDate);

            await m.addColumn(debtPayments, debtPayments.receiptNumber);
            await m.addColumn(debtPayments, debtPayments.groupId);
            await customStatement(
              "ALTER TABLE debt_payments ADD COLUMN status TEXT NOT NULL DEFAULT 'COMPLETED'",
            );
            await m.addColumn(debtPayments, debtPayments.reversalReason);
            await m.addColumn(debtPayments, debtPayments.reversedAt);
          }

          await _createIndexes();
        },
        beforeOpen: (OpeningDetails details) async {
          // Enforce SQLite foreign key constraints on every connection.
          await customStatement('PRAGMA foreign_keys = ON');
          // Guarantee baseline USD & ZiG currency rows exist offline.
          await _seedCurrencyTypes();
        },
      );

  Future<void> _seedCurrencyTypes() async {
    final nowEpoch = DateTime.now().toUtc().millisecondsSinceEpoch ~/ 1000;
    await customStatement(
      '''
      INSERT OR IGNORE INTO currency_types
        (code, name, symbol, minor_unit_digits, minor_unit_name, is_active, sort_order, created_at)
      VALUES
        ('USD', 'US Dollar', 'US\$', 2, 'cents', 1, 0, ?),
        ('ZIG', 'Zimbabwe Gold', 'ZiG ', 2, 'cents', 1, 1, ?)
      ''',
      [nowEpoch, nowEpoch],
    );
  }

  /// Creates normalized category records from any legacy text category values
  /// on existing products and links `products.category_id`.
  Future<void> _backfillCategoriesFromProducts() async {
    final rows = await customSelect(
      '''
      SELECT DISTINCT shop_id, TRIM(category) AS cat_name
      FROM products
      WHERE category IS NOT NULL AND TRIM(category) <> ''
      ''',
    ).get();

    final nowEpoch = DateTime.now().toUtc().millisecondsSinceEpoch ~/ 1000;
    for (final row in rows) {
      final shopId = row.read<String>('shop_id');
      final catName = row.read<String>('cat_name');
      final existing = await customSelect(
        'SELECT id FROM categories WHERE shop_id = ? AND LOWER(name) = LOWER(?) LIMIT 1',
        variables: [Variable.withString(shopId), Variable.withString(catName)],
      ).getSingleOrNull();

      final categoryId = existing != null
          ? existing.read<String>('id')
          : 'cat_${shopId}_${catName.toLowerCase().replaceAll(RegExp(r'[^a-z0-9]+'), '_')}';

      if (existing == null) {
        await customStatement(
          '''
          INSERT OR IGNORE INTO categories
            (id, shop_id, name, is_active, sort_order, created_at, updated_at)
          VALUES (?, ?, ?, 1, 100, ?, ?)
          ''',
          [categoryId, shopId, catName, nowEpoch, nowEpoch],
        );
      }

      await customStatement(
        '''
        UPDATE products
        SET category_id = ?
        WHERE shop_id = ? AND LOWER(TRIM(category)) = LOWER(?) AND category_id IS NULL
        ''',
        [categoryId, shopId, catName],
      );
    }
  }

  /// Phase 14 database maintenance helper: runs SQLite integrity & FK checks
  /// without ever deleting financial records.
  Future<DbHealthReport> runIntegrityCheck() async {
    final integrityRows = await customSelect('PRAGMA integrity_check').get();
    final integrityOk = integrityRows.length == 1 &&
        (integrityRows.first.data.values.first?.toString().toLowerCase() == 'ok');

    final fkRows = await customSelect('PRAGMA foreign_key_check').get();
    final dupRows = await customSelect(
      '''
      SELECT idempotency_key, COUNT(*) AS cnt
      FROM sales
      WHERE idempotency_key IS NOT NULL
      GROUP BY idempotency_key
      HAVING cnt > 1
      ''',
    ).get();

    return DbHealthReport(
      integrityOk: integrityOk,
      foreignKeyViolations: fkRows.length,
      duplicateSaleKeys: dupRows.length,
    );
  }

  Future<void> _createIndexes() async {
    await customStatement(
      'CREATE UNIQUE INDEX IF NOT EXISTS idx_categories_shop_name ON categories(shop_id, name COLLATE NOCASE)',
    );
    await customStatement(
      'CREATE INDEX IF NOT EXISTS idx_products_shop ON products(shop_id)',
    );
    await customStatement(
      'CREATE INDEX IF NOT EXISTS idx_products_category ON products(category_id)',
    );
    await customStatement(
      'CREATE INDEX IF NOT EXISTS idx_products_shop_currency ON products(shop_id, currency)',
    );
    await customStatement(
      'CREATE INDEX IF NOT EXISTS idx_customers_shop ON customers(shop_id)',
    );
    await customStatement(
      'CREATE INDEX IF NOT EXISTS idx_sales_shop_date ON sales(shop_id, created_at)',
    );
    await customStatement(
      'CREATE UNIQUE INDEX IF NOT EXISTS idx_sales_idempotency ON sales(idempotency_key) WHERE idempotency_key IS NOT NULL',
    );
    await customStatement(
      'CREATE INDEX IF NOT EXISTS idx_sales_customer ON sales(customer_id)',
    );
    await customStatement(
      'CREATE INDEX IF NOT EXISTS idx_stock_movements_product ON stock_movements(product_id, created_at)',
    );
    await customStatement(
      'CREATE INDEX IF NOT EXISTS idx_debt_payments_customer ON debt_payments(customer_id, created_at)',
    );
    await customStatement(
      'CREATE INDEX IF NOT EXISTS idx_debt_payments_shop_date ON debt_payments(shop_id, created_at)',
    );
    await customStatement(
      'CREATE INDEX IF NOT EXISTS idx_debt_payments_sale ON debt_payments(sale_id)',
    );
    await customStatement(
      'CREATE INDEX IF NOT EXISTS idx_debt_payments_group ON debt_payments(group_id)',
    );
    await customStatement(
      'CREATE INDEX IF NOT EXISTS idx_expenses_shop_date ON expenses(shop_id, created_at)',
    );
    await customStatement(
      'CREATE INDEX IF NOT EXISTS idx_sync_queue_status ON sync_queue(status, created_at)',
    );
    await customStatement(
      'CREATE INDEX IF NOT EXISTS idx_transfers_shop_status ON stock_transfers(shop_id, status)',
    );
  }
}

class DbHealthReport {
  const DbHealthReport({
    required this.integrityOk,
    required this.foreignKeyViolations,
    required this.duplicateSaleKeys,
  });

  final bool integrityOk;
  final int foreignKeyViolations;
  final int duplicateSaleKeys;

  bool get isHealthy =>
      integrityOk && foreignKeyViolations == 0 && duplicateSaleKeys == 0;
}

LazyDatabase _openConnection() {
  return LazyDatabase(() async {
    final dbFolder = await getApplicationDocumentsDirectory();
    final file = File(p.join(dbFolder.path, 'tuckshop_books.sqlite'));
    return NativeDatabase.createInBackground(file);
  });
}
