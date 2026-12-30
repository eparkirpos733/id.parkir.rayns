package id.eparkir.rayns.ui.template

import android.content.Context
import id.eparkir.rayns.R
import id.eparkir.rayns.data.template.EntryTemplatePrintData

object EntryTemplateLabels {
    fun fromContext(
        context: Context,
        brandName: String,
        address: String,
        ticketNo: String,
        gateName: String,
        operatorName: String,
        plateNumber: String,
        vehicleType: String,
        entryTimeFormatted: String,
        memberId: String? = null,
        memberName: String? = null,
        memberExpiredAt: String? = null,
        checkInBaseUrl: String = ""
    ): EntryTemplatePrintData = EntryTemplatePrintData(
        brandName = brandName,
        address = address,
        ticketNo = "${context.getString(R.string.entry_tpl_lbl_ticket)} $ticketNo",
        gateName = "${context.getString(R.string.entry_tpl_lbl_gate)} $gateName",
        operatorName = "${context.getString(R.string.entry_tpl_lbl_operator)} $operatorName",
        plateNumber = "${context.getString(R.string.entry_tpl_lbl_plate)} $plateNumber",
        vehicleType = "${context.getString(R.string.entry_tpl_lbl_vehicle)} $vehicleType",
        entryTimeFormatted = "${context.getString(R.string.entry_tpl_lbl_time)} $entryTimeFormatted",
        memberId = memberId?.let { "${context.getString(R.string.entry_tpl_lbl_member)} $it" },
        memberName = memberName,
        memberExpiredAt = memberExpiredAt?.let { "${context.getString(R.string.entry_tpl_lbl_exp)} $it" },
        checkInBaseUrl = checkInBaseUrl
    )
}
