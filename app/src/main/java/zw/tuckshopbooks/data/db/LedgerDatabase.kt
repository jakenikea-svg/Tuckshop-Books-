package zw.tuckshopbooks.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import zw.tuckshopbooks.data.db.entity.UserEntity

/**
 * The 2.0 ledger database.
 *
 * A separate file from 1.1.0's `tuckshop_books.db` on purpose: the tables are congruent, but
 * an upgrade path that rewrites a live database in place cannot be verified without a
 * device, and a shop's books are not a place to guess. 1.1.0 exports JSON, 2.0 imports it.
 *
 * Placeholder registration: only `users` is declared for now, so `LedgerSchemaTest` fails
 * on the tables that are missing instead of passing vacuously.
 */
@Database(
    entities = [UserEntity::class],
    version = 1,
    exportSchema = true
)
abstract class LedgerDatabase : RoomDatabase() {

    companion object {
        const val FILE_NAME = "tuckshop_books_v2.db"
    }
}
