package zw.tuckshopbooks.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import zw.tuckshopbooks.data.db.entity.AuditLogEntity
import zw.tuckshopbooks.data.db.entity.PaymentEntity
import zw.tuckshopbooks.data.db.entity.ProductEntity
import zw.tuckshopbooks.data.db.entity.SaleEntity
import zw.tuckshopbooks.data.db.entity.SaleItemEntity
import zw.tuckshopbooks.data.db.entity.StockCountEntity
import zw.tuckshopbooks.data.db.entity.StockMovementEntity
import zw.tuckshopbooks.data.db.entity.StockSessionEntity
import zw.tuckshopbooks.data.db.entity.SyncQueueEntity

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

    // Stock ----------------------------------------------------------------------------

    @Insert
    suspend fun insertStockMovement(movement: StockMovementEntity)

    @Query("SELECT * FROM stock_movements WHERE shopId = :shopId ORDER BY createdAt")
    suspend fun stockMovements(shopId: String): List<StockMovementEntity>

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
