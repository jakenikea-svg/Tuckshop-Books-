import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../money/money.dart';
import '../sync/sync_service.dart';
import 'app_database.dart';
import 'daos/customer_dao.dart';
import 'daos/expense_dao.dart';
import 'daos/multi_shop_dao.dart';
import 'daos/product_dao.dart';
import 'daos/sales_dao.dart';
import 'daos/shop_dao.dart';
import 'daos/stock_count_dao.dart';

/// Singleton Drift database provider disposed automatically with the container.
final appDatabaseProvider = Provider<AppDatabase>((ref) {
  final db = AppDatabase();
  ref.onDispose(db.close);
  return db;
});

final shopDaoProvider = Provider<ShopDao>((ref) {
  return ref.watch(appDatabaseProvider).shopDao;
});

final productDaoProvider = Provider<ProductDao>((ref) {
  return ref.watch(appDatabaseProvider).productDao;
});

final customerDaoProvider = Provider<CustomerDao>((ref) {
  return ref.watch(appDatabaseProvider).customerDao;
});

final salesDaoProvider = Provider<SalesDao>((ref) {
  return ref.watch(appDatabaseProvider).salesDao;
});

final stockCountDaoProvider = Provider<StockCountDao>((ref) {
  return ref.watch(appDatabaseProvider).stockCountDao;
});

final expenseDaoProvider = Provider<ExpenseDao>((ref) {
  return ref.watch(appDatabaseProvider).expenseDao;
});

final multiShopDaoProvider = Provider<MultiShopDao>((ref) {
  return ref.watch(appDatabaseProvider).multiShopDao;
});

final syncServiceProvider = Provider<SyncService>((ref) {
  return SyncService(ref.watch(appDatabaseProvider));
});

/// Currently selected dashboard currency (USD and ZiG are always viewed separately).
final selectedCurrencyProvider = StateProvider<CurrencyCode>((ref) {
  return CurrencyCode.usd;
});

final activeShopProvider = StreamProvider<Shop?>((ref) {
  return ref.watch(shopDaoProvider).watchActiveShop();
});

final primaryUserProvider = StreamProvider<User?>((ref) {
  return ref.watch(shopDaoProvider).watchPrimaryUser();
});

final allShopsProvider = StreamProvider<List<Shop>>((ref) {
  return ref.watch(multiShopDaoProvider).watchAllShops();
});

final currencyTypesProvider = StreamProvider<List<CurrencyType>>((ref) {
  return ref.watch(productDaoProvider).watchCurrencyTypes();
});

final shopCategoriesProvider = StreamProvider<List<Category>>((ref) {
  final shop = ref.watch(activeShopProvider).valueOrNull;
  if (shop == null) return Stream.value(const []);
  return ref.watch(productDaoProvider).watchCategories(shop.id);
});

final allShopCategoriesProvider = StreamProvider<List<Category>>((ref) {
  final shop = ref.watch(activeShopProvider).valueOrNull;
  if (shop == null) return Stream.value(const []);
  return ref
      .watch(productDaoProvider)
      .watchCategories(shop.id, includeInactive: true);
});

final shopProductsProvider = StreamProvider<List<Product>>((ref) {
  final shop = ref.watch(activeShopProvider).valueOrNull;
  if (shop == null) return Stream.value(const []);
  return ref.watch(productDaoProvider).watchProducts(shop.id);
});

final lowStockProductsProvider = StreamProvider<List<Product>>((ref) {
  final shop = ref.watch(activeShopProvider).valueOrNull;
  if (shop == null) return Stream.value(const []);
  return ref.watch(productDaoProvider).watchLowStockProducts(shop.id);
});

final productByIdProvider =
    StreamProvider.family<Product?, String>((ref, productId) {
  return ref.watch(productDaoProvider).watchProductById(productId);
});

final productMovementsProvider =
    StreamProvider.family<List<StockMovement>, String>((ref, productId) {
  return ref.watch(productDaoProvider).watchStockMovementsForProduct(productId);
});

final stockSearchQueryProvider = StateProvider<String>((ref) => '');
final selectedCategoryFilterProvider = StateProvider<String?>((ref) => null);
final selectedStockCurrencyFilterProvider =
    StateProvider<CurrencyCode?>((ref) => null);
