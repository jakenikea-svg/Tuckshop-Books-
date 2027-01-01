package zw.tuckshopbooks.feature.root

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import zw.tuckshopbooks.feature.home.HomeState
import zw.tuckshopbooks.feature.sell.SellProduct
import zw.tuckshopbooks.feature.sell.SellState
import zw.tuckshopbooks.money.CurrencyCode
import zw.tuckshopbooks.money.Money

/**
 * The first screen an owner meets, decided by what is on the phone rather than by code.
 *
 * These are the four lives the app can be in: a fresh install, a shop that has never set a PIN
 * (1.1.0 owners), a shop that is locked, and a shop that has just been opened. Getting this
 * wrong is how an owner loses their books or meets an empty Home, so each case is stated here.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class TuckshopRootTest {

    @get:Rule
    val compose = createComposeRule()

    private fun home() = HomeState(
        shopName = "KwaMemory Tuckshop",
        todaySalesCount = 2,
        todayUsd = Money.of(2500, CurrencyCode.USD),
        todayZig = Money.of(0, CurrencyCode.ZIG),
        isLoading = false
    )

    private fun sell() = SellState(
        currency = CurrencyCode.USD,
        products = listOf(SellProduct("milk", "Milk", Money.of(1250, CurrencyCode.USD), onHand = 12))
    )

    private fun setRoot(
        start: Bootstrap,
        pinIsRight: Boolean = true,
        onSetupSaved: suspend (zw.tuckshopbooks.feature.setup.SetupState) -> Unit = {}
    ) {
        compose.setContent {
            TuckshopRoot(
                bootstrap = { start },
                loadHome = { home() },
                loadSell = { _, _ -> sell() },
                onSetupSaved = onSetupSaved,
                onPinEntered = { pinIsRight }
            )
        }
    }

    @Test
    fun aFreshInstallIsAskedToOpenAShop() {
        setRoot(Bootstrap(hasShop = false))

        compose.onNodeWithText("Open the shop").assertIsDisplayed()
        compose.onNodeWithText("Start selling").assertIsDisplayed()
    }

    @Test
    fun aFailedUpgradeImportDoesNotOfferBlankSetup() {
        setRoot(Bootstrap(hasShop = false, legacyImportBlocked = true))

        compose.onNodeWithText("We couldn't safely import your existing books.").assertIsDisplayed()
        compose.onNodeWithText("Your original books were not changed. Setup is paused to avoid opening a blank shop.").assertIsDisplayed()
        compose.onNodeWithText("Open the shop").assertDoesNotExist()
    }

    @Test
    fun aShopWithNoPinGoesStraightToTheBooks() {
        // 1.1.0 stored a PIN, so this case is a shop whose PIN predates the hash — it is opened
        // rather than locked out, which is the same decision 1.1.0 made.
        setRoot(Bootstrap(hasShop = true, hasPin = false, shopName = "KwaMemory Tuckshop"))

        compose.onNodeWithText("KwaMemory Tuckshop").assertIsDisplayed()
        compose.onNodeWithText("Unlock").assertDoesNotExist()
    }

    @Test
    fun aShopWithAPinWaitsAtTheLock() {
        setRoot(Bootstrap(hasShop = true, hasPin = true, shopName = "KwaMemory Tuckshop"))

        compose.onNodeWithText("Unlock").assertIsDisplayed()
        compose.onNodeWithText("Enter your PIN to open the books").assertIsDisplayed()
    }

    @Test
    fun theRightPinOpensTheShop() {
        setRoot(Bootstrap(hasShop = true, hasPin = true, shopName = "KwaMemory Tuckshop"))

        compose.onNode(hasSetTextAction()).performTextInput("1234")
        compose.onNodeWithText("Unlock").performClick()

        compose.onNodeWithText("Unlock").assertDoesNotExist()
        compose.onNodeWithText("KwaMemory Tuckshop").assertIsDisplayed()
    }

    @Test
    fun aWrongPinKeepsTheLockUpAndSaysWhy() {
        setRoot(Bootstrap(hasShop = true, hasPin = true, shopName = "KwaMemory Tuckshop"), pinIsRight = false)

        compose.onNode(hasSetTextAction()).performTextInput("9999")
        compose.onNodeWithText("Unlock").performClick()

        compose.onNodeWithText("That PIN is not right. Try again.").assertIsDisplayed()
        compose.onNodeWithText("Unlock").assertIsDisplayed()
    }

    @Test
    fun startingWithoutANameAndAPinSavesNothing() {
        var saves = 0
        setRoot(Bootstrap(hasShop = false), onSetupSaved = { saves++ })

        compose.onNodeWithText("Start selling").performClick()

        assertEquals(0, saves)
    }
}
