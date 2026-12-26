package id.eparkir.rayns.navigation

import android.graphics.Color
import android.graphics.Rect
import android.graphics.Typeface
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.drawerlayout.widget.DrawerLayout
import id.eparkir.rayns.R

class DrawerPosController(
    private val drawerRoot: View,
    private val onMenuSelected: (String) -> Unit,
    private val onDrawerOpened: (() -> Unit)? = null
) {

    private val allMenuItems = listOf(
        "nav_dashboard" to R.id.item_nav_dashboard,
        "nav_gate_masuk" to R.id.item_nav_gate_masuk,
        "nav_gate_keluar" to R.id.item_nav_gate_keluar,
        "nav_kendaraan_area" to R.id.item_nav_kendaraan_area,
        "nav_member_langganan" to R.id.item_nav_member_langganan,
        "nav_tiket_hilang" to R.id.item_nav_tiket_hilang,
        "nav_koreksi_transaksi" to R.id.item_nav_koreksi_transaksi,
        "nav_riwayat_transaksi" to R.id.item_nav_riwayat_transaksi,
        "nav_rekap_shift" to R.id.item_nav_rekap_shift,
        "nav_laporan_periode" to R.id.item_nav_laporan_periode,
        "nav_master_tarif" to R.id.item_nav_master_tarif,
        "nav_template_struk" to R.id.item_nav_template_struk,
        "nav_pengaturan_pembayaran" to R.id.item_nav_pengaturan_pembayaran,
        "nav_perangkat_printer" to R.id.item_nav_perangkat_printer,
        "nav_profil_operator" to R.id.item_nav_profil_operator,
        "nav_logout" to R.id.item_nav_logout
    )

    init {
        val contentView = drawerRoot.findViewById<View>(R.id.drawer_root_content) ?: drawerRoot
        val density = contentView.resources.displayMetrics.density
        val basePadding = Rect(
            contentView.paddingLeft,
            contentView.paddingTop,
            contentView.paddingRight,
            contentView.paddingBottom
        )

        ViewCompat.setOnApplyWindowInsetsListener(drawerRoot) { _, insets ->
            val topInset = insets.getInsets(
                WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.displayCutout()
            ).top
            val bottomInset = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            contentView.updatePadding(
                left = basePadding.left,
                top = basePadding.top + topInset,
                right = basePadding.right,
                bottom = basePadding.bottom + bottomInset + (8 * density).toInt()
            )
            insets
        }
        drawerRoot.post { ViewCompat.requestApplyInsets(drawerRoot) }

        (drawerRoot.parent as? DrawerLayout)?.addDrawerListener(object : DrawerLayout.SimpleDrawerListener() {
            override fun onDrawerOpened(drawerView: View) {
                if (drawerView === drawerRoot) {
                    onDrawerOpened?.invoke()
                }
            }
        })
    }

    fun bind(activeMenuKey: String = "nav_dashboard") {
        setupCollapsibleGroup(
            headerId = R.id.header_group_member,
            containerId = R.id.container_group_member,
            arrowId = R.id.arrow_group_member
        )
        setupCollapsibleGroup(
            headerId = R.id.header_group_laporan,
            containerId = R.id.container_group_laporan,
            arrowId = R.id.arrow_group_laporan
        )
        setupCollapsibleGroup(
            headerId = R.id.header_group_master,
            containerId = R.id.container_group_master,
            arrowId = R.id.arrow_group_master
        )

        allMenuItems.forEach { (menuKey, viewId) ->
            drawerRoot.findViewById<TextView>(viewId)?.setOnClickListener {
                setActiveMenu(menuKey)
                onMenuSelected(menuKey)
            }
        }

        expandGroupIfContains(activeMenuKey)
        setActiveMenu(activeMenuKey)
    }

    fun setOperatorInfo(nama: String, email: String) {
        drawerRoot.findViewById<TextView>(R.id.tv_drawer_nama)?.text = nama
        drawerRoot.findViewById<TextView>(R.id.tv_drawer_email)?.text = email
    }

    private fun setupCollapsibleGroup(headerId: Int, containerId: Int, arrowId: Int) {
        val header = drawerRoot.findViewById<LinearLayout>(headerId) ?: return
        val container = drawerRoot.findViewById<LinearLayout>(containerId) ?: return
        val arrow = drawerRoot.findViewById<TextView>(arrowId)

        header.setOnClickListener {
            val isVisible = container.visibility == View.VISIBLE
            container.visibility = if (isVisible) View.GONE else View.VISIBLE
            arrow?.text = if (isVisible) "▸" else "▾"
        }
    }

    private fun expandGroupIfContains(menuKey: String) {
        when (menuKey) {
            "nav_member_langganan", "nav_tiket_hilang", "nav_koreksi_transaksi" -> {
                drawerRoot.findViewById<LinearLayout>(R.id.container_group_member)?.visibility = View.VISIBLE
                drawerRoot.findViewById<TextView>(R.id.arrow_group_member)?.text = "▾"
            }
            "nav_riwayat_transaksi", "nav_rekap_shift", "nav_laporan_periode" -> {
                drawerRoot.findViewById<LinearLayout>(R.id.container_group_laporan)?.visibility = View.VISIBLE
                drawerRoot.findViewById<TextView>(R.id.arrow_group_laporan)?.text = "▾"
            }
            "nav_master_tarif", "nav_template_struk", "nav_pengaturan_pembayaran",
            "nav_perangkat_printer", "nav_profil_operator" -> {
                drawerRoot.findViewById<LinearLayout>(R.id.container_group_master)?.visibility = View.VISIBLE
                drawerRoot.findViewById<TextView>(R.id.arrow_group_master)?.text = "▾"
            }
        }
    }

    fun setActiveMenu(activeKey: String) {
        allMenuItems.forEach { (menuKey, viewId) ->
            val tv = drawerRoot.findViewById<TextView>(viewId) ?: return@forEach
            val isActive = menuKey == activeKey
            if (isActive) {
                tv.setBackgroundColor(Color.parseColor("#1E293B"))
                tv.setTextColor(Color.parseColor("#F8FAFC"))
                tv.setTypeface(tv.typeface, Typeface.BOLD)
            } else {
                tv.setBackgroundColor(Color.TRANSPARENT)
                tv.setTextColor(
                    if (menuKey == "nav_logout") Color.parseColor("#FCA5A5")
                    else Color.parseColor("#E2E8F0")
                )
                tv.setTypeface(tv.typeface, Typeface.NORMAL)
            }
        }
    }
}
