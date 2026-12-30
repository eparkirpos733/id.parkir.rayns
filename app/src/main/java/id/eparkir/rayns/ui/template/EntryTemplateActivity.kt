package id.eparkir.rayns.ui.template

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ProgressBar
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import id.eparkir.rayns.BaseActivity
import id.eparkir.rayns.PosHeaderController
import id.eparkir.rayns.R
import id.eparkir.rayns.auth.WorkerApiConfig
import id.eparkir.rayns.data.auth.AuthSessionStore
import id.eparkir.rayns.data.template.EntryTemplate
import id.eparkir.rayns.data.template.EntryTemplateApiClient
import id.eparkir.rayns.data.template.EntryTemplateRepository
import id.eparkir.rayns.data.template.TemplateVersionConflictException
import kotlinx.coroutines.launch

class EntryTemplateActivity : BaseActivity() {

    override fun applyTopInsetToContent(): Boolean = true

    private lateinit var headerCtrl: PosHeaderController
    private lateinit var progressBar: ProgressBar
    private lateinit var adapter: EntryTemplateAdapter
    private lateinit var repo: EntryTemplateRepository
    private var currentItems: List<EntryTemplate> = emptyList()
    private var operatorName: String = ""

    private val editorLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && !isFinishing && !isDestroyed) {
            loadTemplates()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_entry_template)

        val headerRoot = findViewById<View>(R.id.headerPosRoot)
            ?: findViewById<View>(R.id.include_header)
            ?: findViewById<View>(android.R.id.content)
        headerCtrl = PosHeaderController(headerRoot)

        operatorName = intent.getStringExtra("NAMA_OPERATOR").orEmpty()
        headerCtrl.bind(
            title = getString(R.string.entry_tpl_title),
            subtitle = operatorName,
            badgeText = getString(R.string.entry_tpl_active_badge),
            isBackNavigation = true
        ) { finish() }

        progressBar = findViewById(R.id.progress_bar)
        val rv = findViewById<RecyclerView>(R.id.rv_templates)
        val btnAdd = findViewById<Button>(R.id.btn_add_template)

        val sessionStore = AuthSessionStore(applicationContext)
        val api = EntryTemplateApiClient(WorkerApiConfig.BASE_URL, sessionStore)
        repo = EntryTemplateRepository(api)

        val prefs = getSharedPreferences(PREFS_BRANDING, Context.MODE_PRIVATE)
        val savedBrand = prefs.getString(KEY_BRAND_NAME, "").orEmpty()
            .ifBlank { getString(R.string.header_pos_title) }
        val savedLocation = prefs.getString(KEY_LOCATION_NAME, "").orEmpty()
            .ifBlank { operatorName }
        val savedTicket = prefs.getString(KEY_SAMPLE_TICKET, "").orEmpty()

        val sampleData = EntryTemplateLabels.fromContext(
            context = this,
            brandName = savedBrand,
            address = savedLocation,
            ticketNo = savedTicket,
            gateName = "GATE-1",
            operatorName = operatorName.ifBlank { "Operator" },
            plateNumber = "B 1234 XYZ",
            vehicleType = "MOTOR",
            entryTimeFormatted = "08:00"
        )

        adapter = EntryTemplateAdapter(
            sampleData = sampleData,
            onActivate = { item -> mutate { repo.activateTemplate(item.id) } },
            onEdit = { item -> openEditor(item, savedBrand, savedLocation) },
            onReset = { item -> confirmReset(item) },
            onDelete = { item -> confirmDelete(item) }
        )

        rv.layoutManager = LinearLayoutManager(this)
        rv.adapter = adapter

        btnAdd.setOnClickListener { openEditor(null, savedBrand, savedLocation) }

        loadTemplates()
    }

    private fun confirmReset(item: EntryTemplate) {
        AlertDialog.Builder(this)
            .setTitle(R.string.entry_tpl_reset)
            .setMessage(getString(R.string.tpl_toast_reset_draft, item.code.ifBlank { item.name }))
            .setNegativeButton(R.string.entry_tpl_cancel, null)
            .setPositiveButton(R.string.entry_tpl_reset) { _, _ ->
                mutate { repo.resetSystemTemplate(item.id) }
            }
            .show()
    }

    private fun confirmDelete(item: EntryTemplate) {
        AlertDialog.Builder(this)
            .setTitle(R.string.entry_tpl_delete)
            .setMessage("${item.code.ifBlank { item.name }} — ${item.name}")
            .setNegativeButton(R.string.entry_tpl_cancel, null)
            .setPositiveButton(R.string.entry_tpl_delete) { _, _ ->
                mutate { repo.deleteOrHide(item.id) }
            }
            .show()
    }

    private fun openEditor(initial: EntryTemplate?, brandName: String, locationName: String) {
        val intent = Intent(this, TemplateEditorActivity::class.java).apply {
            putExtra(TemplateEditorActivity.EXTRA_TEMPLATE_MODE, TemplateEditorActivity.TemplateMode.ENTRY.name)
            putExtra("NAMA_OPERATOR", operatorName)
            putExtra(EXTRA_BRAND_NAME, brandName)
            putExtra(EXTRA_LOCATION_NAME, locationName)
            if (initial != null) {
                putExtra(TemplateEditorActivity.EXTRA_ENTRY_TEMPLATE_JSON, initial.toJsonPayload())
                putExtra(TemplateEditorActivity.EXTRA_ENTRY_TEMPLATE_ID, initial.id)
                putExtra(TemplateEditorActivity.EXTRA_ENTRY_TEMPLATE_VERSION, initial.version)
                putExtra(TemplateEditorActivity.EXTRA_ENTRY_TEMPLATE_IS_SYSTEM, initial.isSystem)
                putExtra(TemplateEditorActivity.EXTRA_ENTRY_TEMPLATE_IS_ACTIVE, initial.isActive)
            }
        }
        editorLauncher.launch(intent)
    }

    private fun loadTemplates() {
        lifecycleScope.launch {
            progressBar.visibility = View.VISIBLE
            repo.loadTemplates()
                .onSuccess { res ->
                    if (isFinishing || isDestroyed) return@onSuccess
                    currentItems = res.items
                    adapter.submitList(res.items)

                    val activeItem = res.items.firstOrNull { it.id == res.activeId }
                        ?: res.items.firstOrNull { it.isActive }
                    val badgeText = activeItem?.code?.takeIf { it.isNotBlank() }
                        ?: getString(R.string.entry_tpl_active_badge)
                    headerCtrl.updateBadge(badgeText)
                }
                .onFailure { err ->
                    if (!isFinishing && !isDestroyed) showError(err)
                }
            if (!isFinishing && !isDestroyed) {
                progressBar.visibility = View.GONE
            }
        }
    }

    private fun mutate(block: suspend () -> Result<EntryTemplate?>) {
        lifecycleScope.launch {
            progressBar.visibility = View.VISIBLE
            block()
                .onSuccess {
                    if (!isFinishing && !isDestroyed) {
                        loadTemplates()
                    }
                }
                .onFailure { err ->
                    if (!isFinishing && !isDestroyed) {
                        progressBar.visibility = View.GONE
                        showError(err)
                    }
                }
        }
    }

    private fun showError(err: Throwable) {
        val conflict = (err as? TemplateVersionConflictException)
            ?: (err.cause as? TemplateVersionConflictException)
        if (conflict != null) {
            Toast.makeText(this, R.string.entry_tpl_conflict, Toast.LENGTH_SHORT).show()
            loadTemplates()
            return
        }
        val msg = err.message.orEmpty()
        if (msg.isNotBlank()) {
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
        }
    }

    companion object {
        const val PREFS_BRANDING = "eparkir_template_branding"
        const val KEY_BRAND_NAME = "brand_name"
        const val KEY_LOCATION_NAME = "location_name"
        const val KEY_SAMPLE_TICKET = "sample_ticket"
        const val EXTRA_BRAND_NAME = "EXTRA_BRAND_NAME"
        const val EXTRA_LOCATION_NAME = "EXTRA_LOCATION_NAME"
    }
}
