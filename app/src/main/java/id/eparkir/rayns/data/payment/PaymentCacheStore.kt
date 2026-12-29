package id.eparkir.rayns.data.payment

import android.content.Context
import org.json.JSONObject

class PaymentCacheStore(context: Context) {
    private val prefs = context.getSharedPreferences("eparkir_payment_cache", Context.MODE_PRIVATE)

    private fun keyForUser(userId: String): String = "cfg_USER_${userId.trim()}"

    fun load(userId: String): PaymentMethodConfig {
        val raw = prefs.getString(keyForUser(userId), null) ?: return PaymentMethodConfig.empty(userId)
        return runCatching { PaymentMethodConfig.fromJson(JSONObject(raw), userId) }
            .getOrElse { PaymentMethodConfig.empty(userId) }
    }

    fun save(config: PaymentMethodConfig) {
        prefs.edit().putString(keyForUser(config.userId), config.toJson().toString()).apply()
    }
}
