import 'package:drift/drift.dart';

/// Core relational tables for Tuckshop Books (MVP + Phases 3, 5, 7, 9, 10, 13).
///
/// Rules enforced here:
/// - UUID primary keys stored as TEXT for conflict-free multi-device sync.
/// - All monetary columns are integer minor units (never floating-point).
/// - Timestamps are UTC; display in Africa/Harare timezone.
/// - Foreign keys enforced via `PRAGMA foreign_keys = ON` in AppDatabase.
/// - Every shop-owned table carries `shopId`.

class Users extends Table {
  TextColumn get id => text()();
  TextColumn get fullName => text()();
  TextColumn get phone => text()();
  TextColumn get email => text().nullable()();
  DateTimeColumn get createdAt => dateTime().withDefault(currentDateAndTime)();

  @override
  Set<Column> get primaryKey => {id};
}

class Shops extends Table {
  TextColumn get id => text()();
  TextColumn get ownerId => text().references(Users, #id)();
  TextColumn get name => text()();
  TextColumn get phone => text()();
  TextColumn get address => text().nullable()();
  TextColumn get timezone =>
      text().withDefault(const Constant('Africa/Harare'))();
  TextColumn get defaultCurrency => text().customConstraint(
        "NOT NULL DEFAULT 'USD' CHECK (default_currency IN ('USD', 'ZIG'))",
      )();
  DateTimeColumn get createdAt => dateTime().withDefault(currentDateAndTime)();
  BoolColumn get isActive => boolean().withDefault(const Constant(true))();

  @override
  Set<Column> get primaryKey => {id};
}

@DataClassName('Branch')
class Branches extends Table {
  TextColumn get id => text()();
  TextColumn get shopId => text().references(Shops, #id)();
  TextColumn get name => text()();
  TextColumn get location => text()();
  TextColumn get contactPhone => text().nullable()();
  TextColumn get managerUserId => text().nullable().references(Users, #id)();
  DateTimeColumn get openedAt => dateTime().withDefault(currentDateAndTime)();
  BoolColumn get isActive => boolean().withDefault(const Constant(true))();

  @override
  Set<Column> get primaryKey => {id};
}

class BranchMembers extends Table {
  TextColumn get id => text()();
  TextColumn get shopId => text().references(Shops, #id)();
  TextColumn get branchId => text().nullable().references(Branches, #id)();
  TextColumn get userId => text().references(Users, #id)();
  TextColumn get fullName => text()();
  TextColumn get phone => text()();
  TextColumn get role => text().customConstraint(
        "NOT NULL CHECK (role IN ('OWNER', 'ADMIN', 'BRANCH_MANAGER', 'CASHIER', 'STOCK_CONTROLLER'))",
      )();
  TextColumn get customPermissionsJson =>
      text().withDefault(const Constant('{}'))();
  BoolColumn get isActive => boolean().withDefault(const Constant(true))();
  DateTimeColumn get createdAt => dateTime().withDefault(currentDateAndTime)();

  @override
  Set<Column> get primaryKey => {id};
}

class CurrencyTypes extends Table {
  TextColumn get code => text().customConstraint(
        "NOT NULL CHECK (code IN ('USD', 'ZIG'))",
      )();
  TextColumn get name => text()();
  TextColumn get symbol => text()();
  IntColumn get minorUnitDigits =>
      integer().withDefault(const Constant(2))();
  TextColumn get minorUnitName => text()();
  BoolColumn get isActive => boolean().withDefault(const Constant(true))();
  IntColumn get sortOrder => integer().withDefault(const Constant(0))();
  DateTimeColumn get createdAt => dateTime().withDefault(currentDateAndTime)();

  @override
  Set<Column> get primaryKey => {code};
}

class Categories extends Table {
  TextColumn get id => text()();
  TextColumn get shopId => text().references(Shops, #id)();
  TextColumn get name => text()();
  TextColumn get iconKey => text().nullable()();
  BoolColumn get isActive => boolean().withDefault(const Constant(true))();
  IntColumn get sortOrder => integer().withDefault(const Constant(0))();
  DateTimeColumn get createdAt => dateTime().withDefault(currentDateAndTime)();
  DateTimeColumn get updatedAt => dateTime().withDefault(currentDateAndTime)();

  @override
  Set<Column> get primaryKey => {id};
}

class Products extends Table {
  TextColumn get id => text()();
  TextColumn get shopId => text().references(Shops, #id)();
  TextColumn get branchId => text().nullable().references(Branches, #id)();
  TextColumn get categoryId =>
      text().nullable().references(Categories, #id)();
  TextColumn get name => text()();
  TextColumn get category => text()();
  TextColumn get unit => text()();
  TextColumn get currency => text().customConstraint(
        "NOT NULL CHECK (currency IN ('USD', 'ZIG')) REFERENCES currency_types(code)",
      )();
  IntColumn get costPrice => integer()(); // minor units (WAC cost basis)
  IntColumn get sellingPrice => integer()(); // minor units
  IntColumn get quantity => integer().withDefault(const Constant(0))();
  IntColumn get lowStockLevel => integer().withDefault(const Constant(5))();
  BoolColumn get isActive => boolean().withDefault(const Constant(true))();
  IntColumn get version => integer().withDefault(const Constant(1))();
  DateTimeColumn get createdAt => dateTime().withDefault(currentDateAndTime)();
  DateTimeColumn get updatedAt => dateTime().withDefault(currentDateAndTime)();

  @override
  Set<Column> get primaryKey => {id};
}

class Customers extends Table {
  TextColumn get id => text()();
  TextColumn get shopId => text().references(Shops, #id)();
  TextColumn get name => text()();
  TextColumn get phone => text()();
  TextColumn get address => text().nullable()();
  TextColumn get notes => text().nullable()();
  DateTimeColumn get createdAt => dateTime().withDefault(currentDateAndTime)();
  DateTimeColumn get updatedAt => dateTime().withDefault(currentDateAndTime)();
  BoolColumn get isActive => boolean().withDefault(const Constant(true))();
  IntColumn get version => integer().withDefault(const Constant(1))();

  @override
  Set<Column> get primaryKey => {id};
}

class StockSessions extends Table {
  TextColumn get id => text()();
  TextColumn get shopId => text().references(Shops, #id)();
  TextColumn get branchId => text().nullable().references(Branches, #id)();
  TextColumn get mode => text().customConstraint(
        "NOT NULL CHECK (mode IN ('INDIVIDUAL', 'COUNT'))",
      )();
  TextColumn get status => text().customConstraint(
        "NOT NULL CHECK (status IN ('OPEN', 'CLOSED'))",
      )();
  DateTimeColumn get startedAt => dateTime().withDefault(currentDateAndTime)();
  DateTimeColumn get closedAt => dateTime().nullable()();

  @override
  Set<Column> get primaryKey => {id};
}

class Sales extends Table {
  TextColumn get id => text()();
  TextColumn get shopId => text().references(Shops, #id)();
  TextColumn get branchId => text().nullable().references(Branches, #id)();
  TextColumn get sessionId => text().references(StockSessions, #id)();
  TextColumn get cashierUserId => text().nullable().references(Users, #id)();
  TextColumn get saleNumber => text()();
  TextColumn get idempotencyKey => text().nullable()(); // prevents duplicate sales
  TextColumn get saleMode => text().customConstraint(
        "NOT NULL CHECK (sale_mode IN ('INDIVIDUAL', 'COUNT'))",
      )();
  TextColumn get customerId => text().nullable().references(Customers, #id)();
  TextColumn get currency => text().customConstraint(
        "NOT NULL CHECK (currency IN ('USD', 'ZIG'))",
      )();
  IntColumn get subtotal => integer()(); // minor units
  IntColumn get discount => integer().withDefault(const Constant(0))();
  IntColumn get total => integer()(); // minor units
  TextColumn get status => text().customConstraint(
        "NOT NULL DEFAULT 'COMPLETED' CHECK (status IN ('COMPLETED', 'VOIDED', 'REVERSED'))",
      )();
  TextColumn get voidReason => text().nullable()();
  DateTimeColumn get dueDate => dateTime().nullable()();
  BoolColumn get isEstimate => boolean().withDefault(const Constant(false))();
  DateTimeColumn get createdAt => dateTime().withDefault(currentDateAndTime)();

  @override
  Set<Column> get primaryKey => {id};
}

class SaleItems extends Table {
  TextColumn get id => text()();
  TextColumn get saleId => text().references(Sales, #id)();
  TextColumn get productId => text().references(Products, #id)();
  TextColumn get productName => text()(); // historical snapshot
  IntColumn get quantity => integer()();
  IntColumn get costPrice => integer()(); // historical minor units
  IntColumn get sellingPrice => integer()(); // historical minor units
  IntColumn get lineTotal => integer()(); // minor units

  @override
  Set<Column> get primaryKey => {id};
}

class Payments extends Table {
  TextColumn get id => text()();
  TextColumn get shopId => text().references(Shops, #id)();
  TextColumn get saleId => text().references(Sales, #id)();
  IntColumn get amount => integer()(); // minor units
  TextColumn get currency => text().customConstraint(
        "NOT NULL CHECK (currency IN ('USD', 'ZIG'))",
      )();
  TextColumn get paymentMethod => text().customConstraint(
        "NOT NULL CHECK (payment_method IN ('CASH', 'MOBILE_MONEY'))",
      )();
  DateTimeColumn get createdAt => dateTime().withDefault(currentDateAndTime)();

  @override
  Set<Column> get primaryKey => {id};
}

class DebtPayments extends Table {
  TextColumn get id => text()();
  TextColumn get shopId => text().references(Shops, #id)();
  TextColumn get customerId => text().references(Customers, #id)();
  TextColumn get saleId => text().nullable().references(Sales, #id)();
  TextColumn get receiptNumber => text().nullable()();
  TextColumn get groupId => text().nullable()(); // links mixed cash + mobile repayments
  IntColumn get amount => integer()(); // minor units
  TextColumn get currency => text().customConstraint(
        "NOT NULL CHECK (currency IN ('USD', 'ZIG'))",
      )();
  TextColumn get paymentMethod => text().customConstraint(
        "NOT NULL CHECK (payment_method IN ('CASH', 'MOBILE_MONEY'))",
      )();
  TextColumn get status => text().customConstraint(
        "NOT NULL DEFAULT 'COMPLETED' CHECK (status IN ('COMPLETED', 'REVERSED'))",
      )();
  TextColumn get note => text().nullable()();
  TextColumn get reversalReason => text().nullable()();
  DateTimeColumn get reversedAt => dateTime().nullable()();
  DateTimeColumn get createdAt => dateTime().withDefault(currentDateAndTime)();

  @override
  Set<Column> get primaryKey => {id};
}

class Expenses extends Table {
  TextColumn get id => text()();
  TextColumn get shopId => text().references(Shops, #id)();
  TextColumn get branchId => text().nullable().references(Branches, #id)();
  TextColumn get category => text()();
  TextColumn get description => text()();
  IntColumn get amount => integer()(); // minor units
  TextColumn get currency => text().customConstraint(
        "NOT NULL CHECK (currency IN ('USD', 'ZIG'))",
      )();
  TextColumn get paymentMethod => text().customConstraint(
        "NOT NULL CHECK (payment_method IN ('CASH', 'MOBILE_MONEY'))",
      )();
  BoolColumn get isInventoryPurchase =>
      boolean().withDefault(const Constant(false))();
  DateTimeColumn get createdAt => dateTime().withDefault(currentDateAndTime)();
  TextColumn get receiptPath => text().nullable()();
  TextColumn get notes => text().nullable()();

  @override
  Set<Column> get primaryKey => {id};
}

class StockMovements extends Table {
  TextColumn get id => text()();
  TextColumn get shopId => text().references(Shops, #id)();
  TextColumn get branchId => text().nullable().references(Branches, #id)();
  TextColumn get productId => text().references(Products, #id)();
  TextColumn get movementType => text().customConstraint(
        "NOT NULL CHECK (movement_type IN ('OPENING', 'RESTOCK', 'SALE', 'DAMAGED', 'EXPIRED', 'SPILLED', 'SPOILED', 'ADJUSTMENT', 'RETURN', 'REVERSAL', 'TRANSFER_OUT', 'TRANSFER_IN'))",
      )();
  IntColumn get quantityChange => integer()(); // + or -
  TextColumn get referenceId => text().nullable()();
  TextColumn get reason => text()();
  DateTimeColumn get createdAt => dateTime().withDefault(currentDateAndTime)();

  @override
  Set<Column> get primaryKey => {id};
}

class StockCounts extends Table {
  TextColumn get id => text()();
  TextColumn get shopId => text().references(Shops, #id)();
  TextColumn get sessionId => text().references(StockSessions, #id)();
  TextColumn get productId => text().references(Products, #id)();
  IntColumn get openingQuantity => integer()();
  IntColumn get restockedQuantity => integer().withDefault(const Constant(0))();
  IntColumn get wastedQuantity => integer().withDefault(const Constant(0))();
  IntColumn get closingQuantity => integer().nullable()();
  IntColumn get estimatedSold => integer().withDefault(const Constant(0))();
  IntColumn get stockDifference => integer().withDefault(const Constant(0))();
  BoolColumn get isConfirmed => boolean().withDefault(const Constant(false))();

  @override
  Set<Column> get primaryKey => {id};
}

class StockTransfers extends Table {
  TextColumn get id => text()();
  TextColumn get shopId => text().references(Shops, #id)();
  TextColumn get fromBranchId => text().references(Branches, #id)();
  TextColumn get toBranchId => text().references(Branches, #id)();
  TextColumn get idempotencyKey => text()();
  TextColumn get status => text().customConstraint(
        "NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'APPROVED', 'COMPLETED', 'CANCELLED'))",
      )();
  TextColumn get requestedByUserId => text().references(Users, #id)();
  TextColumn get approvedByUserId => text().nullable().references(Users, #id)();
  TextColumn get notes => text().nullable()();
  DateTimeColumn get createdAt => dateTime().withDefault(currentDateAndTime)();
  DateTimeColumn get completedAt => dateTime().nullable()();

  @override
  Set<Column> get primaryKey => {id};
}

class StockTransferItems extends Table {
  TextColumn get id => text()();
  TextColumn get transferId => text().references(StockTransfers, #id)();
  TextColumn get productId => text().references(Products, #id)();
  TextColumn get productName => text()();
  IntColumn get quantity => integer()();

  @override
  Set<Column> get primaryKey => {id};
}

class CashSessions extends Table {
  TextColumn get id => text()();
  TextColumn get shopId => text().references(Shops, #id)();
  TextColumn get branchId => text().nullable().references(Branches, #id)();
  TextColumn get cashierUserId => text().nullable().references(Users, #id)();
  TextColumn get currency => text().customConstraint(
        "NOT NULL CHECK (currency IN ('USD', 'ZIG'))",
      )();
  TextColumn get paymentAccount => text().customConstraint(
        "NOT NULL CHECK (payment_account IN ('CASH', 'MOBILE_MONEY'))",
      )();
  IntColumn get openingBalance => integer()(); // minor units
  IntColumn get expectedClosing => integer()(); // minor units
  IntColumn get actualClosing => integer().nullable()();
  IntColumn get difference => integer().nullable()();
  TextColumn get status => text().customConstraint(
        "NOT NULL CHECK (status IN ('OPEN', 'CLOSED'))",
      )();
  DateTimeColumn get openedAt => dateTime().withDefault(currentDateAndTime)();
  DateTimeColumn get closedAt => dateTime().nullable()();

  @override
  Set<Column> get primaryKey => {id};
}

class SubscriptionStates extends Table {
  TextColumn get id => text()();
  TextColumn get shopId => text().references(Shops, #id)();
  TextColumn get plan => text().customConstraint(
        "NOT NULL DEFAULT 'FREE' CHECK (plan IN ('FREE', 'TRIAL', 'MONTHLY', 'ANNUAL'))",
      )();
  TextColumn get status => text().customConstraint(
        "NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'EXPIRED', 'GRACE'))",
      )();
  DateTimeColumn get startedAt => dateTime().withDefault(currentDateAndTime)();
  DateTimeColumn get expiresAt => dateTime().nullable()();
  // Read-only access to historical records is ALWAYS preserved after expiry.

  @override
  Set<Column> get primaryKey => {id};
}

class AuditLogs extends Table {
  TextColumn get id => text()();
  TextColumn get shopId => text().references(Shops, #id)();
  TextColumn get branchId => text().nullable().references(Branches, #id)();
  TextColumn get userId => text().references(Users, #id)();
  TextColumn get action => text()();
  TextColumn get entityType => text()();
  TextColumn get entityId => text()();
  TextColumn get oldValuesJson => text().nullable()();
  TextColumn get newValuesJson => text().nullable()();
  DateTimeColumn get createdAt => dateTime().withDefault(currentDateAndTime)();

  @override
  Set<Column> get primaryKey => {id};
}

class SyncQueue extends Table {
  TextColumn get id => text()();
  TextColumn get shopId => text().references(Shops, #id)();
  TextColumn get entityType => text()();
  TextColumn get entityId => text()();
  TextColumn get operation => text().customConstraint(
        "NOT NULL CHECK (operation IN ('INSERT', 'UPDATE', 'DELETE'))",
      )();
  TextColumn get payloadJson => text()();
  TextColumn get status => text().customConstraint(
        "NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'SYNCED', 'FAILED', 'CONFLICT'))",
      )();
  IntColumn get retryCount => integer().withDefault(const Constant(0))();
  DateTimeColumn get createdAt => dateTime().withDefault(currentDateAndTime)();

  @override
  Set<Column> get primaryKey => {id};
}
