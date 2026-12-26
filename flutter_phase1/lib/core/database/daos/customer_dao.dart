import 'dart:convert';

import 'package:drift/drift.dart';
import 'package:uuid/uuid.dart';

import '../../money/money.dart';
import '../app_database.dart';
import '../tables.dart';

part 'customer_dao.g.dart';

/// Default age in days before an unpaid credit sale without an explicit
/// `dueDate` is flagged as overdue.
const int defaultCreditOverdueDays = 14;

/// A single credit sale with checkout payment breakdown and live balance.
class CreditSaleEntry {
  const CreditSaleEntry({
    required this.sale,
    required this.currency,
    required this.items,
    required this.checkoutCashMinor,
    required this.checkoutMobileMinor,
    required this.originalCreditMinor,
    required this.repaidMinor,
    required this.remainingMinor,
    required this.isOverdue,
  });

  final Sale sale;
  final CurrencyCode currency;
  final List<SaleItem> items;
  final int checkoutCashMinor;
  final int checkoutMobileMinor;
  final int originalCreditMinor;
  final int repaidMinor;
  final int remainingMinor;
  final bool isOverdue;

  int get checkoutPaidMinor => checkoutCashMinor + checkoutMobileMinor;
  bool get isSettled => remainingMinor <= 0;
}

/// Groups one or two `debt_payments` rows (cash + mobile) belonging to the same
/// repayment transaction (shared `groupId`).
class RepaymentRecord {
  const RepaymentRecord({
    required this.groupKey,
    required this.receiptNumber,
    required this.currency,
    required this.customerId,
    required this.saleId,
    required this.cashMinor,
    required this.mobileMinor,
    required this.status,
    required this.createdAt,
    required this.rows,
    this.note,
    this.reversalReason,
    this.reversedAt,
  });

  final String groupKey;
  final String receiptNumber;
  final CurrencyCode currency;
  final String customerId;
  final String? saleId;
  final int cashMinor;
  final int mobileMinor;
  final String status; // COMPLETED or REVERSED
  final DateTime createdAt;
  final List<DebtPayment> rows;
  final String? note;
  final String? reversalReason;
  final DateTime? reversedAt;

  int get totalMinor => cashMinor + mobileMinor;
  bool get isMixed => cashMinor > 0 && mobileMinor > 0;
  bool get isReversed => status == 'REVERSED';

  String get methodLabel {
    if (isMixed) return 'Cash + Mobile';
    if (cashMinor > 0) return 'Cash';
    return 'Mobile Money';
  }
}

/// Per-currency debt summary for one customer (never mixes USD and ZiG).
class CustomerCurrencyLedger {
  const CustomerCurrencyLedger({
    required this.currency,
    required this.totalCreditIssuedMinor,
    required this.totalRepaymentsMinor,
    required this.outstandingMinor,
    required this.unpaidTransactionCount,
    required this.overdueTransactionCount,
    required this.overdueMinor,
    required this.sales,
    required this.repayments,
    this.lastPaymentDate,
  });

  final CurrencyCode currency;
  final int totalCreditIssuedMinor;
  final int totalRepaymentsMinor;
  final int outstandingMinor;
  final int unpaidTransactionCount;
  final int overdueTransactionCount;
  final int overdueMinor;
  final List<CreditSaleEntry> sales;
  final List<RepaymentRecord> repayments;
  final DateTime? lastPaymentDate;

  bool get hasDebt => outstandingMinor > 0;
  bool get hasOverdue => overdueMinor > 0;
  bool get hasActivity => sales.isNotEmpty || repayments.isNotEmpty;
}

/// Complete customer profile with strictly separated USD and ZiG ledgers.
class CustomerCreditAccount {
  const CustomerCreditAccount({
    required this.customer,
    required this.usd,
    required this.zig,
  });

  final Customer customer;
  final CustomerCurrencyLedger usd;
  final CustomerCurrencyLedger zig;

