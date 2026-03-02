package com.friction.app

import android.content.Context
import android.content.SharedPreferences
import java.time.LocalDate

class FrictionPrefs(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("friction_prefs", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_UNLOCK_COUNT = "unlock_count"
        private const val KEY_LAST_DATE = "last_date"
        private const val KEY_SERVICE_ENABLED = "service_enabled"

        const val BASE_WAIT_SECONDS = 5
        const val INCREMENT_SECONDS = 2
    }

    /** Number of unlocks recorded today. */
    var unlockCount: Int
        get() {
            resetIfNewDay()
            return prefs.getInt(KEY_UNLOCK_COUNT, 0)
        }
        private set(value) {
            prefs.edit().putInt(KEY_UNLOCK_COUNT, value).apply()
        }

    var serviceEnabled: Boolean
        get() = prefs.getBoolean(KEY_SERVICE_ENABLED, false)
        set(value) {
            prefs.edit().putBoolean(KEY_SERVICE_ENABLED, value).apply()
        }

    /** Calculate wait time in seconds for the current unlock. */
    fun currentWaitSeconds(): Int {
        resetIfNewDay()
        val count = prefs.getInt(KEY_UNLOCK_COUNT, 0)
        return BASE_WAIT_SECONDS + (count * INCREMENT_SECONDS)
    }

    /** Record an unlock and return the new count. */
    fun recordUnlock(): Int {
        resetIfNewDay()
        val newCount = prefs.getInt(KEY_UNLOCK_COUNT, 0) + 1
        unlockCount = newCount
        return newCount
    }

    /** Reset unlock count if it's a new day. */
    private fun resetIfNewDay() {
        val today = LocalDate.now().toString()
        val lastDate = prefs.getString(KEY_LAST_DATE, null)
        if (lastDate != today) {
            prefs.edit()
                .putInt(KEY_UNLOCK_COUNT, 0)
                .putString(KEY_LAST_DATE, today)
                .apply()
        }
    }
}
