package id.eparkir.rayns.data.template

import androidx.annotation.StringRes
import id.eparkir.rayns.R

enum class TemplateAlign(@StringRes val labelRes: Int) {
    LEFT(R.string.tpl_align_left),
    CENTER(R.string.tpl_align_center),
    RIGHT(R.string.tpl_align_right)
}

data class TemplateColumnsConfig(
    val showHeader: Boolean = true,
    val showSubHeader: Boolean = true,
    val showLocation: Boolean = false,
    val showAddress: Boolean = false,
    val showDocSubtitle: Boolean = false,
    val showTicketCode: Boolean = true,
    val showGateInOut: Boolean = true,
    val showOperator: Boolean = true,
    val showPlateAndVehicle: Boolean = true,
    val showDuration: Boolean = false,
    val showCardInfo: Boolean = false,
    val showFooter: Boolean = true
)

data class TemplateLabelsConfig(
    val operatorLabel: String = "",
    val entryTimeLabel: String = "",
    val exitTimeLabel: String = "",
    val gateInLabel: String = "",
    val gateOutLabel: String = "",
    val plateLabel: String = "",
    val durationLabel: String = "",
    val feeLabel: String = "",
    val penaltyLabel: String = "",
    val penaltyNoteHint: String = "",
    val cashLabel: String = "",
    val qrisLabel: String = ""
)

data class TemplatePaymentConfig(
    val cashEnabled: Boolean = false,
    val cashSampleReceived: String = "",
    val qrisEnabled: Boolean = false,
    val qrisSampleMerchant: String = "",
    val cardSampleInitialBalance: String = "",
    val cardSampleDeducted: String = ""
)

data class TemplateStyleConfig(
    val paperWidthMm: Int = 58,
    val fontHeaderSp: Int = 20,
    val fontBodySp: Int = 12,
    val titleFontSp: Int = 16,
    val titleBold: Boolean = true,
    val subTitleFontSp: Int = 14,
    val subTitleBold: Boolean = false,
    val docTitleFontSp: Int = 14,
    val docTitleBold: Boolean = false,
    val boldHeader: Boolean = true,
    val boldBody: Boolean = false,
    val showDivider: Boolean = false,
    val dividerAfterLocation: Boolean = false,
    val dividerAfterDuration: Boolean = false,
    val showLogo: Boolean = true,
    val logoUri: String = ""
)

data class TemplateEditorConfig(
    val mode: String = "ENTRY",
    val templateName: String = "",
    val templateType: String = "",
    val headerText: String = "",
    val headerAlign: TemplateAlign = TemplateAlign.CENTER,
    val subHeaderText: String = "",
    val subHeaderAlign: TemplateAlign = TemplateAlign.CENTER,
    val locationAlign: TemplateAlign = TemplateAlign.CENTER,
    val addressText: String = "",
    val addressAlign: TemplateAlign = TemplateAlign.CENTER,
    val docSubtitleText: String = "",
    val docSubtitleAlign: TemplateAlign = TemplateAlign.LEFT,
    val gateInText: String = "",
    val gateOutText: String = "",
    val samplePlate: String = "",
    val footerText: String = "",
    val style: TemplateStyleConfig = TemplateStyleConfig(),
    val columns: TemplateColumnsConfig = TemplateColumnsConfig(),
    val labels: TemplateLabelsConfig = TemplateLabelsConfig(),
    val payment: TemplatePaymentConfig = TemplatePaymentConfig()
)
