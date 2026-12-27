package zw.tuckshopbooks.data.repository

import android.content.Context
import zw.tuckshopbooks.data.local.TuckshopDatabase
import zw.tuckshopbooks.data.prefs.AppPreferences

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val database: TuckshopDatabase = TuckshopDatabase.getInstance(appContext)
    val preferences: AppPreferences = AppPreferences(appContext)
    val repository: TuckshopRepository = TuckshopRepository(database, preferences)
}
