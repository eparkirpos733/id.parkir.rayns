package id.eparkir.rayns.ui.template

import java.security.SecureRandom

object TicketCodeGenerator {

    enum class Mode(val label: String) {
        ALPHANUMERIC("Mix Huruf & Angka"),
        NUMERIC("Angka Saja"),
        ALPHA("Huruf Saja")
    }

    private const val MAX_LENGTH = 12
    private const val DIGITS = "0123456789"
    private const val LETTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
    private const val MIXED = LETTERS + DIGITS
    private val random = SecureRandom()

    fun generate(prefixRaw: String, mode: Mode): String {
        val cleanPrefix = prefixRaw
            .uppercase()
            .replace(Regex("[^A-Z0-9]"), "")
            .take(6)

        val remaining = (MAX_LENGTH - cleanPrefix.length).coerceAtLeast(1)
        val pool = when (mode) {
            Mode.NUMERIC -> DIGITS
            Mode.ALPHA -> LETTERS
            Mode.ALPHANUMERIC -> MIXED
        }

        val body = buildString(remaining) {
            repeat(remaining) {
                append(pool[random.nextInt(pool.length)])
            }
        }
        return (cleanPrefix + body).take(MAX_LENGTH)
    }

    fun sanitizeManual(raw: String, prefixRaw: String = ""): String {
        val cleaned = raw.uppercase().replace(Regex("[^A-Z0-9]"), "").take(MAX_LENGTH)
        if (cleaned.isNotEmpty()) return cleaned
        return generate(prefixRaw, Mode.ALPHANUMERIC)
    }
}