  bool get hasAnyDebt => usd.hasDebt || zig.hasDebt;
  bool get hasAnyOverdue => usd.hasOverdue || zig.hasOverdue;
  int get totalUnpaidCount =>
      usd.unpaidTransactionCount + zig.unpaidTransactionCount;

  DateTime? get lastPaymentDate {
    final a = usd.lastPaymentDate;
    final b = zig.lastPaymentDate;
    if (a == null) return b;
    if (b == null) return a;
    return a.isAfter(b) ? a : b;
  }

  CustomerCurrencyLedger ledgerFor(CurrencyCode code) =>
      code == CurrencyCode.usd ? usd : zig;
}

class CurrencyDebtTotals {
  const CurrencyDebtTotals({
    required this.currency,
    required this.totalCreditIssuedMinor,
    required this.totalRepaymentsMinor,
    required this.outstandingMinor,
    required this.overdueMinor,
    required this.customersOwingCount,
    required this.overdueCustomersCount,
  });

  final CurrencyCode currency;
  final int totalCreditIssuedMinor;
  final int totalRepaymentsMinor;
  final int outstandingMinor;
  final int overdueMinor;
  final int customersOwingCount;
  final int overdueCustomersCount;
}

class CreditBookSnapshot {
  const CreditBookSnapshot({
    required this.accounts,
    required this.usdTotals,
    required this.zigTotals,
  });

  final List<CustomerCreditAccount> accounts;
  final CurrencyDebtTotals usdTotals;
  final CurrencyDebtTotals zigTotals;
}

class RepaymentReceipt {
  const RepaymentReceipt({
    required this.groupId,
    required this.receiptNumber,
    required this.customerId,
    required this.customerName,
    required this.currency,
    required this.originalDebtMinor,
    required this.cashPaidMinor,
    required this.mobilePaidMinor,
    required this.remainingBalanceMinor,
    required this.createdAt,
    this.saleId,
    this.note,
  });

  final String groupId;
  final String receiptNumber;
  final String customerId;
  final String customerName;
  final CurrencyCode currency;
  final int originalDebtMinor;
  final int cashPaidMinor;
  final int mobilePaidMinor;
  final int remainingBalanceMinor;
  final DateTime createdAt;
  final String? saleId;
  final String? note;

  int get totalRepaidMinor => cashPaidMinor + mobilePaidMinor;
  bool get isMixed => cashPaidMinor > 0 && mobilePaidMinor > 0;
  bool get isSettled => remainingBalanceMinor <= 0;
}

