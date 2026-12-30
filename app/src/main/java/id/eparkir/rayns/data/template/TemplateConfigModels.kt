package id.eparkir.rayns.data.template

enum class TemplateAlign(val label: String) {
    LEFT("Rata Kiri"),
    CENTER("Tengah"),
    RIGHT("Rata Kanan")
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
    val showDuration: Boolean = true,
    val showCardInfo: Boolean = true,
    val showFooter: Boolean = true
)

data class TemplateLabelsConfig(
    val operatorLabel: String = "Kasir",
    val entryTimeLabel: String = "Masuk",
    val exitTimeLabel: String = "Keluar",
    val gateInLabel: String = "Gate In",
    val gateOutLabel: String = "Gate Out",
    val plateLabel: String = "No. Polisi",
    val durationLabel: String = "Durasi",
    val feeLabel: String = "Biaya Parkir",
    val penaltyLabel: String = "Denda",
    val penaltyNoteHint: String = "Catatan Denda / Verifikasi",
    val cashLabel: String = "Tunai",
    val qrisLabel: String = "QRIS"
)

data class TemplatePaymentConfig(
    val cashEnabled: Boolean = true,
    val cashSampleReceived: String = "",
    val qrisEnabled: Boolean = true,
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
    val dividerAfterLocation: Boolean = true,
    val dividerAfterDuration: Boolean = true,
    val showLogo: Boolean = true,
    val logoUri: String = ""
)

data class TemplateEditorConfig(
    val mode: String = "EXIT", // "ENTRY" | "EXIT"
    val templateName: String = "",
    val templateType: String = "Mall 3 (Sewa, Pajak & Total)",
    val headerText: String = "",
    val headerAlign: TemplateAlign = TemplateAlign.CENTER,
    val subHeaderText: String = "",
    val subHeaderAlign: TemplateAlign = TemplateAlign.CENTER,
    val locationAlign: TemplateAlign = TemplateAlign.CENTER,
    val addressText: String = "",
    val addressAlign: TemplateAlign = TemplateAlign.CENTER,
    val docSubtitleText: String = "STRUK PEMBAYARAN",
    val docSubtitleAlign: TemplateAlign = TemplateAlign.LEFT,
    val gateInText: String = "GATE-IN",
    val gateOutText: String = "GATE-OUT",
    val samplePlate: String = "B 1234 XYZ",
    val footerText: String = "",
    val style: TemplateStyleConfig = TemplateStyleConfig(),
    val columns: TemplateColumnsConfig = TemplateColumnsConfig(
        showDuration = false,
        showCardInfo = false
    ),
    val labels: TemplateLabelsConfig = TemplateLabelsConfig(),
    val payment: TemplatePaymentConfig = TemplatePaymentConfig()
)
