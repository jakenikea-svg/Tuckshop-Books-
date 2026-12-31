package zw.tuckshopbooks

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.room.Room
import zw.tuckshopbooks.data.backup.BackupRepository
import zw.tuckshopbooks.data.db.LedgerDatabase
import zw.tuckshopbooks.data.local.TuckshopDatabase
import zw.tuckshopbooks.data.migration.LegacyDatabaseReader
import zw.tuckshopbooks.data.prefs.AndroidBookPrefs
import zw.tuckshopbooks.data.startup.AppStartup
import zw.tuckshopbooks.data.startup.NewShop
import zw.tuckshopbooks.feature.home.HomeState
import zw.tuckshopbooks.feature.home.HomeStateLoader
import zw.tuckshopbooks.feature.nav.WiredShop
import zw.tuckshopbooks.feature.root.Bootstrap
import zw.tuckshopbooks.feature.root.TuckshopRoot
import zw.tuckshopbooks.feature.sell.SellState
import zw.tuckshopbooks.feature.sell.SellStateLoader
import zw.tuckshopbooks.ui.theme.TuckshopTheme

/**
 * The composition root: the only place that knows about files, preferences and the clock.
 *
 * Everything above this class takes its collaborators as parameters, which is why the screens
 * and the startup logic can be tested without an Activity. The 1.1.0 container is still in the
 * tree but nothing here reaches for it any more.
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val context = applicationContext
        val db = Room.databaseBuilder(context, LedgerDatabase::class.java, LedgerDatabase.FILE_NAME)
            .build()
        val prefs = AndroidBookPrefs(context)
        val startup = AppStartup(
            db = db,
            backup = BackupRepository(db),
            // Read-only: 1.1.0's database is only ever read, never opened for writing.
            legacy = LegacyDatabaseReader(TuckshopDatabase.getInstance(context).tuckshopDao()),
            prefs = prefs
        )
        val version = runCatching {
            packageManager.getPackageInfo(packageName, 0).versionName
        }.getOrNull() ?: ""

        setContent {
            TuckshopTheme {
                TuckshopRoot(
                    bootstrap = {
                        val state = startup.bootstrap()
                        Bootstrap(
                            hasShop = state.hasShop,
                            hasPin = state.hasPin,
                            shopName = state.shopName,
                            legacyImportBlocked = state.legacyImportBlocked
                        )
                    },
                    loadHome = {
                        prefs.activeShopId()
                            ?.let { shopId -> HomeStateLoader(db).load(shopId) }
                            ?: HomeState()
                    },
                    loadSell = { currency, basket ->
                        prefs.activeShopId()
                            ?.let { shopId -> SellStateLoader(db).load(shopId, currency, basket) }
                            ?: SellState(currency = currency, basket = basket)
                    },
                    onSetupSaved = { state ->
                        startup.createShop(
                            NewShop(
                                ownerName = state.ownerName,
                                shopName = state.shopName,
                                phone = state.phone,
                                currency = state.defaultCurrency,
                                pin = state.pin
                            )
                        )
                    },
                    onPinEntered = startup::verifyPin,
                    ready = {
                        prefs.activeShopId()?.let { shopId ->
                            WiredShop(db = db, shopId = shopId, version = version)
                        }
                    }
                )
            }
        }
    }
}
