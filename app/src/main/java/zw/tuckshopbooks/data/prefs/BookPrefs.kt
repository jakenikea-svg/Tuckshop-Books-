package zw.tuckshopbooks.data.prefs

import android.content.Context

/**
 * The handful of facts 2.0 has to remember between launches: where the books are, and the PIN
 * hash that guards them.
 *
 * An interface, because the startup logic is tested with a fake and because these are the only
 * writes in the app that are not in the database — worth keeping in one narrow place.
 */
interface BookPrefs {
    fun pinHash(): String?
    fun activeShopId(): String?
    fun savePinHash(hash: String)
    fun saveActiveShopId(shopId: String)
}

/** SharedPreferences rather than DataStore: four scalars, read once at launch. */
class AndroidBookPrefs(context: Context) : BookPrefs {

    private val store = context.applicationContext
        .getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    override fun pinHash(): String? = store.getString(KEY_PIN_HASH, null)

    override fun activeShopId(): String? = store.getString(KEY_ACTIVE_SHOP, null)

    override fun savePinHash(hash: String) {
        store.edit().putString(KEY_PIN_HASH, hash).apply()
    }

    override fun saveActiveShopId(shopId: String) {
        store.edit().putString(KEY_ACTIVE_SHOP, shopId).apply()
    }

    private companion object {
        const val FILE_NAME = "tuckshop_books_2"
        const val KEY_PIN_HASH = "pin_hash"
        const val KEY_ACTIVE_SHOP = "active_shop_id"
    }
}
