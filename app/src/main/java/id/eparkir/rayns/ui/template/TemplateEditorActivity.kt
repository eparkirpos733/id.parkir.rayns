package id.eparkir.rayns.ui.template

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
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
import id.eparkir.rayns.data.template.EntryTemplateRepository
import id.eparkir.rayns.data.template.HeaderAlign
import id.eparkir.rayns.data.template.TemplateAlign
import id.eparkir.rayns.data.template.TemplateVersionConflictException
import kotlinx.coroutines.launch
import org.json.JSONObject

class TemplateEditorActivity : BaseActivity() {

    enum class TemplateMode {
        ENTRY,
        EXIT
    }

    private lateinit var tabContainers: List<FrameLayout>
    private lateinit var tvSubtitle: TextView
    private lateinit var tvModeBadge: TextView
    private lateinit var repo: EntryTemplateRepository

    private var initialEntryTemplate: EntryTemplate? = null
    private var operatorName: String = ""

    private val mode: TemplateMode by lazy {
        val raw = intent.getStringExtra(EXTRA_TEMPLATE_MODE).orEmpty().uppercase()
        if (raw == TemplateMode.EXIT.name) TemplateMode.EXIT else TemplateMode.ENTRY
    }

    override fun applySystemBarInsetsToContent(): Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_template_editor)

        val sessionStore = AuthSessionStore(applicationContext)
        repo = EntryTemplateRepository(EntryTemplateApiClient(WorkerApiConfig.BASE_URL, sessionStore))

        parseInitialTemplate()
        setupInsets()
        bindHeader()
        bindTabs()
        inflateTabContents()
        bindIdentitasSpinners()
        populateFromInitial()
        bindBottomBar()
        switchTab(0)
    }

    private fun parseInitialTemplate() {
        val rawJson = intent.getStringExtra(EXTRA_ENTRY_TEMPLATE_JSON).orEmpty()
        if (rawJson.isNotBlank()) {
            runCatching {
                val parsed = EntryTemplateApiClientParser.parse(JSONObject(rawJson))
                initialEntryTemplate = parsed.copy(
                    id = intent.getStringExtra(EXTRA_ENTRY_TEMPLATE_ID) ?: parsed.id,
                    version = intent.getIntExtra(EXTRA_ENTRY_TEMPLATE_VERSION, parsed.version),
                    isSystem = intent.getBooleanExtra(EXTRA_ENTRY_TEMPLATE_IS_SYSTEM, parsed.isSystem),
                    isActive = intent.getBooleanExtra(EXTRA_ENTRY_TEMPLATE_IS_ACTIVE, parsed.isActive)
                )
            }
        }
    }

    private fun setupInsets() {
        val header = findViewById<View>(R.id.header_editor_root)
        val bottomBar = findViewById<View>(R.id.bar_editor_actions)
        val headerBaseTop = header.paddingTop
        val bottomBaseBottom = bottomBar.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.root_template_editor)) { _, insets ->
            val sysBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            header.updatePadding(top = headerBaseTop + sysBars.top)
            bottomBar.updatePadding(bottom = bottomBaseBottom + maxOf(sysBars.bottom, ime.bottom))
            insets
        }
    }

    private fun bindHeader() {
        findViewById<ImageButton>(R.id.btn_back_editor).setOnClickListener { finish() }
        tvSubtitle = findViewById(R.id.tv_editor_subtitle)
        tvModeBadge = findViewById(R.id.tv_editor_mode_badge)

        operatorName = intent.getStringExtra("NAMA_OPERATOR").orEmpty()
        val isExit = mode == TemplateMode.EXIT
        val labelMode = getString(if (isExit) R.string.tpl_mode_exit else R.string.tpl_mode_entry)
        tvSubtitle.text = if (operatorName.isNotBlank()) {
            getString(R.string.tpl_editor_subtitle_mode_operator, labelMode, operatorName)
        } else {
            getString(R.string.tpl_editor_subtitle_mode_only, labelMode)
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
        val icons = listOf(
            android.R.drawable.ic_menu_myplaces,
            android.R.drawable.ic_menu_gallery,
            android.R.drawable.ic_menu_manage,
            android.R.drawable.ic_menu_sort_by_size,
            android.R.drawable.ic_menu_view
        )

        titles.forEachIndexed { index, title ->
            tabLayout.addTab(
                tabLayout.newTab()
                    .setText(title)
                    .setIcon(icons[index])
            )
        }

        tabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) = switchTab(tab.position)
            override fun onTabUnselected(tab: TabLayout.Tab) = Unit
            override fun onTabReselected(tab: TabLayout.Tab) = switchTab(tab.position)
        })
    }

    private fun inflateTabContents() {
        layoutInflater.inflate(R.layout.tab_template_identitas, tabContainers[0], true)
        layoutInflater.inflate(R.layout.tab_template_kolom, tabContainers[3], true)

        val isExit = mode == TemplateMode.EXIT
        tabContainers[3].findViewById<View>(R.id.section_payment_methods)?.visibility =
            if (isExit) View.VISIBLE else View.GONE
        tabContainers[3].findViewById<View>(R.id.sw_col_duration)?.visibility =
            if (isExit) View.VISIBLE else View.GONE
        tabContainers[3].findViewById<View>(R.id.sw_col_card)?.visibility =
            if (isExit) View.VISIBLE else View.GONE
    }

    private fun bindIdentitasSpinners() {
        val aligns = TemplateAlign.entries.map { getString(it.labelRes) }
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, aligns)
        tabContainers[0].findViewById<Spinner>(R.id.sp_header_align)?.adapter = adapter
        tabContainers[0].findViewById<Spinner>(R.id.sp_subheader_align)?.adapter = adapter
    }

    private fun populateFromInitial() {
        val base = initialEntryTemplate
        val idRoot = tabContainers[0]
        val colRoot = tabContainers[3]

        idRoot.findViewById<EditText>(R.id.et_tpl_name)?.setText(base?.name.orEmpty())
        idRoot.findViewById<EditText>(R.id.et_header_text)?.setText(base?.headerTitle.orEmpty())
        idRoot.findViewById<EditText>(R.id.et_subheader_text)?.setText(base?.subtitle.orEmpty())

        val alignIdx = when (base?.headerAlign) {
            HeaderAlign.LEFT -> 0
            HeaderAlign.RIGHT -> 2
            else -> 1
        }
        idRoot.findViewById<Spinner>(R.id.sp_header_align)?.setSelection(alignIdx)

        colRoot.findViewById<SwitchMaterial>(R.id.sw_col_header)?.isChecked = base != null
        colRoot.findViewById<SwitchMaterial>(R.id.sw_col_subheader)?.isChecked =
            base?.subtitle?.isNotBlank() == true
        colRoot.findViewById<SwitchMaterial>(R.id.sw_col_address)?.isChecked = base?.showAddress == true
        colRoot.findViewById<SwitchMaterial>(R.id.sw_col_ticket)?.isChecked = base?.showTicketNo ?: true
        colRoot.findViewById<SwitchMaterial>(R.id.sw_col_gate)?.isChecked = base?.showGateOperator == true
        colRoot.findViewById<SwitchMaterial>(R.id.sw_col_plate)?.isChecked = base?.showPlate ?: true
    }

    private fun buildEntryTemplateFromForm(): EntryTemplate {
        val base = initialEntryTemplate
        val idRoot = tabContainers[0]
        val colRoot = tabContainers[3]

        val name = idRoot.findViewById<EditText>(R.id.et_tpl_name)?.text?.toString()?.trim().orEmpty()
        val header = idRoot.findViewById<EditText>(R.id.et_header_text)?.text?.toString()?.trim().orEmpty()
        val subheader = idRoot.findViewById<EditText>(R.id.et_subheader_text)?.text?.toString()?.trim().orEmpty()
        val align = when (idRoot.findViewById<Spinner>(R.id.sp_header_align)?.selectedItemPosition) {
            0 -> HeaderAlign.LEFT
            2 -> HeaderAlign.RIGHT
            else -> HeaderAlign.CENTER
        }

        return (base ?: EntryTemplate(
            id = "",
            scopeKey = EntryTemplateKeys.SCOPE_GLOBAL,
            code = "",
            name = "",
            headerTitle = "",
            barcodeFormat = BarcodeFormat.CODE_128,
            barcodeSize = BarcodeSize.MEDIUM
        )).copy(
            name = name.ifEmpty { base?.name.orEmpty() },
            headerTitle = header.ifEmpty { base?.headerTitle.orEmpty() },
            subtitle = subheader,
            headerAlign = align,
            showAddress = colRoot.findViewById<SwitchMaterial>(R.id.sw_col_address)?.isChecked ?: false,
            showTicketNo = colRoot.findViewById<SwitchMaterial>(R.id.sw_col_ticket)?.isChecked ?: true,
            showGateOperator = colRoot.findViewById<SwitchMaterial>(R.id.sw_col_gate)?.isChecked ?: false,
            showPlate = colRoot.findViewById<SwitchMaterial>(R.id.sw_col_plate)?.isChecked ?: true
        )
    }

    private fun switchTab(position: Int) {
        tabContainers.forEachIndexed { idx, container ->
            container.visibility = if (idx == position) View.VISIBLE else View.GONE
        }
        findViewById<View>(R.id.scroll_editor_content).scrollTo(0, 0)
    }

    private fun bindBottomBar() {
        val btnSave = findViewById<MaterialButton>(R.id.btn_save_template)
        val btnReset = findViewById<MaterialButton>(R.id.btn_reset_template)
        val btnTestPrint = findViewById<MaterialButton>(R.id.btn_test_print_template)

        btnSave.setOnClickListener {
            if (mode == TemplateMode.EXIT) {
                Toast.makeText(this, getString(R.string.tpl_toast_save_ready, mode.name), Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val updated = buildEntryTemplateFromForm()
            val isCreate = initialEntryTemplate == null || initialEntryTemplate?.id.isNullOrBlank()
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
            populateFromInitial()
            Toast.makeText(this, getString(R.string.tpl_toast_reset_draft, mode.name), Toast.LENGTH_SHORT).show()
        }

        btnTestPrint.setOnClickListener {
            val tpl = buildEntryTemplateFromForm()
            val sample = EntryTemplateLabels.fromContext(
                context = this,
                brandName = getString(R.string.header_pos_title),
                address = operatorName,
                ticketNo = "",
                gateName = "",
                operatorName = operatorName,
                plateNumber = "",
                vehicleType = "",
                entryTimeFormatted = ""
            )
            val preview = EntryTemplateFormatter.renderPreviewText(tpl, sample)
            Toast.makeText(this, preview.lines().firstOrNull().orEmpty().ifBlank {
                getString(R.string.tpl_toast_test_print_ready, mode.name)
            }, Toast.LENGTH_SHORT).show()
        }
    }

    companion object {
        const val EXTRA_TEMPLATE_MODE = "EXTRA_TEMPLATE_MODE"
        const val EXTRA_ENTRY_TEMPLATE_JSON = "EXTRA_ENTRY_TEMPLATE_JSON"
        const val EXTRA_ENTRY_TEMPLATE_ID = "EXTRA_ENTRY_TEMPLATE_ID"
        const val EXTRA_ENTRY_TEMPLATE_VERSION = "EXTRA_ENTRY_TEMPLATE_VERSION"
        const val EXTRA_ENTRY_TEMPLATE_IS_SYSTEM = "EXTRA_ENTRY_TEMPLATE_IS_SYSTEM"
        const val EXTRA_ENTRY_TEMPLATE_IS_ACTIVE = "EXTRA_ENTRY_TEMPLATE_IS_ACTIVE"
    }
}
