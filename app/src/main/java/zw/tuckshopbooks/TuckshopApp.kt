package zw.tuckshopbooks

import android.app.Application
import zw.tuckshopbooks.data.repository.AppContainer

class TuckshopApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
