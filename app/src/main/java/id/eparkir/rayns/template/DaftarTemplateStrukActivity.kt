package id.eparkir.rayns.template

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.google.android.material.card.MaterialCardView
import id.eparkir.rayns.PosHeaderController
import id.eparkir.rayns.R
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.Executors

class DaftarTemplateStrukActivity : AppCompatActivity() {

    private lateinit var templateStore: TemplateStrukStore
    private lateinit var containerDaftar: LinearLayout
    private val daftarItem = mutableListOf<ItemTemplateStruk>()

    private var userScopeKey: String = "guest"
    private val syncExecutor = Executors.newSingleThreadExecutor()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_daftar_template_struk)

        terapkanInsets()

        templateStore = TemplateStrukStore(this)
        userScopeKey = templateStore.getCurrentUserKey()

        PosHeaderController(findViewById(R.id.headerPosRoot)).bind(
            title = "Template Struk Keluar",
            subtitle = "Kelola Template Struk Keluar",
            badgeText = "TEMPLATE",
            isBackNavigation = true,
            onNavClick = { finish() }
        )

        containerDaftar = findViewById(R.id.containerDaftarTemplate)

        findViewById<Button>(R.id.btnTambahTemplate).setOnClickListener {
            startActivity(Intent(this, PengaturanTemplateStrukActivity::class.java))
        }

        muatDaftarLokal()
        renderDaftar()
        sinkronDariDbApi()
    }

    private fun terapkanInsets() {
        val scroll = findViewById<View>(R.id.scrollDaftarTemplate)
        val baseLeft = scroll.paddingLeft
        val baseRight = scroll.paddingRight
        val baseBottom = scroll.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(scroll) { v, insets ->
            val nav = insets.getInsets(WindowInsetsCompat.Type.navigationBars())
            v.updatePadding(
                left = baseLeft + nav.left,
                right = baseRight + nav.right,
                bottom = baseBottom + nav.bottom
            )
            insets
        }
    }

    override fun onResume() {
        super.onResume()
        userScopeKey = templateStore.getCurrentUserKey()
        muatDaftarLokal()
        renderDaftar()
    }

    override fun onDestroy() {
        syncExecutor.shutdownNow()
        super.onDestroy()
    }

    private fun prefsList() = getSharedPreferences("eparkir_template_list_$userScopeKey", MODE_PRIVATE)

    private fun isItemAktif(item: ItemTemplateStruk, aktifId: String, aktifKode: String): Boolean {
        return if (aktifId.isNotBlank()) {
            item.id == aktifId
        } else {
            item.id == "bawaan_$aktifKode" || (item.isDefaultItem && item.jenisTemplate.kode == aktifKode)
        }
    }

    private fun muatDaftarLokal() {
        val aktifKode = templateStore.ambilTemplateAktif().kode
        val aktifId = templateStore.ambilIdTemplateAktif()

        val baseItems = TemplateStrukKeluar.entries.map { enumVal ->
            val itemId = "bawaan_${enumVal.kode}"
            val custom = templateStore.ambilCustomTemplate(enumVal)
            val extra = templateStore.ambilExtraTemplate(itemId).takeIf {
                prefsList().contains("extra_present_$itemId") || custom.extra != ExtraTemplateConfig()
            } ?: custom.extra

            ItemTemplateStruk(
                id = itemId,
                namaTemplate = enumVal.labelTampilan,
                jenisTemplate = enumVal,
                judul = custom.judul,
                labelLokasi = custom.labelLokasi,
                subJudulDokumen = custom.subJudulDokumen,
                alamatGedung = custom.alamatGedung,
                kodeGate = custom.kodeGate,
                labelTiket = custom.labelTiket,
                prefixTiket = custom.prefixTiket,
                modeGenerateTiket = custom.modeGenerateTiket,
                catatanTambahan = custom.catatanTambahan,
                fotoGedungBase64 = custom.fotoGedungBase64,
                fotoGedungUrl = custom.fotoGedungUrl,
                fotoGedungFileId = custom.fotoGedungFileId,
                tampilkanLogo = custom.tampilkanLogo,
                ukuranFontHeader = custom.ukuranFontHeader,
                ukuranFontBody = custom.ukuranFontBody,
                tebalHeader = custom.tebalHeader,
                tebalBody = custom.tebalBody,
                tampilkanGaris = custom.tampilkanGaris,
                footer = custom.footer,
                isDefaultItem = enumVal.kode == aktifKode && aktifId.isBlank(),
                rataJudul = custom.rataJudul,
                rataLabelLokasi = custom.rataLabelLokasi,
                rataSubJudul = custom.rataSubJudul,
                rataAlamat = custom.rataAlamat,
                extra = extra
            )
        }.toMutableList()

        val rawJson = prefsList().getString("items_$userScopeKey", "[]").orEmpty()
        try {
            val arr = JSONArray(rawJson)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                if (id.isBlank()) continue
                val jenis = TemplateStrukKeluar.fromKode(obj.optString("jenisKode"))
                val extra = ExtraTemplateConfig.fromJson(
                    obj.optString("extraJson").ifBlank { templateStore.ambilExtraTemplate(id).toJson() }
                )
                baseItems.add(
                    ItemTemplateStruk(
                        id = id,
                        namaTemplate = obj.optString("namaTemplate").ifBlank { jenis.labelTampilan },
                        jenisTemplate = jenis,
                        judul = obj.optString("judul"),
                        labelLokasi = obj.optString("labelLokasi"),
                        subJudulDokumen = obj.optString("subJudulDokumen"),
                        alamatGedung = obj.optString("alamatGedung"),
                        kodeGate = obj.optString("kodeGate").ifBlank { jenis.kodeGateDefault },
                        labelTiket = obj.optString("labelTiket").ifBlank { jenis.labelTiketDefault },
                        prefixTiket = obj.optString("prefixTiket").ifBlank { jenis.prefixTiketDefault },
                        modeGenerateTiket = templateStore.normalisasiModeTiket(
                            obj.optString("modeGenerateTiket").ifBlank { jenis.modeTiketDefault }
                        ),
                        catatanTambahan = obj.optString("catatanTambahan"),
                        fotoGedungBase64 = obj.optString("fotoGedungBase64"),
                        fotoGedungUrl = obj.optString("fotoGedungUrl"),
                        fotoGedungFileId = obj.optString("fotoGedungFileId"),
                        tampilkanLogo = obj.optBoolean("tampilkanLogo", true),
                        ukuranFontHeader = templateStore.normalisasiFontSize(obj.optInt("ukuranFontHeader", 16), 16),
                        ukuranFontBody = templateStore.normalisasiFontSize(obj.optInt("ukuranFontBody", 12), 12),
                        tebalHeader = obj.optBoolean("tebalHeader", true),
                        tebalBody = obj.optBoolean("tebalBody", false),
                        tampilkanGaris = obj.optBoolean("tampilkanGaris", CustomTemplateStruk.defaultTampilkanGaris(jenis)),
                        footer = obj.optString("footer"),
                        isDefaultItem = obj.optBoolean("isDefaultItem", false),
                        rataJudul = PerataanTeksStruk.fromKode(obj.optString("rataJudul")),
                        rataLabelLokasi = PerataanTeksStruk.fromKode(obj.optString("rataLabelLokasi")),
                        rataSubJudul = PerataanTeksStruk.fromKode(obj.optString("rataSubJudul", PerataanTeksStruk.CENTER.kode)),
                        rataAlamat = PerataanTeksStruk.fromKode(obj.optString("rataAlamat")),
                        extra = extra
                    )
                )
            }
        } catch (_: Exception) {
        }

        val normalized = baseItems.map { item ->
            item.copy(isDefaultItem = isItemAktif(item, aktifId, aktifKode))
        }

        daftarItem.clear()
        daftarItem.addAll(normalized)
    }

    private fun simpanCustomItemsKeLokal(customOnly: List<ItemTemplateStruk>) {
        val arr = JSONArray()
        for (item in customOnly) {
            templateStore.simpanExtraTemplate(item.id, item.extra)
            val obj = JSONObject().apply {
                put("id", item.id)
                put("namaTemplate", item.namaTemplate)
                put("jenisKode", item.jenisTemplate.kode)
                put("judul", item.judul)
                put("labelLokasi", item.labelLokasi)
                put("subJudulDokumen", item.subJudulDokumen)
                put("alamatGedung", item.alamatGedung)
                put("kodeGate", item.kodeGate)
                put("labelTiket", item.labelTiket)
                put("prefixTiket", item.prefixTiket)
                put("modeGenerateTiket", item.modeGenerateTiket)
                put("catatanTambahan", item.catatanTambahan)
                put("fotoGedungBase64", item.fotoGedungBase64)
                put("fotoGedungUrl", item.fotoGedungUrl)
                put("fotoGedungFileId", item.fotoGedungFileId)
                put("tampilkanLogo", item.tampilkanLogo)
                put("ukuranFontHeader", item.ukuranFontHeader)
                put("ukuranFontBody", item.ukuranFontBody)
                put("tebalHeader", item.tebalHeader)
                put("tebalBody", item.tebalBody)
                put("tampilkanGaris", item.tampilkanGaris)
                put("footer", item.footer)
                put("rataJudul", item.rataJudul.kode)
                put("rataLabelLokasi", item.rataLabelLokasi.kode)
                put("rataSubJudul", item.rataSubJudul.kode)
                put("rataAlamat", item.rataAlamat.kode)
                put("extraJson", item.extra.toJson())
                put("isDefaultItem", item.isDefaultItem)
            }
            arr.put(obj)
        }
        prefsList().edit().putString("items_$userScopeKey", arr.toString()).apply()
    }

    private fun sinkronDariDbApi() {
        if (syncExecutor.isShutdown) return
        syncExecutor.execute {
            val json = TemplateDbSyncClient.fetchTemplatesJson(userScopeKey) ?: return@execute
            if (!json.optBoolean("ok", false)) return@execute

            val activeObj = json.optJSONObject("active")
            val itemsArr = json.optJSONArray("items") ?: JSONArray()

            val remoteCustom = mutableListOf<ItemTemplateStruk>()
            for (i in 0 until itemsArr.length()) {
                val obj = itemsArr.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                if (id.isBlank()) continue
                val jenis = TemplateStrukKeluar.fromKode(obj.optString("jenis_kode"))
                val extra = ExtraTemplateConfig.fromJson(obj.optString("extra_json", "{}"))
                remoteCustom.add(
                    ItemTemplateStruk(
                        id = id,
                        namaTemplate = obj.optString("nama_template").ifBlank { jenis.labelTampilan },
                        jenisTemplate = jenis,
                        judul = obj.optString("judul"),
                        labelLokasi = obj.optString("label_lokasi"),
                        subJudulDokumen = obj.optString("sub_judul_dokumen"),
                        alamatGedung = obj.optString("alamat_gedung"),
                        kodeGate = obj.optString("kode_gate").ifBlank { jenis.kodeGateDefault },
                        labelTiket = obj.optString("label_tiket").ifBlank { jenis.labelTiketDefault },
                        prefixTiket = obj.optString("prefix_tiket").ifBlank { jenis.prefixTiketDefault },
                        modeGenerateTiket = templateStore.normalisasiModeTiket(
                            obj.optString("mode_generate_tiket").ifBlank { jenis.modeTiketDefault }
                        ),
                        catatanTambahan = obj.optString("catatan_tambahan"),
                        fotoGedungBase64 = obj.optString("foto_gedung_base64"),
                        fotoGedungUrl = obj.optString("foto_gedung_url"),
                        fotoGedungFileId = obj.optString("foto_gedung_file_id"),
                        tampilkanLogo = obj.optInt("tampilkan_logo", 1) == 1,
                        ukuranFontHeader = templateStore.normalisasiFontSize(obj.optInt("ukuran_font_header", 16), 16),
                        ukuranFontBody = templateStore.normalisasiFontSize(obj.optInt("ukuran_font_body", 12), 12),
                        tebalHeader = obj.optInt("tebal_header", 1) == 1,
                        tebalBody = obj.optInt("tebal_body", 0) == 1,
                        tampilkanGaris = obj.optInt(
                            "tampilkan_garis",
                            if (CustomTemplateStruk.defaultTampilkanGaris(jenis)) 1 else 0
                        ) == 1,
                        footer = obj.optString("footer"),
                        isDefaultItem = obj.optInt("is_default_item", 0) == 1,
                        rataJudul = PerataanTeksStruk.fromKode(obj.optString("rata_judul")),
                        rataLabelLokasi = PerataanTeksStruk.fromKode(obj.optString("rata_label_lokasi")),
                        rataSubJudul = PerataanTeksStruk.fromKode(obj.optString("rata_sub_judul", PerataanTeksStruk.CENTER.kode)),
                        rataAlamat = PerataanTeksStruk.fromKode(obj.optString("rata_alamat")),
                        extra = extra
                    )
                )
            }

            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                if (activeObj != null) {
                    val activeId = activeObj.optString("active_template_id").trim()
                    val activeKode = activeObj.optString("active_template_kode")
                        .ifBlank { activeObj.optString("template_kode") }
                    if (activeId.isNotBlank()) {
                        templateStore.simpanIdTemplateAktif(activeId)
                    }
                    if (activeKode.isNotBlank()) {
                        val tpl = TemplateStrukKeluar.fromKode(activeKode)
                        val activeExtra = ExtraTemplateConfig.fromJson(activeObj.optString("extra_json", "{}"))
                        templateStore.simpanTemplateAktif(tpl)
                        templateStore.simpanCustomTemplate(
                            CustomTemplateStruk(
                                template = tpl,
                                judul = activeObj.optString("judul").ifBlank { tpl.judulDefault },
                                labelLokasi = activeObj.optString("label_lokasi").ifBlank { tpl.labelLokasiDefault },
                                subJudulDokumen = activeObj.optString("sub_judul_dokumen"),
                                alamatGedung = activeObj.optString("alamat_gedung"),
                                kodeGate = activeObj.optString("kode_gate").ifBlank { tpl.kodeGateDefault },
                                labelTiket = activeObj.optString("label_tiket").ifBlank { tpl.labelTiketDefault },
                                prefixTiket = activeObj.optString("prefix_tiket").ifBlank { tpl.prefixTiketDefault },
                                modeGenerateTiket = templateStore.normalisasiModeTiket(
                                    activeObj.optString("mode_generate_tiket").ifBlank { tpl.modeTiketDefault }
                                ),
                                catatanTambahan = activeObj.optString("catatan_tambahan"),
                                fotoGedungBase64 = activeObj.optString("foto_gedung_base64"),
                                fotoGedungUrl = activeObj.optString("foto_gedung_url"),
                                fotoGedungFileId = activeObj.optString("foto_gedung_file_id"),
                                tampilkanLogo = activeObj.optInt("tampilkan_logo", 1) == 1,
                                ukuranFontHeader = templateStore.normalisasiFontSize(activeObj.optInt("ukuran_font_header", 16), 16),
                                ukuranFontBody = templateStore.normalisasiFontSize(activeObj.optInt("ukuran_font_body", 12), 12),
                                tebalHeader = activeObj.optInt("tebal_header", 1) == 1,
                                tebalBody = activeObj.optInt("tebal_body", 0) == 1,
                                tampilkanGaris = activeObj.optInt(
                                    "tampilkan_garis",
                                    if (CustomTemplateStruk.defaultTampilkanGaris(tpl)) 1 else 0
                                ) == 1,
                                footer = activeObj.optString("footer").ifBlank { tpl.footerDefault },
                                rataJudul = PerataanTeksStruk.fromKode(activeObj.optString("rata_judul")),
                                rataLabelLokasi = PerataanTeksStruk.fromKode(activeObj.optString("rata_label_lokasi")),
                                rataSubJudul = PerataanTeksStruk.fromKode(activeObj.optString("rata_sub_judul", PerataanTeksStruk.CENTER.kode)),
                                rataAlamat = PerataanTeksStruk.fromKode(activeObj.optString("rata_alamat")),
                                extra = activeExtra
                            )
                        )
                        if (activeId.isNotBlank()) {
                            templateStore.simpanExtraTemplate(activeId, activeExtra)
                        }
                    }
                }
                simpanCustomItemsKeLokal(remoteCustom)
                muatDaftarLokal()
                renderDaftar()
            }
        }
    }

    private fun renderDaftar() {
        containerDaftar.removeAllViews()
        if (daftarItem.isEmpty()) {
            val tvKosong = TextView(this).apply {
                text = "Belum ada template struk tersimpan."
                setTextColor(Color.parseColor("#94A3B8"))
                textSize = 13f
                setPadding(dp(12), dp(12), dp(12), dp(12))
            }
            containerDaftar.addView(tvKosong)
            return
        }

        daftarItem.forEachIndexed { index, item ->
            val card = MaterialCardView(this).apply {
                radius = dp(12).toFloat()
                cardElevation = 0f
                setCardBackgroundColor(Color.parseColor("#111827"))
                strokeColor = if (item.isDefaultItem) Color.parseColor("#0284C7") else Color.parseColor("#1E293B")
                strokeWidth = dp(1)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { if (index > 0) topMargin = dp(10) }
                setOnClickListener { tampilkanOpsiItem(item) }
            }

            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), dp(12), dp(14), dp(12))
            }

            val colText = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }

            val tvNama = TextView(this).apply {
                text = item.namaTemplate
                setTextColor(Color.parseColor("#F8FAFC"))
                textSize = 14f
                setTypeface(typeface, Typeface.BOLD)
            }

            val tvJudul = TextView(this).apply {
                text = "Header: ${item.judul.ifBlank { "-" }} (H:${item.ukuranFontHeader}sp / B:${item.ukuranFontBody}sp)"
                setTextColor(Color.parseColor("#CBD5E1"))
                textSize = 12f
                setPadding(0, dp(3), 0, 0)
            }

            val tvMeta = TextView(this).apply {
                val gateInfo = item.kodeGate.ifBlank { "-" }
                val prefixInfo = item.prefixTiket.ifBlank { "-" }
                text = "Gate: $gateInfo • ${item.labelTiket}: $prefixInfo (${item.modeGenerateTiket})"
                setTextColor(Color.parseColor("#7DD3FC"))
                textSize = 11f
                setPadding(0, dp(2), 0, 0)
            }

            val tvExtra = TextView(this).apply {
                text = "Kertas: ${item.extra.lebarKertasMm}mm • Copy: ${item.extra.jumlahCopy} • Garis: ${item.extra.karakterGaris}"
                setTextColor(Color.parseColor("#64748B"))
                textSize = 11f
                setPadding(0, dp(2), 0, 0)
            }

            val tvFooter = TextView(this).apply {
                text = "Footer: ${item.footer.ifBlank { "-" }}"
                setTextColor(Color.parseColor("#94A3B8"))
                textSize = 12f
                setPadding(0, dp(2), 0, 0)
            }

            val badge = TextView(this).apply {
                text = if (item.isDefaultItem) "AKTIF" else "EDIT / HAPUS"
                setTextColor(Color.parseColor("#7DD3FC"))
                textSize = 10f
                setTypeface(typeface, Typeface.BOLD)
                setPadding(dp(10), dp(4), dp(10), dp(4))
                background = GradientDrawable().apply {
                    cornerRadius = dp(99).toFloat()
                    setColor(Color.parseColor("#0C4A6E"))
                }
            }

            colText.addView(tvNama)
            colText.addView(tvJudul)
            colText.addView(tvMeta)
            colText.addView(tvExtra)
            colText.addView(tvFooter)
            row.addView(colText)
            row.addView(badge)
            card.addView(row)
            containerDaftar.addView(card)
        }
    }

    private fun tampilkanOpsiItem(item: ItemTemplateStruk) {
        AlertDialog.Builder(this)
            .setTitle(item.namaTemplate)
            .setItems(arrayOf("Jadikan Aktif", "Edit Template", "Hapus Template")) { _, which ->
                when (which) {
                    0 -> jadikanAktif(item)
                    1 -> bukaHalamanEdit(item)
                    2 -> konfirmasiHapusItem(item)
                }
            }
            .show()
    }

    private fun jadikanAktif(item: ItemTemplateStruk) {
        val nowMillis = System.currentTimeMillis()
        val custom = CustomTemplateStruk(
            template = item.jenisTemplate,
            judul = item.judul,
            labelLokasi = item.labelLokasi,
            subJudulDokumen = item.subJudulDokumen,
            alamatGedung = item.alamatGedung,
            kodeGate = item.kodeGate,
            labelTiket = item.labelTiket,
            prefixTiket = item.prefixTiket,
            modeGenerateTiket = item.modeGenerateTiket,
            catatanTambahan = item.catatanTambahan,
            fotoGedungBase64 = item.fotoGedungBase64,
            fotoGedungUrl = item.fotoGedungUrl,
            fotoGedungFileId = item.fotoGedungFileId,
            tampilkanLogo = item.tampilkanLogo,
            ukuranFontHeader = item.ukuranFontHeader,
            ukuranFontBody = item.ukuranFontBody,
            tebalHeader = item.tebalHeader,
            tebalBody = item.tebalBody,
            tampilkanGaris = item.tampilkanGaris,
            footer = item.footer,
            rataJudul = item.rataJudul,
            rataLabelLokasi = item.rataLabelLokasi,
            rataSubJudul = item.rataSubJudul,
            rataAlamat = item.rataAlamat,
            extra = item.extra
        )
        templateStore.simpanTemplateAktif(item.jenisTemplate)
        templateStore.simpanIdTemplateAktif(item.id)
        templateStore.simpanCustomTemplate(custom)
        templateStore.simpanExtraTemplate(item.id, item.extra)
        prefsList().edit().putBoolean("extra_present_${item.id}", true).apply()

        val payload = TemplateDbSyncClient.buildActivePayload(
            lokasiKey = userScopeKey,
            namaLokasi = custom.labelLokasi.ifBlank { item.namaTemplate },
            custom = custom,
            updatedAt = nowMillis,
            activeTemplateId = item.id
        )
        syncExecutor.execute {
            TemplateDbSyncClient.postActivePayload(userScopeKey, payload)
        }

        muatDaftarLokal()
        renderDaftar()
        Toast.makeText(this, "Template ${item.namaTemplate} diaktifkan", Toast.LENGTH_SHORT).show()
    }

    private fun bukaHalamanEdit(item: ItemTemplateStruk) {
        val intentEdit = Intent(this, PengaturanTemplateStrukActivity::class.java).apply {
            putExtra("TEMPLATE_ITEM_ID", item.id)
            putExtra("NAMA_TEMPLATE", item.namaTemplate)
            putExtra("JENIS_TEMPLATE_KODE", item.jenisTemplate.kode)
            putExtra("JUDUL_TEMPLATE", item.judul)
            putExtra("LABEL_LOKASI_TEMPLATE", item.labelLokasi)
            putExtra("SUB_JUDUL_TEMPLATE", item.subJudulDokumen)
            putExtra("ALAMAT_GEDUNG_TEMPLATE", item.alamatGedung)
            putExtra("KODE_GATE_TEMPLATE", item.kodeGate)
            putExtra("LABEL_TIKET_TEMPLATE", item.labelTiket)
            putExtra("PREFIX_TIKET_TEMPLATE", item.prefixTiket)
            putExtra("MODE_TIKET_TEMPLATE", item.modeGenerateTiket)
            putExtra("CATATAN_TAMBAHAN_TEMPLATE", item.catatanTambahan)
            putExtra("FOTO_GEDUNG_B64_TEMPLATE", item.fotoGedungBase64)
            putExtra("FOTO_GEDUNG_URL_TEMPLATE", item.fotoGedungUrl)
            putExtra("FOTO_GEDUNG_FILE_ID_TEMPLATE", item.fotoGedungFileId)
            putExtra("TAMPILKAN_LOGO_TEMPLATE", item.tampilkanLogo)
            putExtra("FONT_HEADER_TEMPLATE", item.ukuranFontHeader)
            putExtra("FONT_BODY_TEMPLATE", item.ukuranFontBody)
            putExtra("TEBAL_HEADER_TEMPLATE", item.tebalHeader)
            putExtra("TEBAL_BODY_TEMPLATE", item.tebalBody)
            putExtra("TAMPILKAN_GARIS_TEMPLATE", item.tampilkanGaris)
            putExtra("FOOTER_TEMPLATE", item.footer)
            putExtra("RATA_JUDUL_TEMPLATE", item.rataJudul.kode)
            putExtra("RATA_LABEL_LOKASI_TEMPLATE", item.rataLabelLokasi.kode)
            putExtra("RATA_SUB_JUDUL_TEMPLATE", item.rataSubJudul.kode)
            putExtra("RATA_ALAMAT_TEMPLATE", item.rataAlamat.kode)
            putExtra("EXTRA_TEMPLATE_JSON", item.extra.toJson())
        }
        startActivity(intentEdit)
    }

    private fun konfirmasiHapusItem(item: ItemTemplateStruk) {
        AlertDialog.Builder(this)
            .setTitle("Hapus Template")
            .setMessage("Yakin ingin menghapus template \"${item.namaTemplate}\"?")
            .setPositiveButton("Hapus") { _, _ -> hapusItem(item) }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun hapusItem(item: ItemTemplateStruk) {
        if (item.id.startsWith("bawaan_")) {
            templateStore.resetTemplateKeDefault(item.jenisTemplate)
            templateStore.hapusExtraTemplate(item.id)
            prefsList().edit().remove("extra_present_${item.id}").apply()
            if (templateStore.ambilIdTemplateAktif() == item.id) {
                templateStore.simpanIdTemplateAktif("")
            }
        } else {
            val sisaCustom = daftarItem.filter { !it.id.startsWith("bawaan_") && it.id != item.id }
            simpanCustomItemsKeLokal(sisaCustom)
            templateStore.hapusExtraTemplate(item.id)
            prefsList().edit().remove("extra_present_${item.id}").apply()
            if (templateStore.ambilIdTemplateAktif() == item.id) {
                templateStore.simpanIdTemplateAktif("")
            }
            TemplateDbSyncClient.deleteItem(userScopeKey, item.id)
        }
        muatDaftarLokal()
        renderDaftar()
        Toast.makeText(this, "Template dihapus", Toast.LENGTH_SHORT).show()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
