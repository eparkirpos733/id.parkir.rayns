package id.eparkir.rayns.data.payment

data class CheckoutPaymentOptions(
    val userId: String,
    val scopeKey: String,
    val enabledMethods: List<PaymentMethodType>,
    val selectedMethod: PaymentMethodType,
    val cashAutoChange: Boolean,
    val quickAmounts: List<Long>,
    val qrisMode: QrisMode,
    val qrisMerchantName: String,
    val qrisNmid: String,
    val qrisPayload: String,
    val qrisImageUrl: String,
    val qrisDynamicRef: String,
    val emoneyProviders: List<String>,
    val emoneyRequireRef: Boolean,
    val emoneyReceiptNote: String
)

data class CheckoutPaymentSubmission(
    val method: PaymentMethodType,
    val tariffAmount: Long,
    val cashReceived: Long? = null,
    val provider: String = "",
    val referenceNo: String = ""
) {
    fun cashChange(): Long {
        if (method != PaymentMethodType.CASH) return 0L
        val received = cashReceived ?: return 0L
        return (received - tariffAmount).coerceAtLeast(0L)
    }
}

object CheckoutPaymentHelper {

    fun buildOptions(config: PaymentMethodConfig): CheckoutPaymentOptions {
        val enabled = buildList {
            if (config.cashEnabled) add(PaymentMethodType.CASH)
            if (config.qrisEnabled) add(PaymentMethodType.QRIS)
            if (config.emoneyEnabled) add(PaymentMethodType.E_MONEY)
        }.ifEmpty { listOf(PaymentMethodType.CASH) }

        val selected = if (config.isMethodEnabled(config.defaultMethod)) {
            config.defaultMethod
        } else {
            enabled.first()
        }

        val quickAmounts = config.cashQuickAmounts
            .split(",")
            .mapNotNull { it.trim().replace(".", "").toLongOrNull() }
            .filter { it > 0L }
            .distinct()

        val providers = config.emoneyProviders
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()

        return CheckoutPaymentOptions(
            userId = config.userId,
            scopeKey = config.scopeKey,
            enabledMethods = enabled,
            selectedMethod = selected,
            cashAutoChange = config.cashAutoChange,
            quickAmounts = quickAmounts,
            qrisMode = config.qrisMode,
            qrisMerchantName = config.qrisMerchantName,
            qrisNmid = config.qrisNmid,
            qrisPayload = config.qrisPayload,
            qrisImageUrl = config.qrisImageUrl,
            qrisDynamicRef = config.qrisDynamicRef,
            emoneyProviders = providers,
            emoneyRequireRef = config.emoneyRequireRef,
            emoneyReceiptNote = config.emoneyReceiptNote
        )
    }

    fun validate(
        options: CheckoutPaymentOptions,
        submission: CheckoutPaymentSubmission
    ): String? {
        if (submission.method !in options.enabledMethods) {
            return "Metode pembayaran tidak aktif untuk akun ini"
        }
        return when (submission.method) {
            PaymentMethodType.CASH -> {
                if (options.cashAutoChange) {
                    val received = submission.cashReceived
                    if (received == null || received < submission.tariffAmount) {
                        "Uang diterima kurang dari tarif"
                    } else null
                } else null
            }
            PaymentMethodType.QRIS -> {
                when (options.qrisMode) {
                    QrisMode.STATIC -> {
                        if (options.qrisImageUrl.isBlank() && options.qrisPayload.isBlank()) {
                            "QRIS Statis belum dikonfigurasi di akun ini"
                        } else null
                    }
                    QrisMode.DYNAMIC -> {
                        if (options.qrisDynamicRef.isBlank()) {
                            "Referensi QRIS Dinamis belum dikonfigurasi"
                        } else null
                    }
                }
            }
            PaymentMethodType.E_MONEY -> {
                if (options.emoneyRequireRef && submission.referenceNo.isBlank()) {
                    "Nomor referensi / trace wajib diisi"
                } else null
            }
        }
    }
}
