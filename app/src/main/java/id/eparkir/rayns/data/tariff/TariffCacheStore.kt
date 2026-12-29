package id.eparkir.rayns.data.tariff

import android.content.Context
import org.json.JSONArray

class TariffCacheStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveAll(scopeKey: String = DEFAULT_SCOPE, rules: List<TariffRule>) {
        val normalizedScope = normalizeScope(scopeKey)
        val arr = JSONArray()
        rules.forEach { arr.put(it.toJson(includeExpectedVersion = true)) }
        prefs.edit()
            .putString(keyRules(normalizedScope), arr.toString())
            .putLong(keySyncedAt(normalizedScope), System.currentTimeMillis())
            .apply()
    }

    fun upsertRule(scopeKey: String = DEFAULT_SCOPE, rule: TariffRule) {
        val normalizedScope = normalizeScope(scopeKey)
        val current = loadAll(normalizedScope).toMutableMap()
        current[rule.vehicleType] = rule
        saveAll(normalizedScope, current.values.toList())
    }

    fun loadAll(scopeKey: String = DEFAULT_SCOPE): Map<TariffVehicleType, TariffRule> {
        val raw = prefs.getString(keyRules(normalizeScope(scopeKey)), null) ?: return emptyMap()
        return runCatching {
            val arr = JSONArray(raw)
            buildMap {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val rule = TariffRule.fromJson(obj)
                    put(rule.vehicleType, rule)
                }
            }
        }.getOrDefault(emptyMap())
    }

    fun loadRule(
        vehicleType: TariffVehicleType,
        scopeKey: String = DEFAULT_SCOPE
    ): TariffRule? = loadAll(scopeKey)[vehicleType]

    fun getLastSyncedAtMillis(scopeKey: String = DEFAULT_SCOPE): Long =
        prefs.getLong(keySyncedAt(normalizeScope(scopeKey)), 0L)

    fun maxVersion(scopeKey: String = DEFAULT_SCOPE): Int =
        loadAll(scopeKey).values.maxOfOrNull { it.version } ?: 0

    fun clear(scopeKey: String = DEFAULT_SCOPE) {
        val normalizedScope = normalizeScope(scopeKey)
        prefs.edit()
            .remove(keyRules(normalizedScope))
            .remove(keySyncedAt(normalizedScope))
            .apply()
    }

    private fun normalizeScope(raw: String): String =
        raw.trim().uppercase().ifBlank { DEFAULT_SCOPE }

    private fun keyRules(scope: String): String = "rules_$scope"
    private fun keySyncedAt(scope: String): String = "synced_at_$scope"

    companion object {
        private const val PREFS_NAME = "eparkir_tariff_cache"
        private const val DEFAULT_SCOPE = "GLOBAL"
    }
}
