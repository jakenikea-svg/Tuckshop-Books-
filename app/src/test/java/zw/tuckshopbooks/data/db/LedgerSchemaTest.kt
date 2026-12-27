package zw.tuckshopbooks.data.db

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import zw.tuckshopbooks.data.db.entity.PaymentEntity
import zw.tuckshopbooks.data.db.entity.SaleEntity
import zw.tuckshopbooks.data.db.entity.SyncQueueEntity

/**
 * Guards the shape of the 2.0 database, the same way `DatabaseSchemaTest` guards 1.1.0's.
 *
 * The schema carries a shop's whole financial history: a table that quietly disappears, a
 * foreign key that stops being enforced, or money that stops being an integer corrupts
 * books with no visible error. Anything that changes these tables fails here first.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LedgerSchemaTest {

    private lateinit var db: LedgerDatabase

    private val expectedTables = setOf(
        "users", "shops", "products", "customers",
        "stock_sessions", "stock_counts", "sales", "sale_items",
        "payments", "debt_payments", "expenses", "stock_movements",
        "cash_sessions", "audit_logs", "sync_queue"
    )

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, LedgerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun tables(): Set<String> {
        val found = mutableSetOf<String>()
        db.openHelper.readableDatabase
            .query("SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%' AND name NOT LIKE 'android_%' AND name NOT LIKE 'room_%'")
            .use { cursor ->
                while (cursor.moveToNext()) found.add(cursor.getString(0))
            }
        return found
    }

    private fun columnsOf(table: String): Map<String, String> {
        val columns = mutableMapOf<String, String>()
        db.openHelper.readableDatabase.query("PRAGMA table_info($table)").use { cursor ->
            val nameIndex = cursor.getColumnIndex("name")
            val typeIndex = cursor.getColumnIndex("type")
            while (cursor.moveToNext()) {
                columns[cursor.getString(nameIndex)] = cursor.getString(typeIndex).uppercase()
            }
        }
        return columns
    }

    @Test
    fun everyTableInTheDataModelExists() {
        val missing = expectedTables - tables()
        assertTrue("missing tables in the 2.0 schema: $missing", missing.isEmpty())
    }

    @Test
    fun noTableIsShippedThatTheDataModelDoesNotDescribe() {
        val extra = tables() - expectedTables
        assertTrue("tables nobody documented: $extra", extra.isEmpty())
    }

    @Test
    fun paymentRowsCannotOrphanTheirSale() {
        // Block body on purpose: an expression body ending in assertThrows() returns the
        // Throwable, and JUnit 4 then rejects the whole class as non-void — the same footgun
        // CONTRIBUTING.md warns about, and it caught this file too.
        val payments = db.openHelper.writableDatabase

        assertThrows(SQLiteConstraintException::class.java) {
            payments.execSQL(
                "INSERT INTO payments (id, shopId, saleId, amountMinor, currency, paymentMethod, createdAt) " +
                    "VALUES ('p1', 'shop', 'missing-sale', 100, 'USD', 'CASH', 0)"
            )
        }
    }

    @Test
    fun saleItemsCannotOrphanTheirSale() {
        val writable = db.openHelper.writableDatabase

        assertThrows(SQLiteConstraintException::class.java) {
            writable.execSQL(
                "INSERT INTO sale_items (id, saleId, productId, productName, quantity, costPriceMinor, " +
                    "sellingPriceMinor, lineTotalMinor) VALUES ('i1', 'missing-sale', 'p', 'Bread', 1, 70, 120, 120)"
            )
        }
    }

    @Test
    fun moneyIsStoredAsIntegerMinorUnits() {
        val moneyColumns = mapOf(
            "products" to listOf("costPriceMinor", "sellingPriceMinor"),
            "sales" to listOf("subtotalMinor", "discountMinor", "totalMinor"),
            "sale_items" to listOf("costPriceMinor", "sellingPriceMinor", "lineTotalMinor"),
            "payments" to listOf("amountMinor"),
            "debt_payments" to listOf("amountMinor"),
            "expenses" to listOf("amountMinor"),
            "cash_sessions" to listOf(
                "openingBalanceMinor", "expectedClosingMinor", "actualClosingMinor", "differenceMinor"
            )
        )

        moneyColumns.forEach { (table, columns) ->
            val actual = columnsOf(table)
            columns.forEach { column ->
                val type = actual[column]
                assertTrue("$table.$column is missing", type != null)
                assertTrue(
                    "$table.$column should be INTEGER, was $type — no floating point for money",
                    type!!.startsWith("INTEGER")
                )
            }
        }
    }

    @Test
    fun syncQueueRecordsThatSomethingChangedWithoutAPayload() {
        // The known gap from the 1.1.0 notes, pinned so nobody assumes otherwise: a real
        // outbox needs the row itself, and adding that is a schema change with a migration.
        val columns = columnsOf("sync_queue")

        assertTrue(columns.containsKey("payloadSummary"))
        assertTrue("payload column must not appear without a migration", !columns.containsKey("payload"))
    }
}
