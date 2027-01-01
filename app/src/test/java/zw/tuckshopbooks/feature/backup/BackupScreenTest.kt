package zw.tuckshopbooks.feature.backup

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Two buttons and one promise: the books can leave the phone and come back. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class BackupScreenTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun aShopThatHasNeverBackedUpIsToldSo() {
        compose.setContent { BackupScreen(state = BackupState(), actions = BackupActions()) }

        compose.onNodeWithText("Never backed up").assertIsDisplayed()
    }

    @Test
    fun theLastBackupIsShown() {
        compose.setContent {
            BackupScreen(state = BackupState(lastExportText = "Saved this morning"), actions = BackupActions())
        }

        compose.onNodeWithText("Saved this morning").assertIsDisplayed()
    }

    @Test
    fun savingACopyIsHandedToTheCaller() {
        var exports = 0
        compose.setContent { BackupScreen(state = BackupState(), actions = BackupActions(onExport = { exports++ })) }

        compose.onNodeWithText("Save a copy").performClick()

        assertEquals(1, exports)
    }

    @Test
    fun bringingBooksBackIsHandedToTheCaller() {
        var restores = 0
        compose.setContent { BackupScreen(state = BackupState(), actions = BackupActions(onRestore = { restores++ })) }

        compose.onNodeWithText("Bring books back").performClick()

        assertEquals(1, restores)
    }
}
