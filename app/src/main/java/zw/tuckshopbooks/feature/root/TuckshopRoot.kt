package zw.tuckshopbooks.feature.root

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import kotlinx.coroutines.launch
import zw.tuckshopbooks.designsystem.TuckshopSpace
import zw.tuckshopbooks.feature.home.HomeState
import zw.tuckshopbooks.feature.lock.LockActions
import zw.tuckshopbooks.feature.lock.LockScreen
import zw.tuckshopbooks.feature.lock.LockState
import zw.tuckshopbooks.feature.nav.TuckshopNavHost
import zw.tuckshopbooks.feature.sell.SellLine
import zw.tuckshopbooks.feature.sell.SellState
import zw.tuckshopbooks.feature.setup.SetupActions
import zw.tuckshopbooks.feature.setup.SetupScreen
import zw.tuckshopbooks.feature.setup.SetupState
import zw.tuckshopbooks.money.CurrencyCode

/** What the phone looks like before anything is drawn: is there a shop, and is it locked? */
data class Bootstrap(
    val hasShop: Boolean = false,
    val hasPin: Boolean = false,
    val shopName: String = "",
    val legacyImportBlocked: Boolean = false
)

private const val WRONG_PIN = "That PIN is not right. Try again."
private const val SAVE_FAILED = "The shop could not be saved. Try again."

/**
 * The first screen an owner meets, decided by what is on the phone and not by code.
 *
 * Three states, in the order the app moves through them: no shop → Setup, shop with a PIN →
 * Lock, otherwise → the books. A shop whose PIN predates the hash opens rather than locking
 * out, because a four-digit PIN that was never hashed cannot be verified and being locked out
 * of your own shop is the worse failure of the two.
 *
 * Nothing here touches Room or the launcher: the caller supplies `bootstrap`, the loaders and
 * the PIN check, which is what keeps this testable and keeps the composition root in one place.
 */
@Composable
fun TuckshopRoot(
    bootstrap: suspend () -> Bootstrap,
    loadHome: suspend () -> HomeState,
    loadSell: suspend (CurrencyCode, List<SellLine>) -> SellState,
    onSetupSaved: suspend (SetupState) -> Unit,
    onPinEntered: (String) -> Boolean,
    modifier: Modifier = Modifier,
    ready: (@Composable () -> Unit)? = null
) {
    var start by remember { mutableStateOf<Bootstrap?>(null) }
    var setup by remember { mutableStateOf(SetupState()) }
    var lock by remember { mutableStateOf(LockState()) }
    var unlocked by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        val bootstrapped = bootstrap()
        start = bootstrapped
        unlocked = bootstrapped.hasShop && !bootstrapped.hasPin
        lock = lock.copy(shopName = bootstrapped.shopName)
    }

    val current = start
    when {
        current == null -> Opening()

        current.legacyImportBlocked -> ImportBlocked(modifier)

        !current.hasShop -> SetupScreen(
            state = setup,
            actions = SetupActions(
                onOwnerNameChange = { setup = setup.copy(ownerName = it) },
                onShopNameChange = { setup = setup.copy(shopName = it) },
                onPhoneChange = { setup = setup.copy(phone = it) },
                onCurrencyChange = { setup = setup.copy(defaultCurrency = it) },
                onPinChange = { setup = setup.copy(pin = it) },
                onConfirmPinChange = { setup = setup.copy(confirmPin = it) },
                onSave = {
                    if (setup.canSave) {
                        val saving = setup.copy(isSaving = true, error = null)
                        setup = saving
                        scope.launch {
                            runCatching { onSetupSaved(saving) }
                                .onSuccess {
                                    setup = saving.copy(isSaving = false)
                                    start = current.copy(hasShop = true, shopName = saving.shopName)
                                    // The PIN was chosen a moment ago; asking for it again
                                    // immediately would be theatre, so this launch is unlocked.
                                    unlocked = true
                                }
                                .onFailure { setup = saving.copy(isSaving = false, error = SAVE_FAILED) }
                        }
                    }
                }
            ),
            modifier = modifier
        )

        !unlocked -> LockScreen(
            state = lock.copy(shopName = current.shopName),
            actions = LockActions(
                onPinChange = { typed ->
                    if (!lock.isLockedOut) {
                        lock = lock.copy(pin = typed.take(LockState.PIN_LENGTH), error = null)
                    }
                },
                onUnlock = {
                    if (lock.canUnlock && onPinEntered(lock.pin)) {
                        lock = lock.copy(pin = "", error = null)
                        unlocked = true
                    } else if (lock.canUnlock) {
                        lock = lock.copy(
                            pin = "",
                            failedAttempts = lock.failedAttempts + 1,
                            error = WRONG_PIN
                        )
                    }
                }
            ),
            modifier = modifier
        )

        // The caller may supply the whole shop (database wiring); without it the shell still
        // renders with the two screens it can build for itself.
        else -> if (ready != null) {
            ready()
        } else {
            TuckshopNavHost(
                loadHome = loadHome,
                loadSell = loadSell,
                modifier = modifier
            )
        }
    }
}

@Composable
private fun ImportBlocked(modifier: Modifier) {
    Box(
        modifier = modifier.fillMaxSize().padding(TuckshopSpace.md),
        contentAlignment = Alignment.Center
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(TuckshopSpace.sm),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = "We couldn't safely import your existing books.")
            Text(text = "Your original books were not changed. Setup is paused to avoid opening a blank shop.")
            Text(text = "Close and reopen the app to retry. Do not clear its storage.")
        }
    }
}

@Composable
private fun Opening() {
    Box(
        modifier = Modifier.fillMaxSize().padding(TuckshopSpace.md),
        contentAlignment = Alignment.Center
    ) {
        Text(text = "Opening the shop…")
    }
}
