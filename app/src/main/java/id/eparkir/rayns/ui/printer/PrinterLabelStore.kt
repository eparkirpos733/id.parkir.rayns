package id.eparkir.rayns.ui.printer

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class PrinterLabelStore(context: Context) {

    private val prefs =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Volatile
    private var entries: List<PrinterDictionaryEntry> = loadFromPrefs()

    fun replaceFromJsonArray(jsonArray: JSONArray) {
        val parsed = buildList {
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.optJSONObject(i) ?: continue
                val domain = obj.optInt("domain", -1)
                val code = obj.optInt("code", -1)
                val label = obj.optString("label", "").trim()
                if (domain > 0 && code > 0 && label.isNotEmpty()) {
                    add(
                        PrinterDictionaryEntry(
                            domain = domain,
                            domainName = obj.optString("domain_name", "").trim(),
                            code = code,
                            itemKey = obj.optString("item_key", "").trim(),
                            label = label,
                            updatedAt = obj.optString("updated_at", "").trim()
                        )
                    )
                }
            }
        }
        entries = parsed
        prefs.edit().putString(KEY_ITEMS_JSON, jsonArray.toString()).apply()
    }

    fun label(domain: Int, code: Int): String? =
        entries.firstOrNull { it.domain == domain && it.code == code }?.label

    fun labelByKey(domainName: String, itemKey: String): String? =
        entries.firstOrNull {
            it.domainName.equals(domainName.trim(), ignoreCase = true) &&
                it.itemKey.equals(itemKey.trim(), ignoreCase = true)
        }?.label

    fun modeLabel(mode: PrinterConnectionMode): String =
        label(mode.domain, mode.code) ?: mode.name

    fun stateLabel(state: PrinterConnectionState): String =
        label(state.domain, state.code) ?: state.name

    fun failureLabel(reason: PrintFailureReason): String =
        label(reason.domain, reason.code) ?: reason.name

    fun testModeLabel(testMode: TestPrintMode): String =
        label(testMode.domain, testMode.code) ?: testMode.name

    fun successLabel(resultCode: Int): String =
        label(PrintSuccessCode.TEST_PRINT_OK.domain, resultCode) ?: "#$resultCode"

    fun hasCachedDictionary(): Boolean = entries.isNotEmpty()

    private fun loadFromPrefs(): List<PrinterDictionaryEntry> {
        val raw = prefs.getString(KEY_ITEMS_JSON, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj: JSONObject = arr.optJSONObject(i) ?: continue
                    val domain = obj.optInt("domain", -1)
                    val code = obj.optInt("code", -1)
                    val label = obj.optString("label", "").trim()
                    if (domain > 0 && code > 0 && label.isNotEmpty()) {
                        add(
                            PrinterDictionaryEntry(
                                domain = domain,
                                domainName = obj.optString("domain_name", "").trim(),
                                code = code,
                                itemKey = obj.optString("item_key", "").trim(),
                                label = label,
                                updatedAt = obj.optString("updated_at", "").trim()
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    companion object {
        private const val PREFS_NAME = "eparkir_printer_dictionary_cache_v2"
        private const val KEY_ITEMS_JSON = "items_json"
    }
}
