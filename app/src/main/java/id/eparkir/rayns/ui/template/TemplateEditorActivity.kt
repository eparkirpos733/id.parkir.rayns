package id.eparkir.rayns.ui.template

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.switchmaterial.SwitchMaterial
import com.google.android.material.tabs.TabLayout
import id.eparkir.rayns.BaseActivity
import id.eparkir.rayns.R
import id.eparkir.rayns.auth.WorkerApiConfig
import id.eparkir.rayns.data.auth.AuthSessionStore
import id.eparkir.rayns.data.template.BarcodeFormat
import id.eparkir.rayns.data.template.BarcodeSize
import id.eparkir.rayns.data.template.EntryTemplate
import id.eparkir.rayns.data.template.EntryTemplateApiClient
import id.eparkir.rayns.data.template.EntryTemplateApiClientParser
import id.eparkir.rayns.data.template.EntryTemplateFormatter
import id.eparkir.rayns.data.template.EntryTemplateKeys
import id.eparkir.rayns.data.template.EntryTemplateLogoUploader
import id.eparkir.rayns.data.template.EntryTemplatePrintData
import id.eparkir.rayns.data.template.EntryTemplateRepository
import id.eparkir.rayns.data.template.HeaderAlign
import id.eparkir.rayns.data.template.QrContentMode
import id.eparkir.rayns.data.template.TemplateVersionConflictException
import id.eparkir.rayns.ui.printer.BluetoothPrinterClient
import id.eparkir.rayns.ui.printer.EscPosBuilder
import id.eparkir.rayns.ui.printer.LanPrinterClient
import id.eparkir.rayns.ui.printer.OperatorIdentity
import id.eparkir.rayns.ui.printer.PrintColorMode
import id.eparkir.rayns.ui.printer.PrintFailureReason
import id.eparkir.rayns.ui.printer.PrintResult
import id.eparkir.rayns.ui.printer.PrinterConfigStore
import id.eparkir.rayns.ui.printer.PrinterConnectionMode
import id.eparkir.rayns.ui.printer.ThermalPrinterClient
import id.eparkir.rayns.ui.printer.UsbPrinterClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL

class TemplateEditorActivity : BaseActivity() {

    enum class TemplateMode { ENTRY, EXIT }

    private lateinit var tabContainers: List<FrameLayout>
    private lateinit var tvSubtitle: TextView
    private lateinit var tvModeBadge: TextView
    private lateinit var repo: EntryTemplateRepository
    private lateinit var logoUploader: EntryTemplateLogoUploader

    private var initialTemplate: EntryTemplate? = null
    private var operatorName: String = ""
    private var currentLogoUrl: String = ""
    private var currentLogoFileId: String = ""
    private var currentBrandName: String = ""
    private var currentLocationName: String = ""

    private val mode: TemplateMode by lazy {
        val raw = intent.getStringExtra(EXTRA_TEMPLATE_MODE).orEmpty().uppercase()
        if (raw == TemplateMode.EXIT.name) TemplateMode.EXIT else TemplateMode.ENTRY
    }

