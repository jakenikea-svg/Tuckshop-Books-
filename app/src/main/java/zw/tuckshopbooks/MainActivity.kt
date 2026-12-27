package zw.tuckshopbooks

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import zw.tuckshopbooks.ui.navigation.MainAppScaffold
import zw.tuckshopbooks.ui.screens.PinLockScreen
import zw.tuckshopbooks.ui.screens.SetupWizardScreen
import zw.tuckshopbooks.ui.state.TuckshopViewModel
import zw.tuckshopbooks.ui.theme.TuckshopTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as TuckshopApp).container

        setContent {
            TuckshopTheme {
                val viewModel: TuckshopViewModel = viewModel(
                    factory = TuckshopViewModel.Factory(container.repository, container.preferences)
                )
                val bundle by viewModel.bundle.collectAsStateWithLifecycle()
                val isUnlocked by viewModel.isUnlocked.collectAsStateWithLifecycle()
                val lockMessage by viewModel.lockMessage.collectAsStateWithLifecycle()

                // Re-arm the PIN lock after a real absence, while tolerating the brief stop
                // caused by a document picker or share sheet.
                val lifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner, viewModel) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_STOP -> viewModel.onAppBackgrounded()
                            Lifecycle.Event.ON_START -> viewModel.onAppForegrounded()
                            else -> Unit
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                LaunchedEffect(bundle.isLoading, bundle.prefs.pinEnabled) {
                    if (!bundle.isLoading && !bundle.prefs.pinEnabled) {
                        viewModel.bypassLockWhenPinDisabled()
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    when {
                        bundle.isLoading -> {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            }
                        }

                        bundle.shop == null -> {
                            SetupWizardScreen(
                                onComplete = { ownerName, phone, email, shopName, address, currency, usdCash, usdMobile, zigCash, zigMobile, addStarters ->
                                    viewModel.setupShop(
                                        ownerName = ownerName,
                                        ownerPhone = phone,
                                        ownerEmail = email,
                                        shopName = shopName,
                                        shopAddress = address,
                                        defaultCurrency = currency,
                                        openingUsdCashMinor = usdCash,
                                        openingUsdMobileMinor = usdMobile,
                                        openingZigCashMinor = zigCash,
                                        openingZigMobileMinor = zigMobile,
                                        addStarterProducts = addStarters
                                    )
                                }
                            )
                        }

                        bundle.prefs.pinEnabled && !isUnlocked -> {
                            PinLockScreen(
                                shopName = bundle.shop?.name ?: "Tuckshop Books",
                                message = lockMessage,
                                onSubmit = { pin -> viewModel.unlockWithPin(pin) }
                            )
                        }

                        else -> {
                            MainAppScaffold(bundle = bundle, viewModel = viewModel)
                        }
                    }
                }
            }
        }
    }
}
