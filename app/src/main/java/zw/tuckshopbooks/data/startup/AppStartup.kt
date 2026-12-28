package zw.tuckshopbooks.data.startup

import zw.tuckshopbooks.data.backup.BackupRepository
import zw.tuckshopbooks.data.db.LedgerDatabase
import zw.tuckshopbooks.data.migration.LegacyDatabaseReader
import zw.tuckshopbooks.data.prefs.BookPrefs
import zw.tuckshopbooks.feature.setup.SetupState

/** What the app knows about itself before the first frame is drawn. */
data class StartState(
    val hasShop: Boolean = false,
    val hasPin: Boolean = false,
    val shopName: String = ""
)

/** Placeholder — the tests state the contract. */
class AppStartup(
    private val db: LedgerDatabase,
    private val backup: BackupRepository,
    private val legacy: LegacyDatabaseReader,
    private val prefs: BookPrefs,
    private val clock: () -> Long = System::currentTimeMillis
) {
    suspend fun bootstrap(): StartState = StartState()

    suspend fun createShop(state: SetupState): StartState = StartState()

    fun verifyPin(pin: String): Boolean = false
}
