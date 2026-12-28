package zw.tuckshopbooks.feature.setup

import zw.tuckshopbooks.money.CurrencyCode

/**
 * First run: the three things the app cannot ask for later without getting in the way —
 * who the owner is, what the shop is called, and the four-digit PIN that locks the books.
 *
 * Validation lives here, not in the screen, so "you can save" is one tested rule rather than
 * a condition spread across a button and two text fields.
 */
data class SetupState(
    val ownerName: String = "",
    val shopName: String = "",
    val phone: String = "",
    val defaultCurrency: CurrencyCode = CurrencyCode.USD,
    val pin: String = "",
    val confirmPin: String = "",
    val isSaving: Boolean = false,
    val error: String? = null
) {
    val pinsMatch: Boolean get() = pin.isNotEmpty() && pin == confirmPin
    val pinIsComplete: Boolean get() = pin.length == PIN_LENGTH

    /** The single rule the Save button obeys. */
    val canSave: Boolean
        get() = ownerName.isNotBlank() &&
            shopName.isNotBlank() &&
            pinIsComplete &&
            pinsMatch &&
            !isSaving

    companion object {
        const val PIN_LENGTH = 4
    }
}

data class SetupActions(
    val onOwnerNameChange: (String) -> Unit = {},
    val onShopNameChange: (String) -> Unit = {},
    val onPhoneChange: (String) -> Unit = {},
    val onCurrencyChange: (CurrencyCode) -> Unit = {},
    val onPinChange: (String) -> Unit = {},
    val onConfirmPinChange: (String) -> Unit = {},
    val onSave: () -> Unit = {}
)
