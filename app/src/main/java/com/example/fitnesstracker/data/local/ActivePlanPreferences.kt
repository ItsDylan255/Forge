package com.example.fitnesstracker.data.local

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Aktiver Trainingsplan im Gym-Tab (null = keiner). Seine Tage stehen offen oben,
 * alle anderen Pläne sind darunter zugeklappt.
 */
object ActivePlanPreferences {

    private const val PREFS = "active_plan_prefs"
    private const val KEY_ACTIVE_PLAN = "active_plan_id"

    private val activePlanId = MutableStateFlow<Long?>(null)
    @Volatile private var loaded = false

    fun flow(context: Context): StateFlow<Long?> {
        ensureLoaded(context)
        return activePlanId.asStateFlow()
    }

    fun set(context: Context, planId: Long?) {
        prefs(context).edit().apply {
            if (planId == null) remove(KEY_ACTIVE_PLAN) else putLong(KEY_ACTIVE_PLAN, planId)
        }.apply()
        loaded = true
        activePlanId.value = planId
    }

    private fun ensureLoaded(context: Context) {
        if (loaded) return
        val p = prefs(context)
        activePlanId.value = if (p.contains(KEY_ACTIVE_PLAN)) p.getLong(KEY_ACTIVE_PLAN, 0L) else null
        loaded = true
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
