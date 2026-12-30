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
        ticketNo = ticketNo,
        gateName = gateName,
        operatorName = operatorName,
        plateNumber = plateNumber,
        vehicleType = vehicleType,
        entryTimeFormatted = entryTimeFormatted,
        labelTicket = context.getString(R.string.entry_tpl_lbl_ticket),
        labelGate = context.getString(R.string.entry_tpl_lbl_gate),
        labelOperator = context.getString(R.string.entry_tpl_lbl_operator),
        labelPlate = context.getString(R.string.entry_tpl_lbl_plate),
        labelVehicle = context.getString(R.string.entry_tpl_lbl_vehicle),
        labelEntryTime = context.getString(R.string.entry_tpl_lbl_time),
        labelMember = context.getString(R.string.entry_tpl_lbl_member),
        labelMemberExp = context.getString(R.string.entry_tpl_lbl_exp),
        memberId = memberId,
        memberName = memberName,
        memberExpiredAt = memberExpiredAt,
        checkInBaseUrl = checkInBaseUrl
    )
}
