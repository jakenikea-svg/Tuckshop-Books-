import 'dart:convert';

import 'package:drift/drift.dart';
import 'package:uuid/uuid.dart';

import '../app_database.dart';
import '../tables.dart';

part 'shop_dao.g.dart';

/// Handles owner profile & tuckshop setup, initial open trading session,
/// and opening USD/ZiG cash & mobile money balances atomically.
@DriftAccessor(
  tables: [
    Users,
    Shops,
    Categories,
    StockSessions,
    CashSessions,
    AuditLogs,
    SyncQueue,
  ],
)
class ShopDao extends DatabaseAccessor<AppDatabase> with _$ShopDaoMixin {
  ShopDao(super.db);

  static const _uuid = Uuid();

  Stream<Shop?> watchActiveShop() {
    return (select(shops)
          ..where((s) => s.isActive.equals(true))
          ..limit(1))
        .watchSingleOrNull();
  }

  Stream<User?> watchPrimaryUser() {
    return (select(users)..limit(1)).watchSingleOrNull();
  }

  Future<Shop> createShopWithOpeningBalances({
    required String ownerName,
    required String phone,
    String? email,
    required String shopName,
    String? address,
    required String defaultCurrency,
    required int openingUsdCashMinor,
    required int openingUsdMobileMinor,
    required int openingZigCashMinor,
    required int openingZigMobileMinor,
  }) {
    return transaction(() async {
      final userId = _uuid.v4();
      final shopId = _uuid.v4();
      final now = DateTime.now().toUtc();

      await into(users).insert(
        UsersCompanion.insert(
          id: userId,
          fullName: ownerName.trim(),
          phone: phone.trim(),
          email: Value(email?.trim().isEmpty ?? true ? null : email!.trim()),
          createdAt: Value(now),
        ),
      );

      final shopCompanion = ShopsCompanion.insert(
        id: shopId,
        ownerId: userId,
        name: shopName.trim(),
        phone: phone.trim(),
        address: Value(address?.trim().isEmpty ?? true ? null : address!.trim()),
        defaultCurrency: Value(defaultCurrency),
        timezone: const Value('Africa/Harare'),
        createdAt: Value(now),
      );
      await into(shops).insert(shopCompanion);

      // Start initial Individual trading session (prevents double-counting)
      await into(stockSessions).insert(
        StockSessionsCompanion.insert(
          id: _uuid.v4(),
          shopId: shopId,
          mode: 'INDIVIDUAL',
          status: 'OPEN',
          startedAt: Value(now),
        ),
      );

      // Opening balances strictly separate per currency & payment account
      final openingAccounts = <(String, String, int)>[
        ('USD', 'CASH', openingUsdCashMinor),
        ('USD', 'MOBILE_MONEY', openingUsdMobileMinor),
        ('ZIG', 'CASH', openingZigCashMinor),
        ('ZIG', 'MOBILE_MONEY', openingZigMobileMinor),
      ];
      for (final (currency, account, opening) in openingAccounts) {
        await into(cashSessions).insert(
          CashSessionsCompanion.insert(
            id: _uuid.v4(),
            shopId: shopId,
            currency: currency,
            paymentAccount: account,
            openingBalance: opening,
            expectedClosing: opening,
            status: 'OPEN',
            openedAt: Value(now),
          ),
        );
      }

      // Seed starter product categories for the new shop (offline-ready).
      await _seedDefaultCategories(shopId, now);

      final summary = jsonEncode({
        'shopName': shopName.trim(),
        'defaultCurrency': defaultCurrency,
      });
      await into(auditLogs).insert(
        AuditLogsCompanion.insert(
          id: _uuid.v4(),
          shopId: shopId,
          userId: userId,
          action: 'SHOP_CREATED',
          entityType: 'shops',
          entityId: shopId,
          newValuesJson: Value(summary),
          createdAt: Value(now),
        ),
      );
      await into(syncQueue).insert(
        SyncQueueCompanion.insert(
          id: _uuid.v4(),
          shopId: shopId,
          entityType: 'shops',
          entityId: shopId,
          operation: 'INSERT',
          payloadJson: summary,
          createdAt: Value(now),
        ),
      );

      return (select(shops)..where((s) => s.id.equals(shopId))).getSingle();
    });
  }

  Future<void> _seedDefaultCategories(String shopId, DateTime now) async {
    const defaults = <(String, String)>[
      ('Beverages', 'local_drink'),
      ('Bread & Bakery', 'bakery_dining'),
      ('Snacks & Sweets', 'cookie'),
      ('Groceries', 'shopping_basket'),
      ('Dairy & Eggs', 'egg'),
      ('Airtime & Data', 'phone_android'),
      ('Household', 'cleaning_services'),
      ('General', 'inventory_2'),
    ];
    for (var i = 0; i < defaults.length; i++) {
      final (name, iconKey) = defaults[i];
      await into(categories).insert(
        CategoriesCompanion.insert(
          id: _uuid.v4(),
          shopId: shopId,
          name: name,
          iconKey: Value(iconKey),
          sortOrder: Value(i),
          createdAt: Value(now),
          updatedAt: Value(now),
        ),
        mode: InsertMode.insertOrIgnore,
      );
    }
  }

  Future<void> ensureDefaultCategories(String shopId) async {
    final existing = await (select(categories)
          ..where((c) => c.shopId.equals(shopId))
          ..limit(1))
        .getSingleOrNull();
    if (existing == null) {
      await _seedDefaultCategories(shopId, DateTime.now().toUtc());
    }
  }
}
