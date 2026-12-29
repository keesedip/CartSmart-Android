package com.keesedip.cartsmart

import android.app.Application
import com.keesedip.cartsmart.data.local.CartSmartDatabase
import com.keesedip.cartsmart.data.local.SettingsRepository
import com.keesedip.cartsmart.data.repository.CartSmartRepository
import com.keesedip.cartsmart.data.sync.FirebaseLiveSyncManager

class CartSmartApp : Application() {

    val database: CartSmartDatabase by lazy { CartSmartDatabase.getInstance(this) }
    val liveSyncManager: FirebaseLiveSyncManager by lazy {
        FirebaseLiveSyncManager(this, database.dao())
    }
    val repository: CartSmartRepository by lazy {
        CartSmartRepository(database.dao(), liveSyncManager)
    }
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(this) }

    override fun onCreate() {
        super.onCreate()
        liveSyncManager.startObservingSharedLists()
    }
}
