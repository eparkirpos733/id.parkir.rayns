package id.eparkir.rayns.data.payment

import android.content.Context
import id.eparkir.rayns.auth.WorkerApiConfig
import id.eparkir.rayns.data.auth.AuthSessionStore

class PaymentSettingsRepository(
    context: Context,
    private val sessionStore: AuthSessionStore = AuthSessionStore(context.applicationContext),
    private val cacheStore: PaymentCacheStore = PaymentCacheStore(context.applicationContext),
    private val apiClient: PaymentApiClient = PaymentApiClient(
        baseUrl = WorkerApiConfig.BASE_URL,
        sessionStore = sessionStore
    )
) {
    fun activeUserId(): String {
        val user = sessionStore.getUser() ?: return ""
        return user.uid.trim().ifBlank {
            user.id.takeIf { it > 0L }?.toString().orEmpty()
        }
    }

    fun loadCachedForActiveUser(): PaymentMethodConfig {
        val uid = activeUserId()
        return if (uid.isBlank()) PaymentMethodConfig.empty("") else cacheStore.load(uid)
    }

    suspend fun syncActiveUser(): PaymentSyncResult {
        val uid = activeUserId()
        if (uid.isBlank()) return PaymentSyncResult.Error("Sesi user tidak ditemukan")
        return when (val res = apiClient.fetch(uid)) {
            is PaymentSyncResult.Success -> {
                cacheStore.save(res.config)
                res
            }
            is PaymentSyncResult.Conflict -> {
                cacheStore.save(res.current)
                res
            }
            is PaymentSyncResult.Error -> res
        }
    }
}
