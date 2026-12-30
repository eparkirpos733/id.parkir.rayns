package id.eparkir.rayns.navigation

import android.content.Context
import android.content.Intent
import id.eparkir.rayns.auth.WorkerApiConfig
import id.eparkir.rayns.ui.payment.PaymentMethodsActivity
import id.eparkir.rayns.ui.printer.PrinterConfigActivity
import id.eparkir.rayns.ui.profile.ProfilOperatorActivity
import id.eparkir.rayns.ui.tariff.MasterTarifActivity
import id.eparkir.rayns.ui.template.EntryTemplateActivity

object PosRouteRegistry {

    data class OperatorContext(
        val uid: String,
        val email: String,
        val username: String,
        val fullName: String,
        val fotoPath: String = "",
        val fotoUrl: String = ""
    )

    fun intentFor(
        context: Context,
        menuKey: String,
        operator: OperatorContext
    ): Intent? = when (menuKey) {
        "nav_master_tarif" -> Intent(context, MasterTarifActivity::class.java).apply {
            putExtra("UID_OPERATOR", operator.uid)
            putExtra("EMAIL_AKUN", operator.email)
            putExtra("NAMA_OPERATOR", operator.fullName)
        }
        "nav_template_struk" -> Intent(context, EntryTemplateActivity::class.java).apply {
            putExtra("UID_OPERATOR", operator.uid)
            putExtra("EMAIL_AKUN", operator.email)
            putExtra("NAMA_OPERATOR", operator.fullName)
        }
        "nav_pengaturan_pembayaran" -> Intent(context, PaymentMethodsActivity::class.java).apply {
            putExtra("UID_OPERATOR", operator.uid)
            putExtra("EMAIL_AKUN", operator.email)
            putExtra("NAMA_OPERATOR", operator.fullName)
        }
        "nav_profil_operator" -> Intent(context, ProfilOperatorActivity::class.java).apply {
            putExtra("NAMA_OPERATOR", operator.fullName)
            putExtra("EMAIL_AKUN", operator.email)
            putExtra("FOTO_PROFIL_PATH", operator.fotoPath)
            putExtra("FOTO_PROFIL_URL", operator.fotoUrl)
        }
        "nav_perangkat_printer" -> Intent(context, PrinterConfigActivity::class.java).apply {
            putExtra(PrinterConfigActivity.EXTRA_UID, operator.uid)
            putExtra(PrinterConfigActivity.EXTRA_EMAIL, operator.email)
            putExtra(PrinterConfigActivity.EXTRA_USERNAME, operator.username)
            putExtra(PrinterConfigActivity.EXTRA_FULL_NAME, operator.fullName)
            putExtra(PrinterConfigActivity.EXTRA_WORKER_BASE_URL, WorkerApiConfig.BASE_URL)
        }
        else -> null
    }
}
