package zw.tuckshopbooks.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import zw.tuckshopbooks.data.db.dao.LedgerDao
import zw.tuckshopbooks.data.db.entity.AuditLogEntity
import zw.tuckshopbooks.data.db.entity.CashSessionEntity
import zw.tuckshopbooks.data.db.entity.CustomerEntity
import zw.tuckshopbooks.data.db.entity.DebtPaymentEntity
import zw.tuckshopbooks.data.db.entity.ExpenseEntity
import zw.tuckshopbooks.data.db.entity.PaymentEntity
import zw.tuckshopbooks.data.db.entity.ProductEntity
import zw.tuckshopbooks.data.db.entity.SaleEntity
import zw.tuckshopbooks.data.db.entity.SaleItemEntity
import zw.tuckshopbooks.data.db.entity.ShopEntity
import zw.tuckshopbooks.data.db.entity.StockCountEntity
import zw.tuckshopbooks.data.db.entity.StockMovementEntity
import zw.tuckshopbooks.data.db.entity.StockSessionEntity
import zw.tuckshopbooks.data.db.entity.SyncQueueEntity
import zw.tuckshopbooks.data.db.entity.UserEntity

/**
 * The 2.0 ledger database.
 *
 * A separate file from 1.1.0's `tuckshop_books.db` on purpose. The tables are congruent with
 * [`docs/data-model.md`](../../../../../../../docs/data-model.md), but an in-place database
 * upgrade cannot be verified from this sandbox (no device, no emulator), and a shop's books
 * are not a place to guess. 1.1.0 exports JSON; 2.0 imports it, and that path is unit-tested.
 */
@Database(
    entities = [
        UserEntity::class,
        ShopEntity::class,
        ProductEntity::class,
        CustomerEntity::class,
        StockSessionEntity::class,
        StockCountEntity::class,
        StockMovementEntity::class,
        SaleEntity::class,
        SaleItemEntity::class,
        PaymentEntity::class,
        DebtPaymentEntity::class,
        ExpenseEntity::class,
        CashSessionEntity::class,
        AuditLogEntity::class,
        SyncQueueEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class LedgerDatabase : RoomDatabase() {

    abstract fun ledgerDao(): LedgerDao

    companion object {
        const val FILE_NAME = "tuckshop_books_v2.db"
    }
}
