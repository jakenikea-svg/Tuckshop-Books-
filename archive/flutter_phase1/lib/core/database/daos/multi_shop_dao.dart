import 'dart:convert';

import 'package:drift/drift.dart';
import 'package:uuid/uuid.dart';

import '../app_database.dart';
import '../tables.dart';

part 'multi_shop_dao.g.dart';

/// Phase 13 Role-Based Access Control (least privilege).
enum StaffRole {
  owner('OWNER', 'Owner'),
  admin('ADMIN', 'Administrator'),
  branchManager('BRANCH_MANAGER', 'Branch Manager'),
  cashier('CASHIER', 'Cashier'),
  stockController('STOCK_CONTROLLER', 'Stock Controller');

  const StaffRole(this.code, this.label);

  final String code;
  final String label;

  static StaffRole fromCode(String raw) => StaffRole.values.firstWhere(
        (r) => r.code == raw.toUpperCase(),
        orElse: () => StaffRole.cashier,
      );

  bool get canViewProfit =>
      this == owner || this == admin || this == branchManager;
  bool get canRecordSales =>
      this == owner || this == admin || this == branchManager || this == cashier;
  bool get canAdjustStock =>
      this == owner ||
      this == admin ||
      this == branchManager ||
      this == stockController;
  bool get canApproveTransfers =>
      this == owner || this == admin || this == branchManager;
  bool get canManageStaff => this == owner || this == admin;
  bool get canManageShops => this == owner;
}

