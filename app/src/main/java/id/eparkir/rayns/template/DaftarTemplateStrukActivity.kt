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
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.google.android.material.card.MaterialCardView
import id.eparkir.rayns.BaseActivity
import id.eparkir.rayns.PosHeaderController
import id.eparkir.rayns.R
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.Executors

class DaftarTemplateStrukActivity : BaseActivity() {

    private lateinit var templateStore: TemplateStrukStore
    private lateinit var containerDaftar: LinearLayout
    private val daftarItem = mutableListOf<ItemTemplateStruk>()

    private lateinit var userScopeKey: String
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
            item.id == aktifId ||
                (aktifId == "override_${item.jenisTemplate.kode}" && item.id == "bawaan_${item.jenisTemplate.kode}")
        } else {
            item.id == "bawaan_$aktifKode" || (item.isDefaultItem && item.jenisTemplate.kode == aktifKode)
        }
    }

    private fun bacaCustomItemsDariPrefs(): MutableList<ItemTemplateStruk> {
        val hasil = mutableListOf<ItemTemplateStruk>()
        val rawJson = prefsList().getString("items_$userScopeKey", "[]").orEmpty()
        try {
            val arr = JSONArray(rawJson)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                if (id.isBlank()) continue
                val jenis = TemplateStrukKeluar.fromKode(obj.optString("jenisKode"))
                val extra = ExtraTemplateConfig.fromJson(
                    obj.optString("extraJson").ifBlank {
                        templateStore.ambilExtraTemplate(id, userScopeKey).toJson()
                    }
                )
                hasil.add(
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
                        prefixTiket = templateStore.normalisasiPrefixTiket(
                            obj.optString("prefixTiket"),
                            jenis.prefixTiketDefault
                        ),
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
                        aktifDiDaftar = obj.optBoolean("aktifDiDaftar", true),
                        rataJudul = PerataanTeksStruk.fromKode(obj.optString("rataJudul")),
                        rataLabelLokasi = PerataanTeksStruk.fromKode(obj.optString("rataLabelLokasi")),
                        rataSubJudul = PerataanTeksStruk.fromKode(obj.optString("rataSubJudul", PerataanTeksStruk.LEFT.kode)),
                        rataAlamat = PerataanTeksStruk.fromKode(obj.optString("rataAlamat")),
                        extra = extra
                    )
                )
            }
        } catch (_: Exception) {
        }
        return hasil
    }

    private fun muatDaftarLokal() {
        val aktifKode = templateStore.ambilTemplateAktif(userScopeKey).kode
        val aktifId = templateStore.ambilIdTemplateAktif(userScopeKey)
        val listPrefs = prefsList()

        val overrideByJenis = mutableMapOf<TemplateStrukKeluar, ItemTemplateStruk>()
        val extraCustomItems = mutableListOf<ItemTemplateStruk>()

        for (parsed in bacaCustomItemsDariPrefs()) {
            if (parsed.id == "override_${parsed.jenisTemplate.kode}") {
                overrideByJenis[parsed.jenisTemplate] = parsed
            } else {
                extraCustomItems.add(parsed)
            }
        }

        val baseItems = TemplateStrukKeluar.entries.map { enumVal ->
            val itemId = "bawaan_${enumVal.kode}"
            val overrideItem = overrideByJenis[enumVal]
            val custom = templateStore.ambilCustomTemplate(enumVal, userScopeKey)
            val extra = when {
                overrideItem != null -> overrideItem.extra
                listPrefs.contains("extra_present_$itemId") -> templateStore.ambilExtraTemplate(itemId, userScopeKey)
                else -> custom.extra
            }

            val base = ItemTemplateStruk(
                id = itemId,
                namaTemplate = overrideItem?.namaTemplate ?: enumVal.labelTampilan,
                jenisTemplate = enumVal,
                judul = overrideItem?.judul ?: custom.judul,
                labelLokasi = overrideItem?.labelLokasi ?: custom.labelLokasi,
                subJudulDokumen = overrideItem?.subJudulDokumen ?: custom.subJudulDokumen,
                alamatGedung = overrideItem?.alamatGedung ?: custom.alamatGedung,
                kodeGate = overrideItem?.kodeGate ?: custom.kodeGate,
                labelTiket = overrideItem?.labelTiket ?: custom.labelTiket,
                prefixTiket = overrideItem?.prefixTiket ?: custom.prefixTiket,
                modeGenerateTiket = overrideItem?.modeGenerateTiket ?: custom.modeGenerateTiket,
                catatanTambahan = overrideItem?.catatanTambahan ?: custom.catatanTambahan,
                fotoGedungBase64 = overrideItem?.fotoGedungBase64 ?: custom.fotoGedungBase64,
                fotoGedungUrl = overrideItem?.fotoGedungUrl ?: custom.fotoGedungUrl,
                fotoGedungFileId = overrideItem?.fotoGedungFileId ?: custom.fotoGedungFileId,
                tampilkanLogo = overrideItem?.tampilkanLogo ?: custom.tampilkanLogo,
                ukuranFontHeader = overrideItem?.ukuranFontHeader ?: custom.ukuranFontHeader,
                ukuranFontBody = overrideItem?.ukuranFontBody ?: custom.ukuranFontBody,
                tebalHeader = overrideItem?.tebalHeader ?: custom.tebalHeader,
                tebalBody = overrideItem?.tebalBody ?: custom.tebalBody,
                tampilkanGaris = overrideItem?.tampilkanGaris ?: custom.tampilkanGaris,
                footer = overrideItem?.footer ?: custom.footer,
                isDefaultItem = enumVal.kode == aktifKode && aktifId.isBlank(),
                aktifDiDaftar = overrideItem?.aktifDiDaftar ?: true,
                rataJudul = overrideItem?.rataJudul ?: custom.rataJudul,
                rataLabelLokasi = overrideItem?.rataLabelLokasi ?: custom.rataLabelLokasi,
                rataSubJudul = overrideItem?.rataSubJudul ?: custom.rataSubJudul,
                rataAlamat = overrideItem?.rataAlamat ?: custom.rataAlamat,
                extra = extra
            )
            base
        }.filter { it.aktifDiDaftar }.toMutableList()

        val mergedItems = (baseItems + extraCustomItems.filter { it.aktifDiDaftar }).map { item ->
            item.copy(isDefaultItem = isItemAktif(item, aktifId, aktifKode))
        }

        daftarItem.clear()
        daftarItem.addAll(mergedItems)
    }

    private fun simpanCustomItemsKeLokal(customOnly: List<ItemTemplateStruk>) {
        val arr = JSONArray()
        val editor = prefsList().edit()
        for (item in customOnly) {
            templateStore.simpanExtraTemplate(item.id, item.extra, userScopeKey)
            editor.putBoolean("extra_present_${item.id}", true)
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
                put("aktifDiDaftar", item.aktifDiDaftar)
            }
            arr.put(obj)
        }
        editor.putString("items_$userScopeKey", arr.toString()).apply()
    }

    private fun sinkronDariDbApi() {
        if (syncExecutor.isShutdown) return
        val scope = userScopeKey
        syncExecutor.execute {
            val rootObj = TemplateDbSyncClient.fetchTemplatesJson(scope, scope) ?: return@execute
            val state = TemplateDbSyncClient.parseTemplatesResponse(rootObj) ?: return@execute

            val existingById = bacaCustomItemsDariPrefs().associateBy { it.id }
            val remoteCustom = state.items.map { remote ->
                val jenis = TemplateStrukKeluar.fromKode(remote.jenisKode)
                ItemTemplateStruk(
                    id = remote.id,
                    namaTemplate = remote.namaTemplate.ifBlank { jenis.labelTampilan },
                    jenisTemplate = jenis,
                    judul = remote.judul,
                    labelLokasi = remote.labelLokasi,
                    subJudulDokumen = remote.subJudulDokumen,
                    alamatGedung = remote.alamatGedung,
                    kodeGate = remote.kodeGate.ifBlank { jenis.kodeGateDefault },
                    labelTiket = remote.labelTiket.ifBlank { jenis.labelTiketDefault },
                    prefixTiket = templateStore.normalisasiPrefixTiket(remote.prefixTiket, jenis.prefixTiketDefault),
                    modeGenerateTiket = templateStore.normalisasiModeTiket(
                        remote.modeGenerateTiket.ifBlank { jenis.modeTiketDefault }
                    ),
                    catatanTambahan = remote.catatanTambahan,
                    fotoGedungBase64 = remote.fotoGedungBase64,
                    fotoGedungUrl = remote.fotoGedungUrl,
                    fotoGedungFileId = remote.fotoGedungFileId,
                    tampilkanLogo = remote.tampilkanLogo,
                    ukuranFontHeader = templateStore.normalisasiFontSize(remote.ukuranFontHeader, 16),
                    ukuranFontBody = templateStore.normalisasiFontSize(remote.ukuranFontBody, 12),
                    tebalHeader = remote.tebalHeader,
                    tebalBody = remote.tebalBody,
                    tampilkanGaris = remote.tampilkanGaris,
                    footer = remote.footer,
                    isDefaultItem = remote.isDefaultItem,
                    aktifDiDaftar = existingById[remote.id]?.aktifDiDaftar ?: true,
                    rataJudul = remote.rataJudul,
                    rataLabelLokasi = remote.rataLabelLokasi,
                    rataSubJudul = remote.rataSubJudul,
                    rataAlamat = remote.rataAlamat,
                    extra = remote.extra
                )
            }

            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                val listPrefs = getSharedPreferences("eparkir_template_list_$scope", MODE_PRIVATE)
                val localUpdatedAt = listPrefs.getLong("last_local_sync_ms", 0L)
                val remoteUpdatedAt = rootObj.optLong("updatedAt", 0L)
                val hasLocalItems = bacaCustomItemsDariPrefs().isNotEmpty()

                if (hasLocalItems && localUpdatedAt > remoteUpdatedAt && remoteUpdatedAt > 0L) {
                    return@runOnUiThread
                }

                val activeCustom = state.activeCustom
                if (activeCustom != null) {
                    if (state.activeTemplateId.isNotBlank()) {
                        templateStore.simpanIdTemplateAktif(state.activeTemplateId, scope)
                        templateStore.simpanExtraTemplate(state.activeTemplateId, activeCustom.extra, scope)
                    }
                    templateStore.simpanTemplateAktif(activeCustom.template, scope)
                    templateStore.simpanCustomTemplate(activeCustom, scope)
                }
                if (remoteCustom.isNotEmpty() || !hasLocalItems) {
                    simpanCustomItemsKeLokal(remoteCustom)
                    if (remoteUpdatedAt > 0L) {
                        listPrefs.edit().putLong("last_local_sync_ms", remoteUpdatedAt).apply()
                    }
                }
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

            val flags = buildList {
                add("${item.extra.lebarKertasMm}mm")
                add("Copy:${item.extra.jumlahCopy}")
                add("Garis:${item.extra.karakterGaris}")
                if (item.extra.modeRingkas) add("Ringkas")
                if (item.extra.tampilkanShift) add("Shift")
                if (item.extra.tampilkanRincianTarif) add("Rincian")
                if (item.extra.autoCut) add("AutoCut")
            }.joinToString(" • ")

            val tvExtra = TextView(this).apply {
                text = flags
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
        val scope = userScopeKey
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
        templateStore.simpanTemplateAktif(item.jenisTemplate, scope)
        templateStore.simpanIdTemplateAktif(item.id, scope)
        templateStore.simpanCustomTemplate(custom, scope)
        templateStore.simpanExtraTemplate(item.id, item.extra, scope)
        prefsList().edit()
            .putBoolean("extra_present_${item.id}", true)
            .putLong("last_local_sync_ms", nowMillis)
            .apply()

        val payload = TemplateDbSyncClient.buildActivePayload(
            lokasiKey = scope,
            namaLokasi = custom.labelLokasi.ifBlank { item.namaTemplate },
            custom = custom,
            updatedAt = nowMillis,
            activeTemplateId = item.id
        )
        if (!syncExecutor.isShutdown) {
            syncExecutor.execute {
                TemplateDbSyncClient.postActivePayload(scope, payload, scope)
            }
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
        val currentCustom = bacaCustomItemsDariPrefs()
        val scopePrefs = prefsList()
        val scope = userScopeKey
        val nowMillis = System.currentTimeMillis()

        if (item.id.startsWith("bawaan_")) {
            templateStore.resetTemplateKeDefault(item.jenisTemplate, scope)
            templateStore.hapusExtraTemplate(item.id, scope)
            templateStore.hapusExtraTemplate("override_${item.jenisTemplate.kode}", scope)
            scopePrefs.edit()
                .remove("extra_present_${item.id}")
                .putLong("last_local_sync_ms", nowMillis)
                .apply()
            val sisaCustom = currentCustom.filterNot { it.id == "override_${item.jenisTemplate.kode}" }
            simpanCustomItemsKeLokal(sisaCustom)
            if (templateStore.ambilIdTemplateAktif(scope) == item.id) {
                templateStore.simpanIdTemplateAktif("", scope)
            }
            val overrideId = "override_${item.jenisTemplate.kode}"
            if (!syncExecutor.isShutdown) {
                syncExecutor.execute {
                    TemplateDbSyncClient.deleteItem(scope, overrideId, scope)
                }
            }
        } else {
            val sisaCustom = currentCustom.filterNot { it.id == item.id }
            simpanCustomItemsKeLokal(sisaCustom)
            templateStore.hapusExtraTemplate(item.id, scope)
            scopePrefs.edit()
                .remove("extra_present_${item.id}")
                .putLong("last_local_sync_ms", nowMillis)
                .apply()
            if (templateStore.ambilIdTemplateAktif(scope) == item.id) {
                templateStore.simpanIdTemplateAktif("", scope)
            }
            val idHapus = item.id
            if (!syncExecutor.isShutdown) {
                syncExecutor.execute {
                    TemplateDbSyncClient.deleteItem(scope, idHapus, scope)
                }
            }
        }
        muatDaftarLokal()
        renderDaftar()
        Toast.makeText(this, "Template dihapus", Toast.LENGTH_SHORT).show()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
