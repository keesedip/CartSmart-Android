package com.keesedip.cartsmart

import android.app.Application
import com.keesedip.cartsmart.data.local.CartSmartDatabase
import com.keesedip.cartsmart.data.local.SettingsRepository
import com.keesedip.cartsmart.data.notifications.SharedListNotificationHelper
import com.keesedip.cartsmart.data.repository.CartSmartRepository
import com.keesedip.cartsmart.data.sync.FirebaseLiveSyncManager
import kotlinx.coroutines.flow.first

class CartSmartApp : Application() {

    val database: CartSmartDatabase by lazy { CartSmartDatabase.getInstance(this) }
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(this) }
    val notificationHelper: SharedListNotificationHelper by lazy {
        SharedListNotificationHelper(this)
    }
    val liveSyncManager: FirebaseLiveSyncManager by lazy {
        FirebaseLiveSyncManager(
            context = this,
            dao = database.dao(),
            notificationHelper = notificationHelper,
            notificationsEnabledProvider = {
                settingsRepository.settings.first().sharedListNotificationsEnabled
            },
        )
    }
    val repository: CartSmartRepository by lazy {
        CartSmartRepository(database.dao(), liveSyncManager)
    }

    override fun onCreate() {
        super.onCreate()
        notificationHelper.ensureChannel()
        liveSyncManager.startObservingSharedLists()
    }
}
