package id.eparkir.rayns.template

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.card.MaterialCardView
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import id.eparkir.rayns.PosHeaderController
import id.eparkir.rayns.R
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.Executors

data class ItemTemplateStruk(
    val id: String,
    val namaTemplate: String,
    val jenisTemplate: TemplateStrukKeluar,
    val judul: String,
    val labelLokasi: String,
    val alamatGedung: String = "",
    val catatanTambahan: String = "",
    val fotoGedungBase64: String = "",
    val footer: String,
    val isDefaultItem: Boolean = false,
    val rataJudul: PerataanTeksStruk = PerataanTeksStruk.LEFT,
    val rataLabelLokasi: PerataanTeksStruk = PerataanTeksStruk.LEFT,
    val rataAlamat: PerataanTeksStruk = PerataanTeksStruk.LEFT
)

class DaftarTemplateStrukActivity : AppCompatActivity() {

    private lateinit var templateStore: TemplateStrukStore
    private lateinit var containerDaftar: LinearLayout
    private val daftarItem = mutableListOf<ItemTemplateStruk>()

    private var userScopeKey: String = "guest"
    private val database by lazy { FirebaseDatabase.getInstance() }
    private val syncExecutor = Executors.newSingleThreadExecutor()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_daftar_template_struk)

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
        sinkronDariFirebase()
        sinkronDariDbApi()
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

    private fun refItemsFirebase() = database
        .getReference("template_struk_config")
        .child(userScopeKey)
        .child("items")

    private fun prefsList() = getSharedPreferences("eparkir_template_list_$userScopeKey", MODE_PRIVATE)

    private fun muatDaftarLokal() {
        val aktifKode = templateStore.ambilTemplateAktif().kode
        val baseItems = TemplateStrukKeluar.entries.map { enumVal ->
            val custom = templateStore.ambilCustomTemplate(enumVal)
            ItemTemplateStruk(
                id = "bawaan_${enumVal.kode}",
                namaTemplate = enumVal.labelTampilan,
                jenisTemplate = enumVal,
                judul = custom.judul,
                labelLokasi = custom.labelLokasi,
                alamatGedung = custom.alamatGedung,
                catatanTambahan = custom.catatanTambahan,
                fotoGedungBase64 = custom.fotoGedungBase64,
                footer = custom.footer,
                isDefaultItem = enumVal.kode == aktifKode,
                rataJudul = custom.rataJudul,
                rataLabelLokasi = custom.rataLabelLokasi,
                rataAlamat = custom.rataAlamat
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
                baseItems.add(
                    ItemTemplateStruk(
                        id = id,
                        namaTemplate = obj.optString("namaTemplate").ifBlank { jenis.labelTampilan },
                        jenisTemplate = jenis,
                        judul = obj.optString("judul"),
                        labelLokasi = obj.optString("labelLokasi"),
                        alamatGedung = obj.optString("alamatGedung"),
                        catatanTambahan = obj.optString("catatanTambahan"),
                        fotoGedungBase64 = obj.optString("fotoGedungBase64"),
                        footer = obj.optString("footer"),
                        isDefaultItem = obj.optBoolean("isDefaultItem", false),
                        rataJudul = PerataanTeksStruk.fromKode(obj.optString("rataJudul")),
                        rataLabelLokasi = PerataanTeksStruk.fromKode(obj.optString("rataLabelLokasi")),
                        rataAlamat = PerataanTeksStruk.fromKode(obj.optString("rataAlamat"))
                    )
                )
            }
        } catch (_: Exception) {
            // Abaikan JSON lokal yang tidak valid
        }

        daftarItem.clear()
        daftarItem.addAll(baseItems)
    }

    private fun simpanCustomItemsKeLokal(customOnly: List<ItemTemplateStruk>) {
        val arr = JSONArray()
        for (item in customOnly) {
            val obj = JSONObject().apply {
                put("id", item.id)
                put("namaTemplate", item.namaTemplate)
                put("jenisKode", item.jenisTemplate.kode)
                put("judul", item.judul)
                put("labelLokasi", item.labelLokasi)
                put("alamatGedung", item.alamatGedung)
                put("catatanTambahan", item.catatanTambahan)
                put("fotoGedungBase64", item.fotoGedungBase64)
                put("footer", item.footer)
                put("rataJudul", item.rataJudul.kode)
                put("rataLabelLokasi", item.rataLabelLokasi.kode)
                put("rataAlamat", item.rataAlamat.kode)
                put("isDefaultItem", item.isDefaultItem)
            }
            arr.put(obj)
        }
        prefsList().edit().putString("items_$userScopeKey", arr.toString()).apply()
    }

    private fun sinkronDariFirebase() {
        refItemsFirebase().addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (!snapshot.exists()) return
                val remoteCustom = mutableListOf<ItemTemplateStruk>()
                for (child in snapshot.children) {
                    val id = child.key.orEmpty().trim()
                    if (id.isBlank()) continue
                    val namaTemplate = child.child("namaTemplate").getValue(String::class.java).orEmpty()
                    val jenisKode = child.child("jenisKode").getValue(String::class.java)
                    val jenis = TemplateStrukKeluar.fromKode(jenisKode)
                    val judul = child.child("judul").getValue(String::class.java).orEmpty()
                    val labelLokasi = child.child("labelLokasi").getValue(String::class.java).orEmpty()
                    val alamatGedung = child.child("alamatGedung").getValue(String::class.java).orEmpty()
                    val catatanTambahan = child.child("catatanTambahan").getValue(String::class.java).orEmpty()
                    val fotoGedungBase64 = child.child("fotoGedungBase64").getValue(String::class.java).orEmpty()
                    val footer = child.child("footer").getValue(String::class.java).orEmpty()
                    val rataJudul = PerataanTeksStruk.fromKode(child.child("rataJudul").getValue(String::class.java))
                    val rataLabelLokasi = PerataanTeksStruk.fromKode(child.child("rataLabelLokasi").getValue(String::class.java))
                    val rataAlamat = PerataanTeksStruk.fromKode(child.child("rataAlamat").getValue(String::class.java))
                    val isDefault = child.child("isDefaultItem").getValue(Boolean::class.java) ?: false

                    remoteCustom.add(
                        ItemTemplateStruk(
                            id = id,
                            namaTemplate = namaTemplate.ifBlank { jenis.labelTampilan },
                            jenisTemplate = jenis,
                            judul = judul,
                            labelLokasi = labelLokasi,
                            alamatGedung = alamatGedung,
                            catatanTambahan = catatanTambahan,
                            fotoGedungBase64 = fotoGedungBase64,
                            footer = footer,
                            isDefaultItem = isDefault,
                            rataJudul = rataJudul,
                            rataLabelLokasi = rataLabelLokasi,
                            rataAlamat = rataAlamat
                        )
                    )
                }
                simpanCustomItemsKeLokal(remoteCustom)
                if (!isFinishing && !isDestroyed) {
                    muatDaftarLokal()
                    renderDaftar()
                }
            }

            override fun onCancelled(error: DatabaseError) {
                // Tetap gunakan data lokal
            }
        })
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
                val jenisKode = obj.optString("jenis_kode")
                val jenis = TemplateStrukKeluar.fromKode(jenisKode)
                remoteCustom.add(
                    ItemTemplateStruk(
                        id = id,
                        namaTemplate = obj.optString("nama_template").ifBlank { jenis.labelTampilan },
                        jenisTemplate = jenis,
                        judul = obj.optString("judul"),
                        labelLokasi = obj.optString("label_lokasi"),
                        alamatGedung = obj.optString("alamat_gedung"),
                        catatanTambahan = obj.optString("catatan_tambahan"),
                        fotoGedungBase64 = obj.optString("foto_gedung_base64"),
                        footer = obj.optString("footer"),
                        isDefaultItem = obj.optInt("is_default_item", 0) == 1,
                        rataJudul = PerataanTeksStruk.fromKode(
                            obj.optString("rata_judul").ifBlank { obj.optString("rataJudul") }
                        ),
                        rataLabelLokasi = PerataanTeksStruk.fromKode(
                            obj.optString("rata_label_lokasi").ifBlank { obj.optString("rataLabelLokasi") }
                        ),
                        rataAlamat = PerataanTeksStruk.fromKode(
                            obj.optString("rata_alamat").ifBlank { obj.optString("rataAlamat") }
                        )
                    )
                )
            }

            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                if (activeObj != null) {
                    val activeKode = activeObj.optString("active_template_kode")
                        .ifBlank { activeObj.optString("template_kode") }
                    if (activeKode.isNotBlank()) {
                        val tpl = TemplateStrukKeluar.fromKode(activeKode)
                        templateStore.simpanTemplateAktif(tpl)
                        templateStore.simpanCustomTemplate(
                            CustomTemplateStruk(
                                template = tpl,
                                judul = activeObj.optString("judul").ifBlank { tpl.judulDefault },
                                labelLokasi = activeObj.optString("label_lokasi").ifBlank { tpl.labelLokasiDefault },
                                alamatGedung = activeObj.optString("alamat_gedung"),
                                catatanTambahan = activeObj.optString("catatan_tambahan"),
                                fotoGedungBase64 = activeObj.optString("foto_gedung_base64"),
                                footer = activeObj.optString("footer").ifBlank { tpl.footerDefault },
                                rataJudul = PerataanTeksStruk.fromKode(
                                    activeObj.optString("rata_judul").ifBlank { activeObj.optString("rataJudul") }
                                ),
                                rataLabelLokasi = PerataanTeksStruk.fromKode(
                                    activeObj.optString("rata_label_lokasi").ifBlank { activeObj.optString("rataLabelLokasi") }
                                ),
                                rataAlamat = PerataanTeksStruk.fromKode(
                                    activeObj.optString("rata_alamat").ifBlank { activeObj.optString("rataAlamat") }
                                )
                            )
                        )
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
                ).apply {
                    if (index > 0) topMargin = dp(10)
                }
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
                text = "Header: ${item.judul.ifBlank { "-" }}"
                setTextColor(Color.parseColor("#CBD5E1"))
                textSize = 12f
                setPadding(0, dp(3), 0, 0)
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
            colText.addView(tvFooter)
            row.addView(colText)
            row.addView(badge)
            card.addView(row)
            containerDaftar.addView(card)
        }
    }

    private fun tampilkanOpsiItem(item: ItemTemplateStruk) {
        val opsi = arrayOf("Edit Template", "Hapus Template")
        AlertDialog.Builder(this)
            .setTitle(item.namaTemplate)
            .setItems(opsi) { _, which ->
                when (which) {
                    0 -> bukaHalamanEdit(item)
                    1 -> konfirmasiHapusItem(item)
                }
            }
            .show()
    }

    private fun bukaHalamanEdit(item: ItemTemplateStruk) {
        val intentEdit = Intent(this, PengaturanTemplateStrukActivity::class.java).apply {
            putExtra("TEMPLATE_ITEM_ID", item.id)
            putExtra("NAMA_TEMPLATE", item.namaTemplate)
            putExtra("JENIS_TEMPLATE_KODE", item.jenisTemplate.kode)
            putExtra("JUDUL_TEMPLATE", item.judul)
            putExtra("LABEL_LOKASI_TEMPLATE", item.labelLokasi)
            putExtra("ALAMAT_GEDUNG_TEMPLATE", item.alamatGedung)
            putExtra("CATATAN_TAMBAHAN_TEMPLATE", item.catatanTambahan)
            putExtra("FOTO_GEDUNG_B64_TEMPLATE", item.fotoGedungBase64)
            putExtra("FOOTER_TEMPLATE", item.footer)
            putExtra("RATA_JUDUL_TEMPLATE", item.rataJudul.kode)
            putExtra("RATA_LABEL_LOKASI_TEMPLATE", item.rataLabelLokasi.kode)
            putExtra("RATA_ALAMAT_TEMPLATE", item.rataAlamat.kode)
        }
        startActivity(intentEdit)
    }

    private fun konfirmasiHapusItem(item: ItemTemplateStruk) {
        AlertDialog.Builder(this)
            .setTitle("Hapus Template")
            .setMessage("Yakin ingin menghapus template \"${item.namaTemplate}\"?")
            .setPositiveButton("Hapus") { _, _ ->
                hapusItem(item)
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun hapusItem(item: ItemTemplateStruk) {
        if (item.id.startsWith("bawaan_")) {
            templateStore.resetTemplateKeDefault(item.jenisTemplate)
            database.getReference("template_struk_config")
                .child(userScopeKey)
                .child("active")
                .removeValue()
            TemplateDbSyncClient.deleteActive(userScopeKey)
        } else {
            val sisaCustom = daftarItem.filter { !it.id.startsWith("bawaan_") && it.id != item.id }
            simpanCustomItemsKeLokal(sisaCustom)
            refItemsFirebase().child(item.id).removeValue()
            TemplateDbSyncClient.deleteItem(userScopeKey, item.id)
        }

        muatDaftarLokal()
        renderDaftar()
        Toast.makeText(this, "Template dihapus", Toast.LENGTH_SHORT).show()
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }
}
