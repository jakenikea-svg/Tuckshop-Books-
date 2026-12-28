package zw.tuckshopbooks.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import zw.tuckshopbooks.data.db.entity.AuditLogEntity
import zw.tuckshopbooks.data.db.entity.CustomerEntity
import zw.tuckshopbooks.data.db.entity.CashSessionEntity
import zw.tuckshopbooks.data.db.entity.DebtPaymentEntity
import zw.tuckshopbooks.data.db.entity.ExpenseEntity
import zw.tuckshopbooks.data.db.entity.PaymentEntity
import zw.tuckshopbooks.data.db.entity.ProductEntity
import zw.tuckshopbooks.data.db.entity.SaleEntity
import zw.tuckshopbooks.data.db.entity.SaleItemEntity
import zw.tuckshopbooks.data.db.entity.StockCountEntity
import zw.tuckshopbooks.data.db.entity.StockMovementEntity
import zw.tuckshopbooks.data.db.entity.StockSessionEntity
import zw.tuckshopbooks.data.db.entity.ShopEntity
import zw.tuckshopbooks.data.db.entity.SyncQueueEntity
import zw.tuckshopbooks.data.db.entity.UserEntity

/**
 * Queries used by the 2.0 repositories.
 *
 * Deliberately narrow: each method is here because a repository test needs it. Wide "get
 * everything" queries are how a screen ends up loading a shop's whole history to show one
 * number.
 */
@Dao
interface LedgerDao {

    // Products -------------------------------------------------------------------------

    @Insert
    suspend fun insertProduct(product: ProductEntity)

    @Query("SELECT * FROM products WHERE id = :id")
    suspend fun productById(id: String): ProductEntity?

    @Query("SELECT * FROM products WHERE shopId = :shopId ORDER BY name")
    suspend fun products(shopId: String): List<ProductEntity>

    @Query("SELECT * FROM products WHERE shopId = :shopId AND isActive = 1 ORDER BY name")
    suspend fun activeProducts(shopId: String): List<ProductEntity>

    @Update
    suspend fun updateProduct(product: ProductEntity)

    // Sessions -------------------------------------------------------------------------

    @Insert
    suspend fun insertStockSession(session: StockSessionEntity)

    @Query("SELECT * FROM stock_sessions WHERE shopId = :shopId AND status = 'OPEN' LIMIT 1")
    suspend fun openStockSession(shopId: String): StockSessionEntity?

    @Query("SELECT * FROM stock_sessions WHERE id = :id")
    suspend fun stockSessionById(id: String): StockSessionEntity?

    @Update
    suspend fun updateStockSession(session: StockSessionEntity)

    // Stock counts ---------------------------------------------------------------------

    @Insert
    suspend fun insertStockCounts(counts: List<StockCountEntity>)

    @Query("SELECT * FROM stock_counts WHERE sessionId = :sessionId ORDER BY productName")
    suspend fun stockCounts(sessionId: String): List<StockCountEntity>

    @Update
    suspend fun updateStockCount(count: StockCountEntity)

    // Sales ----------------------------------------------------------------------------

    @Insert
    suspend fun insertSale(sale: SaleEntity)

    @Query("SELECT * FROM sales WHERE id = :id")
    suspend fun saleById(id: String): SaleEntity?

    @Query("SELECT * FROM sales WHERE shopId = :shopId ORDER BY createdAt")
    suspend fun sales(shopId: String): List<SaleEntity>

    @Query("SELECT COUNT(*) FROM sales WHERE shopId = :shopId")
    suspend fun saleCount(shopId: String): Int

    @Insert
    suspend fun insertSaleItems(items: List<SaleItemEntity>)

    @Query("SELECT * FROM sale_items WHERE saleId = :saleId")
    suspend fun saleItems(saleId: String): List<SaleItemEntity>

    @Insert
    suspend fun insertPayments(payments: List<PaymentEntity>)

    @Query("SELECT * FROM payments WHERE saleId = :saleId")
    suspend fun payments(saleId: String): List<PaymentEntity>

    @Query("SELECT * FROM payments WHERE shopId = :shopId")
    suspend fun shopPayments(shopId: String): List<PaymentEntity>

    // Customers and credit -------------------------------------------------------------

    @Insert
    suspend fun insertCustomer(customer: CustomerEntity)

    @Query("SELECT * FROM customers WHERE id = :id")
    suspend fun customerById(id: String): CustomerEntity?

    @Query("SELECT * FROM customers WHERE shopId = :shopId ORDER BY name")
    suspend fun customers(shopId: String): List<CustomerEntity>

    @Insert
    suspend fun insertDebtPayment(payment: DebtPaymentEntity)

    @Query("SELECT * FROM debt_payments WHERE shopId = :shopId ORDER BY createdAt")
    suspend fun debtPayments(shopId: String): List<DebtPaymentEntity>

    // Expenses -------------------------------------------------------------------------

    @Insert
    suspend fun insertExpense(expense: ExpenseEntity)

