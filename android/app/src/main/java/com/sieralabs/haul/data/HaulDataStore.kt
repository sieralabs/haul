package com.sieralabs.haul.data

import android.content.Context
import androidx.datastore.preferences.preferencesDataStore

internal val Context.haulDataStore by preferencesDataStore("haul-settings")
