package com.personalrecap.app.service.battery

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

private val Context.batteryState: DataStore<Preferences> by preferencesDataStore(name = "battery_state")

@Singleton
class DataStoreChargingStateStore @Inject constructor(
    @ApplicationContext private val context: Context,
) : ChargingStateStore {
    private val charging = booleanPreferencesKey("charging")
    private val since = longPreferencesKey("since_ms")

    override suspend fun get(): ChargingState {
        val p = context.batteryState.data.first()
        return ChargingState(p[charging], p[since])
    }

    override suspend fun set(state: ChargingState) {
        context.batteryState.edit { p ->
            if (state.charging == null) p.remove(charging) else p[charging] = state.charging
            if (state.sinceMs == null) p.remove(since) else p[since] = state.sinceMs
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
object BatteryModule {
    @Provides @Singleton
    fun provideStore(impl: DataStoreChargingStateStore): ChargingStateStore = impl
}
