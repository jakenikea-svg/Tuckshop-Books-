package zw.tuckshopbooks.feature.backup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import zw.tuckshopbooks.designsystem.TuckshopSpace
import zw.tuckshopbooks.designsystem.components.AwningHeader
import zw.tuckshopbooks.designsystem.components.PrimaryButton
import zw.tuckshopbooks.designsystem.components.SecondaryButton
import zw.tuckshopbooks.designsystem.components.SectionCard

data class BackupState(
    val lastExportText: String? = null,
    val isWorking: Boolean = false,
    val error: String? = null,
    val notice: String? = null
) {
    val hasExported: Boolean get() = lastExportText != null
}

data class BackupActions(
    val onExport: () -> Unit = {},
    val onRestore: () -> Unit = {}
)

/**
 * Two buttons and one promise: the books can leave the phone, and can come back.
 *
 * Restoring always writes a safety copy first — that happens in `BackupRepository`, not here —
 * so this screen can say "your current books are kept" without lying.
 */
@Composable
fun BackupScreen(
    state: BackupState,
    actions: BackupActions,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        AwningHeader(
            title = "Backup",
            subtitle = state.lastExportText ?: "Never backed up"
        )

        Column(
            modifier = Modifier.fillMaxSize().padding(TuckshopSpace.md),
            verticalArrangement = Arrangement.spacedBy(TuckshopSpace.md)
        ) {
            SectionCard(title = "Keep a copy", subtitle = "A file you can email to yourself.") {
                Column(verticalArrangement = Arrangement.spacedBy(TuckshopSpace.sm)) {
                    Text(
                        text = "Save the whole shop as one file. If the phone is lost or broken, " +
                            "this file is what brings the books back.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            PrimaryButton(
                label = "Save a copy",
                onClick = actions.onExport,
                enabled = !state.isWorking
            )
            SecondaryButton(
                label = "Bring books back",
                onClick = actions.onRestore,
                enabled = !state.isWorking
            )

            state.notice?.let { notice ->
                Text(text = notice, style = MaterialTheme.typography.bodyMedium)
            }
            state.error?.let { error ->
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Text(
                text = "Bringing books back keeps a copy of what is on the phone now, so a " +
                    "restore can be undone by restoring again.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
