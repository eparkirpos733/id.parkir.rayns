package id.eparkir.rayns.ui.template

import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.google.android.material.button.MaterialButton
import com.google.android.material.tabs.TabLayout
import id.eparkir.rayns.BaseActivity
import id.eparkir.rayns.R

class TemplateEditorActivity : BaseActivity() {

    enum class TemplateMode {
        ENTRY,
        EXIT
    }

    private lateinit var tabContainers: List<FrameLayout>
    private lateinit var tvSubtitle: TextView
    private lateinit var tvModeBadge: TextView

    private val mode: TemplateMode by lazy {
        val raw = intent.getStringExtra(EXTRA_TEMPLATE_MODE).orEmpty().uppercase()
        if (raw == TemplateMode.EXIT.name) TemplateMode.EXIT else TemplateMode.ENTRY
    }

    override fun applySystemBarInsetsToContent(): Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_template_editor)

        setupInsets()
        bindHeader()
        bindTabs()
        inflateTabContents()
        bindBottomBar()
        switchTab(0)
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

        val operatorName = intent.getStringExtra("NAMA_OPERATOR").orEmpty()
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

    private fun switchTab(position: Int) {
        tabContainers.forEachIndexed { idx, container ->
            container.visibility = if (idx == position) View.VISIBLE else View.GONE
        }
        findViewById<View>(R.id.scroll_editor_content).scrollTo(0, 0)
    }

    private fun bindBottomBar() {
        findViewById<MaterialButton>(R.id.btn_save_template).setOnClickListener {
            Toast.makeText(this, getString(R.string.tpl_toast_save_ready, mode.name), Toast.LENGTH_SHORT).show()
        }
        findViewById<MaterialButton>(R.id.btn_reset_template).setOnClickListener {
            Toast.makeText(this, getString(R.string.tpl_toast_reset_draft, mode.name), Toast.LENGTH_SHORT).show()
        }
        findViewById<MaterialButton>(R.id.btn_test_print_template).setOnClickListener {
            Toast.makeText(this, getString(R.string.tpl_toast_test_print_ready, mode.name), Toast.LENGTH_SHORT).show()
        }
    }

    companion object {
        const val EXTRA_TEMPLATE_MODE = "EXTRA_TEMPLATE_MODE"
    }
}
