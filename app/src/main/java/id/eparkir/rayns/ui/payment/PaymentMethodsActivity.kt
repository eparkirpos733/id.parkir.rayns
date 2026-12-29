package id.eparkir.rayns.ui.payment

import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.chip.Chip
import id.eparkir.rayns.BaseActivity
import id.eparkir.rayns.PosHeaderController
import id.eparkir.rayns.R
import id.eparkir.rayns.auth.WorkerApiConfig
import id.eparkir.rayns.data.auth.AuthSessionStore
import id.eparkir.rayns.data.payment.PaymentApiClient
import id.eparkir.rayns.data.payment.PaymentCacheStore
import id.eparkir.rayns.data.payment.PaymentMethodConfig
import id.eparkir.rayns.data.payment.PaymentMethodType
import id.eparkir.rayns.data.payment.PaymentSyncResult
import id.eparkir.rayns.data.payment.QrisMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

class PaymentMethodsActivity : BaseActivity() {

    private lateinit var sessionStore: AuthSessionStore
    private lateinit var cacheStore: PaymentCacheStore
    private lateinit var apiClient: PaymentApiClient

    private var currentUserId: String = ""
    private var currentConfig: PaymentMethodConfig = PaymentMethodConfig.empty("")
    private var isBindingUi: Boolean = false
    private var isBusy: Boolean = false

    // Header & Info Akun
    private lateinit var tvVersionBadge: TextView
    private lateinit var tvOperatorAccount: TextView
    private lateinit var tvUpdatedInfo: TextView
    private lateinit var btnSyncAccount: MaterialButton

    // Default method
    private lateinit var toggleDefaultMethod: MaterialButtonToggleGroup
    private lateinit var btnDefaultCash: MaterialButton
    private lateinit var btnDefaultQris: MaterialButton
    private lateinit var btnDefaultEmoney: MaterialButton

    // 1. CASH
    private lateinit var cbCashEnabled: MaterialCheckBox
    private lateinit var groupCashFields: LinearLayout
    private lateinit var cbCashAutoChange: MaterialCheckBox
    private lateinit var etCashQuickAmounts: EditText

    // 2. QRIS
    private lateinit var cbQrisEnabled: MaterialCheckBox
    private lateinit var groupQrisFields: LinearLayout
    private lateinit var rgQrisMode: RadioGroup
    private lateinit var rbQrisStatic: RadioButton
    private lateinit var rbQrisDynamic: RadioButton
    private lateinit var ivQrisPreview: ImageView
    private lateinit var btnUploadQris: MaterialButton
    private lateinit var btnRemoveQris: MaterialButton
    private lateinit var tvQrisUploadStatus: TextView
    private lateinit var etQrisMerchantName: EditText
    private lateinit var etQrisNmid: EditText
    private lateinit var etQrisPayload: EditText
    private lateinit var tvQrisDynamicRefLabel: TextView
    private lateinit var etQrisDynamicRef: EditText

    // 3. E_MONEY
    private lateinit var cbEmoneyEnabled: MaterialCheckBox
    private lateinit var groupEmoneyFields: LinearLayout
    private lateinit var chipEmoney: Chip
    private lateinit var chipFlazz: Chip
    private lateinit var chipBrizzi: Chip
    private lateinit var chipTapcash: Chip
    private lateinit var chipEwallet: Chip
    private lateinit var cbEmoneyRequireRef: MaterialCheckBox
    private lateinit var etEmoneyReceiptNote: EditText

    // Footer
    private lateinit var btnSavePayments: MaterialButton
    private lateinit var tvSyncStatus: TextView

    private val pickQrisImageLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            uploadSelectedQris(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_payment_methods)

        sessionStore = AuthSessionStore(applicationContext)
        cacheStore = PaymentCacheStore(applicationContext)
        apiClient = PaymentApiClient(
            baseUrl = WorkerApiConfig.BASE_URL,
            sessionStore = sessionStore
        )

        val user = sessionStore.getUser()
        currentUserId = user?.uid?.trim().orEmpty()
            .ifBlank { user?.id?.takeIf { it > 0L }?.toString().orEmpty() }
            .ifBlank { intent.getStringExtra("UID_OPERATOR").orEmpty().trim() }

        if (currentUserId.isBlank() || sessionStore.isTokenExpired()) {
            finish()
            return
        }

        bindViews()
        setupHeader()
        bindListeners()

