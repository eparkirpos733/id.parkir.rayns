package id.eparkir.rayns.template

import org.json.JSONObject

data class ExtraTemplateConfig(
    val lebarKertasMm: Int = 58,
    val jumlahCopy: Int = 1,
    val feedLines: Int = 0,
    val karakterGaris: String = "-",
    val tampilkanDurasi: Boolean = true,
    val tampilkanInfoKartu: Boolean = true,
    val labelGateMasuk: String = "Gate in",
    val labelGateKeluar: String = "Gate out",
    val labelOperator: String = "Petugas",
    val labelPlatNomor: String = "Nopol",
    val labelDurasi: String = "Duration",
    val labelBiayaParkir: String = "Biaya Parkir",
    val labelDenda: String = "Denda",
    val catatanDenda: String = ""
) {
    fun toJson(): String = JSONObject().apply {
        put("lebar_kertas_mm", if (lebarKertasMm == 80) 80 else 58)
        put("jumlah_copy", jumlahCopy.coerceIn(1, 5))
        put("feed_lines", feedLines.coerceIn(0, 6))
        put("karakter_garis", karakterGaris.trim().ifBlank { "-" }.take(2))
        put("tampilkan_durasi", tampilkanDurasi)
        put("tampilkan_info_kartu", tampilkanInfoKartu)
        put("label_gate_masuk", labelGateMasuk.trim().ifBlank { "Gate in" })
        put("label_gate_keluar", labelGateKeluar.trim().ifBlank { "Gate out" })
        put("label_operator", labelOperator.trim().ifBlank { "Petugas" })
        put("label_plat_nomor", labelPlatNomor.trim().ifBlank { "Nopol" })
        put("label_durasi", labelDurasi.trim().ifBlank { "Duration" })
        put("label_biaya_parkir", labelBiayaParkir.trim().ifBlank { "Biaya Parkir" })
        put("label_denda", labelDenda.trim().ifBlank { "Denda" })
        put("catatan_denda", catatanDenda.trim())
    }.toString()

    companion object {
        fun fromJson(raw: String?): ExtraTemplateConfig {
            val text = raw?.trim().orEmpty()
            if (text.isBlank()) return ExtraTemplateConfig()
            return try {
                val obj = JSONObject(text)
                val lebarRaw = obj.optInt("lebar_kertas_mm", obj.optInt("lebarKertasMm", 58))
                val lebar = if (lebarRaw == 80) 80 else 58
                ExtraTemplateConfig(
                    lebarKertasMm = lebar,
                    jumlahCopy = obj.optInt("jumlah_copy", obj.optInt("jumlahCopy", 1)).coerceIn(1, 5),
                    feedLines = obj.optInt("feed_lines", obj.optInt("feedLines", 0)).coerceIn(0, 6),
                    karakterGaris = obj.optString("karakter_garis", obj.optString("karakterGaris", "-"))
                        .trim().ifBlank { "-" }.take(2),
                    tampilkanDurasi = obj.optBoolean("tampilkan_durasi", obj.optBoolean("tampilkanDurasi", true)),
                    tampilkanInfoKartu = obj.optBoolean("tampilkan_info_kartu", obj.optBoolean("tampilkanInfoKartu", true)),
                    labelGateMasuk = obj.optString("label_gate_masuk", obj.optString("labelGateMasuk", "Gate in"))
                        .trim().ifBlank { "Gate in" },
                    labelGateKeluar = obj.optString("label_gate_keluar", obj.optString("labelGateKeluar", "Gate out"))
                        .trim().ifBlank { "Gate out" },
                    labelOperator = obj.optString("label_operator", obj.optString("labelOperator", "Petugas"))
                        .trim().ifBlank { "Petugas" },
                    labelPlatNomor = obj.optString("label_plat_nomor", obj.optString("labelPlatNomor", "Nopol"))
                        .trim().ifBlank { "Nopol" },
                    labelDurasi = obj.optString("label_durasi", obj.optString("labelDurasi", "Duration"))
                        .trim().ifBlank { "Duration" },
                    labelBiayaParkir = obj.optString("label_biaya_parkir", obj.optString("labelBiayaParkir", "Biaya Parkir"))
                        .trim().ifBlank { "Biaya Parkir" },
                    labelDenda = obj.optString("label_denda", obj.optString("labelDenda", "Denda"))
                        .trim().ifBlank { "Denda" },
                    catatanDenda = obj.optString("catatan_denda", obj.optString("catatanDenda", "")).trim()
                )
            } catch (_: Exception) {
                ExtraTemplateConfig()
            }
        }
    }
}
