import 'dart:math' as math;

import '../money/money.dart';

/// Pure, deterministic financial calculation engine for Tuckshop Books
/// (Phases 6, 10, 11).
///
/// Strict accounting rules:
/// - All amounts are integer minor units (`int`).
/// - USD and ZiG are ALWAYS computed independently (never combined).
/// - Gross Profit = Net Sales Revenue - Cost of Goods Sold (COGS).
/// - Net Profit   = Gross Profit - Operating Expenses.
/// - Inventory (stock) purchases are EXCLUDED from Operating Expenses.
/// - Debt repayments are EXCLUDED from new Sales Revenue.
/// - Reversed/voided sales are EXCLUDED from totals & COGS.
/// - Stock valuation uses the documented Weighted Average Cost (WAC) stored on each product.
class FinancialEngine {
  const FinancialEngine._();

  static CurrencyFinancialSummary summarizeCurrency({
    required CurrencyCode currency,
    required List<SaleRecord> sales,
    required List<SaleItemRecord> saleItems,
    required List<PaymentRecord> payments,
    required List<DebtPaymentRecord> debtPayments,
    required List<ExpenseRecord> expenses,
    required List<ProductSnapshot> products,
    DateTime? fromInclusive,
    DateTime? toExclusive,
  }) {
    bool inWindow(DateTime ts) {
      if (fromInclusive != null && ts.isBefore(fromInclusive)) return false;
      if (toExclusive != null && !ts.isBefore(toExclusive)) return false;
      return true;
    }

    final completedSales = sales.where((s) =>
        s.currency == currency &&
        s.status == 'COMPLETED' &&
        inWindow(s.createdAt));

    final saleIds = completedSales.map((s) => s.id).toSet();
    final totalSalesMinor = completedSales.fold(0, (sum, s) => sum + s.totalMinor);
    final estimatedSalesMinor = completedSales
        .where((s) => s.isEstimate)
        .fold(0, (sum, s) => sum + s.totalMinor);

    final cogsMinor = saleItems
        .where((i) => saleIds.contains(i.saleId))
        .fold(0, (sum, i) => sum + (i.costPriceMinor * i.quantity));

    final cashSaleMinor = payments
        .where((p) =>
            p.currency == currency &&
            saleIds.contains(p.saleId) &&
            p.method == 'CASH')
        .fold(0, (sum, p) => sum + p.amountMinor);

    final mobileSaleMinor = payments
        .where((p) =>
            p.currency == currency &&
            saleIds.contains(p.saleId) &&
            p.method == 'MOBILE_MONEY')
        .fold(0, (sum, p) => sum + p.amountMinor);

    final creditIssuedMinor =
        math.max(0, totalSalesMinor - (cashSaleMinor + mobileSaleMinor));

    final debtCashMinor = debtPayments
        .where((d) =>
            d.currency == currency &&
            d.method == 'CASH' &&
            inWindow(d.createdAt))
        .fold(0, (sum, d) => sum + d.amountMinor);

    final debtMobileMinor = debtPayments
        .where((d) =>
            d.currency == currency &&
            d.method == 'MOBILE_MONEY' &&
            inWindow(d.createdAt))
        .fold(0, (sum, d) => sum + d.amountMinor);

    final operatingExpensesMinor = expenses
        .where((e) =>
            e.currency == currency &&
            !e.isInventoryPurchase &&
            inWindow(e.createdAt))
        .fold(0, (sum, e) => sum + e.amountMinor);

    final inventoryPurchasesMinor = expenses
        .where((e) =>
            e.currency == currency &&
            e.isInventoryPurchase &&
            inWindow(e.createdAt))
        .fold(0, (sum, e) => sum + e.amountMinor);

    final grossProfitMinor = totalSalesMinor - cogsMinor;
    final netProfitMinor = grossProfitMinor - operatingExpensesMinor;

    // All-time outstanding customer debt in this currency (excludes reversed sales)
    final allCompletedIds = sales
        .where((s) => s.currency == currency && s.status == 'COMPLETED')
        .map((s) => s.id)
        .toSet();
    final allSalesTotal = sales
        .where((s) => s.currency == currency && s.status == 'COMPLETED')
        .fold(0, (sum, s) => sum + s.totalMinor);
    final allSalesPaid = payments
        .where((p) => p.currency == currency && allCompletedIds.contains(p.saleId))
        .fold(0, (sum, p) => sum + p.amountMinor);
    final allRepayments = debtPayments
        .where((d) => d.currency == currency)
        .fold(0, (sum, d) => sum + d.amountMinor);
    final totalOutstandingDebtMinor =
        math.max(0, allSalesTotal - allSalesPaid - allRepayments);

    // Weighted Average Cost (WAC) stock valuation for active products in this currency
    final stockValueMinor = products
        .where((p) => p.isActive && p.currency == currency && p.quantity > 0)
        .fold(0, (sum, p) => sum + (p.costPriceMinor * p.quantity));

    final lowStockCount = products
        .where((p) =>
            p.isActive &&
            p.currency == currency &&
            p.quantity > 0 &&
            p.quantity <= p.lowStockLevel)
        .length;
    final outOfStockCount = products
        .where((p) => p.isActive && p.currency == currency && p.quantity <= 0)
        .length;

    return CurrencyFinancialSummary(
      currency: currency,
      saleCount: completedSales.length,
      totalSalesMinor: totalSalesMinor,
      estimatedSalesMinor: estimatedSalesMinor,
      cogsMinor: cogsMinor,
      grossProfitMinor: grossProfitMinor,
      operatingExpensesMinor: operatingExpensesMinor,
      inventoryPurchasesMinor: inventoryPurchasesMinor,
      netProfitMinor: netProfitMinor,
      cashReceivedMinor: cashSaleMinor + debtCashMinor,
      mobileMoneyReceivedMinor: mobileSaleMinor + debtMobileMinor,
      creditIssuedMinor: creditIssuedMinor,
      debtRepaymentsMinor: debtCashMinor + debtMobileMinor,
      totalOutstandingDebtMinor: totalOutstandingDebtMinor,
      stockValueMinor: stockValueMinor,
      lowStockCount: lowStockCount,
      outOfStockCount: outOfStockCount,
    );
  }

