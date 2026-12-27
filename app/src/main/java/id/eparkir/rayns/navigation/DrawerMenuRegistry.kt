package id.eparkir.rayns.navigation

import androidx.annotation.IdRes
import id.eparkir.rayns.R

object DrawerMenuRegistry {

    data class MenuItem(
        val key: String,
        @IdRes val viewId: Int,
        val isDestructive: Boolean = false
    )

    data class CollapsibleGroup(
        val key: String,
        @IdRes val headerId: Int,
        @IdRes val containerId: Int,
        @IdRes val arrowId: Int,
        val memberKeys: Set<String>
    )

    val items: List<MenuItem> = listOf(
        MenuItem("nav_dashboard", R.id.item_nav_dashboard),
        MenuItem("nav_gate_masuk", R.id.item_nav_gate_masuk),
        MenuItem("nav_gate_keluar", R.id.item_nav_gate_keluar),
        MenuItem("nav_kendaraan_area", R.id.item_nav_kendaraan_area),
        MenuItem("nav_member_langganan", R.id.item_nav_member_langganan),
        MenuItem("nav_tiket_hilang", R.id.item_nav_tiket_hilang),
        MenuItem("nav_koreksi_transaksi", R.id.item_nav_koreksi_transaksi),
        MenuItem("nav_riwayat_transaksi", R.id.item_nav_riwayat_transaksi),
        MenuItem("nav_rekap_shift", R.id.item_nav_rekap_shift),
        MenuItem("nav_laporan_periode", R.id.item_nav_laporan_periode),
        MenuItem("nav_master_tarif", R.id.item_nav_master_tarif),
        MenuItem("nav_template_struk", R.id.item_nav_template_struk),
        MenuItem("nav_pengaturan_pembayaran", R.id.item_nav_pengaturan_pembayaran),
        MenuItem("nav_perangkat_printer", R.id.item_nav_perangkat_printer),
        MenuItem("nav_profil_operator", R.id.item_nav_profil_operator),
        MenuItem("nav_logout", R.id.item_nav_logout, isDestructive = true)
    )

    val groups: List<CollapsibleGroup> = listOf(
        CollapsibleGroup(
            key = "member",
            headerId = R.id.header_group_member,
            containerId = R.id.container_group_member,
            arrowId = R.id.arrow_group_member,
            memberKeys = setOf("nav_member_langganan", "nav_tiket_hilang", "nav_koreksi_transaksi")
        ),
        CollapsibleGroup(
            key = "laporan",
            headerId = R.id.header_group_laporan,
            containerId = R.id.container_group_laporan,
            arrowId = R.id.arrow_group_laporan,
            memberKeys = setOf("nav_riwayat_transaksi", "nav_rekap_shift", "nav_laporan_periode")
        ),
        CollapsibleGroup(
            key = "master",
            headerId = R.id.header_group_master,
            containerId = R.id.container_group_master,
            arrowId = R.id.arrow_group_master,
            memberKeys = setOf(
                "nav_master_tarif",
                "nav_template_struk",
                "nav_pengaturan_pembayaran",
                "nav_perangkat_printer",
                "nav_profil_operator"
            )
        )
    )
}
