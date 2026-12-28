package zw.tuckshopbooks.feature.home

import zw.tuckshopbooks.data.db.LedgerDatabase

/**
 * Placeholder — the tests state the contract; this returns values that fail them.
 */
class HomeStateLoader(
    private val db: LedgerDatabase,
    private val clock: () -> Long = System::currentTimeMillis
) {

    suspend fun load(shopId: String): HomeState = HomeState()
}