  /// Cash reconciliation: Expected = Opening + Receipts - Payments.
  static CashReconciliation reconcileCash({
    required int openingBalanceMinor,
    required int saleReceiptsMinor,
    required int debtRepaymentsMinor,
    required int expensesPaidMinor,
    required int actualCountedMinor,
  }) {
    final expected = openingBalanceMinor +
        saleReceiptsMinor +
        debtRepaymentsMinor -
        expensesPaidMinor;
    return CashReconciliation(
      openingBalanceMinor: openingBalanceMinor,
      expectedClosingMinor: expected,
      actualCountedMinor: actualCountedMinor,
      varianceMinor: actualCountedMinor - expected,
    );
  }

  /// Phase 11 Stock Intelligence (transparent linear estimate from recent sales).
  static List<ProductIntelligence> analyzeProducts({
    required List<ProductSnapshot> products,
    required List<SaleRecord> completedSales,
    required List<SaleItemRecord> saleItems,
    required int lookbackDays,
    int targetCoverageDays = 14,
  }) {
    final days = math.max(1, lookbackDays);
    final validIds = completedSales
        .where((s) => s.status == 'COMPLETED')
        .map((s) => s.id)
        .toSet();

    final qtyByProduct = <String, int>{};
    final revByProduct = <String, int>{};
    final profitByProduct = <String, int>{};

    for (final item in saleItems) {
      if (!validIds.contains(item.saleId)) continue;
      qtyByProduct[item.productId] = (qtyByProduct[item.productId] ?? 0) + item.quantity;
      revByProduct[item.productId] = (revByProduct[item.productId] ?? 0) + item.lineTotalMinor;
      profitByProduct[item.productId] = (profitByProduct[item.productId] ?? 0) +
          (item.lineTotalMinor - item.costPriceMinor * item.quantity);
    }

    final list = products.where((p) => p.isActive).map((p) {
      final soldQty = qtyByProduct[p.id] ?? 0;
      final avgDaily = soldQty / days;
      final estDaysLeft = avgDaily > 0 ? (p.quantity / avgDaily).floor() : null;
      final suggestedReorder = avgDaily > 0
          ? math.max(0, (avgDaily * targetCoverageDays).ceil() - p.quantity)
          : (p.quantity <= p.lowStockLevel ? p.lowStockLevel * 2 : 0);
      final revenue = revByProduct[p.id] ?? 0;
      final profit = profitByProduct[p.id] ?? 0;
      final marginPct = revenue > 0 ? (profit * 100.0) / revenue : 0.0;

      return ProductIntelligence(
        productId: p.id,
        productName: p.name,
        currency: p.currency,
        currentStock: p.quantity,
        unitsSold: soldQty,
        averageDailySales: avgDaily,
        estimatedDaysRemaining: estDaysLeft,
        suggestedReorderQty: suggestedReorder,
        revenueMinor: revenue,
        grossProfitMinor: profit,
        marginPercent: marginPct,
        isDeadStock: soldQty == 0 && p.quantity > 0,
      );
    }).toList();

    list.sort((a, b) => b.revenueMinor.compareTo(a.revenueMinor));
    return list;
  }

  /// Phase 6 CSV export helper (RFC 4180 escaped).
  static String exportSalesCsv({
    required CurrencyCode currency,
    required List<SaleRecord> sales,
  }) {
    final buf = StringBuffer()
      ..writeln('SaleNumber,DateUTC,Currency,Mode,Status,IsEstimate,Subtotal,Discount,Total');
    for (final s in sales.where((x) => x.currency == currency)) {
      buf.writeln([
        _csv(s.saleNumber),
        _csv(s.createdAt.toUtc().toIso8601String()),
        s.currency.code,
        s.isEstimate ? 'STOCK_COUNT' : 'INDIVIDUAL',
        s.status,
        s.isEstimate.toString(),
        MoneyUtils.toPlainInput(s.subtotalMinor),
        MoneyUtils.toPlainInput(s.discountMinor),
        MoneyUtils.toPlainInput(s.totalMinor),
      ].join(','));
    }
    return buf.toString();
  }