    private val pickLogoLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        uploadSelectedLogo(uri)
    }

    override fun applySystemBarInsetsToContent(): Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_template_editor)

        val sessionStore = AuthSessionStore(applicationContext)
        repo = EntryTemplateRepository(EntryTemplateApiClient(WorkerApiConfig.BASE_URL, sessionStore))
        logoUploader = EntryTemplateLogoUploader(applicationContext, sessionStore)

        parseInitialTemplate()
        setupInsets()
        bindHeader()
        bindTabs()
        inflateTabs()
        applyModeVisibility()
        bindSpinners()
        bindTicketGenerator()
        bindLogoActions()
        populateForm()
        bindBottomBar()
        switchTab(0)
    }

    private fun parseInitialTemplate() {
        val prefs = getSharedPreferences(EntryTemplateActivity.PREFS_BRANDING, Context.MODE_PRIVATE)
        currentBrandName = intent.getStringExtra(EntryTemplateActivity.EXTRA_BRAND_NAME)
            ?.trim().orEmpty()
            .ifBlank { prefs.getString(EntryTemplateActivity.KEY_BRAND_NAME, "").orEmpty().trim() }
            .ifBlank { getString(R.string.header_pos_title) }

        currentLocationName = intent.getStringExtra(EntryTemplateActivity.EXTRA_LOCATION_NAME)
            ?.trim().orEmpty()
            .ifBlank { prefs.getString(EntryTemplateActivity.KEY_LOCATION_NAME, "").orEmpty().trim() }

        val rawJson = intent.getStringExtra(EXTRA_ENTRY_TEMPLATE_JSON).orEmpty()
        if (rawJson.isNotBlank()) {
            runCatching {
                val parsed = EntryTemplateApiClientParser.parse(JSONObject(rawJson))
                initialTemplate = parsed.copy(
                    id = intent.getStringExtra(EXTRA_ENTRY_TEMPLATE_ID) ?: parsed.id,
                    version = intent.getIntExtra(EXTRA_ENTRY_TEMPLATE_VERSION, parsed.version),
                    isSystem = intent.getBooleanExtra(EXTRA_ENTRY_TEMPLATE_IS_SYSTEM, parsed.isSystem),
                    isActive = intent.getBooleanExtra(EXTRA_ENTRY_TEMPLATE_IS_ACTIVE, parsed.isActive)
                )
            }
        }
    }

    private fun persistBrandingPrefs(
        brandName: String,
        locationName: String,
        ticketPrefix: String,
        sampleTicket: String,
        operatorLabel: String,
        sampleOperator: String
    ) {
        currentBrandName = brandName.trim().ifBlank { getString(R.string.header_pos_title) }
        currentLocationName = locationName.trim()
        getSharedPreferences(EntryTemplateActivity.PREFS_BRANDING, Context.MODE_PRIVATE)
            .edit()
            .putString(EntryTemplateActivity.KEY_BRAND_NAME, currentBrandName)
            .putString(EntryTemplateActivity.KEY_LOCATION_NAME, currentLocationName)
            .putString(KEY_TICKET_PREFIX, ticketPrefix.trim().uppercase().take(6))
            .putString(KEY_SAMPLE_TICKET, TicketCodeGenerator.sanitizeManual(sampleTicket, ticketPrefix))
            .putString(KEY_OPERATOR_LABEL, operatorLabel.trim().ifBlank { "Operator" })
            .putString(KEY_SAMPLE_OPERATOR, sampleOperator.trim())
            .apply()
    }

    private fun setupInsets() {
        val header = findViewById<View>(R.id.header_editor_root)
        val bottomBar = findViewById<View>(R.id.bar_editor_actions)
        val headerPadTop = header.paddingTop
        val bottomPadBottom = bottomBar.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.root_template_editor)) { _, insets ->
            val sys = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            header.updatePadding(top = headerPadTop + sys.top)
            bottomBar.updatePadding(bottom = bottomPadBottom + maxOf(sys.bottom, ime.bottom))
            insets
        }
    }

    private fun bindHeader() {
        findViewById<ImageButton>(R.id.btn_back_editor).setOnClickListener { finish() }
        tvSubtitle = findViewById(R.id.tv_editor_subtitle)
        tvModeBadge = findViewById(R.id.tv_editor_mode_badge)

        operatorName = intent.getStringExtra("NAMA_OPERATOR").orEmpty()
        val isExit = mode == TemplateMode.EXIT
        val modeLabel = getString(if (isExit) R.string.tpl_mode_exit else R.string.tpl_mode_entry)
        tvSubtitle.text = if (operatorName.isNotBlank()) {
            getString(R.string.tpl_editor_subtitle_mode_operator, modeLabel, operatorName)
        } else {
            getString(R.string.tpl_editor_subtitle_mode_only, modeLabel)
        }
        tvModeBadge.text = getString(if (isExit) R.string.tpl_mode_code_exit else R.string.tpl_mode_code_entry)
    }

    private fun bindTabs() {
        val tabLayout = findViewById<TabLayout>(R.id.tab_editor_sections)
        tabContainers = listOf(
            findViewById(R.id.container_tab_identitas),
            findViewById(R.id.container_tab_logo),
            findViewById(R.id.container_tab_tampilan),
            findViewById(R.id.container_tab_kolom),
            findViewById(R.id.container_tab_preview)
        )

        val titles = listOf(
            getString(R.string.tpl_tab_identitas),
            getString(R.string.tpl_tab_logo),
            getString(R.string.tpl_tab_tampilan),
            getString(R.string.tpl_tab_kolom),
            getString(R.string.tpl_tab_preview)
        )
        titles.forEach { tabLayout.addTab(tabLayout.newTab().setText(it)) }

        tabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) = switchTab(tab.position)
            override fun onTabUnselected(tab: TabLayout.Tab) = Unit
            override fun onTabReselected(tab: TabLayout.Tab) = switchTab(tab.position)
        })
    }

    private fun inflateTabs() {
        layoutInflater.inflate(R.layout.tab_template_identitas, tabContainers[0], true)
        layoutInflater.inflate(R.layout.tab_template_logo, tabContainers[1], true)
        layoutInflater.inflate(R.layout.tab_template_tampilan, tabContainers[2], true)
        layoutInflater.inflate(R.layout.tab_template_kolom, tabContainers[3], true)
        layoutInflater.inflate(R.layout.tab_template_preview, tabContainers[4], true)
    }

    private fun removeViewWithLabelAbove(root: View, viewId: Int) {
        val target = root.findViewById<View>(viewId) ?: return
        val parent = target.parent as? ViewGroup ?: return
        val idx = parent.indexOfChild(target)
        if (idx > 0) {
            val prev = parent.getChildAt(idx - 1)
            if (prev is TextView) {
                parent.removeView(prev)
            }
        }
        parent.removeView(target)
    }

    private fun applyModeVisibility() {
        if (mode == TemplateMode.EXIT) return

        val idRoot = tabContainers[0]
        removeViewWithLabelAbove(idRoot, R.id.et_gate_in)
    }

    private fun bindSpinners() {
        val idRoot = tabContainers[0]
        val styleRoot = tabContainers[2]

        val alignLabels = HeaderAlign.entries.map { it.wireValue }
        idRoot.findViewById<Spinner>(R.id.sp_header_align)?.adapter =
            ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, alignLabels)
        idRoot.findViewById<Spinner>(R.id.sp_subheader_align)?.adapter =
            ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, alignLabels)

        idRoot.findViewById<Spinner>(R.id.sp_ticket_gen_mode)?.adapter =
            ArrayAdapter(
                this,
                android.R.layout.simple_spinner_dropdown_item,
                TicketCodeGenerator.Mode.entries.map { it.label }
            )

        val papers = listOf("58mm", "80mm")
        styleRoot.findViewById<Spinner>(R.id.sp_paper_width)?.adapter =
            ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, papers)

        val formats = BarcodeFormat.entries.map { it.wireValue }
        styleRoot.findViewById<Spinner>(R.id.sp_barcode_fmt)?.adapter =
            ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, formats)

        val sizes = BarcodeSize.entries.map { it.wireValue }
        styleRoot.findViewById<Spinner>(R.id.sp_barcode_size)?.adapter =
            ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, sizes)

        val qrModes = QrContentMode.entries.map { it.wireValue }
        styleRoot.findViewById<Spinner>(R.id.sp_qr_content_mode)?.adapter =
            ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, qrModes)
    }

    private fun bindTicketGenerator() {
        val idRoot = tabContainers[0]
        val colRoot = tabContainers[3]

        idRoot.findViewById<MaterialButton>(R.id.btn_generate_ticket)?.setOnClickListener {
            val prefix = idRoot.findViewById<EditText>(R.id.et_ticket_prefix)?.text?.toString().orEmpty()
            val modeIdx = idRoot.findViewById<Spinner>(R.id.sp_ticket_gen_mode)?.selectedItemPosition ?: 0
            val genMode = TicketCodeGenerator.Mode.entries.getOrElse(modeIdx) {
                TicketCodeGenerator.Mode.ALPHANUMERIC
            }
            val code = TicketCodeGenerator.generate(prefix, genMode)
            colRoot.findViewById<EditText>(R.id.et_sample_ticket)?.setText(code)
            Toast.makeText(this, "Tiket digenerate: $code", Toast.LENGTH_SHORT).show()
        }
    }

    private fun bindLogoActions() {
        val logoRoot = tabContainers[1]
        logoRoot.findViewById<MaterialButton>(R.id.btn_pick_logo)?.setOnClickListener {
            pickLogoLauncher.launch("image/*")
        }
        logoRoot.findViewById<MaterialButton>(R.id.btn_clear_logo)?.setOnClickListener {
            currentLogoUrl = ""
            currentLogoFileId = ""
            logoRoot.findViewById<SwitchMaterial>(R.id.sw_show_logo)?.isChecked = false
            updateLogoPreviewUi()
        }
    }

    private fun uploadSelectedLogo(uri: Uri) {
        val logoRoot = tabContainers[1]
        val btnPick = logoRoot.findViewById<MaterialButton>(R.id.btn_pick_logo)
        val tvStatus = logoRoot.findViewById<TextView>(R.id.tv_logo_status)
        val scopeKey = initialTemplate?.scopeKey ?: EntryTemplateKeys.SCOPE_GLOBAL

        btnPick?.isEnabled = false
        tvStatus?.text = "Mengupload logo..."

        lifecycleScope.launch {
            logoUploader.upload(uri, scopeKey)
                .onSuccess { uploaded ->
                    if (isFinishing || isDestroyed) return@onSuccess
                    currentLogoUrl = uploaded.url
                    currentLogoFileId = uploaded.fileId
                    logoRoot.findViewById<SwitchMaterial>(R.id.sw_show_logo)?.isChecked = true
                    updateLogoPreviewUi()
                    Toast.makeText(this@TemplateEditorActivity, "Logo terupload", Toast.LENGTH_SHORT).show()
                }
                .onFailure { err ->
                    if (isFinishing || isDestroyed) return@onFailure
                    tvStatus?.text = err.message ?: "Gagal upload logo"
                    Toast.makeText(this@TemplateEditorActivity, tvStatus?.text, Toast.LENGTH_SHORT).show()
                }
            btnPick?.isEnabled = true
        }
    }

    private suspend fun fetchBitmapFromUrl(url: String): Bitmap? = withContext(Dispatchers.IO) {
        if (url.isBlank()) return@withContext null
        runCatching {
            URL(url).openStream().use { BitmapFactory.decodeStream(it) }
        }.getOrNull()
    }

    private fun updateLogoPreviewUi() {
        val logoRoot = tabContainers[1]
        val tvStatus = logoRoot.findViewById<TextView>(R.id.tv_logo_status)
        val ivLogo = logoRoot.findViewById<ImageView>(R.id.iv_logo_preview)

        if (currentLogoUrl.isBlank()) {
            tvStatus?.text = getString(R.string.tpl_logo_empty)
            ivLogo?.setImageDrawable(null)
            return
        }

        tvStatus?.text = getString(R.string.tpl_logo_selected, currentLogoUrl)
        lifecycleScope.launch {
            val bmp = fetchBitmapFromUrl(currentLogoUrl)
            if (!isFinishing && !isDestroyed && bmp != null) {
                ivLogo?.setImageBitmap(bmp)
            }
        }
    }

    private fun populateForm() {
        val prefs = getSharedPreferences(EntryTemplateActivity.PREFS_BRANDING, Context.MODE_PRIVATE)
        val savedPrefix = prefs.getString(KEY_TICKET_PREFIX, "TKT").orEmpty().ifBlank { "TKT" }
        val savedTicket = prefs.getString(KEY_SAMPLE_TICKET, "").orEmpty()
        val savedOperatorLabel = prefs.getString(KEY_OPERATOR_LABEL, "Operator").orEmpty().ifBlank { "Operator" }
        val savedSampleOperator = prefs.getString(KEY_SAMPLE_OPERATOR, "")
            .orEmpty()
            .ifBlank { operatorName.ifBlank { "Operator" } }

        val base = initialTemplate
        val idRoot = tabContainers[0]
        val logoRoot = tabContainers[1]
        val styleRoot = tabContainers[2]
        val colRoot = tabContainers[3]

        idRoot.findViewById<EditText>(R.id.et_brand_name)?.setText(currentBrandName)
        idRoot.findViewById<EditText>(R.id.et_location_name)?.setText(currentLocationName)
        idRoot.findViewById<EditText>(R.id.et_ticket_prefix)?.setText(savedPrefix)

        val etCode = idRoot.findViewById<EditText>(R.id.et_tpl_code)
        etCode?.setText(base?.code.orEmpty())
        etCode?.isEnabled = base == null || base.id.isBlank()

        idRoot.findViewById<EditText>(R.id.et_tpl_name)?.setText(base?.name.orEmpty())
        idRoot.findViewById<EditText>(R.id.et_header_text)?.setText(base?.headerTitle.orEmpty())
        idRoot.findViewById<EditText>(R.id.et_subheader_text)?.setText(base?.subtitle.orEmpty())
        idRoot.findViewById<Spinner>(R.id.sp_header_align)?.setSelection(
            HeaderAlign.entries.indexOf(base?.headerAlign ?: HeaderAlign.CENTER).coerceAtLeast(0)
        )

        currentLogoUrl = base?.logoUrl.orEmpty()
        currentLogoFileId = base?.logoFileId.orEmpty()
        logoRoot.findViewById<SwitchMaterial>(R.id.sw_show_logo)?.isChecked = base?.showLogo ?: false
        updateLogoPreviewUi()

        styleRoot.findViewById<Spinner>(R.id.sp_paper_width)?.setSelection(
            if (base?.paperWidthMm == EntryTemplateKeys.PAPER_80) 1 else 0
        )
        styleRoot.findViewById<Spinner>(R.id.sp_barcode_fmt)?.setSelection(
            BarcodeFormat.entries.indexOf(base?.barcodeFormat ?: BarcodeFormat.CODE_128).coerceAtLeast(0)
        )
        styleRoot.findViewById<Spinner>(R.id.sp_barcode_size)?.setSelection(
            BarcodeSize.entries.indexOf(base?.barcodeSize ?: BarcodeSize.MEDIUM).coerceAtLeast(0)
        )
        styleRoot.findViewById<Spinner>(R.id.sp_qr_content_mode)?.setSelection(
            QrContentMode.entries.indexOf(base?.qrContentMode ?: QrContentMode.TICKET_NO).coerceAtLeast(0)
        )
        styleRoot.findViewById<SwitchMaterial>(R.id.sw_compact_mode)?.isChecked = base?.compactMode ?: false
        styleRoot.findViewById<SwitchMaterial>(R.id.sw_barcode_tall)?.isChecked = base?.barcodeTall ?: false
        styleRoot.findViewById<EditText>(R.id.et_footer_lines)?.setText(
            base?.footerLines.orEmpty().joinToString("\n")
        )

        colRoot.findViewById<SwitchMaterial>(R.id.sw_col_header)?.isChecked = base != null
        colRoot.findViewById<SwitchMaterial>(R.id.sw_col_subheader)?.isChecked =
            base?.subtitle?.isNotBlank() == true
        colRoot.findViewById<SwitchMaterial>(R.id.sw_col_ticket)?.isChecked = base?.showTicketNo ?: true
        colRoot.findViewById<SwitchMaterial>(R.id.sw_col_gate)?.isChecked = base?.showGateOperator == true
        colRoot.findViewById<SwitchMaterial>(R.id.sw_col_plate)?.isChecked = base?.showPlate ?: true

        colRoot.findViewById<EditText>(R.id.et_lbl_operator)?.setText(savedOperatorLabel)
        colRoot.findViewById<EditText>(R.id.et_lbl_gate_in)?.setText(base?.code?.ifBlank { "Gate" } ?: "Gate")
        colRoot.findViewById<EditText>(R.id.et_lbl_ticket)?.setText("No. Tiket")
        colRoot.findViewById<EditText>(R.id.et_lbl_plate)?.setText("Plat")
        colRoot.findViewById<EditText>(R.id.et_lbl_vehicle)?.setText("Kendaraan")
        colRoot.findViewById<EditText>(R.id.et_lbl_member)?.setText("Member")

        val initialTicket = savedTicket.ifBlank {
            TicketCodeGenerator.generate(savedPrefix, TicketCodeGenerator.Mode.ALPHANUMERIC)
        }
        colRoot.findViewById<EditText>(R.id.et_sample_operator)?.setText(savedSampleOperator)
        colRoot.findViewById<EditText>(R.id.et_sample_ticket)?.setText(initialTicket)
        colRoot.findViewById<EditText>(R.id.et_sample_gate)?.setText(base?.code?.ifBlank { "GATE-1" } ?: "GATE-1")
        colRoot.findViewById<EditText>(R.id.et_sample_vehicle)?.setText("MOTOR")
        colRoot.findViewById<EditText>(R.id.et_sample_time)?.setText("08:00")
    }

    private fun buildFromForm(): EntryTemplate {
        val base = initialTemplate
        val idRoot = tabContainers[0]
        val logoRoot = tabContainers[1]
        val styleRoot = tabContainers[2]
        val colRoot = tabContainers[3]

        val brandInput = idRoot.findViewById<EditText>(R.id.et_brand_name)?.text?.toString()?.trim().orEmpty()
        val locationInput = idRoot.findViewById<EditText>(R.id.et_location_name)?.text?.toString()?.trim().orEmpty()
        val ticketPrefix = idRoot.findViewById<EditText>(R.id.et_ticket_prefix)?.text?.toString()?.trim().orEmpty()
        val sampleTicket = colRoot.findViewById<EditText>(R.id.et_sample_ticket)?.text?.toString()?.trim().orEmpty()
        val operatorLabel = colRoot.findViewById<EditText>(R.id.et_lbl_operator)?.text?.toString()?.trim().orEmpty()
        val sampleOperator = colRoot.findViewById<EditText>(R.id.et_sample_operator)?.text?.toString()?.trim().orEmpty()
        persistBrandingPrefs(brandInput, locationInput, ticketPrefix, sampleTicket, operatorLabel, sampleOperator)

        val rawCode = idRoot.findViewById<EditText>(R.id.et_tpl_code)?.text?.toString()?.trim()?.uppercase().orEmpty()
        val name = idRoot.findViewById<EditText>(R.id.et_tpl_name)?.text?.toString()?.trim().orEmpty()
        val header = idRoot.findViewById<EditText>(R.id.et_header_text)?.text?.toString()?.trim().orEmpty()
        val subheader = idRoot.findViewById<EditText>(R.id.et_subheader_text)?.text?.toString()?.trim().orEmpty()

        val align = HeaderAlign.entries.getOrElse(
            idRoot.findViewById<Spinner>(R.id.sp_header_align)?.selectedItemPosition ?: 1
        ) { HeaderAlign.CENTER }

        val paperWidth = if (styleRoot.findViewById<Spinner>(R.id.sp_paper_width)?.selectedItemPosition == 1) {
            EntryTemplateKeys.PAPER_80
        } else {
            EntryTemplateKeys.PAPER_58
        }
        val fmt = BarcodeFormat.entries.getOrElse(
            styleRoot.findViewById<Spinner>(R.id.sp_barcode_fmt)?.selectedItemPosition ?: 1
        ) { BarcodeFormat.CODE_128 }
        val size = BarcodeSize.entries.getOrElse(
            styleRoot.findViewById<Spinner>(R.id.sp_barcode_size)?.selectedItemPosition ?: 1
        ) { BarcodeSize.MEDIUM }
        val qrMode = QrContentMode.entries.getOrElse(
            styleRoot.findViewById<Spinner>(R.id.sp_qr_content_mode)?.selectedItemPosition ?: 0
        ) { QrContentMode.TICKET_NO }

        val showFooter = colRoot.findViewById<SwitchMaterial>(R.id.sw_col_footer)?.isChecked ?: true
        val footerLines = if (showFooter) {
            styleRoot.findViewById<EditText>(R.id.et_footer_lines)
                ?.text?.toString()
                ?.lines()
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.take(8)
                .orEmpty()
        } else {
            emptyList()
        }

        val showLogo = logoRoot.findViewById<SwitchMaterial>(R.id.sw_show_logo)?.isChecked ?: false
        val showHeader = colRoot.findViewById<SwitchMaterial>(R.id.sw_col_header)?.isChecked ?: true
        val showSubheader = colRoot.findViewById<SwitchMaterial>(R.id.sw_col_subheader)?.isChecked ?: true

        return EntryTemplate(
            id = base?.id.orEmpty(),
            scopeKey = base?.scopeKey ?: EntryTemplateKeys.SCOPE_GLOBAL,
            code = if (base == null || base.id.isBlank()) rawCode else base.code,
            name = name.ifEmpty { "Template Tiket Masuk" },
            subtitle = if (showSubheader) subheader else "",
            headerTitle = if (showHeader) header.ifEmpty { "TIKET PARKIR MASUK" } else "",
            headerAlign = align,
            paperWidthMm = paperWidth,
            compactMode = styleRoot.findViewById<SwitchMaterial>(R.id.sw_compact_mode)?.isChecked ?: false,
            showLogo = showLogo && currentLogoUrl.isNotBlank(),
            logoUrl = currentLogoUrl,
            logoFileId = if (currentLogoUrl.isBlank()) "" else currentLogoFileId,
            showAddress = locationInput.isNotBlank(),
            showTicketNo = colRoot.findViewById<SwitchMaterial>(R.id.sw_col_ticket)?.isChecked ?: true,
            showGateOperator = colRoot.findViewById<SwitchMaterial>(R.id.sw_col_gate)?.isChecked ?: false,
            showPlate = colRoot.findViewById<SwitchMaterial>(R.id.sw_col_plate)?.isChecked ?: true,
            showVehicleType = base?.showVehicleType ?: true,
            showEntryTime = base?.showEntryTime ?: true,
            showMemberInfo = base?.showMemberInfo ?: false,
            barcodeFormat = fmt,
            barcodeSize = size,
            qrContentMode = qrMode,
            barcodeTall = styleRoot.findViewById<SwitchMaterial>(R.id.sw_barcode_tall)?.isChecked ?: false,
            footerLines = footerLines,
            isSystem = base?.isSystem ?: false,
            isActive = base?.isActive ?: false,
            isHidden = base?.isHidden ?: false,
            version = base?.version ?: 1
        )
    }

    private fun buildPrintData(tpl: EntryTemplate): EntryTemplatePrintData {
        val idRoot = tabContainers[0]
        val colRoot = tabContainers[3]

        val brandText = idRoot.findViewById<EditText>(R.id.et_brand_name)
            ?.text?.toString()?.trim().orEmpty()
            .ifBlank { currentBrandName.ifBlank { getString(R.string.header_pos_title) } }
        val locationText = idRoot.findViewById<EditText>(R.id.et_location_name)
            ?.text?.toString()?.trim().orEmpty()
            .ifBlank { currentLocationName.ifBlank { operatorName } }

        val samplePlate = idRoot.findViewById<EditText>(R.id.et_sample_plate)
            ?.text?.toString()?.trim().orEmpty().ifBlank { "B 1234 XYZ" }

        val lblOperator = colRoot.findViewById<EditText>(R.id.et_lbl_operator)
            ?.text?.toString()?.trim().orEmpty()
            .ifBlank { "Operator" }
        val sampleOperator = colRoot.findViewById<EditText>(R.id.et_sample_operator)
            ?.text?.toString()?.trim().orEmpty()
            .ifBlank { operatorName.ifBlank { "Operator" } }
        val lblIn = "Masuk"
        val lblGateIn = colRoot.findViewById<EditText>(R.id.et_lbl_gate_in)
            ?.text?.toString()?.trim().orEmpty().ifBlank { tpl.code.ifBlank { "GATE-1" } }
        val lblTicket = colRoot.findViewById<EditText>(R.id.et_lbl_ticket)
            ?.text?.toString()?.trim().orEmpty().ifBlank { "No. Tiket" }
        val lblPlate = colRoot.findViewById<EditText>(R.id.et_lbl_plate)
            ?.text?.toString()?.trim().orEmpty().ifBlank { "Plat" }
        val lblVehicle = colRoot.findViewById<EditText>(R.id.et_lbl_vehicle)
            ?.text?.toString()?.trim().orEmpty().ifBlank { "Kendaraan" }
        val lblMember = colRoot.findViewById<EditText>(R.id.et_lbl_member)
            ?.text?.toString()?.trim().orEmpty().ifBlank { "Member" }

        val prefix = idRoot.findViewById<EditText>(R.id.et_ticket_prefix)?.text?.toString().orEmpty()
        val rawTicket = colRoot.findViewById<EditText>(R.id.et_sample_ticket)?.text?.toString().orEmpty()
        val sampleTicket = TicketCodeGenerator.sanitizeManual(rawTicket, prefix)
        val sampleGate = colRoot.findViewById<EditText>(R.id.et_sample_gate)
            ?.text?.toString()?.trim().orEmpty()
            .ifBlank { lblGateIn }
        val sampleVehicle = colRoot.findViewById<EditText>(R.id.et_sample_vehicle)
            ?.text?.toString()?.trim().orEmpty().ifBlank { "MOTOR" }
        val sampleTime = colRoot.findViewById<EditText>(R.id.et_sample_time)
            ?.text?.toString()?.trim().orEmpty().ifBlank { "08:00" }

        return EntryTemplatePrintData(
            brandName = brandText,
            address = locationText,
            ticketNo = sampleTicket,
            gateName = sampleGate,
            operatorName = sampleOperator,
            plateNumber = samplePlate,
            vehicleType = sampleVehicle,
            entryTimeFormatted = sampleTime,
            labelTicket = lblTicket,
            labelGate = lblGateIn,
            labelOperator = lblOperator,
            labelPlate = lblPlate,
            labelVehicle = lblVehicle,
            labelEntryTime = lblIn,
            labelMember = lblMember
        )
    }

    private fun stripBarcodePlaceholderLines(raw: String): String {
        val ignored = setOf("SMALL", "MEDIUM", "LARGE", "TKT-001")
        return raw.lines()
            .filterNot { line ->
                val trimmed = line.trim()
                trimmed in ignored || (trimmed.startsWith("/") && trimmed.endsWith("/"))
            }
            .joinToString("\n")
    }

    private fun renderPreview() {
        val tpl = buildFromForm()
        val sample = buildPrintData(tpl)
        val previewText = stripBarcodePlaceholderLines(
            EntryTemplateFormatter.renderPreviewText(tpl, sample)
        )
        val previewRoot = tabContainers[4]
        previewRoot.findViewById<TextView>(R.id.tv_preview_entry_paper)?.text = previewText

        val ivPreviewLogo = previewRoot.findViewById<ImageView>(R.id.iv_preview_logo)
        if (tpl.showLogo && tpl.logoUrl.isNotBlank()) {
            ivPreviewLogo?.visibility = View.VISIBLE
            lifecycleScope.launch {
                val bmp = fetchBitmapFromUrl(tpl.logoUrl)
                if (!isFinishing && !isDestroyed && bmp != null) {
                    ivPreviewLogo?.setImageBitmap(bmp)
                }
            }
        } else {
            ivPreviewLogo?.visibility = View.GONE
        }

        val ivQr = previewRoot.findViewById<ImageView>(R.id.iv_preview_qr)
        val tvQrCaption = previewRoot.findViewById<TextView>(R.id.tv_preview_qr_caption)
        if (tpl.barcodeFormat == BarcodeFormat.QR_CODE) {
            val payload = EntryTemplateFormatter.buildScanPayload(tpl, sample)
            val qrSize = when (tpl.barcodeSize) {
                BarcodeSize.SMALL -> 132
                BarcodeSize.MEDIUM -> 176
                BarcodeSize.LARGE -> 224
            }
            val qrBmp = QrPreviewGenerator.generateBitmap(payload, qrSize)
            if (qrBmp != null) {
                ivQr?.layoutParams = ivQr?.layoutParams?.apply {
                    width = qrSize
                    height = qrSize
                }
                ivQr?.setImageBitmap(qrBmp)
                ivQr?.visibility = View.VISIBLE
            } else {
                ivQr?.visibility = View.GONE
            }
            tvQrCaption?.visibility = View.GONE
        } else {
            ivQr?.visibility = View.GONE
            tvQrCaption?.visibility = View.GONE
        }
    }

    private fun switchTab(position: Int) {
        tabContainers.forEachIndexed { idx, container ->
            container.visibility = if (idx == position) View.VISIBLE else View.GONE
        }
        if (position == 4) renderPreview()
        findViewById<View>(R.id.scroll_editor_content).scrollTo(0, 0)
    }

    private fun hasBluetoothConnectPermission(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.BLUETOOTH_CONNECT
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun bindBottomBar() {
        val btnSave = findViewById<MaterialButton>(R.id.btn_save_template)
        val btnReset = findViewById<MaterialButton>(R.id.btn_reset_template)
        val btnTestPrint = findViewById<MaterialButton>(R.id.btn_test_print_template)

        btnSave.setOnClickListener {
            if (mode == TemplateMode.EXIT) {
                val idRoot = tabContainers[0]
                val colRoot = tabContainers[3]
                val brandInput = idRoot.findViewById<EditText>(R.id.et_brand_name)?.text?.toString()?.trim().orEmpty()
                val locationInput = idRoot.findViewById<EditText>(R.id.et_location_name)?.text?.toString()?.trim().orEmpty()
                val ticketPrefix = idRoot.findViewById<EditText>(R.id.et_ticket_prefix)?.text?.toString()?.trim().orEmpty()
                val sampleTicket = colRoot.findViewById<EditText>(R.id.et_sample_ticket)?.text?.toString()?.trim().orEmpty()
                val operatorLabel = colRoot.findViewById<EditText>(R.id.et_lbl_operator)?.text?.toString()?.trim().orEmpty()
                val sampleOperator = colRoot.findViewById<EditText>(R.id.et_sample_operator)?.text?.toString()?.trim().orEmpty()
                persistBrandingPrefs(brandInput, locationInput, ticketPrefix, sampleTicket, operatorLabel, sampleOperator)
                Toast.makeText(this, getString(R.string.tpl_toast_save_ready, mode.name), Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val updated = buildFromForm()
            val isCreate = initialTemplate == null || initialTemplate?.id.isNullOrBlank()
            btnSave.isEnabled = false

            lifecycleScope.launch {
                val res = if (isCreate) {
                    repo.createCustom(updated)
                } else {
                    repo.updateTemplate(updated, updated.version)
                }
                btnSave.isEnabled = true
                if (isFinishing || isDestroyed) return@launch

                res.onSuccess {
                    setResult(Activity.RESULT_OK)
                    finish()
                }.onFailure { err ->
                    val conflict = (err as? TemplateVersionConflictException)
                        ?: (err.cause as? TemplateVersionConflictException)
                    val msg = if (conflict != null) {
                        getString(R.string.entry_tpl_conflict)
                    } else {
                        err.message.orEmpty()
                    }
                    if (msg.isNotBlank()) Toast.makeText(this@TemplateEditorActivity, msg, Toast.LENGTH_SHORT).show()
                }
            }
        }

        btnReset.setOnClickListener {
            populateForm()
            Toast.makeText(this, getString(R.string.tpl_toast_reset_draft, mode.name), Toast.LENGTH_SHORT).show()
        }

        btnTestPrint.setOnClickListener {
            val tpl = buildFromForm()
            val sample = buildPrintData(tpl)
            val preview = stripBarcodePlaceholderLines(
                EntryTemplateFormatter.renderPreviewText(tpl, sample)
            )

            val sessionUser = AuthSessionStore(applicationContext).getUser()
            val identity = OperatorIdentity(
                uid = sessionUser?.uid,
                email = sessionUser?.email,
                username = sessionUser?.username,
                fullName = operatorName.ifBlank { sessionUser?.fullName }
            )
            val configStore = PrinterConfigStore(this)
            val config = configStore.load(identity)

            if (!config.hasTargetConfigured()) {
                Toast.makeText(this, getString(R.string.printer_badge_offline), Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (config.mode == PrinterConnectionMode.BLUETOOTH && !hasBluetoothConnectPermission()) {
                Toast.makeText(this, PrintFailureReason.IZIN_DITOLAK.name, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val client: ThermalPrinterClient = when (config.mode) {
                PrinterConnectionMode.LAN -> LanPrinterClient()
                PrinterConnectionMode.BLUETOOTH -> BluetoothPrinterClient(this)
                PrinterConnectionMode.USB -> UsbPrinterClient(this)
            }

            btnTestPrint.isEnabled = false
            lifecycleScope.launch {
                val logoBitmap = if (tpl.showLogo && tpl.logoUrl.isNotBlank()) {
                    fetchBitmapFromUrl(tpl.logoUrl)
                } else {
                    null
                }

                val qrPayload = EntryTemplateFormatter.buildScanPayload(tpl, sample)
                val qrSize = when (tpl.barcodeSize) {
                    BarcodeSize.SMALL -> 144
                    BarcodeSize.MEDIUM -> 192
                    BarcodeSize.LARGE -> 240
                }
                val qrBitmap = if (tpl.barcodeFormat == BarcodeFormat.QR_CODE) {
                    QrPreviewGenerator.generateBitmap(qrPayload, qrSize)
                } else {
                    null
                }

                val escPayload = EscPosBuilder.buildTemplatePrint(
                    paperWidthMm = tpl.paperWidthMm,
                    autoCut = config.autoCut,
                    previewText = preview,
                    logoBitmap = logoBitmap,
                    qrBitmap = qrBitmap,
                    qrCaption = "",
                    colorMode = PrintColorMode.BLACK,
                    matchLogoTo80mm = true
                )

                val nowMs = System.currentTimeMillis()
                val result = client.sendTestPrint(config, escPayload.bytes)
                btnTestPrint.isEnabled = true
                if (isFinishing || isDestroyed) return@launch

                when (result) {
                    is PrintResult.Success -> {
                        configStore.recordTestResult(identity, result.timestampMs, "${result.resultCode}@${result.timestampMs}")
                        Toast.makeText(this@TemplateEditorActivity, getString(R.string.printer_sync_ok), Toast.LENGTH_SHORT).show()
                    }
                    is PrintResult.Failure -> {
                        configStore.recordTestResult(identity, nowMs, "ERR:${result.reason.code}")
                        val msg = if (result.detail.isNotBlank()) {
                            "${result.reason.name} (${result.detail})"
                        } else {
                            result.reason.name
                        }
                        Toast.makeText(this@TemplateEditorActivity, msg, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_TEMPLATE_MODE = "EXTRA_TEMPLATE_MODE"
        const val EXTRA_ENTRY_TEMPLATE_JSON = "EXTRA_ENTRY_TEMPLATE_JSON"
        const val EXTRA_ENTRY_TEMPLATE_ID = "EXTRA_ENTRY_TEMPLATE_ID"
        const val EXTRA_ENTRY_TEMPLATE_VERSION = "EXTRA_ENTRY_TEMPLATE_VERSION"
        const val EXTRA_ENTRY_TEMPLATE_IS_SYSTEM = "EXTRA_ENTRY_TEMPLATE_IS_SYSTEM"
        const val EXTRA_ENTRY_TEMPLATE_IS_ACTIVE = "EXTRA_ENTRY_TEMPLATE_IS_ACTIVE"
        private const val KEY_TICKET_PREFIX = "ticket_prefix"
        private const val KEY_SAMPLE_TICKET = "sample_ticket"
        private const val KEY_OPERATOR_LABEL = "operator_label"
        private const val KEY_SAMPLE_OPERATOR = "sample_operator"
    }
}
