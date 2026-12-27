package zw.tuckshopbooks.data.backup

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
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
import zw.tuckshopbooks.data.db.LedgerDatabase
import zw.tuckshopbooks.data.db.entity.CustomerEntity
import zw.tuckshopbooks.data.db.entity.ProductEntity
import zw.tuckshopbooks.data.db.entity.SaleEntity
import zw.tuckshopbooks.data.db.entity.ShopEntity
import zw.tuckshopbooks.data.model.SaleMode
import zw.tuckshopbooks.data.model.SaleStatus

/**
 * The backup file is the owner's insurance. Two rules matter more than any feature:
 * a corrupt or newer file must never touch live data, and the only backups that exist in
 * the world — the ones 1.1.0 wrote — must still import.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BackupRepositoryTest {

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

    private fun shop(name: String = "KwaMemory Tuckshop") = ShopEntity(
        id = shopId,
        ownerId = "user-1",
        name = name,
        phone = "0771 000 000"
    )

    private suspend fun seed(
        shopName: String = "KwaMemory Tuckshop",
        productName: String = "Milk"
    ) {
        db.ledgerDao().insertUser(
            zw.tuckshopbooks.data.db.entity.UserEntity(
                id = "user-1",
                fullName = "Memory Chikafu",
                phone = "0771 000 000"
            )
        )
        db.ledgerDao().insertShop(shop(shopName))
        db.ledgerDao().insertProduct(
            ProductEntity(
                id = "product-1",
                shopId = shopId,
                name = productName,
                category = "Dairy",
                unit = "Bottle",
                currency = "USD",
                costPriceMinor = 60,
                sellingPriceMinor = 100,
                quantity = 12
            )
        )
        db.ledgerDao().insertCustomer(
            CustomerEntity(id = "cust-1", shopId = shopId, name = "Tendai", phone = "0772 000 000")
        )
        db.ledgerDao().insertSale(
            SaleEntity(
                id = "sale-1",
                shopId = shopId,
                sessionId = "session-1",
                saleNumber = "S-0001",
                saleMode = SaleMode.INDIVIDUAL.name,
                currency = "USD",
                subtotalMinor = 200,
                discountMinor = 0,
                totalMinor = 200,
                status = SaleStatus.COMPLETED.name
            )
        )
    }

    @Test
    fun theExportSaysWhatItContains() {
        runBlocking {
            seed()

            val json = repository.export(shopId)
            val preview = repository.inspect(json)

            assertEquals("KwaMemory Tuckshop", preview.shopName)
            assertEquals(BackupDocument.CURRENT_VERSION, preview.backupVersion)
            assertEquals(1, preview.saleCount)
            assertEquals(1, preview.customerCount)
            assertEquals(1, preview.productCount)
        }
    }

    @Test
    fun aVersionOneFileStillImports() {
        runBlocking {
            // Exactly the shape 1.1.0 wrote: no syncQueue key at all.
            val legacy = """
                {
                  "backupVersion": 1,
                  "exportedAt": 1700000000000,
                  "shop": {
                    "id": "shop-1",
                    "ownerId": "user-1",
                    "name": "Old Shop",
                    "phone": "0771 000 000"
                  },
                  "products": [
                    {
                      "id": "product-9",
                      "shopId": "shop-1",
                      "name": "Bread",
                      "category": "Bakery",
                      "unit": "Loaf",
                      "currency": "USD",
                      "costPriceMinor": 80,
                      "sellingPriceMinor": 100,
                      "quantity": 20
                    }
                  ]
                }
            """.trimIndent()

            val preview = repository.inspect(legacy)
            assertEquals(BackupDocument.LEGACY_VERSION, preview.backupVersion)
            assertEquals("Old Shop", preview.shopName)

            repository.restore(legacy) { }
            assertEquals("Bread", db.ledgerDao().products(shopId).single().name)
        }
    }

    @Test
    fun garbageIsRefusedAndTheBooksSurvive() {
        runBlocking {
            seed()

            val failure = assertThrows(IllegalStateException::class.java) {
                runBlocking { repository.restore("{not json") { } }
            }

            assertTrue(
                "Was: ${failure.message}",
                failure.message.orEmpty().contains("Invalid backup file")
            )
            assertEquals("Milk", db.ledgerDao().products(shopId).single().name)
        }
    }

    @Test
    fun aNewerFileIsRefusedByItsVersionNumber() {
        runBlocking {
            seed()
            val fromTheFuture = repository.export(shopId).replace("\"backupVersion\":2", "\"backupVersion\":42")

            val failure = assertThrows(IllegalStateException::class.java) {
                runBlocking { repository.restore(fromTheFuture) { } }
            }

            assertTrue("Was: ${failure.message}", failure.message.orEmpty().contains("42"))
            assertEquals("Milk", db.ledgerDao().products(shopId).single().name)
        }
    }

    @Test
    fun theSafetyCopyIsWrittenBeforeAnythingIsDeleted() {
        runBlocking {
            seed()
            val incoming = repository.export(shopId)
                .replace("Milk", "Bread")
                .replace("\"product-1\"", "\"product-2\"")

            var safetyCopy: String? = null
            var milkWasStillThereWhenTheCopyWasMade = false
            db.ledgerDao().clearProducts()
            db.ledgerDao().insertProduct(
                ProductEntity(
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
            )

            repository.restore(incoming) { copy ->
                safetyCopy = copy
                milkWasStillThereWhenTheCopyWasMade =
                    db.ledgerDao().products(shopId).any { it.name == "Milk" }
            }

            assertTrue("the safety copy must be written before the wipe", milkWasStillThereWhenTheCopyWasMade)
            assertTrue("Was: $safetyCopy", safetyCopy.orEmpty().contains("Milk"))
            assertEquals(listOf("Bread"), db.ledgerDao().products(shopId).map { it.name })
        }
    }

    @Test
    fun restoreReplacesTheWholeShop() {
        runBlocking {
            seed(shopName = "Before", productName = "Milk")
            val incoming = repository.export(shopId)
                .replace("KwaMemory Tuckshop", "After")
                .replace("\"Milk\"", "\"Bread\"")

            val restored = repository.restore(incoming) { }

            assertEquals("After", restored.name)
            assertEquals("Bread", db.ledgerDao().products(shopId).single().name)
            assertEquals(1, db.ledgerDao().sales(shopId).size)
            assertEquals(1, db.ledgerDao().customers(shopId).size)
        }
    }
}