  static String _csv(String raw) {
    final escaped = raw.replaceAll('"', '""');
    return '"$escaped"';
  }
}

class SaleRecord {
  const SaleRecord({
    required this.id,
    required this.saleNumber,
    required this.currency,
    required this.subtotalMinor,
    required this.discountMinor,
    required this.totalMinor,
    required this.status,
    required this.isEstimate,
    required this.createdAt,
  });

  final String id;
  final String saleNumber;
  final CurrencyCode currency;
  final int subtotalMinor;
  final int discountMinor;
  final int totalMinor;
  final String status;
  final bool isEstimate;
  final DateTime createdAt;
}

class SaleItemRecord {
  const SaleItemRecord({
    required this.saleId,
    required this.productId,
    required this.quantity,
    required this.costPriceMinor,
    required this.lineTotalMinor,
  });

  final String saleId;
  final String productId;
  final int quantity;
  final int costPriceMinor;
  final int lineTotalMinor;
}

class PaymentRecord {
  const PaymentRecord({
    required this.saleId,
    required this.currency,
    required this.method,
    required this.amountMinor,
  });

  final String saleId;
  final CurrencyCode currency;
  final String method;
  final int amountMinor;
}

class DebtPaymentRecord {
  const DebtPaymentRecord({
    required this.currency,
    required this.method,
    required this.amountMinor,
    required this.createdAt,
  });

  final CurrencyCode currency;
  final String method;
  final int amountMinor;
  final DateTime createdAt;
}

class ExpenseRecord {
  const ExpenseRecord({
    required this.currency,
    required this.amountMinor,
    required this.isInventoryPurchase,
    required this.createdAt,
  });

  final CurrencyCode currency;
  final int amountMinor;
  final bool isInventoryPurchase;
  final DateTime createdAt;
}

class ProductSnapshot {
  const ProductSnapshot({
    required this.id,
    required this.name,
    required this.currency,
    required this.costPriceMinor,
    required this.quantity,
    required this.lowStockLevel,
    required this.isActive,
  });

  final String id;
  final String name;
  final CurrencyCode currency;
  final int costPriceMinor;
  final int quantity;
  final int lowStockLevel;
  final bool isActive;
}

class CurrencyFinancialSummary {
  const CurrencyFinancialSummary({
    required this.currency,
    required this.saleCount,
    required this.totalSalesMinor,
    required this.estimatedSalesMinor,
    required this.cogsMinor,
    required this.grossProfitMinor,
    required this.operatingExpensesMinor,
    required this.inventoryPurchasesMinor,
    required this.netProfitMinor,
    required this.cashReceivedMinor,
    required this.mobileMoneyReceivedMinor,
    required this.creditIssuedMinor,
    required this.debtRepaymentsMinor,
    required this.totalOutstandingDebtMinor,
    required this.stockValueMinor,
    required this.lowStockCount,
    required this.outOfStockCount,
  });

  final CurrencyCode currency;
  final int saleCount;
  final int totalSalesMinor;
  final int estimatedSalesMinor;
  final int cogsMinor;
  final int grossProfitMinor;
  final int operatingExpensesMinor;
  final int inventoryPurchasesMinor;
  final int netProfitMinor;
  final int cashReceivedMinor;
  final int mobileMoneyReceivedMinor;
  final int creditIssuedMinor;
  final int debtRepaymentsMinor;
  final int totalOutstandingDebtMinor;
  final int stockValueMinor;
  final int lowStockCount;
  final int outOfStockCount;

  double get grossMarginPercent =>
      totalSalesMinor > 0 ? (grossProfitMinor * 100.0) / totalSalesMinor : 0.0;
}

class CashReconciliation {
  const CashReconciliation({
    required this.openingBalanceMinor,
    required this.expectedClosingMinor,
    required this.actualCountedMinor,
    required this.varianceMinor,
  });

  final int openingBalanceMinor;
  final int expectedClosingMinor;
  final int actualCountedMinor;
  final int varianceMinor;

  bool get isBalanced => varianceMinor == 0;
}

class ProductIntelligence {
  const ProductIntelligence({
    required this.productId,
    required this.productName,
    required this.currency,
    required this.currentStock,
    required this.unitsSold,
    required this.averageDailySales,
    required this.estimatedDaysRemaining,
    required this.suggestedReorderQty,
    required this.revenueMinor,
    required this.grossProfitMinor,
    required this.marginPercent,
    required this.isDeadStock,
  });

  final String productId;
  final String productName;
  final CurrencyCode currency;
  final int currentStock;
  final int unitsSold;
  final double averageDailySales;
  final int? estimatedDaysRemaining; // ESTIMATE only
  final int suggestedReorderQty; // ESTIMATE only
  final int revenueMinor;
  final int grossProfitMinor;
  final double marginPercent;
  final bool isDeadStock;
}
