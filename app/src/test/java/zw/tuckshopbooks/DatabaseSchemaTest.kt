package zw.tuckshopbooks

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import zw.tuckshopbooks.data.local.PaymentEntity
import zw.tuckshopbooks.data.local.TuckshopDatabase
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Guards the shape of the on-device database.
 *
 * These assertions exist because the schema carries a shop's entire financial
 * history: a table that quietly disappears, or a foreign key that stops being
 * enforced, corrupts books without any visible error. Anything that changes the
 * shipped tables must fail here first.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DatabaseSchemaTest {

    private lateinit var db: TuckshopDatabase

    private val expectedTables = setOf(
        "users",
        "shops",
        "products",
        "customers",
        "stock_sessions",
        "stock_counts",
        "sales",
        "sale_items",
        "payments",
        "debt_payments",
        "expenses",
        "stock_movements",
        "cash_sessions",
        "audit_logs",
        "sync_queue"
    )

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, TuckshopDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `every entity table exists in the shipped schema`() {
        val actual = mutableSetOf<String>()
        db.openHelper.readableDatabase
            .query("SELECT name FROM sqlite_master WHERE type = 'table'")
            .use { cursor ->
                while (cursor.moveToNext()) {
                    actual.add(cursor.getString(0))
                }
            }

        val missing = expectedTables - actual
        assertTrue("missing tables in the Room schema: $missing", missing.isEmpty())
    }

    @Test
    fun `foreign keys are enforced so orphan financial rows cannot be written`() {
        var foreignKeysEnabled = false
        db.openHelper.readableDatabase.query("PRAGMA foreign_keys").use { cursor ->
            if (cursor.moveToFirst()) foreignKeysEnabled = cursor.getInt(0) == 1
        }
        assertTrue("PRAGMA foreign_keys must be ON for a ledger database", foreignKeysEnabled)

        // A payment must never exist without the sale it settles.
        assertThrows(SQLiteConstraintException::class.java) {
            runBlocking {
                db.tuckshopDao().insertPayments(
                    listOf(
                        PaymentEntity(
                            shopId = "shop-without-sales",
                            saleId = "sale-that-does-not-exist",
                            amountMinor = 100L,
                            currency = "USD",
                            paymentMethod = "CASH"
                        )
                    )
                )
            }
        }
    }

    @Test
    fun `money columns store integer minor units`() {
        val columns = mutableMapOf<String, String>()
        db.openHelper.readableDatabase.query("PRAGMA table_info(products)").use { cursor ->
            val nameIndex = cursor.getColumnIndex("name")
            val typeIndex = cursor.getColumnIndex("type")
            while (cursor.moveToNext()) {
                columns[cursor.getString(nameIndex)] = cursor.getString(typeIndex)
            }
        }

        assertEquals("INTEGER", columns["costPriceMinor"])
        assertEquals("INTEGER", columns["sellingPriceMinor"])
        assertEquals("INTEGER", columns["quantity"])
    }
}
