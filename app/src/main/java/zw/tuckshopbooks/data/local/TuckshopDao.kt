package zw.tuckshopbooks.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TuckshopDao {

    // Users & Shops
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUser(user: UserEntity)

    @Query("SELECT * FROM users LIMIT 1")
    fun observePrimaryUser(): Flow<UserEntity?>

    @Query("SELECT * FROM users LIMIT 1")
    suspend fun getPrimaryUser(): UserEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShop(shop: ShopEntity)

    @Update
    suspend fun updateShop(shop: ShopEntity)

    @Query("SELECT * FROM shops WHERE id = :shopId LIMIT 1")
    fun observeShop(shopId: String): Flow<ShopEntity?>

    @Query("SELECT * FROM shops WHERE isActive = 1 LIMIT 1")
    fun observeActiveShop(): Flow<ShopEntity?>

    @Query("SELECT * FROM shops WHERE id = :shopId LIMIT 1")
    suspend fun getShopById(shopId: String): ShopEntity?

    // Products
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProduct(product: ProductEntity)

    @Update
    suspend fun updateProduct(product: ProductEntity)

    @Query("SELECT * FROM products WHERE shopId = :shopId ORDER BY isActive DESC, name ASC")
    fun observeAllProducts(shopId: String): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE shopId = :shopId AND isActive = 1 ORDER BY name ASC")
    suspend fun getActiveProducts(shopId: String): List<ProductEntity>

    @Query("SELECT * FROM products WHERE id = :productId LIMIT 1")
    suspend fun getProductById(productId: String): ProductEntity?

    @Query("UPDATE products SET quantity = :newQty, updatedAt = :updatedAt, version = version + 1 WHERE id = :productId")
    suspend fun updateProductQuantity(productId: String, newQty: Int, updatedAt: Long = System.currentTimeMillis())

    // Customers
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomer(customer: CustomerEntity)

    @Update
    suspend fun updateCustomer(customer: CustomerEntity)

    @Query("SELECT * FROM customers WHERE shopId = :shopId AND isActive = 1 ORDER BY name ASC")
    fun observeCustomers(shopId: String): Flow<List<CustomerEntity>>

    @Query("SELECT * FROM customers WHERE shopId = :shopId")
    suspend fun getAllCustomers(shopId: String): List<CustomerEntity>

    @Query("SELECT * FROM customers WHERE id = :customerId LIMIT 1")
    suspend fun getCustomerById(customerId: String): CustomerEntity?

    // Stock Sessions & Counts
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStockSession(session: StockSessionEntity)

    @Update
    suspend fun updateStockSession(session: StockSessionEntity)

    @Query("SELECT * FROM stock_sessions WHERE shopId = :shopId AND status = 'OPEN' ORDER BY startedAt DESC LIMIT 1")
    fun observeOpenStockSession(shopId: String): Flow<StockSessionEntity?>

    @Query("SELECT * FROM stock_sessions WHERE shopId = :shopId AND status = 'OPEN' ORDER BY startedAt DESC LIMIT 1")
    suspend fun getOpenStockSession(shopId: String): StockSessionEntity?

    @Query("SELECT * FROM stock_sessions WHERE shopId = :shopId ORDER BY startedAt DESC")
    suspend fun getAllStockSessions(shopId: String): List<StockSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStockCounts(counts: List<StockCountEntity>)

    @Update
    suspend fun updateStockCount(count: StockCountEntity)

    @Query("SELECT * FROM stock_counts WHERE sessionId = :sessionId ORDER BY productName ASC")
    fun observeStockCountsForSession(sessionId: String): Flow<List<StockCountEntity>>

    @Query("SELECT * FROM stock_counts WHERE sessionId = :sessionId")
    suspend fun getStockCountsForSession(sessionId: String): List<StockCountEntity>

    @Query("SELECT * FROM stock_counts WHERE shopId = :shopId")
    suspend fun getAllStockCounts(shopId: String): List<StockCountEntity>

    // Sales, SaleItems, Payments
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSale(sale: SaleEntity)

    @Update
    suspend fun updateSale(sale: SaleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSaleItems(items: List<SaleItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayments(payments: List<PaymentEntity>)

    @Query("SELECT * FROM sales WHERE shopId = :shopId ORDER BY createdAt DESC")
    fun observeSales(shopId: String): Flow<List<SaleEntity>>

    @Query("SELECT * FROM sales WHERE shopId = :shopId ORDER BY createdAt DESC")
    suspend fun getAllSales(shopId: String): List<SaleEntity>

    @Query("SELECT * FROM sales WHERE id = :saleId LIMIT 1")
    suspend fun getSaleById(saleId: String): SaleEntity?

    @Query("SELECT COUNT(*) FROM sales WHERE shopId = :shopId")
    suspend fun getSaleCount(shopId: String): Int

    @Query("SELECT * FROM sale_items WHERE saleId IN (SELECT id FROM sales WHERE shopId = :shopId)")
    fun observeAllSaleItems(shopId: String): Flow<List<SaleItemEntity>>

    @Query("SELECT * FROM sale_items WHERE saleId = :saleId")
    suspend fun getSaleItemsForSale(saleId: String): List<SaleItemEntity>

    @Query("SELECT * FROM sale_items WHERE saleId IN (SELECT id FROM sales WHERE shopId = :shopId)")
    suspend fun getAllSaleItems(shopId: String): List<SaleItemEntity>

    @Query("SELECT * FROM payments WHERE shopId = :shopId ORDER BY createdAt DESC")
    fun observePayments(shopId: String): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments WHERE shopId = :shopId")
    suspend fun getAllPayments(shopId: String): List<PaymentEntity>

    // Debt Payments
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDebtPayment(debtPayment: DebtPaymentEntity)

    @Query("SELECT * FROM debt_payments WHERE shopId = :shopId ORDER BY createdAt DESC")
    fun observeDebtPayments(shopId: String): Flow<List<DebtPaymentEntity>>

    @Query("SELECT * FROM debt_payments WHERE shopId = :shopId")
    suspend fun getAllDebtPayments(shopId: String): List<DebtPaymentEntity>

    // Expenses
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpense(expense: ExpenseEntity)

    @Query("SELECT * FROM expenses WHERE shopId = :shopId ORDER BY createdAt DESC")
    fun observeExpenses(shopId: String): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses WHERE shopId = :shopId")
    suspend fun getAllExpenses(shopId: String): List<ExpenseEntity>

    // Stock Movements
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStockMovement(movement: StockMovementEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStockMovements(movements: List<StockMovementEntity>)

    @Query("SELECT * FROM stock_movements WHERE shopId = :shopId ORDER BY createdAt DESC LIMIT 250")
    fun observeStockMovements(shopId: String): Flow<List<StockMovementEntity>>

    @Query("SELECT * FROM stock_movements WHERE shopId = :shopId ORDER BY createdAt DESC")
    suspend fun getAllStockMovements(shopId: String): List<StockMovementEntity>

    // Cash Sessions
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCashSession(cashSession: CashSessionEntity)

    @Update
    suspend fun updateCashSession(cashSession: CashSessionEntity)

    @Query("SELECT * FROM cash_sessions WHERE shopId = :shopId ORDER BY openedAt DESC")
    fun observeCashSessions(shopId: String): Flow<List<CashSessionEntity>>

    @Query("SELECT * FROM cash_sessions WHERE shopId = :shopId")
    suspend fun getAllCashSessions(shopId: String): List<CashSessionEntity>

    // Audit Logs
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog(log: AuditLogEntity)

    @Query("SELECT * FROM audit_logs WHERE shopId = :shopId ORDER BY createdAt DESC LIMIT 200")
    fun observeAuditLogs(shopId: String): Flow<List<AuditLogEntity>>

    @Query("SELECT * FROM audit_logs WHERE shopId = :shopId ORDER BY createdAt DESC")
    suspend fun getAllAuditLogs(shopId: String): List<AuditLogEntity>

    // Sync Queue
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSyncQueueEntry(entry: SyncQueueEntity)

    @Query("SELECT * FROM sync_queue WHERE shopId = :shopId ORDER BY createdAt DESC LIMIT 200")
    fun observeSyncQueue(shopId: String): Flow<List<SyncQueueEntity>>

    @Query("SELECT * FROM sync_queue WHERE shopId = :shopId")
    suspend fun getAllSyncQueue(shopId: String): List<SyncQueueEntity>

    @Query("SELECT * FROM products WHERE shopId = :shopId")
    suspend fun getAllProducts(shopId: String): List<ProductEntity>

    // Clear helpers for backup restore (order matters for FKs)
    @Query("DELETE FROM stock_counts")
    suspend fun clearStockCounts()
    @Query("DELETE FROM stock_sessions")
    suspend fun clearStockSessions()
    @Query("DELETE FROM payments")
    suspend fun clearPayments()
    @Query("DELETE FROM sale_items")
    suspend fun clearSaleItems()
    @Query("DELETE FROM sales")
    suspend fun clearSales()
    @Query("DELETE FROM debt_payments")
    suspend fun clearDebtPayments()
    @Query("DELETE FROM expenses")
    suspend fun clearExpenses()
    @Query("DELETE FROM stock_movements")
    suspend fun clearStockMovements()
    @Query("DELETE FROM cash_sessions")
    suspend fun clearCashSessions()
    @Query("DELETE FROM audit_logs")
    suspend fun clearAuditLogs()
    @Query("DELETE FROM sync_queue")
    suspend fun clearSyncQueue()
    @Query("DELETE FROM customers")
    suspend fun clearCustomers()
    @Query("DELETE FROM products")
    suspend fun clearProducts()
    @Query("DELETE FROM shops")
    suspend fun clearShops()
    @Query("DELETE FROM users")
    suspend fun clearUsers()
}
