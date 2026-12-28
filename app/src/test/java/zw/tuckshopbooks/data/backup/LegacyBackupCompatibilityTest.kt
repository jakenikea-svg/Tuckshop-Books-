package zw.tuckshopbooks.data.backup

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import zw.tuckshopbooks.data.db.LedgerDatabase
import zw.tuckshopbooks.data.local.CustomerEntity as LegacyCustomer
import zw.tuckshopbooks.data.local.ProductEntity as LegacyProduct
import zw.tuckshopbooks.data.local.SaleEntity as LegacySale
import zw.tuckshopbooks.data.local.ShopEntity as LegacyShop
import zw.tuckshopbooks.data.local.UserEntity as LegacyUser
import zw.tuckshopbooks.data.repository.TuckshopBackupPayload

/**
 * The upgrade path an existing owner actually takes: export from 1.1.0, import into 2.0.
 *
 * This test uses **1.1.0's own serializer and entity classes**, not a hand-written JSON
 * fixture, so it fails if the 2.0 document ever drifts from what 1.1.0 really wrote. It went
 * green on its first run — no production code changed to make it pass — which is the point:
 * it pins a claim that was previously only asserted from a fixture I wrote myself.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LegacyBackupCompatibilityTest {

    private lateinit var db: LedgerDatabase
    private lateinit var repository: BackupRepository
    private val shopId = "shop-1"

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, LedgerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = BackupRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun legacyExport(): String {
        val payload = TuckshopBackupPayload(
            backupVersion = 1,
            exportedAt = 1_700_000_000_000L,
            user = LegacyUser(id = "user-1", fullName = "Memory Chikafu", phone = "0771 000 000"),
            shop = LegacyShop(
                id = shopId,
                ownerId = "user-1",
                name = "KwaMemory Tuckshop",
                phone = "0771 000 000"
            ),
            products = listOf(
                LegacyProduct(
                    id = "product-1",
                    shopId = shopId,
                    name = "Milk",
                    category = "Dairy",
                    unit = "Bottle",
                    currency = "USD",
                    costPriceMinor = 60,
                    sellingPriceMinor = 100,
                    quantity = 12
                )
            ),
            customers = listOf(
                LegacyCustomer(id = "cust-1", shopId = shopId, name = "Tendai", phone = "0772 000 000")
            ),
            stockSessions = emptyList(),
            stockCounts = emptyList(),
            sales = listOf(
                LegacySale(
                    id = "sale-1",
                    shopId = shopId,
                    sessionId = "session-1",
                    saleNumber = "S-0001",
                    saleMode = "INDIVIDUAL",
                    currency = "USD",
                    subtotalMinor = 200,
                    totalMinor = 200
                )
            ),
            saleItems = emptyList(),
            payments = emptyList(),
            debtPayments = emptyList(),
            expenses = emptyList(),
            stockMovements = emptyList(),
            cashSessions = emptyList(),
            auditLogs = emptyList()
        )

        return Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
            .adapter(TuckshopBackupPayload::class.java)
            .toJson(payload)
    }

    @Test
    fun aFileWrittenByTheOneOneZeroSerializerImports() {
        runBlocking {
            val json = legacyExport()

            val preview = repository.inspect(json)

            assertEquals(1, preview.backupVersion)
            assertEquals("KwaMemory Tuckshop", preview.shopName)
            assertEquals(1, preview.productCount)
            assertEquals(1, preview.saleCount)

            val restored = repository.restore(json) { }

            assertEquals("KwaMemory Tuckshop", restored.name)
            val product = db.ledgerDao().products(shopId).single()
            assertEquals("Milk", product.name)
            assertEquals(100L, product.sellingPriceMinor)
            assertEquals(12, product.quantity)
            assertEquals(1, db.ledgerDao().sales(shopId).size)
            assertEquals("Tendai", db.ledgerDao().customers(shopId).single().name)
        }
    }
}