final showLowStockOnlyProvider = StateProvider<bool>((ref) => false);
final showArchivedProductsProvider = StateProvider<bool>((ref) => false);

final shopSalesProvider = StreamProvider<List<Sale>>((ref) {
  final shop = ref.watch(activeShopProvider).valueOrNull;
  if (shop == null) return Stream.value(const []);
  return ref.watch(salesDaoProvider).watchSales(shop.id);
});

final shopCustomersProvider = StreamProvider<List<Customer>>((ref) {
  final shop = ref.watch(activeShopProvider).valueOrNull;
  if (shop == null) return Stream.value(const []);
  return ref
      .watch(customerDaoProvider)
      .watchCustomers(shop.id, includeInactive: false);
});

final allShopCustomersProvider = StreamProvider<List<Customer>>((ref) {
  final shop = ref.watch(activeShopProvider).valueOrNull;
  if (shop == null) return Stream.value(const []);
  return ref
      .watch(customerDaoProvider)
      .watchCustomers(shop.id, includeInactive: true);
});

final shopSalePaymentsProvider = StreamProvider<List<Payment>>((ref) {
  final shop = ref.watch(activeShopProvider).valueOrNull;
  if (shop == null) return Stream.value(const []);
  return ref.watch(salesDaoProvider).watchPayments(shop.id);
});

final shopSaleItemsProvider = StreamProvider<List<SaleItem>>((ref) {
  return ref.watch(salesDaoProvider).watchAllSaleItems();
});

final shopDebtPaymentsProvider = StreamProvider<List<DebtPayment>>((ref) {
  final shop = ref.watch(activeShopProvider).valueOrNull;
  if (shop == null) return Stream.value(const []);
  return ref.watch(salesDaoProvider).watchDebtPayments(shop.id);
});

/// Reactive credit book computed strictly from real Drift tables.
/// Rebuilds automatically whenever customers, sales, payments, or repayments change.
final creditBookSnapshotProvider = Provider<CreditBookSnapshot>((ref) {
  final customers = ref.watch(allShopCustomersProvider).valueOrNull ?? const [];
  final sales = ref.watch(shopSalesProvider).valueOrNull ?? const [];
  final items = ref.watch(shopSaleItemsProvider).valueOrNull ?? const [];
  final checkoutPayments =
      ref.watch(shopSalePaymentsProvider).valueOrNull ?? const [];
  final debtPayments =
      ref.watch(shopDebtPaymentsProvider).valueOrNull ?? const [];

  return CustomerDao.buildCreditBookSnapshot(
    customers: customers,
    sales: sales,
    saleItems: items,
    checkoutPayments: checkoutPayments,
    debtPayments: debtPayments,
  );
});

final customerCreditAccountProvider =
    Provider.family<CustomerCreditAccount?, String>((ref, customerId) {
  final snapshot = ref.watch(creditBookSnapshotProvider);
  for (final account in snapshot.accounts) {
    if (account.customer.id == customerId) return account;
  }
  return null;
});

final debtSearchQueryProvider = StateProvider<String>((ref) => '');
final debtStatusFilterProvider = StateProvider<String>((ref) => 'ALL'); // ALL, OWING, OVERDUE, SETTLED
final debtCurrencyFilterProvider = StateProvider<CurrencyCode?>((ref) => null);
final debtDateFilterProvider = StateProvider<String>((ref) => 'ALL'); // ALL, 7D, 30D
final showInactiveCustomersProvider = StateProvider<bool>((ref) => false);

final shopExpensesProvider = StreamProvider<List<Expense>>((ref) {
  final shop = ref.watch(activeShopProvider).valueOrNull;
  if (shop == null) return Stream.value(const []);
  return ref.watch(expenseDaoProvider).watchExpenses(shop.id);
});

final stockMovementsProvider = StreamProvider<List<StockMovement>>((ref) {
  final shop = ref.watch(activeShopProvider).valueOrNull;
  if (shop == null) return Stream.value(const []);
  return ref.watch(productDaoProvider).watchStockMovements(shop.id);
});

final openStockSessionProvider = StreamProvider<StockSession?>((ref) {
  final shop = ref.watch(activeShopProvider).valueOrNull;
  if (shop == null) return Stream.value(null);
  return ref.watch(stockCountDaoProvider).watchOpenSession(shop.id);
});