    @Query("SELECT * FROM expenses WHERE shopId = :shopId ORDER BY createdAt")
    suspend fun expenses(shopId: String): List<ExpenseEntity>

    // Cash sessions --------------------------------------------------------------------

    @Insert
    suspend fun insertCashSession(session: CashSessionEntity)

    @Update
    suspend fun updateCashSession(session: CashSessionEntity)

    @Query("SELECT * FROM cash_sessions WHERE id = :id")
    suspend fun cashSessionById(id: String): CashSessionEntity?

    @Query("SELECT * FROM cash_sessions WHERE shopId = :shopId ORDER BY openedAt")
    suspend fun cashSessions(shopId: String): List<CashSessionEntity>

    // Stock ----------------------------------------------------------------------------

    @Insert
    suspend fun insertStockMovement(movement: StockMovementEntity)

    @Query("SELECT * FROM stock_movements WHERE shopId = :shopId ORDER BY createdAt")
    suspend fun stockMovements(shopId: String): List<StockMovementEntity>

    // Backup ---------------------------------------------------------------------------

    @Insert
    suspend fun insertUser(user: UserEntity)

    @Insert
    suspend fun insertShop(shop: ShopEntity)

    @Query("SELECT * FROM shops WHERE id = :id")
    suspend fun shopById(id: String): ShopEntity?

    /** How many shops exist — 0 means this phone has never had a 2.0 shop. */
    @Query("SELECT COUNT(*) FROM shops")
    suspend fun shopCount(): Int

    @Query("SELECT * FROM shops WHERE isActive = 1 LIMIT 1")
    suspend fun activeShop(): ShopEntity?

    @Query("SELECT * FROM users LIMIT 1")
    suspend fun primaryUser(): UserEntity?

    @Insert
    suspend fun insertProducts(products: List<ProductEntity>)

    @Insert
    suspend fun insertCustomers(customers: List<CustomerEntity>)

    @Insert
    suspend fun insertStockSessions(sessions: List<StockSessionEntity>)

    @Query("SELECT * FROM stock_sessions WHERE shopId = :shopId ORDER BY startedAt")
    suspend fun stockSessions(shopId: String): List<StockSessionEntity>

    @Query("SELECT * FROM stock_counts WHERE shopId = :shopId ORDER BY productName")
    suspend fun stockCountsForShop(shopId: String): List<StockCountEntity>

    @Query("SELECT * FROM sale_items WHERE saleId IN (SELECT id FROM sales WHERE shopId = :shopId)")
    suspend fun saleItemsForShop(shopId: String): List<SaleItemEntity>

    @Insert
    suspend fun insertStockMovements(movements: List<StockMovementEntity>)

    @Insert
    suspend fun insertDebtPayments(payments: List<DebtPaymentEntity>)

    @Insert
    suspend fun insertExpenses(expenses: List<ExpenseEntity>)

    @Insert
    suspend fun insertCashSessions(sessions: List<CashSessionEntity>)

    @Insert
    suspend fun insertAuditLogs(logs: List<AuditLogEntity>)

    @Insert
    suspend fun insertSyncQueueRows(rows: List<SyncQueueEntity>)

    // Backup clears, child tables first --------------------------------------------------

    @Query("DELETE FROM sync_queue") suspend fun clearSyncQueue()
    @Query("DELETE FROM audit_logs") suspend fun clearAuditLogs()
    @Query("DELETE FROM cash_sessions") suspend fun clearCashSessions()
    @Query("DELETE FROM stock_movements") suspend fun clearStockMovements()
    @Query("DELETE FROM expenses") suspend fun clearExpenses()
    @Query("DELETE FROM debt_payments") suspend fun clearDebtPayments()
    @Query("DELETE FROM payments") suspend fun clearPayments()
    @Query("DELETE FROM sale_items") suspend fun clearSaleItems()
    @Query("DELETE FROM sales") suspend fun clearSales()
    @Query("DELETE FROM stock_counts") suspend fun clearStockCounts()
    @Query("DELETE FROM stock_sessions") suspend fun clearStockSessions()
    @Query("DELETE FROM customers") suspend fun clearCustomers()
    @Query("DELETE FROM products") suspend fun clearProducts()
    @Query("DELETE FROM shops") suspend fun clearShops()
    @Query("DELETE FROM users") suspend fun clearUsers()

    // Audit and sync -------------------------------------------------------------------

    @Insert
    suspend fun insertAuditLog(log: AuditLogEntity)

    @Query("SELECT * FROM audit_logs WHERE shopId = :shopId ORDER BY createdAt")
    suspend fun auditLogs(shopId: String): List<AuditLogEntity>

    @Insert
    suspend fun insertSyncQueue(entry: SyncQueueEntity)

    @Query("SELECT * FROM sync_queue WHERE shopId = :shopId ORDER BY createdAt")
    suspend fun syncQueue(shopId: String): List<SyncQueueEntity>
}
