package zw.tuckshopbooks.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        UserEntity::class,
        ShopEntity::class,
        ProductEntity::class,
        CustomerEntity::class,
        StockSessionEntity::class,
        StockCountEntity::class,
        SaleEntity::class,
        SaleItemEntity::class,
        PaymentEntity::class,
        DebtPaymentEntity::class,
        ExpenseEntity::class,
        StockMovementEntity::class,
        CashSessionEntity::class,
        AuditLogEntity::class,
        SyncQueueEntity::class
    ],
    version = 1,
    // Schema JSON is written to app/schemas and must be committed: it is the baseline
    // every future Room migration is verified against (see app/schemas/README.md).
    exportSchema = true
)
abstract class TuckshopDatabase : RoomDatabase() {
    abstract fun tuckshopDao(): TuckshopDao

    companion object {
        @Volatile
        private var INSTANCE: TuckshopDatabase? = null

        fun getInstance(context: Context): TuckshopDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TuckshopDatabase::class.java,
                    "tuckshop_books.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
