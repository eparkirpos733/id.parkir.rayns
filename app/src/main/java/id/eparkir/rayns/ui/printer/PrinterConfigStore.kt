package id.eparkir.rayns.ui.printer

import android.content.Context
import android.content.SharedPreferences

data class OperatorIdentity(
    val uid: String? = null,
    val email: String? = null,
    val username: String? = null,
    val fullName: String? = null
) {
    fun displayName(): String {
        val cleanFull = fullName?.trim().orEmpty()
        if (cleanFull.isNotEmpty()) return cleanFull
        val cleanUser = username?.trim().orEmpty()
        if (cleanUser.isNotEmpty()) return cleanUser
        val mailPrefix = email?.trim()?.lowercase()?.substringBefore("@").orEmpty()
        return mailPrefix.ifEmpty { "Operator" }
    }
}

data class PrinterConfig(
    val userKey: String,
    val operatorDisplayName: String = "Operator",
    val posLabel: String = "",
    val mode: PrinterConnectionMode = PrinterConnectionMode.BLUETOOTH,
    val deviceName: String = "",
    val targetAddress: String = "",
    val lanPort: Int = 9100,
    val paperWidthMm: Int = 80,
    val autoCut: Boolean = true,
    val testPrintMode: TestPrintMode = TestPrintMode.LENGKAP,
    val lastTestAt: Long = 0L,
    val lastTestResult: String = ""
) {
    fun hasTargetConfigured(): Boolean = when (mode) {
        PrinterConnectionMode.LAN -> targetAddress.isNotBlank() && lanPort in 1..65535
        PrinterConnectionMode.BLUETOOTH -> targetAddress.isNotBlank()
        PrinterConnectionMode.USB -> targetAddress.isNotBlank() || deviceName.isNotBlank()
    }
}

class PrinterConfigStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun normalizeUserKey(uid: String?, email: String? = null): String {
        val cleanUid = uid?.trim().orEmpty()
        if (cleanUid.isNotEmpty()) {
            return cleanUid.replace(Regex("[^A-Za-z0-9._@-]"), "_")
        }
        val cleanEmail = email?.trim()?.lowercase().orEmpty()
        if (cleanEmail.isNotEmpty()) {
            return cleanEmail.replace(Regex("[^A-Za-z0-9._@-]"), "_")
        }
        return "default_operator"
    }

    fun load(
        identity: OperatorIdentity,
        defaultPosLabel: String = ""
    ): PrinterConfig {
        val key = normalizeUserKey(identity.uid, identity.email)
        val p = "$key."
        val savedName = prefs.getString("${p}operator_name", "").orEmpty().trim()
        val resolvedName = identity.displayName().takeIf { it != "Operator" }
            ?: savedName.ifEmpty { "Operator" }

        val modeCode = prefs.getInt("${p}mode_code", PrinterConnectionMode.BLUETOOTH.code)
        val testModeCode = prefs.getInt("${p}test_mode_code", TestPrintMode.LENGKAP.code)
        val paperWidth = prefs.getInt("${p}paper_width_mm", 80).let {
            if (it == 58 || it == 80) it else 80
        }
        val port = prefs.getInt("${p}lan_port", 9100).let {
            if (it in 1..65535) it else 9100
        }

        return PrinterConfig(
            userKey = key,
            operatorDisplayName = resolvedName,
            posLabel = prefs.getString("${p}pos_label", defaultPosLabel).orEmpty(),
            mode = PrinterConnectionMode.fromCode(modeCode),
            deviceName = prefs.getString("${p}device_name", "").orEmpty(),
            targetAddress = prefs.getString("${p}target_address", "").orEmpty(),
            lanPort = port,
            paperWidthMm = paperWidth,
            autoCut = prefs.getBoolean("${p}auto_cut", true),
            testPrintMode = TestPrintMode.fromCode(testModeCode),
            lastTestAt = prefs.getLong("${p}last_test_at", 0L),
            lastTestResult = prefs.getString("${p}last_test_result", "").orEmpty()
        )
    }

    fun save(config: PrinterConfig) {
        val key = normalizeUserKey(config.userKey)
        val p = "$key."
        val normalizedPort = if (config.lanPort in 1..65535) config.lanPort else 9100
        val normalizedPaper = if (config.paperWidthMm == 58 || config.paperWidthMm == 80) config.paperWidthMm else 80

        prefs.edit()
            .putString("${p}operator_name", config.operatorDisplayName.trim().ifBlank { "Operator" })
            .putString("${p}pos_label", config.posLabel.trim())
            .putInt("${p}mode_code", config.mode.code)
            .putString("${p}device_name", config.deviceName.trim())
            .putString("${p}target_address", config.targetAddress.trim())
            .putInt("${p}lan_port", normalizedPort)
            .putInt("${p}paper_width_mm", normalizedPaper)
            .putBoolean("${p}auto_cut", config.autoCut)
            .putInt("${p}test_mode_code", config.testPrintMode.code)
            .putLong("${p}last_test_at", config.lastTestAt)
            .putString("${p}last_test_result", config.lastTestResult)
            .apply()
    }

    fun recordTestResult(identity: OperatorIdentity, timestampMs: Long, summary: String) {
        val current = load(identity)
        save(
            current.copy(
                lastTestAt = timestampMs,
                lastTestResult = summary.trim()
            )
        )
    }

    fun clear(identity: OperatorIdentity) {
        val key = normalizeUserKey(identity.uid, identity.email)
        val prefix = "$key."
        val editor = prefs.edit()
        prefs.all.keys
            .filter { it.startsWith(prefix) }
            .forEach { editor.remove(it) }
        editor.apply()
    }

    companion object {
        private const val PREFS_NAME = "eparkir_printer_config_v2"
    }
}