/// Phase 10 & 13: Multi-shop, multi-branch management, staff permissions,
/// and duplicate-safe stock transfers between branches.
@DriftAccessor(
  tables: [
    Shops,
    Branches,
    BranchMembers,
    Products,
    StockMovements,
    StockTransfers,
    StockTransferItems,
    AuditLogs,
  ],
)
class MultiShopDao extends DatabaseAccessor<AppDatabase>
    with _$MultiShopDaoMixin {
  MultiShopDao(super.db);

  static const _uuid = Uuid();

  Stream<List<Shop>> watchAllShops() {
    return (select(shops)..orderBy([(t) => OrderingTerm.asc(t.name)])).watch();
  }

  Stream<List<Branch>> watchBranches(String shopId) {
    return (select(branches)
          ..where((t) => t.shopId.equals(shopId))
          ..orderBy([(t) => OrderingTerm.asc(t.name)]))
        .watch();
  }

  Stream<List<BranchMember>> watchStaff(String shopId) {
    return (select(branchMembers)
          ..where((t) => t.shopId.equals(shopId))
          ..orderBy([(t) => OrderingTerm.asc(t.fullName)]))
        .watch();
  }

  Stream<List<StockTransfer>> watchTransfers(String shopId) {
    return (select(stockTransfers)
          ..where((t) => t.shopId.equals(shopId))
          ..orderBy([(t) => OrderingTerm.desc(t.createdAt)]))
        .watch();
  }

  Future<Branch> createBranch({
    required String shopId,
    required String userId,
    required StaffRole actorRole,
    required String name,
    required String location,
    String? contactPhone,
  }) async {
    if (!actorRole.canManageShops) {
      throw StateError('Only owners can create branches.');
    }
    final id = _uuid.v4();
    await transaction(() async {
      await into(branches).insert(
        BranchesCompanion.insert(
          id: id,
          shopId: shopId,
          name: name.trim(),
          location: location.trim(),
          contactPhone: Value(contactPhone?.trim()),
        ),
      );
      await _audit(shopId, id, userId, 'CREATE_BRANCH', 'branch', id, {
        'name': name.trim(),
        'location': location.trim(),
      });
    });
    return (select(branches)..where((t) => t.id.equals(id))).getSingle();
  }

  Future<BranchMember> assignStaffMember({
    required String shopId,
    required String actorUserId,
    required StaffRole actorRole,
    required String memberUserId,
    required String fullName,
    required String phone,
    required StaffRole assignedRole,
    String? branchId,
  }) async {
    if (!actorRole.canManageStaff) {
      throw StateError('You do not have permission to manage staff.');
    }
    if (assignedRole == StaffRole.owner && actorRole != StaffRole.owner) {
      throw StateError('Only an owner can assign the Owner role.');
    }
    final id = _uuid.v4();
    await into(branchMembers).insert(
      BranchMembersCompanion.insert(
        id: id,
        shopId: shopId,
        branchId: Value(branchId),
        userId: memberUserId,
        fullName: fullName.trim(),
        phone: phone.trim(),
        role: assignedRole.code,
      ),
    );
    await _audit(shopId, branchId, actorUserId, 'ASSIGN_STAFF', 'branch_member', id, {
      'full_name': fullName.trim(),
      'role': assignedRole.code,
    });
    return (select(branchMembers)..where((t) => t.id.equals(id))).getSingle();
  }

  /// Deactivates staff access without deleting any historical transactions.
  Future<void> setStaffActive({
    required String shopId,
    required String actorUserId,
    required StaffRole actorRole,
    required String memberId,
    required bool isActive,
  }) async {
    if (!actorRole.canManageStaff) {
      throw StateError('Permission denied.');
    }
    await (update(branchMembers)..where((t) => t.id.equals(memberId))).write(
      BranchMembersCompanion(isActive: Value(isActive)),
    );
    await _audit(shopId, null, actorUserId, isActive ? 'ACTIVATE_STAFF' : 'DEACTIVATE_STAFF', 'branch_member', memberId, {
      'is_active': isActive,
    });
  }

  /// Creates a PENDING stock transfer between two branches (no stock moved until approved & confirmed).
  Future<StockTransfer> requestStockTransfer({
    required String shopId,
    required String fromBranchId,
    required String toBranchId,
    required String requestedByUserId,
    required String idempotencyKey,
    required List<({String productId, String productName, int quantity})> items,
    String? notes,
  }) async {
    if (fromBranchId == toBranchId) {
      throw ArgumentError('Source and destination branches must be different.');
    }
    if (items.isEmpty) {
      throw ArgumentError('Add at least one item to transfer.');
    }
    return transaction(() async {
      final existing = await (select(stockTransfers)
            ..where((t) => t.idempotencyKey.equals(idempotencyKey)))
          .getSingleOrNull();
      if (existing != null) return existing;

      final id = _uuid.v4();
      await into(stockTransfers).insert(
        StockTransfersCompanion.insert(
          id: id,
          shopId: shopId,
          fromBranchId: fromBranchId,
          toBranchId: toBranchId,
          idempotencyKey: idempotencyKey,
          status: 'PENDING',
          requestedByUserId: requestedByUserId,
          notes: Value(notes?.trim()),
        ),
      );
      for (final item in items) {
        await into(stockTransferItems).insert(
          StockTransferItemsCompanion.insert(
            id: _uuid.v4(),
            transferId: id,
            productId: item.productId,
            productName: item.productName,
            quantity: item.quantity,
          ),
        );
      }
      await _audit(shopId, fromBranchId, requestedByUserId, 'REQUEST_TRANSFER', 'stock_transfer', id, {
        'from_branch': fromBranchId,
        'to_branch': toBranchId,
        'items': items.length,
      });
      return (select(stockTransfers)..where((t) => t.id.equals(id))).getSingle();
    });
  }

  /// Approves and completes a pending transfer atomically (prevents duplicate execution).
  Future<void> approveAndCompleteTransfer({
    required String shopId,
    required String transferId,
    required String approverUserId,
    required StaffRole approverRole,
  }) async {
    if (!approverRole.canApproveTransfers) {
      throw StateError('Only Owner, Admin, or Branch Manager can approve stock transfers.');
    }
    await transaction(() async {
      final transfer = await (select(stockTransfers)
            ..where((t) => t.id.equals(transferId) & t.shopId.equals(shopId)))
          .getSingleOrNull();
      if (transfer == null) throw StateError('Transfer not found.');
      if (transfer.status == 'COMPLETED') return; // idempotent

      final items = await (select(stockTransferItems)
            ..where((t) => t.transferId.equals(transferId)))
          .get();

      for (final line in items) {
        final srcProd = await (select(products)..where((t) => t.id.equals(line.productId)))
            .getSingleOrNull();
        if (srcProd == null) throw StateError('Product missing: ${line.productName}');
        if (srcProd.quantity < line.quantity) {
          throw StateError('Insufficient stock at source branch for ${line.productName}.');
        }

        await (update(products)..where((t) => t.id.equals(srcProd.id))).write(
          ProductsCompanion(
            quantity: Value(srcProd.quantity - line.quantity),
            version: Value(srcProd.version + 1),
          ),
        );

        await into(stockMovements).insert(
          StockMovementsCompanion.insert(
            id: _uuid.v4(),
            shopId: shopId,
            branchId: Value(transfer.fromBranchId),
            productId: srcProd.id,
            movementType: 'TRANSFER_OUT',
            quantityChange: -line.quantity,
            referenceId: Value(transferId),
            reason: 'Transfer out to branch ${transfer.toBranchId}',
          ),
        );

        await into(stockMovements).insert(
          StockMovementsCompanion.insert(
            id: _uuid.v4(),
            shopId: shopId,
            branchId: Value(transfer.toBranchId),
            productId: srcProd.id,
            movementType: 'TRANSFER_IN',
            quantityChange: line.quantity,
            referenceId: Value(transferId),
            reason: 'Transfer in from branch ${transfer.fromBranchId}',
          ),
        );
      }

      await (update(stockTransfers)..where((t) => t.id.equals(transferId))).write(
        StockTransfersCompanion(
          status: const Value('COMPLETED'),
          approvedByUserId: Value(approverUserId),
          completedAt: Value(DateTime.now().toUtc()),
        ),
      );
      await _audit(shopId, transfer.fromBranchId, approverUserId, 'COMPLETE_TRANSFER', 'stock_transfer', transferId, {
        'items': items.length,
      });
    });
  }

  Future<void> _audit(
    String shopId,
    String? branchId,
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
        branchId: Value(branchId),
        userId: userId,
        action: action,
        entityType: entityType,
        entityId: entityId,
        newValuesJson: Value(jsonEncode(payload)),
      ),
    );
  }
}