        currentConfig = cacheStore.load(currentUserId)
        bindConfigToUi(currentConfig)
        tvSyncStatus.text = getString(R.string.payment_status_cached)

        fetchFromServer(showLoadingStatus = true)
    }

    private fun bindViews() {
        tvVersionBadge = findViewById(R.id.tvVersionBadge)
        tvOperatorAccount = findViewById(R.id.tvOperatorAccount)
        tvUpdatedInfo = findViewById(R.id.tvUpdatedInfo)
        btnSyncAccount = findViewById(R.id.btnSyncAccount)

        toggleDefaultMethod = findViewById(R.id.toggleDefaultMethod)
        btnDefaultCash = findViewById(R.id.btnDefaultCash)
        btnDefaultQris = findViewById(R.id.btnDefaultQris)
        btnDefaultEmoney = findViewById(R.id.btnDefaultEmoney)

        cbCashEnabled = findViewById(R.id.cbCashEnabled)
        groupCashFields = findViewById(R.id.groupCashFields)
        cbCashAutoChange = findViewById(R.id.cbCashAutoChange)
        etCashQuickAmounts = findViewById(R.id.etCashQuickAmounts)

        cbQrisEnabled = findViewById(R.id.cbQrisEnabled)
        groupQrisFields = findViewById(R.id.groupQrisFields)
        rgQrisMode = findViewById(R.id.rgQrisMode)
        rbQrisStatic = findViewById(R.id.rbQrisStatic)
        rbQrisDynamic = findViewById(R.id.rbQrisDynamic)
        ivQrisPreview = findViewById(R.id.ivQrisPreview)
        btnUploadQris = findViewById(R.id.btnUploadQris)
        btnRemoveQris = findViewById(R.id.btnRemoveQris)
        tvQrisUploadStatus = findViewById(R.id.tvQrisUploadStatus)
        etQrisMerchantName = findViewById(R.id.etQrisMerchantName)
        etQrisNmid = findViewById(R.id.etQrisNmid)
        etQrisPayload = findViewById(R.id.etQrisPayload)
        tvQrisDynamicRefLabel = findViewById(R.id.tvQrisDynamicRefLabel)
        etQrisDynamicRef = findViewById(R.id.etQrisDynamicRef)

        cbEmoneyEnabled = findViewById(R.id.cbEmoneyEnabled)
        groupEmoneyFields = findViewById(R.id.groupEmoneyFields)
        chipEmoney = findViewById(R.id.chipEmoney)
        chipFlazz = findViewById(R.id.chipFlazz)
        chipBrizzi = findViewById(R.id.chipBrizzi)
        chipTapcash = findViewById(R.id.chipTapcash)
        chipEwallet = findViewById(R.id.chipEwallet)
        cbEmoneyRequireRef = findViewById(R.id.cbEmoneyRequireRef)
        etEmoneyReceiptNote = findViewById(R.id.etEmoneyReceiptNote)

        btnSavePayments = findViewById(R.id.btnSavePayments)
        tvSyncStatus = findViewById(R.id.tvSyncStatus)
    }

    private fun setupHeader() {
        val user = sessionStore.getUser()
        val accountLabel = user?.email?.ifBlank { user.username }.orEmpty()
            .ifBlank { intent.getStringExtra("EMAIL_AKUN").orEmpty().trim() }
            .ifBlank { "USER_$currentUserId" }
        tvOperatorAccount.text = getString(R.string.payment_operator_label, accountLabel)

        val headerRoot = findViewById<View>(R.id.headerPosInclude) ?: return
        PosHeaderController(headerRoot).bind(
            title = getString(R.string.payment_title),
            subtitle = "USER_$currentUserId",
            badgeText = getString(R.string.payment_badge_sync),
            isBackNavigation = true,
            onNavClick = { finish() }
        )
        headerRoot.findViewById<TextView>(R.id.tvHeaderBadge)?.setOnClickListener {
            if (!isBusy) fetchFromServer(showLoadingStatus = true)
        }
    }

    private fun bindListeners() {
        btnSyncAccount.setOnClickListener {
            if (!isBusy) fetchFromServer(showLoadingStatus = true)
        }

        cbCashEnabled.setOnCheckedChangeListener { _, _ ->
            if (!isBindingUi) syncSectionStatesAndDefault()
        }
        cbQrisEnabled.setOnCheckedChangeListener { _, _ ->
            if (!isBindingUi) syncSectionStatesAndDefault()
        }
        cbEmoneyEnabled.setOnCheckedChangeListener { _, _ ->
            if (!isBindingUi) syncSectionStatesAndDefault()
        }

        rgQrisMode.setOnCheckedChangeListener { _, _ ->
            if (!isBindingUi) updateQrisModeVisibility()
        }

        btnUploadQris.setOnClickListener {
            if (!isBusy) pickQrisImageLauncher.launch("image/*")
        }

        btnRemoveQris.setOnClickListener {
            if (isBusy) return@setOnClickListener
            currentConfig = currentConfig.copy(qrisImageUrl = "", qrisImageFileId = "")
            ivQrisPreview.setImageDrawable(null)
            tvQrisUploadStatus.text = ""
        }

        btnSavePayments.setOnClickListener {
            if (!isBusy) saveToServer()
        }
    }

    private fun bindConfigToUi(config: PaymentMethodConfig) {
        isBindingUi = true
        try {
            tvVersionBadge.text = getString(R.string.payment_version_badge, config.version)
            val updatedText = config.updatedAt.ifBlank { "-" }
            val byName = config.updatedByName.ifBlank { "" }
            tvUpdatedInfo.text = getString(
                R.string.payment_updated_at,
                if (byName.isNotBlank()) "$updatedText • $byName" else updatedText
            )

            cbCashEnabled.isChecked = config.cashEnabled
            cbCashAutoChange.isChecked = config.cashAutoChange
            etCashQuickAmounts.setText(config.cashQuickAmounts)

            cbQrisEnabled.isChecked = config.qrisEnabled
            rbQrisStatic.isChecked = config.qrisMode == QrisMode.STATIC
            rbQrisDynamic.isChecked = config.qrisMode == QrisMode.DYNAMIC
            etQrisMerchantName.setText(config.qrisMerchantName)
            etQrisNmid.setText(config.qrisNmid)
            etQrisPayload.setText(config.qrisPayload)
            etQrisDynamicRef.setText(config.qrisDynamicRef)
            tvQrisUploadStatus.text = config.qrisImageUrl

            cbEmoneyEnabled.isChecked = config.emoneyEnabled
            applyProvidersToChips(config.emoneyProviders)
            cbEmoneyRequireRef.isChecked = config.emoneyRequireRef
            etEmoneyReceiptNote.setText(config.emoneyReceiptNote)

            setDefaultToggle(config.defaultMethod)
            syncSectionStatesAndDefault()
            loadQrisPreview(config.qrisImageUrl)
        } finally {
            isBindingUi = false
        }
    }

    private fun applyProvidersToChips(raw: String) {
        val selected = raw.split(",")
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .toSet()

        chipEmoney.isChecked = selected.contains("e-money") || selected.contains("emoney")
        chipFlazz.isChecked = selected.contains("flazz")
        chipBrizzi.isChecked = selected.contains("brizzi")
        chipTapcash.isChecked = selected.contains("tapcash")
        chipEwallet.isChecked = selected.contains("e-wallet") || selected.contains("ewallet")
    }

    private fun collectProvidersFromChips(): String = buildList {
        if (chipEmoney.isChecked) add(getString(R.string.payment_emoney_provider_emoney))
        if (chipFlazz.isChecked) add(getString(R.string.payment_emoney_provider_flazz))
        if (chipBrizzi.isChecked) add(getString(R.string.payment_emoney_provider_brizzi))
        if (chipTapcash.isChecked) add(getString(R.string.payment_emoney_provider_tapcash))
        if (chipEwallet.isChecked) add(getString(R.string.payment_emoney_provider_ewallet))
    }.joinToString(",")

    private fun setDefaultToggle(method: PaymentMethodType) {
        val buttonId = when (method) {
            PaymentMethodType.CASH -> R.id.btnDefaultCash
            PaymentMethodType.QRIS -> R.id.btnDefaultQris
            PaymentMethodType.E_MONEY -> R.id.btnDefaultEmoney
        }
        if (toggleDefaultMethod.checkedButtonId != buttonId) {
            toggleDefaultMethod.check(buttonId)
        }
    }

    private fun selectedDefaultMethod(): PaymentMethodType = when (toggleDefaultMethod.checkedButtonId) {
        R.id.btnDefaultQris -> PaymentMethodType.QRIS
        R.id.btnDefaultEmoney -> PaymentMethodType.E_MONEY
        else -> PaymentMethodType.CASH
    }

    private fun syncSectionStatesAndDefault() {
        setGroupEnabled(groupCashFields, cbCashEnabled.isChecked)
        setGroupEnabled(groupQrisFields, cbQrisEnabled.isChecked)
        setGroupEnabled(groupEmoneyFields, cbEmoneyEnabled.isChecked)
        updateQrisModeVisibility()

        btnDefaultCash.isEnabled = cbCashEnabled.isChecked
        btnDefaultQris.isEnabled = cbQrisEnabled.isChecked
        btnDefaultEmoney.isEnabled = cbEmoneyEnabled.isChecked

        val chosen = selectedDefaultMethod()
        val chosenEnabled = when (chosen) {
            PaymentMethodType.CASH -> cbCashEnabled.isChecked
            PaymentMethodType.QRIS -> cbQrisEnabled.isChecked
            PaymentMethodType.E_MONEY -> cbEmoneyEnabled.isChecked
        }
        if (!chosenEnabled) {
            val fallback = when {
                cbCashEnabled.isChecked -> PaymentMethodType.CASH
                cbQrisEnabled.isChecked -> PaymentMethodType.QRIS
                cbEmoneyEnabled.isChecked -> PaymentMethodType.E_MONEY
                else -> PaymentMethodType.CASH
            }
            setDefaultToggle(fallback)
        }
    }

    private fun updateQrisModeVisibility() {
        val isDynamic = rbQrisDynamic.isChecked
        val vis = if (isDynamic) View.VISIBLE else View.GONE
        tvQrisDynamicRefLabel.visibility = vis
        etQrisDynamicRef.visibility = vis
    }

    private fun setGroupEnabled(group: LinearLayout, enabled: Boolean) {
        group.alpha = if (enabled) 1f else 0.45f
        for (i in 0 until group.childCount) {
            setViewTreeEnabled(group.getChildAt(i), enabled)
        }
    }

    private fun setViewTreeEnabled(view: View, enabled: Boolean) {
        view.isEnabled = enabled
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                setViewTreeEnabled(view.getChildAt(i), enabled)
            }
        }
    }

    private fun collectConfigFromUi(): PaymentMethodConfig {
        val mode = if (rbQrisDynamic.isChecked) QrisMode.DYNAMIC else QrisMode.STATIC
        return currentConfig.copy(
            userId = currentUserId,
            scopeKey = "USER_$currentUserId",
            defaultMethod = selectedDefaultMethod(),
            cashEnabled = cbCashEnabled.isChecked,
            cashAutoChange = cbCashAutoChange.isChecked,
            cashQuickAmounts = etCashQuickAmounts.text.toString().trim(),
            qrisEnabled = cbQrisEnabled.isChecked,
            qrisMode = mode,
            qrisMerchantName = etQrisMerchantName.text.toString().trim(),
            qrisNmid = etQrisNmid.text.toString().trim(),
            qrisPayload = etQrisPayload.text.toString().trim(),
            qrisDynamicRef = etQrisDynamicRef.text.toString().trim(),
            emoneyEnabled = cbEmoneyEnabled.isChecked,
            emoneyProviders = collectProvidersFromChips(),
            emoneyRequireRef = cbEmoneyRequireRef.isChecked,
            emoneyReceiptNote = etEmoneyReceiptNote.text.toString().trim()
        )
    }

    private fun validateConfig(cfg: PaymentMethodConfig): String? {
        if (!cfg.cashEnabled && !cfg.qrisEnabled && !cfg.emoneyEnabled) {
            return getString(R.string.payment_err_min_one_method)
        }
        if (!cfg.isMethodEnabled(cfg.defaultMethod)) {
            return getString(R.string.payment_err_default_disabled)
        }
        if (cfg.qrisEnabled && cfg.qrisMode == QrisMode.STATIC) {
            val hasMediaOrPayload = cfg.qrisPayload.isNotBlank() ||
                cfg.qrisImageUrl.isNotBlank() ||
                cfg.qrisImageFileId.isNotBlank()
            if (!hasMediaOrPayload) {
                return getString(R.string.payment_err_qris_static_missing)
            }
        }
        return null
    }

    private fun fetchFromServer(showLoadingStatus: Boolean) {
        setBusy(true)
        if (showLoadingStatus) {
            tvSyncStatus.text = getString(R.string.payment_btn_sync_account) + "..."
        }
        lifecycleScope.launch {
            when (val res = apiClient.fetch(currentUserId)) {
                is PaymentSyncResult.Success -> {
                    currentConfig = res.config
                    cacheStore.save(res.config)
                    bindConfigToUi(res.config)
                    val stamp = res.config.updatedAt.ifBlank { "server" }
                    tvSyncStatus.text = getString(R.string.payment_status_synced, stamp)
                }
                is PaymentSyncResult.Conflict -> {
                    currentConfig = res.current
                    cacheStore.save(res.current)
                    bindConfigToUi(res.current)
                    tvSyncStatus.text = getString(R.string.payment_status_conflict, res.current.version)
                }
                is PaymentSyncResult.Error -> {
                    tvSyncStatus.text = getString(R.string.payment_status_cached) + " • ${res.message}"
                }
            }
            setBusy(false)
        }
    }

    private fun saveToServer() {
        val draft = collectConfigFromUi()
        val err = validateConfig(draft)
        if (err != null) {
            tvSyncStatus.text = err
            return
        }

        setBusy(true)
        lifecycleScope.launch {
            when (val res = apiClient.save(draft)) {
                is PaymentSyncResult.Success -> {
                    currentConfig = res.config
                    cacheStore.save(res.config)
                    bindConfigToUi(res.config)
                    val stamp = res.config.updatedAt.ifBlank { "server" }
                    tvSyncStatus.text = getString(R.string.payment_status_synced, stamp)
                }
                is PaymentSyncResult.Conflict -> {
                    currentConfig = res.current
                    cacheStore.save(res.current)
                    bindConfigToUi(res.current)
                    tvSyncStatus.text = getString(R.string.payment_status_conflict, res.current.version)
                }
                is PaymentSyncResult.Error -> {
                    cacheStore.save(draft)
                    tvSyncStatus.text = "Status: Gagal simpan • ${res.message}"
                }
            }
            setBusy(false)
        }
    }

    private fun uploadSelectedQris(uri: Uri) {
        setBusy(true)
        tvQrisUploadStatus.text = getString(R.string.payment_qris_btn_upload) + "..."
        lifecycleScope.launch {
            val payload = withContext(Dispatchers.IO) {
                val mime = contentResolver.getType(uri).orEmpty().ifBlank { "image/jpeg" }
                val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
                val ext = when {
                    mime.contains("png") -> "png"
                    mime.contains("webp") -> "webp"
                    else -> "jpg"
                }
                Triple("qris_user_${currentUserId}_${System.currentTimeMillis()}.$ext", mime, bytes)
            }

            if (payload.third.isEmpty()) {
                tvQrisUploadStatus.text = "File gambar kosong"
                setBusy(false)
                return@launch
            }

            val uploadRes = apiClient.uploadQrisImage(
                userId = currentUserId,
                fileName = payload.first,
                mimeType = payload.second,
                bytes = payload.third
            )
            if (!uploadRes.ok || uploadRes.url.isBlank()) {
                tvQrisUploadStatus.text = uploadRes.error.ifBlank { "Upload QRIS gagal" }
                setBusy(false)
                return@launch
            }

            currentConfig = currentConfig.copy(
                qrisImageUrl = uploadRes.url,
                qrisImageFileId = uploadRes.fileId
            )
            tvQrisUploadStatus.text = uploadRes.url
            loadQrisPreview(uploadRes.url)
            setBusy(false)
        }
    }

    private fun loadQrisPreview(url: String) {
        if (url.isBlank()) {
            ivQrisPreview.setImageDrawable(null)
            return
        }
        lifecycleScope.launch {
            val bitmap = withContext(Dispatchers.IO) {
                runCatching {
                    val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 10_000
                        readTimeout = 15_000
                    }
                    conn.inputStream.use { BitmapFactory.decodeStream(it) }
                }.getOrNull()
            }
            if (bitmap != null) {
                ivQrisPreview.setImageBitmap(bitmap)
            }
        }
    }

    private fun setBusy(busy: Boolean) {
        isBusy = busy
        btnSavePayments.isEnabled = !busy
        btnSyncAccount.isEnabled = !busy
        btnUploadQris.isEnabled = !busy
        btnRemoveQris.isEnabled = !busy
    }
}
