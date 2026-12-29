package id.eparkir.rayns.data.tariff

import kotlin.math.max
import kotlin.math.min

data class TariffCalcResult(
    val valid: Boolean,
    val totalFee: Long,
    val blockCount: Int,
    val durationMinutes: Long,
    val durationLabel: String,
    val errorMessage: String? = null
)

object TariffCalculator {

    fun calculate(
        rule: TariffRule?,
        entryMillis: Long,
        exitMillis: Long,
        lostTicket: Boolean
    ): TariffCalcResult {
        if (exitMillis < entryMillis) {
            return TariffCalcResult(
                valid = false,
                totalFee = 0L,
                blockCount = 0,
                durationMinutes = 0L,
                durationLabel = "0m",
                errorMessage = "Jam keluar harus lebih besar atau sama dengan jam masuk"
            )
        }

        val durationMin = max(0L, (exitMillis - entryMillis) / 60_000L)
        val label = formatDuration(durationMin)

        if (rule == null || !rule.isActive) {
            val fallback = if (lostTicket) max(0L, rule?.lostTicketFee ?: 0L) else 0L
            return TariffCalcResult(
                valid = true,
                totalFee = fallback,
                blockCount = 0,
                durationMinutes = durationMin,
                durationLabel = label
            )
        }

        var fee = if (rule.pricingMode == PricingMode.FLAT) {
            max(0L, rule.firstBlockFee)
        } else {
            calculateProgressive(rule, durationMin)
        }

        if (lostTicket) {
            fee += max(0L, rule.lostTicketFee)
        }

        val blocks = computeBlocks(rule, durationMin)
        return TariffCalcResult(
            valid = true,
            totalFee = max(0L, fee),
            blockCount = blocks,
            durationMinutes = durationMin,
            durationLabel = label
        )
    }

    private fun calculateProgressive(rule: TariffRule, durationMin: Long): Long {
        if (durationMin <= max(0, rule.gracePeriodMin)) return 0L

        val firstMin = max(1, rule.firstBlockMin).toLong()
        val nextMin = max(1, rule.nextBlockMin).toLong()
        val bufferMin = if (rule.roundingMode == RoundingMode.BUFFER_5M) 5L else 0L

        val dayMin = 24L * 60L
        if (rule.overnightEnabled && rule.dailyCap > 0L && durationMin > dayMin) {
            val fullDays = durationMin / dayMin
            val remMin = durationMin % dayMin
            val remFee = if (remMin == 0L) {
                0L
            } else {
                min(rule.dailyCap, computeBlockFee(rule, remMin, firstMin, nextMin, bufferMin))
            }
            return (fullDays * rule.dailyCap) + remFee
        }

        val rawFee = computeBlockFee(rule, durationMin, firstMin, nextMin, bufferMin)
        return if (rule.dailyCap > 0L) min(rule.dailyCap, rawFee) else rawFee
    }

    private fun computeBlockFee(
        rule: TariffRule,
        durationMin: Long,
        firstMin: Long,
        nextMin: Long,
        bufferMin: Long
    ): Long {
        if (durationMin <= firstMin) return max(0L, rule.firstBlockFee)
        val extraMin = durationMin - firstMin
        val adjustedExtra = max(0L, extraMin - bufferMin)
        val extraBlocks = if (adjustedExtra == 0L) 0L else (adjustedExtra + nextMin - 1L) / nextMin
        return max(0L, rule.firstBlockFee) + (extraBlocks * max(0L, rule.nextBlockFee))
    }

    private fun computeBlocks(rule: TariffRule, durationMin: Long): Int {
        if (rule.pricingMode == PricingMode.FLAT) return 1
        if (durationMin <= max(0, rule.gracePeriodMin)) return 0
        val firstMin = max(1, rule.firstBlockMin).toLong()
        val nextMin = max(1, rule.nextBlockMin).toLong()
        val bufferMin = if (rule.roundingMode == RoundingMode.BUFFER_5M) 5L else 0L
        if (durationMin <= firstMin) return 1
        val adjustedExtra = max(0L, (durationMin - firstMin) - bufferMin)
        val extraBlocks = if (adjustedExtra == 0L) 0L else (adjustedExtra + nextMin - 1L) / nextMin
        return (1L + extraBlocks).toInt()
    }

    private fun formatDuration(totalMin: Long): String {
        val h = totalMin / 60L
        val m = totalMin % 60L
        return when {
            h > 0L && m > 0L -> "${h} Jam ${m} Menit"
            h > 0L -> "${h} Jam"
            else -> "${m} Menit"
        }
    }
}
