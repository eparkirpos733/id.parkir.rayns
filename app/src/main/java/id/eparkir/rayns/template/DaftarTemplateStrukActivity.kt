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
import java.util.concurrent.Executors

class DaftarTemplateStrukActivity : BaseActivity() {

    private lateinit var store: TemplateStrukStore
    private lateinit var containerDaftar: LinearLayout
    private val daftarProfil = mutableListOf<TemplateStrukDocument>()

    private val syncExecutor = Executors.newSingleThreadExecutor()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_daftar_template_struk)

        terapkanInsets()

        store = TemplateStrukStore(this)

        PosHeaderController(findViewById(R.id.headerPosRoot)).bind(
            title = "Template Struk Keluar",
            subtitle = "Kelola Profil Template v2",
            badgeText = "V2",
            isBackNavigation = true,
            onNavClick = { finish() }
        )

        containerDaftar = findViewById(R.id.containerDaftarTemplate)

        findViewById<Button>(R.id.btnTambahTemplate).setOnClickListener {
            val baru = store.createProfileFromPreset(
                preset = TemplateStrukKeluar.STANDAR_POS,
                namaProfil = "Profil Baru ${daftarProfil.size + 1}"
            )
            val intent = Intent(this, PengaturanTemplateStrukActivity::class.java).apply {
                putExtra("TEMPLATE_PROFILE_ID", baru.id)
            }
            startActivity(intent)
        }

        muatDaftarLokal()
        renderDaftar()
        sinkronDariDbApi()
    }

    override fun onResume() {
        super.onResume()
        muatDaftarLokal()
        renderDaftar()
    }

    override fun onDestroy() {
        syncExecutor.shutdownNow()
        super.onDestroy()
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

    private fun muatDaftarLokal() {
        daftarProfil.clear()
        daftarProfil.addAll(store.getAllProfiles())
    }

    private fun sinkronDariDbApi() {
        if (syncExecutor.isShutdown) return
        val scope = store.getActiveProfile().id.ifBlank { "default_v2" }
        syncExecutor.execute {
            val rootObj = TemplateDbSyncClient.fetchTemplatesJson(scope, scope) ?: return@execute
            val state = TemplateDbSyncClient.parseTemplatesResponseV2(rootObj) ?: return@execute

            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                state.items.forEach { remote ->
                    store.saveProfile(remote.document, setAsActive = false)
                }
                val activeDoc = state.activeDocument
                if (activeDoc != null) {
                    store.saveProfile(activeDoc, setAsActive = true)
                }
                muatDaftarLokal()
                renderDaftar()
            }
        }
    }

    private fun renderDaftar() {
        containerDaftar.removeAllViews()
        if (daftarProfil.isEmpty()) {
            val tvKosong = TextView(this).apply {
                text = "Belum ada profil template struk tersimpan."
                setTextColor(Color.parseColor("#94A3B8"))
                textSize = 13f
                setPadding(dp(12), dp(12), dp(12), dp(12))
            }
            containerDaftar.addView(tvKosong)
            return
        }

        val activeId = store.getActiveProfile().id

        daftarProfil.forEachIndexed { index, doc ->
            val isAktif = doc.id == activeId
            val card = MaterialCardView(this).apply {
                radius = dp(12).toFloat()
                cardElevation = 0f
                setCardBackgroundColor(Color.parseColor("#111827"))
                strokeColor = if (isAktif) Color.parseColor("#0284C7") else Color.parseColor("#1E293B")
                strokeWidth = dp(1)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { if (index > 0) topMargin = dp(10) }
                setOnClickListener { tampilkanOpsiProfil(doc) }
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
                text = doc.namaProfil
                setTextColor(Color.parseColor("#F8FAFC"))
                textSize = 14f
                setTypeface(typeface, Typeface.BOLD)
            }

            val judul = doc.identitas.judulHeader.effectiveLabel().ifBlank { "-" }
            val tvJudul = TextView(this).apply {
                text = "Header: $judul (H:${doc.formatHardware.ukuranFontHeader}sp / B:${doc.formatHardware.ukuranFontBody}sp)"
                setTextColor(Color.parseColor("#CBD5E1"))
                textSize = 12f
                setPadding(0, dp(3), 0, 0)
            }

            val gateInfo = doc.overrideAturan.gateKode.ifBlank { "ALL" }
            val sektorInfo = doc.modulSektor.sektorAktif.name
            val tvMeta = TextView(this).apply {
                text = "Gate: $gateInfo • Sektor: $sektorInfo • Preset: ${doc.presetKode}"
                setTextColor(Color.parseColor("#7DD3FC"))
                textSize = 11f
                setPadding(0, dp(2), 0, 0)
            }

            val flags = buildList {
                add("${doc.formatHardware.lebarKertasMm}mm")
                add("Copy:${doc.formatHardware.jumlahCopy}")
                add("Garis:${doc.formatHardware.karakterGaris}")
                if (doc.media.logoUtama.enabled) add("Logo")
                if (doc.media.qrCode.enabled) add("QR")
                if (doc.media.barcode1d.enabled) add("Barcode")
            }.joinToString(" • ")

            val tvExtra = TextView(this).apply {
                text = flags
                setTextColor(Color.parseColor("#64748B"))
                textSize = 11f
                setPadding(0, dp(2), 0, 0)
            }

            val footer = doc.tarifPembayaran.footer.effectiveLabel().ifBlank { "-" }
            val tvFooter = TextView(this).apply {
                text = "Footer: $footer"
                setTextColor(Color.parseColor("#94A3B8"))
                textSize = 12f
                setPadding(0, dp(2), 0, 0)
            }

            val badge = TextView(this).apply {
                text = if (isAktif) "AKTIF" else "EDIT / HAPUS"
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

    private fun tampilkanOpsiProfil(doc: TemplateStrukDocument) {
        AlertDialog.Builder(this)
            .setTitle(doc.namaProfil)
            .setItems(arrayOf("Jadikan Aktif", "Edit Template", "Hapus Profil")) { _, which ->
                when (which) {
                    0 -> jadikanAktif(doc)
                    1 -> bukaHalamanEdit(doc)
                    2 -> konfirmasiHapusProfil(doc)
                }
            }
            .show()
    }

    private fun jadikanAktif(doc: TemplateStrukDocument) {
        store.setActiveProfile(doc.id)
        val nowMillis = System.currentTimeMillis()
        val payload = TemplateDbSyncClient.buildActivePayloadFromDoc(
            lokasiKey = doc.id,
            doc = doc,
            updatedAt = nowMillis
        )
        if (!syncExecutor.isShutdown) {
            syncExecutor.execute {
                TemplateDbSyncClient.postActivePayload(doc.id, payload, doc.id)
            }
        }
        muatDaftarLokal()
        renderDaftar()
        Toast.makeText(this, "Template ${doc.namaProfil} diaktifkan", Toast.LENGTH_SHORT).show()
    }

    private fun bukaHalamanEdit(doc: TemplateStrukDocument) {
        val intentEdit = Intent(this, PengaturanTemplateStrukActivity::class.java).apply {
            putExtra("TEMPLATE_PROFILE_ID", doc.id)
        }
        startActivity(intentEdit)
    }

    private fun konfirmasiHapusProfil(doc: TemplateStrukDocument) {
        AlertDialog.Builder(this)
            .setTitle("Hapus Profil")
            .setMessage("Yakin ingin menghapus profil \"${doc.namaProfil}\"?")
            .setPositiveButton("Hapus") { _, _ -> hapusProfil(doc) }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun hapusProfil(doc: TemplateStrukDocument) {
        val deleted = store.deleteProfile(doc.id)
        if (!deleted) {
            Toast.makeText(this, "Profil default tidak bisa dihapus", Toast.LENGTH_SHORT).show()
            return
        }
        if (!syncExecutor.isShutdown) {
            val idHapus = doc.id
            syncExecutor.execute {
                TemplateDbSyncClient.deleteItem(idHapus, idHapus, idHapus)
            }
        }
        muatDaftarLokal()
        renderDaftar()
        Toast.makeText(this, "Profil dihapus", Toast.LENGTH_SHORT).show()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
