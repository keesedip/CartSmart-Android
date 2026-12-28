package com.keesedip.cartsmart

import android.app.Application
import com.keesedip.cartsmart.data.local.CartSmartDatabase
import com.keesedip.cartsmart.data.local.SettingsRepository
import com.keesedip.cartsmart.data.repository.CartSmartRepository

class CartSmartApp : Application() {

    val database: CartSmartDatabase by lazy { CartSmartDatabase.getInstance(this) }
    val repository: CartSmartRepository by lazy { CartSmartRepository(database.dao()) }
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(this) }
}