/// Phase 4: Customer Management, Credit Book calculations, atomic full/partial/mixed
/// repayments, and non-destructive repayment reversals.
@DriftAccessor(
  tables: [
    Customers,
    Sales,
    SaleItems,
    Payments,
    DebtPayments,
    AuditLogs,
    SyncQueue,
  ],
)
class CustomerDao extends DatabaseAccessor<AppDatabase>
    with _$CustomerDaoMixin {
  CustomerDao(super.db);

  static const _uuid = Uuid();

  Stream<List<Customer>> watchCustomers(
    String shopId, {
    bool includeInactive = false,
  }) {
    final q = select(customers)..where((c) => c.shopId.equals(shopId));
    if (!includeInactive) {
      q.where((c) => c.isActive.equals(true));
    }
    q.orderBy([
      (c) => OrderingTerm.desc(c.isActive),
      (c) => OrderingTerm.asc(c.name),
    ]);
    return q.watch();
  }

  Stream<Customer?> watchCustomerById(String customerId) {
    return (select(customers)..where((c) => c.id.equals(customerId)))
        .watchSingleOrNull();
  }

  Future<Customer> addCustomer({
    required String shopId,
    required String userId,
    required String name,
    required String phone,
    String? address,
    String? notes,
  }) {
    final cleanName = name.trim();
    final cleanPhone = phone.trim();
    if (cleanName.isEmpty) {
      throw ArgumentError('Customer name is required.');
    }
    if (cleanPhone.isEmpty) {
      throw ArgumentError('Customer phone number is required.');
    }

    return transaction(() async {
      final id = _uuid.v4();
      final now = DateTime.now().toUtc();
      final cleanAddress = _emptyToNull(address);
      final cleanNotes = _emptyToNull(notes);

      await into(customers).insert(
        CustomersCompanion.insert(
          id: id,
          shopId: shopId,
          name: cleanName,
          phone: cleanPhone,
          address: Value(cleanAddress),
          notes: Value(cleanNotes),
          createdAt: Value(now),
          updatedAt: Value(now),
        ),
      );

      final payload = {
        'id': id,
        'shop_id': shopId,
        'name': cleanName,
        'phone': cleanPhone,
        'address': cleanAddress,
        'notes': cleanNotes,
      };
      await _logAudit(shopId, userId, 'CUSTOMER_ADDED', 'customers', id, payload, now);
      await _enqueueSync(shopId, 'customers', id, 'INSERT', payload, now);

      return (select(customers)..where((c) => c.id.equals(id))).getSingle();
    });
  }

  Future<Customer> updateCustomer({
    required Customer existing,
    required String userId,
    required String name,
    required String phone,
    String? address,
    String? notes,
  }) {
    final cleanName = name.trim();
    final cleanPhone = phone.trim();
    if (cleanName.isEmpty) {
      throw ArgumentError('Customer name is required.');
    }
    if (cleanPhone.isEmpty) {
      throw ArgumentError('Customer phone number is required.');
    }

    return transaction(() async {
      final now = DateTime.now().toUtc();
      final cleanAddress = _emptyToNull(address);
      final cleanNotes = _emptyToNull(notes);

      await (update(customers)..where((c) => c.id.equals(existing.id))).write(
        CustomersCompanion(
          name: Value(cleanName),
          phone: Value(cleanPhone),
          address: Value(cleanAddress),
          notes: Value(cleanNotes),
          version: Value(existing.version + 1),
          updatedAt: Value(now),
        ),
      );

      final oldValues = {
        'name': existing.name,
        'phone': existing.phone,
        'address': existing.address,
        'notes': existing.notes,
      };
      final newValues = {
        'name': cleanName,
        'phone': cleanPhone,
        'address': cleanAddress,
        'notes': cleanNotes,
        'version': existing.version + 1,
      };
      await _logAudit(
        existing.shopId,
        userId,
        'CUSTOMER_UPDATED',
        'customers',
        existing.id,
        newValues,
        now,
        oldValues: oldValues,
      );
      await _enqueueSync(
        existing.shopId,
        'customers',
        existing.id,
        'UPDATE',
        newValues,
        now,
      );

      return (select(customers)..where((c) => c.id.equals(existing.id)))
          .getSingle();
    });
  }

  /// Safely deactivates or restores a customer WITHOUT deleting credit history.
  Future<void> toggleCustomerActive({
    required Customer customer,
    required String userId,
  }) {
    return transaction(() async {
      final now = DateTime.now().toUtc();
      final nextActive = !customer.isActive;

      await (update(customers)..where((c) => c.id.equals(customer.id))).write(
        CustomersCompanion(
          isActive: Value(nextActive),
          version: Value(customer.version + 1),
          updatedAt: Value(now),
        ),
      );

      final payload = {'isActive': nextActive};
      await _logAudit(
        customer.shopId,
        userId,
        nextActive ? 'CUSTOMER_RESTORED' : 'CUSTOMER_DEACTIVATED',
        'customers',
        customer.id,
        payload,
        now,
      );
      await _enqueueSync(
        customer.shopId,
        'customers',
        customer.id,
        'UPDATE',
        payload,
        now,
      );
    });
  }

  Future<void> deactivateCustomer({
    required Customer customer,
    required String userId,
  }) async {
    if (!customer.isActive) return;
    await toggleCustomerActive(customer: customer, userId: userId);
  }

  Future<void> restoreCustomer({
    required Customer customer,
    required String userId,
  }) async {
    if (customer.isActive) return;
    await toggleCustomerActive(customer: customer, userId: userId);
  }

  /// Computes the complete credit book snapshot from real Drift records.
  /// Keeps USD and ZiG strictly separated at every level.
  Future<CreditBookSnapshot> loadCreditBook(
    String shopId, {
    DateTime? nowUtc,
  }) async {
    final allCustomers = await (select(customers)
          ..where((c) => c.shopId.equals(shopId))
          ..orderBy([
            (c) => OrderingTerm.desc(c.isActive),
            (c) => OrderingTerm.asc(c.name),
          ]))
        .get();
    final allSales = await (select(sales)
          ..where((s) => s.shopId.equals(shopId)))
        .get();
    final allPayments = await (select(payments)
          ..where((p) => p.shopId.equals(shopId)))
        .get();
    final allDebtPayments = await (select(debtPayments)
          ..where((d) => d.shopId.equals(shopId))
          ..orderBy([(d) => OrderingTerm.desc(d.createdAt)]))
        .get();
    final allItems = await select(saleItems).get();

    return buildCreditBookSnapshot(
      customers: allCustomers,
      sales: allSales,
      saleItems: allItems,
      checkoutPayments: allPayments,
      debtPayments: allDebtPayments,
      nowUtc: nowUtc ?? DateTime.now().toUtc(),
    );
  }

  /// Pure deterministic ledger calculator shared by providers, UI, and tests.
  static CreditBookSnapshot buildCreditBookSnapshot({
    required List<Customer> customers,
    required List<Sale> sales,
    required List<SaleItem> saleItems,
    required List<Payment> checkoutPayments,
    required List<DebtPayment> debtPayments,
    DateTime? nowUtc,
  }) {
    final now = (nowUtc ?? DateTime.now().toUtc()).toUtc();
    final itemsBySale = <String, List<SaleItem>>{};
    for (final item in saleItems) {
      itemsBySale.putIfAbsent(item.saleId, () => []).add(item);
    }

    final paymentsBySale = <String, List<Payment>>{};
    for (final p in checkoutPayments) {
      paymentsBySale.putIfAbsent(p.saleId, () => []).add(p);
    }

    final salesByCustomer = <String, List<Sale>>{};
    for (final s in sales) {
      final cid = s.customerId;
      if (cid != null && s.status == 'COMPLETED') {
        salesByCustomer.putIfAbsent(cid, () => []).add(s);
      }
    }

    final debtPaysByCustomer = <String, List<DebtPayment>>{};
    for (final dp in debtPayments) {
      debtPaysByCustomer.putIfAbsent(dp.customerId, () => []).add(dp);
    }

    final accounts = <CustomerCreditAccount>[];
    for (final customer in customers) {
      final cSales = salesByCustomer[customer.id] ?? const [];
      final cDebtPays = debtPaysByCustomer[customer.id] ?? const [];

      accounts.add(
        CustomerCreditAccount(
          customer: customer,
          usd: _buildCurrencyLedger(
            currency: CurrencyCode.usd,
            customerSales: cSales,
            itemsBySale: itemsBySale,
            paymentsBySale: paymentsBySale,
            debtPayments: cDebtPays,
            nowUtc: now,
          ),
          zig: _buildCurrencyLedger(
            currency: CurrencyCode.zig,
            customerSales: cSales,
            itemsBySale: itemsBySale,
            paymentsBySale: paymentsBySale,
            debtPayments: cDebtPays,
            nowUtc: now,
          ),
        ),
      );
    }

    return CreditBookSnapshot(
      accounts: accounts,
      usdTotals: _aggregateTotals(CurrencyCode.usd, accounts),
      zigTotals: _aggregateTotals(CurrencyCode.zig, accounts),
    );
  }

  static CustomerCurrencyLedger _buildCurrencyLedger({
    required CurrencyCode currency,
    required List<Sale> customerSales,
    required Map<String, List<SaleItem>> itemsBySale,
    required Map<String, List<Payment>> paymentsBySale,
    required List<DebtPayment> debtPayments,
    required DateTime nowUtc,
  }) {
    final currencySales = customerSales
        .where((s) => s.currency == currency.code)
        .toList()
      ..sort((a, b) => a.createdAt.compareTo(b.createdAt)); // FIFO

    final currencyDebtPays = debtPayments
        .where((dp) => dp.currency == currency.code)
        .toList();

    final completedDebtPays =
        currencyDebtPays.where((dp) => dp.status == 'COMPLETED').toList();

    // Group repayments for display (mixed cash + mobile share groupId)
    final grouped = <String, List<DebtPayment>>{};
    for (final dp in currencyDebtPays) {
      final key = dp.groupId ?? dp.id;
      grouped.putIfAbsent(key, () => []).add(dp);
    }
    final repaymentRecords = grouped.entries.map((entry) {
      final rows = entry.value;
      final first = rows.first;
      final cash = rows
          .where((r) => r.paymentMethod == 'CASH')
          .fold<int>(0, (sum, r) => sum + r.amount);
      final mobile = rows
          .where((r) => r.paymentMethod == 'MOBILE_MONEY')
          .fold<int>(0, (sum, r) => sum + r.amount);
      final allReversed = rows.every((r) => r.status == 'REVERSED');
      return RepaymentRecord(
        groupKey: entry.key,
        receiptNumber: first.receiptNumber ??
            'RP-${first.id.substring(0, 6).toUpperCase()}',
        currency: currency,
        customerId: first.customerId,
        saleId: first.saleId,
        cashMinor: cash,
        mobileMinor: mobile,
        status: allReversed ? 'REVERSED' : 'COMPLETED',
        createdAt: first.createdAt,
        rows: rows,
        note: first.note,
        reversalReason: first.reversalReason,
        reversedAt: first.reversedAt,
      );
    }).toList()
      ..sort((a, b) => b.createdAt.compareTo(a.createdAt));

    // Calculate original credit issued per sale (checkout unpaid balance)
    final saleCreditMap = <String, int>{};
    final saleCashMap = <String, int>{};
    final saleMobileMap = <String, int>{};
    final creditSales = <Sale>[];

    for (final s in currencySales) {
      final pays = paymentsBySale[s.id] ?? const [];
      final cash = pays
          .where((p) => p.paymentMethod == 'CASH')
          .fold<int>(0, (sum, p) => sum + p.amount);
      final mobile = pays
          .where((p) => p.paymentMethod == 'MOBILE_MONEY')
          .fold<int>(0, (sum, p) => sum + p.amount);
      final credit = (s.total - (cash + mobile)).clamp(0, s.total);
      if (credit > 0) {
        creditSales.add(s);
        saleCreditMap[s.id] = credit;
        saleCashMap[s.id] = cash;
        saleMobileMap[s.id] = mobile;
      }
    }

    // Apply directly linked repayments first, then FIFO allocate unlinked repayments.
    final repaidBySale = <String, int>{
      for (final s in creditSales) s.id: 0,
    };
    var unlinkedPool = 0;

    for (final dp in completedDebtPays) {
      final sid = dp.saleId;
      if (sid != null && repaidBySale.containsKey(sid)) {
        repaidBySale[sid] = (repaidBySale[sid] ?? 0) + dp.amount;
      } else {
        unlinkedPool += dp.amount;
      }
    }

    final saleEntries = <CreditSaleEntry>[];
    var totalCreditIssued = 0;
    var unpaidCount = 0;
    var overdueCount = 0;
    var overdueMinor = 0;

    for (final s in creditSales) {
      final originalCredit = saleCreditMap[s.id] ?? 0;
      totalCreditIssued += originalCredit;

      var allocated = repaidBySale[s.id] ?? 0;
      var remaining = (originalCredit - allocated).clamp(0, originalCredit);

      if (remaining > 0 && unlinkedPool > 0) {
        final take = unlinkedPool < remaining ? unlinkedPool : remaining;
        allocated += take;
        remaining -= take;
        unlinkedPool -= take;
      }

      final dueAt = s.dueDate?.toUtc() ??
          s.createdAt.toUtc().add(const Duration(days: defaultCreditOverdueDays));
      final isOverdue = remaining > 0 && nowUtc.isAfter(dueAt);

      if (remaining > 0) {
        unpaidCount++;
        if (isOverdue) {
          overdueCount++;
          overdueMinor += remaining;
        }
      }

      saleEntries.add(
        CreditSaleEntry(
          sale: s,
          currency: currency,
          items: itemsBySale[s.id] ?? const [],
          checkoutCashMinor: saleCashMap[s.id] ?? 0,
          checkoutMobileMinor: saleMobileMap[s.id] ?? 0,
          originalCreditMinor: originalCredit,
          repaidMinor: allocated,
          remainingMinor: remaining,
          isOverdue: isOverdue,
        ),
      );
    }

    final totalRepayments =
        completedDebtPays.fold<int>(0, (sum, dp) => sum + dp.amount);
    final outstanding = (totalCreditIssued - totalRepayments) < 0
        ? 0
        : totalCreditIssued - totalRepayments;

    DateTime? lastPaymentDate;
    for (final dp in completedDebtPays) {
      if (lastPaymentDate == null || dp.createdAt.isAfter(lastPaymentDate)) {
        lastPaymentDate = dp.createdAt;
      }
    }

    // Most recent credit sales first for UI display
    saleEntries.sort((a, b) => b.sale.createdAt.compareTo(a.sale.createdAt));

    return CustomerCurrencyLedger(
      currency: currency,
      totalCreditIssuedMinor: totalCreditIssued,
      totalRepaymentsMinor: totalRepayments,
      outstandingMinor: outstanding,
      unpaidTransactionCount: unpaidCount,
      overdueTransactionCount: overdueCount,
      overdueMinor: overdueMinor,
      sales: saleEntries,
      repayments: repaymentRecords,
      lastPaymentDate: lastPaymentDate,
    );
  }

  static CurrencyDebtTotals _aggregateTotals(
    CurrencyCode currency,
    List<CustomerCreditAccount> accounts,
  ) {
    var issued = 0;
    var repaid = 0;
    var outstanding = 0;
    var overdue = 0;
    var owingCount = 0;
    var overdueCount = 0;

    for (final a in accounts) {
      final l = a.ledgerFor(currency);
      issued += l.totalCreditIssuedMinor;
      repaid += l.totalRepaymentsMinor;
      outstanding += l.outstandingMinor;
      overdue += l.overdueMinor;
      if (l.hasDebt) owingCount++;
      if (l.hasOverdue) overdueCount++;
    }

    return CurrencyDebtTotals(
      currency: currency,
      totalCreditIssuedMinor: issued,
      totalRepaymentsMinor: repaid,
      outstandingMinor: outstanding,
      overdueMinor: overdue,
      customersOwingCount: owingCount,
      overdueCustomersCount: overdueCount,
    );
  }

  /// Records a full, partial, cash, mobile money, or mixed debt repayment inside
  /// ONE atomic SQLite transaction.
  ///
  /// Enforces:
  /// - USD and ZiG are never mixed.
  /// - Repayments cannot exceed the customer's (or targeted sale's) outstanding
  ///   balance unless [allowOverpayment] is explicitly set to true.
  /// - Mixed cash + mobile repayments share one [groupId] and [receiptNumber].
  Future<RepaymentReceipt> recordRepayment({
    required String shopId,
    required String userId,
    required String customerId,
    required CurrencyCode currency,
    required int cashPaidMinor,
    required int mobilePaidMinor,
    String? saleId,
    String? note,
    bool allowOverpayment = false,
  }) {
    if (cashPaidMinor < 0 || mobilePaidMinor < 0) {
      throw ArgumentError('Repayment amounts cannot be negative.');
    }
    final totalMinor = cashPaidMinor + mobilePaidMinor;
    if (totalMinor <= 0) {
      throw ArgumentError('Enter a cash or mobile money repayment amount.');
    }

    return transaction(() async {
      final customer = await (select(customers)
            ..where((c) => c.id.equals(customerId) & c.shopId.equals(shopId)))
          .getSingleOrNull();
      if (customer == null) {
        throw StateError('Customer not found.');
      }

      // Compute authoritative outstanding balance strictly in this currency.
      final snapshot = await loadCreditBook(shopId);
      final account = snapshot.accounts.firstWhere(
        (a) => a.customer.id == customerId,
      );
      final ledger = account.ledgerFor(currency);

      int originalDebtMinor = ledger.outstandingMinor;
      if (saleId != null) {
        final target = ledger.sales
            .where((s) => s.sale.id == saleId)
            .firstOrNull;
        if (target == null) {
          throw StateError(
            'Selected credit sale was not found in the ${currency.code} ledger.',
          );
        }
        originalDebtMinor = target.remainingMinor;
      }

      if (!allowOverpayment && totalMinor > originalDebtMinor) {
        throw StateError(
          'Repayment (${MoneyUtils.format(totalMinor, currency)}) exceeds outstanding balance (${MoneyUtils.format(originalDebtMinor, currency)}).',
        );
      }

      final now = DateTime.now().toUtc();
      final groupId = _uuid.v4();
      final cleanNote = _emptyToNull(note);

      // Generate human-readable receipt number (RP-0001, RP-0002, ...).
      final existingGroups = await customSelect(
        '''
        SELECT COUNT(DISTINCT COALESCE(group_id, id)) AS cnt
        FROM debt_payments
        WHERE shop_id = ?
        ''',
        variables: [Variable.withString(shopId)],
      ).getSingle();
      final nextNumber = existingGroups.read<int>('cnt') + 1;
      final receiptNumber = 'RP-${nextNumber.toString().padLeft(4, '0')}';

      if (cashPaidMinor > 0) {
        await into(debtPayments).insert(
          DebtPaymentsCompanion.insert(
            id: _uuid.v4(),
            shopId: shopId,
            customerId: customerId,
            saleId: Value(saleId),
            receiptNumber: Value(receiptNumber),
            groupId: Value(groupId),
            amount: cashPaidMinor,
            currency: currency.code,
            paymentMethod: 'CASH',
            status: const Value('COMPLETED'),
            note: Value(cleanNote),
            createdAt: Value(now),
          ),
        );
      }

      if (mobilePaidMinor > 0) {
        await into(debtPayments).insert(
          DebtPaymentsCompanion.insert(
            id: _uuid.v4(),
            shopId: shopId,
            customerId: customerId,
            saleId: Value(saleId),
            receiptNumber: Value(receiptNumber),
            groupId: Value(groupId),
            amount: mobilePaidMinor,
            currency: currency.code,
            paymentMethod: 'MOBILE_MONEY',
            status: const Value('COMPLETED'),
            note: Value(cleanNote),
            createdAt: Value(now),
          ),
        );
      }

      final remainingMinor = (originalDebtMinor - totalMinor) < 0
          ? 0
          : originalDebtMinor - totalMinor;

      final payload = {
        'group_id': groupId,
        'receipt_number': receiptNumber,
        'customer_id': customerId,
        'sale_id': saleId,
        'currency': currency.code,
        'cash_minor': cashPaidMinor,
        'mobile_minor': mobilePaidMinor,
        'total_minor': totalMinor,
        'original_debt_minor': originalDebtMinor,
        'remaining_minor': remainingMinor,
        'note': cleanNote,
      };
      await _logAudit(
        shopId,
        userId,
        'DEBT_REPAYMENT',
        'debt_payments',
        groupId,
        payload,
        now,
      );
      await _enqueueSync(
        shopId,
        'debt_payments',
        groupId,
        'INSERT',
        payload,
        now,
      );

      return RepaymentReceipt(
        groupId: groupId,
        receiptNumber: receiptNumber,
        customerId: customerId,
        customerName: customer.name,
        currency: currency,
        originalDebtMinor: originalDebtMinor,
        cashPaidMinor: cashPaidMinor,
        mobilePaidMinor: mobilePaidMinor,
        remainingBalanceMinor: remainingMinor,
        createdAt: now,
        saleId: saleId,
        note: cleanNote,
      );
    });
  }

  /// Never deletes a repayment row — reverses the whole repayment group
  /// (cash + mobile rows together) so the customer balance updates accurately.
  Future<void> reverseRepayment({
    required String shopId,
    required String userId,
    required String groupKey,
    required String reason,
  }) {
    final cleanReason = reason.trim();
    if (cleanReason.isEmpty) {
      throw ArgumentError('A reason is required to reverse a repayment.');
    }

    return transaction(() async {
      final rows = await (select(debtPayments)
            ..where(
              (d) =>
                  d.shopId.equals(shopId) &
                  (d.groupId.equals(groupKey) | d.id.equals(groupKey)),
            ))
          .get();
      if (rows.isEmpty) {
        throw StateError('Repayment record not found.');
      }
      if (rows.every((r) => r.status == 'REVERSED')) return; // idempotent

      final now = DateTime.now().toUtc();
      for (final row in rows) {
        await (update(debtPayments)..where((d) => d.id.equals(row.id))).write(
          DebtPaymentsCompanion(
            status: const Value('REVERSED'),
            reversalReason: Value(cleanReason),
            reversedAt: Value(now),
          ),
        );
      }

      final payload = {
        'group_key': groupKey,
        'status': 'REVERSED',
        'reason': cleanReason,
      };
      await _logAudit(
        shopId,
        userId,
        'REPAYMENT_REVERSED',
        'debt_payments',
        groupKey,
        payload,
        now,
      );
      await _enqueueSync(
        shopId,
        'debt_payments',
        groupKey,
        'UPDATE',
        payload,
        now,
      );
    });
  }

  String? _emptyToNull(String? raw) {
    final trimmed = raw?.trim() ?? '';
    return trimmed.isEmpty ? null : trimmed;
  }

  Future<void> _logAudit(
    String shopId,
    String userId,
    String action,
    String entityType,
    String entityId,
    Map<String, Object?> payload,
    DateTime now, {
    Map<String, Object?>? oldValues,
  }) {
    return into(auditLogs).insert(
      AuditLogsCompanion.insert(
        id: _uuid.v4(),
        shopId: shopId,
        userId: userId,
        action: action,
        entityType: entityType,
        entityId: entityId,
        oldValuesJson:
            Value(oldValues == null ? null : jsonEncode(oldValues)),
        newValuesJson: Value(jsonEncode(payload)),
        createdAt: Value(now),
      ),
    );
  }

  Future<void> _enqueueSync(
    String shopId,
    String entityType,
    String entityId,
    String operation,
    Map<String, Object?> payload,
    DateTime now,
  ) {
    return into(syncQueue).insert(
      SyncQueueCompanion.insert(
        id: _uuid.v4(),
        shopId: shopId,
        entityType: entityType,
        entityId: entityId,
        operation: operation,
        payloadJson: jsonEncode(payload),
        createdAt: Value(now),
      ),
    );
  }
}
