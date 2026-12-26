package com.example.data.repository

import android.content.Context
import com.example.data.local.TuckshopDatabase
import com.example.data.prefs.AppPreferences

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val database: TuckshopDatabase = TuckshopDatabase.getInstance(appContext)
    val preferences: AppPreferences = AppPreferences(appContext)
    val repository: TuckshopRepository = TuckshopRepository(database, preferences)
}
