package id.eparkir.rayns.template

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.util.UUID

class TemplateStrukStore(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val mediaDir = File(appContext.filesDir, "template_media").apply { mkdirs() }

    fun getCurrentUserKey(): String =
        prefs.getString(KEY_USER_KEY, "default_user").orEmpty().ifBlank { "default_user" }

    fun setCurrentUserKey(userKey: String) {
        prefs.edit().putString(KEY_USER_KEY, userKey.trim().ifBlank { "default_user" }).apply()
    }

    fun getLogoCacheFile(profileId: String): File =
        File(mediaDir, "logo_cache_${profileId.replace(Regex("[^a-zA-Z0-9_-]"), "_")}.png")

    fun getAllProfiles(): List<TemplateStrukDocument> {
        val rawList = prefs.getString(KEY_PROFILES_JSON, null)
        if (rawList.isNullOrBlank()) {
            val defaults = defaultProfiles()
            saveProfilesInternal(defaults)
            return defaults
        }
        return try {
            val arr = JSONArray(rawList)
            val parsed = buildList {
                for (i in 0 until arr.length()) {
                    val item = arr.optString(i, "")
                    if (item.isNotBlank()) add(TemplateStrukDocument.fromJsonString(item))
                }
            }
            parsed.ifEmpty { defaultProfiles() }
        } catch (_: Exception) { defaultProfiles() }
    }

    fun getActiveProfileId(): String {
        val profiles = getAllProfiles()
        val savedId = prefs.getString(KEY_ACTIVE_ID, null)
        return profiles.firstOrNull { it.id == savedId }?.id ?: profiles.first().id
    }

    fun getActiveProfile(): TemplateStrukDocument {
        val profiles = getAllProfiles()
        val activeId = getActiveProfileId()
        return profiles.firstOrNull { it.id == activeId } ?: profiles.first()
    }

    fun setActiveProfile(profileId: String) {
        prefs.edit().putString(KEY_ACTIVE_ID, profileId).apply()
    }

    fun resolveProfileForContext(gateKode: String? = null, golonganKendaraan: String? = null, shiftKode: String? = null): TemplateStrukDocument {
        val profiles = getAllProfiles()
        val g = gateKode?.trim()?.uppercase().orEmpty()
        val v = golonganKendaraan?.trim()?.uppercase().orEmpty()
        val s = shiftKode?.trim()?.uppercase().orEmpty()

        fun matchScore(doc: TemplateStrukDocument): Int {
            val o = doc.overrideAturan
            var score = 0
            if (o.gateKode != "ALL") { if (o.gateKode.equals(g, true)) score += 4 else return -1 }
            if (o.golonganKendaraan != "ALL") { if (o.golonganKendaraan.equals(v, true)) score += 2 else return -1 }
            if (o.shiftKode != "ALL") { if (o.shiftKode.equals(s, true)) score += 1 else return -1 }
            return score
        }

        return profiles.map { it to matchScore(it) }.filter { it.second > 0 }.maxByOrNull { it.second }?.first ?: getActiveProfile()
    }

    fun saveProfile(doc: TemplateStrukDocument, setAsActive: Boolean = false): TemplateStrukDocument {
        val current = getAllProfiles().toMutableList()
        val updated = doc.copy(updatedAtEpochMs = System.currentTimeMillis())
        val idx = current.indexOfFirst { it.id == updated.id }
        if (idx >= 0) current[idx] = updated else current.add(updated)
        saveProfilesInternal(current)
        if (setAsActive) setActiveProfile(updated.id)
        return updated
    }

    fun duplicateProfile(sourceId: String, newName: String? = null): TemplateStrukDocument {
        val source = getAllProfiles().firstOrNull { it.id == sourceId } ?: getActiveProfile()
        val copyId = "tpl_${UUID.randomUUID().toString().take(8)}"
        return saveProfile(
            source.copy(id = copyId, namaProfil = newName?.trim()?.ifEmpty { null } ?: "${source.namaProfil} (Salinan)"),
            setAsActive = true
        )
    }

    fun deleteProfile(profileId: String): Boolean {
        val current = getAllProfiles().toMutableList()
        if (current.size <= 1) return false
        if (!current.removeAll { it.id == profileId }) return false
        saveProfilesInternal(current)
        if (getActiveProfileId() == profileId) setActiveProfile(current.first().id)
        return true
    }

    fun applySectorPreset(targetId: String, sektor: SektorOperasional): TemplateStrukDocument {
        val current = getAllProfiles().firstOrNull { it.id == targetId } ?: getActiveProfile()
        val presetDoc = when (sektor) {
            SektorOperasional.MINIMARKET_RETAIL -> current.copy(
                namaProfil = "Minimarket / Retail",
                presetKode = TemplateStrukKeluar.STANDAR_POS.kode,
                identitas = current.identitas.copy(judulHeader = SwitchLabelConfig(true, "STRUK PARKIR & BELANJA", "STRUK PARKIR & BELANJA")),
                modulSektor = current.modulSektor.copy(sektorAktif = sektor, retailNoStrukBelanja = SwitchLabelConfig(true, "No. Struk Belanja", "No. Struk Belanja"))
            )
            SektorOperasional.RUMAH_SAKIT -> current.copy(
                namaProfil = "Rumah Sakit & Klinik",
                presetKode = TemplateStrukKeluar.RUMAH_SAKIT_KLINIK.kode,
                modulSektor = current.modulSektor.copy(sektorAktif = sektor, rsAmbulansGratis = SwitchLabelConfig(true, "Ambulans / IGD", "Ambulans / IGD"), rsBebasKlakson = SwitchLabelConfig(true, "Area Tenang RS", "Area Tenang RS"))
            )
            SektorOperasional.UNIVERSITAS -> current.copy(
                namaProfil = "Kampus & Universitas",
                presetKode = TemplateStrukKeluar.UNIVERSITAS.kode,
                modulSektor = current.modulSektor.copy(sektorAktif = sektor, kampusKtmNip = SwitchLabelConfig(true, "NIM / NIP Civitas", "NIM / NIP Civitas"))
            )
            SektorOperasional.WISATA_BUS -> current.copy(
                namaProfil = "Wisata, Bus & Kawasan",
                presetKode = TemplateStrukKeluar.PASAR_RAKYAT.kode,
                media = current.media.copy(bilingualIdEn = SwitchLabelConfig(true, "ID / EN", "ID / EN"), logoPemda = SwitchLabelConfig(true, "DISHUB / PEMDA", "DISHUB / PEMDA")),
                modulSektor = current.modulSektor.copy(sektorAktif = sektor, wisataZonaLantai = SwitchLabelConfig(true, "Zona / Lantai", "Zona / Lantai"))
            )
            SektorOperasional.BANK_KCP, SektorOperasional.GEDUNG_KANTOR -> current.copy(
                identitas = current.identitas.copy(samarkanIdentitas = true),
                modulSektor = current.modulSektor.copy(sektorAktif = sektor)
            )
            SektorOperasional.RUKO_KOMERSIAL -> current.copy(modeKonfigurasi = ModeKonfigurasiTemplate.SEDERHANA, modulSektor = current.modulSektor.copy(sektorAktif = sektor))
            SektorOperasional.PASAR_MODERN -> current.copy(modulSektor = current.modulSektor.copy(sektorAktif = sektor))
            SektorOperasional.MALL_HIBURAN -> current.copy(media = current.media.copy(qrCode = SwitchLabelConfig(true, "SCAN VALIDASI", "SCAN VALIDASI")), modulSektor = current.modulSektor.copy(sektorAktif = sektor))
        }
        return saveProfile(presetDoc, setAsActive = true)
    }

    fun getGlobalSampleValues(): MutableMap<String, String> =
        TemplateFieldCatalog.sampleMapFromJson(prefs.getString(KEY_GLOBAL_SAMPLE_JSON, null))

    fun saveGlobalSampleValues(values: Map<String, String>) {
        prefs.edit().putString(KEY_GLOBAL_SAMPLE_JSON, TemplateFieldCatalog.sampleMapToJson(values)).apply()
    }

    fun cacheLogoFromStream(inputStream: InputStream, prefix: String = "logo"): File {
        val outFile = File(mediaDir, "${prefix}_${System.currentTimeMillis()}.png")
        outFile.outputStream().use { output -> inputStream.copyTo(output) }
        return outFile
    }

    private fun saveProfilesInternal(profiles: List<TemplateStrukDocument>) {
        val arr = JSONArray().apply { profiles.forEach { put(it.toJsonString()) } }
        prefs.edit().putString(KEY_PROFILES_JSON, arr.toString()).apply()
    }

    private fun defaultProfiles(): List<TemplateStrukDocument> = listOf(
        TemplateStrukDocument.fromPreset(TemplateStrukKeluar.STANDAR_POS, "tpl_standar_pos"),
        TemplateStrukDocument.fromPreset(TemplateStrukKeluar.MALL_MODE_2, "tpl_mall_mode_2").copy(
            media = MediaVisualConfig(qrCode = SwitchLabelConfig(true, "SCAN VALIDASI", "SCAN VALIDASI"), capStatus = SwitchLabelConfig(true, "STATUS PEMBAYARAN", "STATUS PEMBAYARAN"))
        ),
        TemplateStrukDocument.fromPreset(TemplateStrukKeluar.PASAR_RAKYAT, "tpl_pasar_rakyat")
    )

    companion object {
        private const val PREFS_NAME = "eparkir_template_store_v2"
        private const val KEY_PROFILES_JSON = "profiles_json"
        private const val KEY_ACTIVE_ID = "active_profile_id"
        private const val KEY_USER_KEY = "current_user_key"
        private const val KEY_GLOBAL_SAMPLE_JSON = "global_sample_json"
    }
}
