package com.example.fitnesstracker.data.local

import android.content.Context
import com.example.fitnesstracker.domain.phases.PhaseBlock
import com.example.fitnesstracker.domain.phases.PhasePlan
import com.example.fitnesstracker.domain.phases.PhaseRateUnit
import com.example.fitnesstracker.domain.phases.PhaseType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/** Jahresplan mit Phasen (Cut, Maintenance, Bulk). Als JSON in den SharedPreferences gespeichert. */
object PhasePreferences {

    const val MIN_KCAL = 50
    const val MAX_KCAL = 2000
    const val MIN_PERCENT = 0.05
    const val MAX_PERCENT = 2.0

    private const val PREFS = "phase_prefs"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_BLOCKS = "blocks"

    private val plan = MutableStateFlow(PhasePlan())
    @Volatile private var loaded = false

    fun planFlow(context: Context): StateFlow<PhasePlan> {
        ensureLoaded(context)
        return plan.asStateFlow()
    }

    fun getPlan(context: Context): PhasePlan {
        ensureLoaded(context)
        return plan.value
    }

    fun setPlan(context: Context, value: PhasePlan) {
        val clean = value.copy(blocks = value.blocks.map { it.cleaned() })
        val array = JSONArray()
        clean.blocks.forEach { b ->
            array.put(
                JSONObject()
                    .put("type", b.type.name)
                    .put("start", b.startMonth)
                    .put("end", b.endMonth)
                    .put("unit", b.unit.name)
                    .put("kcal", b.kcalPerDay)
                    .put("percent", b.percentPerWeek)
            )
        }
        prefs(context).edit()
            .putBoolean(KEY_ENABLED, clean.enabled)
            .putString(KEY_BLOCKS, array.toString())
            .apply()
        loaded = true
        plan.value = clean
    }

    private fun PhaseBlock.cleaned() = copy(
        startMonth = startMonth.coerceIn(1, 12),
        endMonth = endMonth.coerceIn(1, 12),
        kcalPerDay = kcalPerDay.coerceIn(MIN_KCAL, MAX_KCAL),
        percentPerWeek = percentPerWeek.coerceIn(MIN_PERCENT, MAX_PERCENT)
    )

    private fun ensureLoaded(context: Context) {
        if (loaded) return
        val p = prefs(context)
        val blocks = runCatching {
            val array = JSONArray(p.getString(KEY_BLOCKS, "[]"))
            (0 until array.length()).mapNotNull { i ->
                val o = array.getJSONObject(i)
                val type = PhaseType.entries.firstOrNull { it.name == o.optString("type") } ?: return@mapNotNull null
                PhaseBlock(
                    type = type,
                    startMonth = o.optInt("start", 1),
                    endMonth = o.optInt("end", 1),
                    unit = PhaseRateUnit.entries.firstOrNull { it.name == o.optString("unit") }
                        ?: PhaseRateUnit.PERCENT_PER_WEEK,
                    kcalPerDay = o.optInt("kcal", 500),
                    percentPerWeek = o.optDouble("percent", 0.5)
                ).cleaned()
            }
        }.getOrDefault(emptyList())
        plan.value = PhasePlan(enabled = p.getBoolean(KEY_ENABLED, false), blocks = blocks)
        loaded = true
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
