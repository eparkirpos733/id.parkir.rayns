package id.eparkir.rayns.ui.tariff

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButtonToggleGroup
import id.eparkir.rayns.BaseActivity
import id.eparkir.rayns.PosHeaderController
import id.eparkir.rayns.R
import id.eparkir.rayns.data.auth.AuthSessionStore
import id.eparkir.rayns.data.tariff.PricingMode
import id.eparkir.rayns.data.tariff.RoundingMode
import id.eparkir.rayns.data.tariff.TariffApiClient
import id.eparkir.rayns.data.tariff.TariffCacheStore
import id.eparkir.rayns.data.tariff.TariffCalculator
import id.eparkir.rayns.data.tariff.TariffRule
import id.eparkir.rayns.data.tariff.TariffSyncResult
import id.eparkir.rayns.data.tariff.TariffVehicleType
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MasterTarifActivity : BaseActivity() {

    override fun applySystemBarInsetsToContent(): Boolean = false

    private lateinit var cacheStore: TariffCacheStore
    private lateinit var apiClient: TariffApiClient
    private lateinit var headerController: PosHeaderController

    private val rulesMap = mutableMapOf<TariffVehicleType, TariffRule>()
    private var currentVehicle = TariffVehicleType.MOTOR

    private var entryMillis: Long = System.currentTimeMillis() - (3L * 60L * 60L * 1000L)
    private var exitMillis: Long = System.currentTimeMillis()
    private var isSaving = false

    private val gateOptions = listOf("ALL")
    private val roundingOptions = listOf(RoundingMode.CEIL, RoundingMode.BUFFER_5M)

    private val rupiahFormat by lazy {
        NumberFormat.getNumberInstance(Locale("in", "ID"))
    }
    private val dateTimeFmt by lazy {
        SimpleDateFormat("dd/MM HH:mm", Locale("in", "ID"))
    }

    // Views
    private lateinit var headerRoot: View
    private lateinit var tvHeaderBadge: TextView
    private lateinit var tvUpdatedInfo: TextView
    private lateinit var tvVersionBadge: TextView
    private lateinit var toggleVehicle: MaterialButtonToggleGroup
    private lateinit var cbRuleActive: CheckBox
    private lateinit var rgPricingMode: RadioGroup
    private lateinit var rbProgressive: RadioButton
    private lateinit var rbFlat: RadioButton
    private lateinit var spGateScope: Spinner
    private lateinit var etGraceMin: EditText
    private lateinit var spRoundingMode: Spinner
    private lateinit var etFirstBlockMin: EditText
    private lateinit var etFirstBlockFee: EditText
    private lateinit var etNextBlockMin: EditText
    private lateinit var etNextBlockFee: EditText
    private lateinit var etDailyCap: EditText
    private lateinit var etLostTicketFee: EditText
    private lateinit var cbOvernight: CheckBox
    private lateinit var btnEntryTime: Button
    private lateinit var btnExitTime: Button
    private lateinit var cbLostTicket: CheckBox
    private lateinit var btnRunSim: Button
    private lateinit var tvSimDuration: TextView
    private lateinit var tvSimTotal: TextView
    private lateinit var btnSaveGlobal: Button
    private lateinit var tvSyncStatus: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_master_tarif)

        val sessionStore = AuthSessionStore(this)
        cacheStore = TariffCacheStore(this)
        apiClient = TariffApiClient(sessionStore = sessionStore)

        bindViews()
        applyInsets()
        setupSpinners()
        setupListeners()

        // Muat cache lokal dulu agar langsung tampil tanpa layar kosong
        rulesMap.putAll(cacheStore.loadAll("GLOBAL"))
        bindRuleToForm(getOrEmptyRule(currentVehicle))
        updateSimTimeButtons()
        runSimulation()

        // Sinkronisasi awal ke server global
        syncFromServer(showToastOnFail = false)
    }

    private fun bindViews() {
        val headerView = findViewById<View?>(R.id.headerPosRoot)
            ?: findViewById<View?>(R.id.headerPosInclude)
            ?: error("Header view not found: check headerPosRoot in header_pos_bar.xml")
        headerRoot = headerView

        tvHeaderBadge = headerRoot.findViewById(R.id.tvHeaderBadge)
        headerController = PosHeaderController(headerRoot).apply {
            bind(
                title = getString(R.string.tariff_title),
                subtitle = getString(R.string.tariff_gate_all),
                badgeText = getString(R.string.tariff_sync),
                isBackNavigation = true,
                onNavClick = { finish() }
            )
        }

        val btnSyncGlobal = findViewById<Button>(R.id.btnSyncGlobal)

        tvUpdatedInfo = findViewById(R.id.tvUpdatedInfo)
        tvVersionBadge = findViewById(R.id.tvVersionBadge)
        toggleVehicle = findViewById(R.id.toggleVehicle)
        cbRuleActive = findViewById(R.id.cbRuleActive)
        rgPricingMode = findViewById(R.id.rgPricingMode)
        rbProgressive = findViewById(R.id.rbProgressive)
        rbFlat = findViewById(R.id.rbFlat)
        spGateScope = findViewById(R.id.spGateScope)
        etGraceMin = findViewById(R.id.etGraceMin)
        spRoundingMode = findViewById(R.id.spRoundingMode)
        etFirstBlockMin = findViewById(R.id.etFirstBlockMin)
        etFirstBlockFee = findViewById(R.id.etFirstBlockFee)
        etNextBlockMin = findViewById(R.id.etNextBlockMin)
        etNextBlockFee = findViewById(R.id.etNextBlockFee)
        etDailyCap = findViewById(R.id.etDailyCap)
        etLostTicketFee = findViewById(R.id.etLostTicketFee)
        cbOvernight = findViewById(R.id.cbOvernight)
        btnEntryTime = findViewById(R.id.btnEntryTime)
        btnExitTime = findViewById(R.id.btnExitTime)
        cbLostTicket = findViewById(R.id.cbLostTicket)
        btnRunSim = findViewById(R.id.btnRunSim)
        tvSimDuration = findViewById(R.id.tvSimDuration)
        tvSimTotal = findViewById(R.id.tvSimTotal)
        btnSaveGlobal = findViewById(R.id.btnSaveGlobal)
        tvSyncStatus = findViewById(R.id.tvSyncStatus)

        tvHeaderBadge.setOnClickListener { syncFromServer(showToastOnFail = true) }
        btnSyncGlobal.setOnClickListener { syncFromServer(showToastOnFail = true) }
    }

    private fun applyInsets() {
        val scrollView = findViewById<View>(R.id.scrollTariff)
        val baseHeaderTop = headerRoot.paddingTop
        val baseScrollBottom = scrollView.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(headerRoot) { v, insets ->
            val statusTop = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top
            v.updatePadding(top = baseHeaderTop + statusTop)
            insets
        }
        ViewCompat.setOnApplyWindowInsetsListener(scrollView) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            v.updatePadding(bottom = baseScrollBottom + maxOf(bars.bottom, ime.bottom))
            insets
        }
        ViewCompat.requestApplyInsets(headerRoot)
        ViewCompat.requestApplyInsets(scrollView)
    }

    private fun setupSpinners() {
        val gateLabels = listOf(getString(R.string.tariff_gate_all))
        spGateScope.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, gateLabels)

        val roundLabels = roundingOptions.map { it.label }
        spRoundingMode.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, roundLabels)
    }

    private fun setupListeners() {
        toggleVehicle.check(R.id.btnTabMotor)
        toggleVehicle.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            val target = when (checkedId) {
                R.id.btnTabMobil -> TariffVehicleType.MOBIL
                R.id.btnTabTrukBus -> TariffVehicleType.TRUK_BUS
                else -> TariffVehicleType.MOTOR
            }
            if (target != currentVehicle) {
                rulesMap[currentVehicle] = readRuleFromForm(currentVehicle)
                currentVehicle = target
                bindRuleToForm(getOrEmptyRule(currentVehicle))
                runSimulation()
            }
        }

        btnEntryTime.setOnClickListener {
            pickDateTime(entryMillis) { picked ->
                entryMillis = picked
                updateSimTimeButtons()
                runSimulation()
            }
        }

        btnExitTime.setOnClickListener {
            pickDateTime(exitMillis) { picked ->
                exitMillis = picked
                updateSimTimeButtons()
                runSimulation()
            }
        }

        cbLostTicket.setOnCheckedChangeListener { _, _ -> runSimulation() }
        btnRunSim.setOnClickListener { runSimulation() }
        btnSaveGlobal.setOnClickListener { saveToGlobal() }
    }

    private fun getOrEmptyRule(type: TariffVehicleType): TariffRule =
        rulesMap[type] ?: TariffRule(scopeKey = "GLOBAL", vehicleType = type)

    private fun bindRuleToForm(rule: TariffRule) {
        cbRuleActive.isChecked = rule.isActive
        if (rule.pricingMode == PricingMode.FLAT) {
            rbFlat.isChecked = true
        } else {
            rbProgressive.isChecked = true
        }
        spGateScope.setSelection(0)

        etGraceMin.setText(rule.gracePeriodMin.toString())
        val roundIdx = roundingOptions.indexOfFirst { it == rule.roundingMode }.coerceAtLeast(0)
        spRoundingMode.setSelection(roundIdx)

        etFirstBlockMin.setText(rule.firstBlockMin.toString())
        etFirstBlockFee.setText(rule.firstBlockFee.toString())
        etNextBlockMin.setText(rule.nextBlockMin.toString())
        etNextBlockFee.setText(rule.nextBlockFee.toString())
        etDailyCap.setText(rule.dailyCap.toString())
        etLostTicketFee.setText(rule.lostTicketFee.toString())
        cbOvernight.isChecked = rule.overnightEnabled

        val actor = rule.updatedByName.ifBlank { "-" }
        val time = rule.updatedAt.ifBlank { "-" }
        tvUpdatedInfo.text = if (rule.updatedByName.isBlank() && rule.updatedAt.isBlank()) {
            getString(R.string.tariff_updated_empty)
        } else {
            getString(R.string.tariff_updated_fmt, actor, time)
        }
        tvVersionBadge.text = getString(R.string.tariff_version_fmt, rule.version)
    }

    private fun readRuleFromForm(type: TariffVehicleType): TariffRule {
        val existing = getOrEmptyRule(type)
        val pricingMode = if (rgPricingMode.checkedRadioButtonId == R.id.rbFlat) {
            PricingMode.FLAT
        } else {
            PricingMode.PROGRESSIVE
        }
        val roundingMode = roundingOptions.getOrElse(spRoundingMode.selectedItemPosition) {
            RoundingMode.CEIL
        }

        return existing.copy(
            scopeKey = "GLOBAL",
            vehicleType = type,
            gateScope = gateOptions.firstOrNull() ?: "ALL",
            isActive = cbRuleActive.isChecked,
            pricingMode = pricingMode,
            gracePeriodMin = etGraceMin.text.toString().toIntOrNull()?.coerceAtLeast(0) ?: 0,
            roundingMode = roundingMode,
            firstBlockMin = etFirstBlockMin.text.toString().toIntOrNull()?.coerceAtLeast(1) ?: 60,
            firstBlockFee = etFirstBlockFee.text.toString().toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
            nextBlockMin = etNextBlockMin.text.toString().toIntOrNull()?.coerceAtLeast(1) ?: 60,
            nextBlockFee = etNextBlockFee.text.toString().toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
            dailyCap = etDailyCap.text.toString().toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
            lostTicketFee = etLostTicketFee.text.toString().toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
            overnightEnabled = cbOvernight.isChecked
        )
    }

    private fun updateSimTimeButtons() {
        btnEntryTime.text = "${getString(R.string.tariff_entry_time)}\n${dateTimeFmt.format(Date(entryMillis))}"
        btnExitTime.text = "${getString(R.string.tariff_exit_time)}\n${dateTimeFmt.format(Date(exitMillis))}"
    }

    private fun pickDateTime(initialMillis: Long, onPicked: (Long) -> Unit) {
        val cal = Calendar.getInstance().apply { timeInMillis = initialMillis }
        DatePickerDialog(
            this,
            { _, year, month, day ->
                TimePickerDialog(
                    this,
                    { _, hour, minute ->
                        cal.set(Calendar.YEAR, year)
                        cal.set(Calendar.MONTH, month)
                        cal.set(Calendar.DAY_OF_MONTH, day)
                        cal.set(Calendar.HOUR_OF_DAY, hour)
                        cal.set(Calendar.MINUTE, minute)
                        cal.set(Calendar.SECOND, 0)
                        onPicked(cal.timeInMillis)
                    },
                    cal.get(Calendar.HOUR_OF_DAY),
                    cal.get(Calendar.MINUTE),
                    true
                ).show()
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    private fun runSimulation() {
        val draftRule = readRuleFromForm(currentVehicle)
        val res = TariffCalculator.calculate(
            rule = draftRule,
            entryMillis = entryMillis,
            exitMillis = exitMillis,
            lostTicket = cbLostTicket.isChecked
        )

        if (!res.valid) {
            tvSimDuration.text = res.errorMessage.orEmpty()
            tvSimTotal.text = getString(R.string.tariff_sim_total_fmt, "0")
            return
        }

        tvSimDuration.text = getString(R.string.tariff_sim_duration_fmt, res.durationLabel, res.blockCount)
        tvSimTotal.text = getString(R.string.tariff_sim_total_fmt, rupiahFormat.format(res.totalFee))
    }

    private fun syncFromServer(showToastOnFail: Boolean) {
        lifecycleScope.launch {
            setBusy(true)
            when (val result = apiClient.fetchTariffs("GLOBAL")) {
                is TariffSyncResult.Success -> {
                    if (result.rules.isNotEmpty()) {
                        rulesMap.clear()
                        result.rules.forEach { rulesMap[it.vehicleType] = it }
                        cacheStore.saveAll("GLOBAL", result.rules)
                        bindRuleToForm(getOrEmptyRule(currentVehicle))
                        runSimulation()
                    }
                    setStatus(getString(R.string.tariff_status_synced), isError = false)
                }

                is TariffSyncResult.Conflict -> {
                    result.currentRule?.let {
                        rulesMap[it.vehicleType] = it
                        cacheStore.upsertRule("GLOBAL", it)
                        if (it.vehicleType == currentVehicle) bindRuleToForm(it)
                    }
                    setStatus(getString(R.string.tariff_status_conflict), isError = true)
                }

                is TariffSyncResult.Error -> {
                    setStatus(getString(R.string.tariff_status_offline), isError = true)
                    if (showToastOnFail) {
                        Toast.makeText(this@MasterTarifActivity, result.message, Toast.LENGTH_SHORT).show()
                    }
                }
            }
            setBusy(false)
        }
    }

    private fun saveToGlobal() {
        if (isSaving) return
        val draft = readRuleFromForm(currentVehicle)
        rulesMap[currentVehicle] = draft
        cacheStore.upsertRule("GLOBAL", draft)

        lifecycleScope.launch {
            setBusy(true)
            when (val result = apiClient.saveTariff(draft)) {
                is TariffSyncResult.Success -> {
                    val updated = result.rules.firstOrNull { it.vehicleType == currentVehicle }
                    if (updated != null) {
                        rulesMap[currentVehicle] = updated
                        cacheStore.upsertRule("GLOBAL", updated)
                        bindRuleToForm(updated)
                    }
                    runSimulation()
                    setStatus(getString(R.string.tariff_status_synced), isError = false)
                    Toast.makeText(this@MasterTarifActivity, R.string.tariff_save_global, Toast.LENGTH_SHORT).show()
                }

                is TariffSyncResult.Conflict -> {
                    result.currentRule?.let {
                        rulesMap[it.vehicleType] = it
                        cacheStore.upsertRule("GLOBAL", it)
                        if (it.vehicleType == currentVehicle) bindRuleToForm(it)
                    }
                    setStatus(getString(R.string.tariff_status_conflict), isError = true)
                    Toast.makeText(this@MasterTarifActivity, result.message, Toast.LENGTH_SHORT).show()
                }

                is TariffSyncResult.Error -> {
                    setStatus(getString(R.string.tariff_status_offline), isError = true)
                    Toast.makeText(this@MasterTarifActivity, result.message, Toast.LENGTH_SHORT).show()
                }
            }
            setBusy(false)
        }
    }

    private fun setBusy(busy: Boolean) {
        isSaving = busy
        btnSaveGlobal.isEnabled = !busy
        btnSaveGlobal.alpha = if (busy) 0.65f else 1.0f
        findViewById<View>(R.id.btnSyncGlobal).isEnabled = !busy
        tvHeaderBadge.isEnabled = !busy
    }

    private fun setStatus(text: String, isError: Boolean) {
        tvSyncStatus.text = text
        tvSyncStatus.setTextColor(if (isError) 0xFFFCA5A5.toInt() else 0xFF6EE7B7.toInt())
    }
}
