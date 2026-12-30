package id.eparkir.rayns.ui.template

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ProgressBar
import android.widget.Toast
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
import id.eparkir.rayns.data.template.EntryTemplateKeys
import id.eparkir.rayns.data.template.EntryTemplateRepository
import id.eparkir.rayns.data.template.TemplateVersionConflictException
import kotlinx.coroutines.launch

class EntryTemplateActivity : BaseActivity() {

    override fun applyTopInsetToContent(): Boolean = false

    private lateinit var headerCtrl: PosHeaderController
    private lateinit var progressBar: ProgressBar
    private lateinit var adapter: EntryTemplateAdapter
    private lateinit var repo: EntryTemplateRepository
    private var currentItems: List<EntryTemplate> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_entry_template)

        val headerRoot = findViewById<View>(R.id.headerPosRoot)
            ?: findViewById<View>(R.id.include_header)
            ?: findViewById<View>(android.R.id.content)
        headerCtrl = PosHeaderController(headerRoot)

        val subtitle = intent.getStringExtra("NAMA_OPERATOR").orEmpty()
        headerCtrl.bind(
            title = getString(R.string.entry_tpl_title),
            subtitle = subtitle,
            badgeText = getString(R.string.entry_tpl_active_badge),
            isBackNavigation = true
        ) { finish() }

        progressBar = findViewById(R.id.progress_bar)
        val rv = findViewById<RecyclerView>(R.id.rv_templates)
        val btnAdd = findViewById<Button>(R.id.btn_add_template)

        val sessionStore = AuthSessionStore(applicationContext)
        val api = EntryTemplateApiClient(WorkerApiConfig.BASE_URL, sessionStore)
        repo = EntryTemplateRepository(api)

        val sampleData = EntryTemplateLabels.fromContext(
            context = this,
            brandName = getString(R.string.header_pos_title),
            address = subtitle,
            ticketNo = "PKR-000124",
            gateName = "GATE-01",
            operatorName = subtitle,
            plateNumber = "B 1234 XY",
            vehicleType = "MOTOR",
            entryTimeFormatted = "08:15"
        )

        adapter = EntryTemplateAdapter(
            sampleData = sampleData,
            onActivate = { item -> mutate { repo.activateTemplate(item.id) } },
            onEdit = { item -> openEditor(item) },
            onReset = { item -> mutate { repo.resetSystemTemplate(item.id) } },
            onDelete = { item -> mutate { repo.deleteOrHide(item.id) } }
        )

        rv.layoutManager = LinearLayoutManager(this)
        rv.adapter = adapter

        btnAdd.setOnClickListener { openEditor(null) }

        loadTemplates()
    }

    private fun openEditor(initial: EntryTemplate?) {
        EntryTemplateEditorDialog(initial) { updated, isCreate ->
            mutate {
                if (isCreate) repo.createCustom(updated)
                else repo.updateTemplate(updated, updated.version)
            }
        }.show(supportFragmentManager, EntryTemplateKeys.K_ITEM)
    }

    private fun loadTemplates() {
        lifecycleScope.launch {
            progressBar.visibility = View.VISIBLE
            repo.loadTemplates()
                .onSuccess { res ->
                    if (isFinishing || isDestroyed) return@onSuccess
                    currentItems = res.items
                    adapter.submitList(res.items)
                    res.activeId?.let { activeId ->
                        val activeCode = res.items.firstOrNull { it.id == activeId }?.code
                        if (!activeCode.isNullOrBlank()) {
                            headerCtrl.updateBadge(activeCode)
                        }
                    }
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
                    if (!isFinishing || !isDestroyed) loadTemplates()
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
}
