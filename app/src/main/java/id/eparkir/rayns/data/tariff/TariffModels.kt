package id.eparkir.rayns.data.tariff

import org.json.JSONObject
import kotlin.math.max

enum class TariffVehicleType(val apiValue: String) {
    MOTOR("MOTOR"),
    MOBIL("MOBIL"),
    TRUK_BUS("TRUK_BUS");

    companion object {
        fun fromApi(raw: String?): TariffVehicleType =
            entries.firstOrNull { it.apiValue.equals(raw?.trim(), ignoreCase = true) } ?: MOTOR
    }
}

enum class PricingMode(val apiValue: String) {
    PROGRESSIVE("PROGRESSIVE"),
    FLAT("FLAT");

    companion object {
        fun fromApi(raw: String?): PricingMode =
            if (raw?.trim()?.equals("FLAT", ignoreCase = true) == true) FLAT else PROGRESSIVE
    }
}

enum class RoundingMode(val apiValue: String, val label: String) {
    CEIL("CEIL", "Ceil"),
    BUFFER_5M("BUFFER_5M", "Buffer 5m");

    companion object {
        fun fromApi(raw: String?): RoundingMode =
            if (raw?.trim()?.equals("BUFFER_5M", ignoreCase = true) == true) BUFFER_5M else CEIL
    }
}

data class TariffRule(
    val scopeKey: String = "GLOBAL",
    val vehicleType: TariffVehicleType,
    val gateScope: String = "ALL",
    val isActive: Boolean = true,
    val pricingMode: PricingMode = PricingMode.PROGRESSIVE,
    val gracePeriodMin: Int = 0,
    val roundingMode: RoundingMode = RoundingMode.CEIL,
    val firstBlockMin: Int = 60,
    val firstBlockFee: Long = 0L,
    val nextBlockMin: Int = 60,
    val nextBlockFee: Long = 0L,
    val dailyCap: Long = 0L,
    val overnightEnabled: Boolean = true,
    val lostTicketFee: Long = 0L,
    val version: Int = 1,
    val updatedByName: String = "",
    val updatedAt: String = ""
) {
    fun toJson(includeExpectedVersion: Boolean = true): JSONObject = JSONObject().apply {
        put("scope_key", scopeKey)
        put("vehicle_type", vehicleType.apiValue)
        put("gate_scope", gateScope)
        put("is_active", if (isActive) 1 else 0)
        put("pricing_mode", pricingMode.apiValue)
        put("grace_period_min", max(0, gracePeriodMin))
        put("rounding_mode", roundingMode.apiValue)
        put("first_block_min", max(1, firstBlockMin))
        put("first_block_fee", max(0L, firstBlockFee))
        put("next_block_min", max(1, nextBlockMin))
        put("next_block_fee", max(0L, nextBlockFee))
        put("daily_cap", max(0L, dailyCap))
        put("overnight_enabled", if (overnightEnabled) 1 else 0)
        put("lost_ticket_fee", max(0L, lostTicketFee))
        if (includeExpectedVersion) put("expected_version", version)
    }

    companion object {
        fun fromJson(obj: JSONObject): TariffRule = TariffRule(
            scopeKey = obj.optString("scope_key", "GLOBAL").ifBlank { "GLOBAL" },
            vehicleType = TariffVehicleType.fromApi(obj.optString("vehicle_type", "MOTOR")),
            gateScope = obj.optString("gate_scope", "ALL").ifBlank { "ALL" },
            isActive = obj.optInt("is_active", 1) != 0,
            pricingMode = PricingMode.fromApi(obj.optString("pricing_mode", "PROGRESSIVE")),
            gracePeriodMin = obj.optInt("grace_period_min", 0),
            roundingMode = RoundingMode.fromApi(obj.optString("rounding_mode", "CEIL")),
            firstBlockMin = max(1, obj.optInt("first_block_min", 60)),
            firstBlockFee = max(0L, obj.optLong("first_block_fee", 0L)),
            nextBlockMin = max(1, obj.optInt("next_block_min", 60)),
            nextBlockFee = max(0L, obj.optLong("next_block_fee", 0L)),
            dailyCap = max(0L, obj.optLong("daily_cap", 0L)),
            overnightEnabled = obj.optInt("overnight_enabled", 1) != 0,
            lostTicketFee = max(0L, obj.optLong("lost_ticket_fee", 0L)),
            version = max(1, obj.optInt("version", 1)),
            updatedByName = obj.optString("updated_by_name", ""),
            updatedAt = obj.optString("updated_at", "")
        )
    }
}
