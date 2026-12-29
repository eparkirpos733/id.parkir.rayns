package id.eparkir.rayns.data.payment

import org.json.JSONObject

enum class PaymentMethodType(val wireValue: String) {
    CASH("CASH"),
    QRIS("QRIS"),
    E_MONEY("E_MONEY");

    companion object {
        fun fromWire(raw: String?): PaymentMethodType =
            entries.firstOrNull { it.wireValue.equals(raw?.trim(), ignoreCase = true) } ?: CASH
    }
}

enum class QrisMode(val wireValue: String) {
    STATIC("STATIC"),
    DYNAMIC("DYNAMIC");

    companion object {
        fun fromWire(raw: String?): QrisMode =
            entries.firstOrNull { it.wireValue.equals(raw?.trim(), ignoreCase = true) } ?: STATIC
    }
}

data class PaymentMethodConfig(
    val userId: String,
    val scopeKey: String,
    val defaultMethod: PaymentMethodType = PaymentMethodType.CASH,
    val cashEnabled: Boolean = true,
    val cashAutoChange: Boolean = true,
    val cashQuickAmounts: String = "",
    val qrisEnabled: Boolean = false,
    val qrisMode: QrisMode = QrisMode.STATIC,
    val qrisMerchantName: String = "",
    val qrisNmid: String = "",
    val qrisPayload: String = "",
    val qrisImageUrl: String = "",
    val qrisImageFileId: String = "",
    val qrisDynamicRef: String = "",
    val emoneyEnabled: Boolean = false,
    val emoneyProviders: String = "",
    val emoneyRequireRef: Boolean = true,
    val emoneyReceiptNote: String = "",
    val version: Int = 0,
    val updatedByName: String = "",
    val updatedAt: String = ""
) {
    fun isMethodEnabled(type: PaymentMethodType): Boolean = when (type) {
        PaymentMethodType.CASH -> cashEnabled
        PaymentMethodType.QRIS -> qrisEnabled
        PaymentMethodType.E_MONEY -> emoneyEnabled
    }

    fun firstEnabledMethod(): PaymentMethodType = when {
        cashEnabled -> PaymentMethodType.CASH
        qrisEnabled -> PaymentMethodType.QRIS
        emoneyEnabled -> PaymentMethodType.E_MONEY
        else -> PaymentMethodType.CASH
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("user_id", userId.toLongOrNull() ?: userId)
        put("scope_key", scopeKey)
        put("default_method", defaultMethod.wireValue)
        put("cash_enabled", if (cashEnabled) 1 else 0)
        put("cash_auto_change", if (cashAutoChange) 1 else 0)
        put("cash_quick_amounts", cashQuickAmounts)
        put("qris_enabled", if (qrisEnabled) 1 else 0)
        put("qris_mode", qrisMode.wireValue)
        put("qris_merchant_name", qrisMerchantName)
        put("qris_nmid", qrisNmid)
        put("qris_payload", qrisPayload)
        put("qris_image_url", qrisImageUrl)
        put("qris_image_file_id", qrisImageFileId)
        put("qris_dynamic_ref", qrisDynamicRef)
        put("emoney_enabled", if (emoneyEnabled) 1 else 0)
        put("emoney_providers", emoneyProviders)
        put("emoney_require_ref", if (emoneyRequireRef) 1 else 0)
        put("emoney_receipt_note", emoneyReceiptNote)
        put("version", version)
        put("updated_by_name", updatedByName)
        put("updated_at", updatedAt)
    }

    companion object {
        fun empty(userId: String): PaymentMethodConfig = PaymentMethodConfig(
            userId = userId,
            scopeKey = "USER_$userId"
        )

        fun fromJson(obj: JSONObject, fallbackUserId: String): PaymentMethodConfig {
            val uid = obj.opt("user_id")?.toString()?.takeIf { it.isNotBlank() && it != "null" } ?: fallbackUserId
            val scope = obj.optString("scope_key", "").ifBlank { "USER_$uid" }
            return PaymentMethodConfig(
                userId = uid,
                scopeKey = scope,
                defaultMethod = PaymentMethodType.fromWire(obj.optString("default_method", "CASH")),
                cashEnabled = obj.optInt("cash_enabled", 1) == 1 || obj.optBoolean("cash_enabled", false),
                cashAutoChange = obj.optInt("cash_auto_change", 1) == 1 || obj.optBoolean("cash_auto_change", false),
                cashQuickAmounts = obj.optString("cash_quick_amounts", ""),
                qrisEnabled = obj.optInt("qris_enabled", 0) == 1 || obj.optBoolean("qris_enabled", false),
                qrisMode = QrisMode.fromWire(obj.optString("qris_mode", "STATIC")),
                qrisMerchantName = obj.optString("qris_merchant_name", ""),
                qrisNmid = obj.optString("qris_nmid", ""),
                qrisPayload = obj.optString("qris_payload", ""),
                qrisImageUrl = obj.optString("qris_image_url", ""),
                qrisImageFileId = obj.optString("qris_image_file_id", ""),
                qrisDynamicRef = obj.optString("qris_dynamic_ref", ""),
                emoneyEnabled = obj.optInt("emoney_enabled", 0) == 1 || obj.optBoolean("emoney_enabled", false),
                emoneyProviders = obj.optString("emoney_providers", ""),
                emoneyRequireRef = obj.optInt("emoney_require_ref", 1) == 1 || obj.optBoolean("emoney_require_ref", false),
                emoneyReceiptNote = obj.optString("emoney_receipt_note", ""),
                version = obj.optInt("version", 0),
                updatedByName = obj.optString("updated_by_name", ""),
                updatedAt = obj.optString("updated_at", "")
            )
        }
    }
}
