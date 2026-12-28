package zw.tuckshopbooks.data.migration

import zw.tuckshopbooks.data.backup.BackupRepository
import zw.tuckshopbooks.data.local.TuckshopDao

/** What happened when a 1.1.0 shop was offered to 2.0 on launch. */
sealed interface LegacyImportOutcome {
    /** A fresh install: there is no 1.1.0 database on this phone. */
    data object NothingToImport : LegacyImportOutcome

    /** 2.0 already has books, so the 1.1.0 ones were left alone. */
    data object AlreadyImported : LegacyImportOutcome

    data class Imported(val shopName: String, val products: Int, val sales: Int) : LegacyImportOutcome

    /** The 1.1.0 books exist but could not be read; 1.1.0 stays the app of record. */
    data class Failed(val reason: String) : LegacyImportOutcome
}

/** Placeholder — the tests state the contract; this reports nothing to import. */
class LegacyDatabaseReader(private val dao: TuckshopDao) {
    suspend fun readAsJson(): String? = null
}

/** Placeholder — the tests state the contract. */
class LegacyShopImporter(
    private val reader: LegacyDatabaseReader,
    private val backup: BackupRepository,
    private val hasAnyShop: suspend () -> Boolean
) {
    suspend fun importOnce(writeSafetyCopy: suspend (String) -> Unit): LegacyImportOutcome =
        LegacyImportOutcome.NothingToImport
}
