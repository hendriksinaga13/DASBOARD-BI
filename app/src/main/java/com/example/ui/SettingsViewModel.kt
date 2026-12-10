package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.M245Database
import com.example.data.local.OutletMasterEntity
import com.example.data.local.SettingConfigEntity
import com.example.data.local.TransactionEntity
import com.example.data.repository.M245Repository
import com.example.domain.AggregateBenchmarkEngine
import com.example.domain.FilterState
import com.example.domain.LocalFilterState
import com.example.domain.M245Formatters
import com.example.domain.SettingsHubUiState
import com.example.domain.UnifiedFilterEngine
import com.example.domain.settings.ExecutiveDashboardSummary
import com.example.domain.settings.FocusProductRule
import com.example.domain.settings.FocusProductRuleEngine
import com.example.domain.settings.HkCalendarConfig
import com.example.domain.settings.HkCalendarEngine
import com.example.domain.settings.HkRangeSummary
import com.example.domain.settings.HolidayEntry
import com.example.domain.settings.IncentiveRule
import com.example.domain.settings.IncentiveRuleEngine
import com.example.domain.settings.NplRule
import com.example.domain.settings.NplRuleEngine
import com.example.domain.settings.PromoProgramRule
import com.example.domain.settings.PromoProgramRuleEngine
import com.example.domain.settings.SettingModule
import com.example.domain.settings.SettingModuleSummary
import com.example.domain.settings.SharedCatalog
import com.example.domain.settings.SharedRuleEngine
import com.example.domain.settings.TargetRule
import com.example.domain.settings.TargetRuleEngine
import com.example.domain.settings.TargetRuleEvaluation
import com.example.domain.settings.TargetType
import com.example.domain.settings.WorkWeekPattern
import com.example.domain.settings.todayIso
import java.util.Locale
import kotlin.math.roundToLong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = M245Repository(
        appContext = application.applicationContext,
        dao = M245Database.getInstance(application).dao()
    )

    private val _state = MutableStateFlow(SettingsHubUiState())
    val state: StateFlow<SettingsHubUiState> = _state.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _executiveFilter = MutableStateFlow(FilterState() to LocalFilterState())

    private var cachedTransactions: List<TransactionEntity> = emptyList()

    init {
        viewModelScope.launch {
            combine(
                repository.transactionsFlow,
                repository.masterOutletsFlow,
                repository.settingConfigsFlow,
                _executiveFilter
            ) { txs, outlets, configs, execFilter ->
                SyncBundle(txs, outlets, configs, execFilter.first, execFilter.second)
            }.collectLatest { bundle ->
                cachedTransactions = bundle.transactions

                val computed = withContext(Dispatchers.Default) {
                    val hkConfig = HkCalendarEngine.fromEntities(bundle.configs)
                    val latestDay = bundle.transactions
                        .asSequence()
                        .map { it.day.trim() }
                        .filter { it.length >= 10 }
                        .maxOrNull()
                    val monthHkSummary = HkCalendarEngine.inferCurrentMonthHk(latestDay, hkConfig)

                    val catalog = SharedRuleEngine.buildCatalog(
                        transactions = bundle.transactions,
                        masterOutlets = bundle.outlets,
                        savedConfigs = bundle.configs
                    )
                    val summaries = SharedRuleEngine.buildModuleSummaries(bundle.configs)
                    val rules = bundle.configs
                        .filter { TargetRuleEngine.isTargetRuleEntity(it) }
                        .mapNotNull { TargetRuleEngine.fromEntity(it) }
                        .sortedByDescending { it.updatedAt }
                    val incentiveRules = bundle.configs
                        .filter { IncentiveRuleEngine.isIncentiveRuleEntity(it) }
                        .mapNotNull { IncentiveRuleEngine.fromEntity(it) }
                        .sortedByDescending { it.updatedAt }
                    val nplRules = bundle.configs
                        .filter { NplRuleEngine.isNplRuleEntity(it) }
                        .mapNotNull { NplRuleEngine.fromEntity(it) }
                        .sortedByDescending { it.updatedAt }
                    val focusRules = bundle.configs
                        .filter { FocusProductRuleEngine.isFocusRuleEntity(it) }
                        .mapNotNull { FocusProductRuleEngine.fromEntity(it) }
                        .sortedByDescending { it.updatedAt }
                    val programRules = bundle.configs
                        .filter { PromoProgramRuleEngine.isProgramRuleEntity(it) }
                        .mapNotNull { PromoProgramRuleEngine.fromEntity(it) }
                        .sortedByDescending { it.updatedAt }

                    // Executive respects Filter Global ∩ Filter Khusus Executive
                    // For commercial rules, apply non-time global+local filter so each rule's own Start–End Date governs time,
                    // while also respecting explicit activeMonths/fromDate/toDate for Executive 5W/13W/LM benchmark.
                    val execScopedNonTimeTx = bundle.transactions.filter { r ->
                        UnifiedFilterEngine.matchTransaction(r, bundle.globalFilter, bundle.localFilter, ignoreTime = true)
                    }
                    val execScopedOutlets = UnifiedFilterEngine.filterMasterOutlets(
                        outlets = bundle.outlets,
                        global = bundle.globalFilter,
                        local = bundle.localFilter
                    )
                    val execFilteredTx = UnifiedFilterEngine.filterTransactions(
                        allRows = bundle.transactions,
                        global = bundle.globalFilter,
                        local = bundle.localFilter
                    )
                    val (execBenchmark, salesmanAggMap) = AggregateBenchmarkEngine.computeWithEntityBreakdown(
                        allRows = bundle.transactions,
                        filteredRows = execFilteredTx,
                        globalFilter = bundle.globalFilter,
                        localFilter = bundle.localFilter,
                        fakturOnly = false,
                        keyExtractor = { it.salesman.ifBlank { "—" } }
                    )

                    val evaluations = rules.map { rule ->
                        TargetRuleEngine.evaluateRule(
                            rule = rule,
                            allTransactions = execScopedNonTimeTx,
                            masterOutlets = execScopedOutlets,
                            hkConfig = hkConfig
                        )
                    }
                    val incentiveEvals = incentiveRules.filter { it.isActive }.map { rule ->
                        IncentiveRuleEngine.evaluateRule(
                            rule = rule,
                            allTransactions = execScopedNonTimeTx,
                            masterOutlets = execScopedOutlets,
                            activeTargetEvaluations = evaluations,
                            catalog = catalog,
                            hkConfig = hkConfig
                        )
                    }
                    val nplEvals = nplRules.filter { it.isActive }.map { rule ->
                        NplRuleEngine.evaluateRule(
                            rule = rule,
                            allTransactions = execScopedNonTimeTx,
                            masterOutlets = execScopedOutlets,
                            catalog = catalog,
                            hkConfig = hkConfig
                        )
                    }
                    val focusEvals = focusRules.filter { it.isActive }.map { rule ->
                        FocusProductRuleEngine.evaluateRule(
                            rule = rule,
                            allTransactions = execScopedNonTimeTx,
                            hkConfig = hkConfig
                        )
                    }
                    val programEvals = programRules.filter { it.isActive }.map { rule ->
                        PromoProgramRuleEngine.evaluateRule(
                            rule = rule,
                            allTransactions = execScopedNonTimeTx,
                            hkConfig = hkConfig
                        )
                    }

                    val executiveSummary = TargetRuleEngine.buildExecutiveSummary(
                        evaluations = evaluations,
                        allTransactions = execScopedNonTimeTx,
                        masterOutlets = execScopedOutlets,
                        catalog = catalog,
                        hkConfig = hkConfig,
                        currentMonthHkSummary = monthHkSummary,
                        benchmark = execBenchmark,
                        salesmanAggregates = salesmanAggMap,
                        incentiveEvals = incentiveEvals,
                        nplEvals = nplEvals,
                        focusEvals = focusEvals,
                        programEvals = programEvals
                    )
                    ComputedSettings(
                        hkConfig = hkConfig,
                        monthHkSummary = monthHkSummary,
                        catalog = catalog,
                        summaries = summaries,
                        rules = rules,
                        incentiveRules = incentiveRules,
                        nplRules = nplRules,
                        focusRules = focusRules,
                        programRules = programRules,
                        evaluations = evaluations,
                        executiveSummary = executiveSummary
                    )
                }

                _state.update { cur ->
                    cur.copy(
                        hkConfig = computed.hkConfig,
                        currentMonthHkSummary = computed.monthHkSummary,
                        catalog = computed.catalog,
                        moduleSummaries = computed.summaries,
                        targetRules = computed.rules,
                        incentiveRules = computed.incentiveRules,
                        nplRules = computed.nplRules,
                        focusRules = computed.focusRules,
                        programRules = computed.programRules,
                        targetRuleEvaluations = computed.evaluations,
                        executiveSummary = computed.executiveSummary
                    )
                }
            }
        }
    }

    fun syncExecutiveFilter(global: FilterState, local: LocalFilterState) {
        val next = global to local
        if (_executiveFilter.value != next) {
            _executiveFilter.value = next
        }
    }

    fun openModule(module: SettingModule?) {
        if (module != null && !module.isImplemented) {
            _snackbarMessage.value = "${module.title} sudah terhubung di mesin bersama dan siap dikerjakan di tahap berikutnya."
            return
        }
        _state.update {
            it.copy(
                activeModule = module,
                editingTargetRule = null,
                editingIncentiveRule = null,
                editingNplRule = null,
                editingFocusRule = null,
                editingProgramRule = null
            )
        }
    }

    fun cancelAnyEditor() {
        _state.update {
            it.copy(
                editingTargetRule = null,
                editingIncentiveRule = null,
                editingNplRule = null,
                editingFocusRule = null,
                editingProgramRule = null
            )
        }
    }

    fun setWorkWeekPattern(pattern: WorkWeekPattern) {
        val updated = _state.value.hkConfig.copy(pattern = pattern)
        viewModelScope.launch {
            repository.saveSettingConfig(HkCalendarEngine.toEntity(updated))
            _snackbarMessage.value = "Pola Mesin HK diperbarui: ${pattern.label}"
        }
    }

    fun addHoliday(dateIso: String, label: String) {
        val cleanDate = dateIso.trim().take(10)
        if (cleanDate.length < 10) return
        val current = _state.value.hkConfig
        val nextList = (current.holidays.filterNot { it.date == cleanDate } +
            HolidayEntry(date = cleanDate, label = label.trim())).sortedBy { it.date }
        val updated = current.copy(holidays = nextList)
        viewModelScope.launch {
            repository.saveSettingConfig(HkCalendarEngine.toEntity(updated))
            _snackbarMessage.value = "Tanggal merah ${M245Formatters.fmtDateId(cleanDate)} ditambahkan ke Mesin HK"
        }
    }

    fun removeHoliday(dateIso: String) {
        val current = _state.value.hkConfig
        val nextList = current.holidays.filterNot { it.date == dateIso }
        val updated = current.copy(holidays = nextList)
        viewModelScope.launch {
            repository.saveSettingConfig(HkCalendarEngine.toEntity(updated))
            _snackbarMessage.value = "Tanggal merah ${M245Formatters.fmtDateId(dateIso)} dihapus"
        }
    }

    fun toggleHolidayDate(dateIso: String) {
        val current = _state.value.hkConfig
        val (updated, added) = HkCalendarEngine.toggleHoliday(dateIso, current)
        viewModelScope.launch {
            repository.saveSettingConfig(HkCalendarEngine.toEntity(updated))
            val labelDate = M245Formatters.fmtDateId(dateIso)
            _snackbarMessage.value = if (added) {
                "Tanggal $labelDate ditandai libur pada Mesin HK"
            } else {
                "Tanggal $labelDate dikembalikan sebagai Hari Kerja"
            }
        }
    }

    fun startCreateTargetRule() {
        val (defaultStart, defaultEnd) = inferDefaultDateRange()
        val draft = TargetRule(
            name = "",
            startDate = defaultStart,
            endDate = defaultEnd
        )
        _state.update { it.copy(editingTargetRule = draft) }
    }

    fun startEditTargetRule(rule: TargetRule) {
        _state.update { it.copy(editingTargetRule = rule) }
    }

    fun cancelTargetRuleEdit() {
        _state.update { it.copy(editingTargetRule = null) }
    }

    fun updateEditingTargetRule(transform: (TargetRule) -> TargetRule) {
        _state.update { cur ->
            val current = cur.editingTargetRule ?: return@update cur
            cur.copy(editingTargetRule = transform(current))
        }
    }

    fun saveEditingTargetRule() {
        val draft = _state.value.editingTargetRule ?: return
        val cleanName = draft.name.trim()
        if (cleanName.isEmpty()) {
            _snackbarMessage.value = "Nama target wajib diisi"
            return
        }
        if (draft.startDate.isBlank() || draft.endDate.isBlank()) {
            _snackbarMessage.value = "Start date dan End date wajib dipilih"
            return
        }
        if (draft.endDate < draft.startDate) {
            _snackbarMessage.value = "End date tidak boleh lebih awal dari Start date"
            return
        }
        if (draft.type == TargetType.PRODUCTIVITY && draft.productivityMetrics.isEmpty()) {
            _snackbarMessage.value = "Tambahkan minimal 1 kolom Productivity (EC, IPT, OA, HHT, VIR, MUST HAVE SKU, dll)"
            return
        }

        val toSave = draft.copy(name = cleanName, updatedAt = System.currentTimeMillis())
        val hkCount = HkCalendarEngine.calculateRange(toSave.startDate, toSave.endDate, _state.value.hkConfig).workingDays
        viewModelScope.launch {
            repository.saveSettingConfig(TargetRuleEngine.toEntity(toSave))
            _state.update { it.copy(editingTargetRule = null) }
            _snackbarMessage.value = "Target \"$cleanName\" ($hkCount HK) disimpan. Pencapaian otomatis tampil di Dashboard Executive."
        }
    }

    fun toggleTargetRuleActive(rule: TargetRule) {
        val updated = rule.copy(isActive = !rule.isActive, updatedAt = System.currentTimeMillis())
        viewModelScope.launch {
            repository.saveSettingConfig(TargetRuleEngine.toEntity(updated))
        }
    }

    fun deleteTargetRule(rule: TargetRule) {
        val entityId = TargetRuleEngine.toEntity(rule).configId
        viewModelScope.launch {
            repository.deleteSettingConfig(entityId)
            _snackbarMessage.value = "Pengaturan target \"${rule.name}\" dihapus"
        }
    }

    /**
     * Ekspor murni konfigurasi target (dilengkapi HK otomatis dari Start Date – End Date).
     */
    fun exportTargetConfigCsv() {
        val rules = _state.value.targetRules
        val hkConfig = _state.value.hkConfig
        if (rules.isEmpty()) {
            _snackbarMessage.value = "Belum ada pengaturan target untuk diekspor"
            return
        }
        viewModelScope.launch {
            val headers = listOf(
                "Nama_Target", "Tipe_Target", "Status", "Start_Date", "End_Date", "HK_Otomatis", "Salesman",
                "Divisi", "Subrandname", "Produk",
                "Target_Omset", "Target_Karton", "Target_Kolom_Productivity"
            )
            val rows = rules.map { r ->
                val hkDays = HkCalendarEngine.calculateRange(r.startDate, r.endDate, hkConfig).workingDays
                val prodTargets = r.productivityMetrics.joinToString(" | ") { m ->
                    "${m.name}: ${String.format(Locale.US, "%.1f", m.targetValue)}"
                }
                listOf(
                    r.name,
                    r.type.label,
                    if (r.isActive) "AKTIF" else "NONAKTIF",
                    r.startDate,
                    r.endDate,
                    hkDays.toString(),
                    r.salesman.ifBlank { "Semua Salesman" },
                    r.divisi.sorted().joinToString("; "),
                    r.subbrands.sorted().joinToString("; "),
                    r.products.sorted().joinToString("; "),
                    r.targetOmset.roundToLong().toString(),
                    String.format(Locale.US, "%.1f", r.targetCarton),
                    prodTargets
                )
            }
            repository.exportCsvAndShare("konfigurasi_target_m245.csv", headers, rows)
        }
    }

    // ─────────────────────────── INSENTIF SETTING CRUD ───────────────────────────

    fun startCreateIncentiveRule() {
        val (defaultStart, defaultEnd) = inferDefaultDateRange()
        _state.update {
            it.copy(editingIncentiveRule = IncentiveRule(startDate = defaultStart, endDate = defaultEnd))
        }
    }

    fun startEditIncentiveRule(rule: IncentiveRule) {
        _state.update { it.copy(editingIncentiveRule = rule) }
    }

    fun cancelIncentiveRuleEdit() {
        _state.update { it.copy(editingIncentiveRule = null) }
    }

    fun updateEditingIncentiveRule(transform: (IncentiveRule) -> IncentiveRule) {
        _state.update { cur ->
            val current = cur.editingIncentiveRule ?: return@update cur
            cur.copy(editingIncentiveRule = transform(current))
        }
    }

    fun saveEditingIncentiveRule() {
        val draft = _state.value.editingIncentiveRule ?: return
        val cleanName = draft.name.trim()
        if (cleanName.isEmpty()) {
            _snackbarMessage.value = "Nama skema insentif wajib diisi"
            return
        }
        if (draft.endDate < draft.startDate) {
            _snackbarMessage.value = "End date tidak boleh lebih awal dari Start date"
            return
        }
        if (draft.tiers.isEmpty() && draft.kpiBonuses.isEmpty()) {
            _snackbarMessage.value = "Tambahkan minimal 1 Tier % Target atau 1 Bonus KPI"
            return
        }
        val toSave = draft.copy(name = cleanName, updatedAt = System.currentTimeMillis())
        viewModelScope.launch {
            repository.saveSettingConfig(IncentiveRuleEngine.toEntity(toSave))
            _state.update { it.copy(editingIncentiveRule = null) }
            _snackbarMessage.value = "Skema insentif \"$cleanName\" disimpan dan aktif di Dashboard Executive."
        }
    }

    fun toggleIncentiveRuleActive(rule: IncentiveRule) {
        val updated = rule.copy(isActive = !rule.isActive, updatedAt = System.currentTimeMillis())
        viewModelScope.launch {
            repository.saveSettingConfig(IncentiveRuleEngine.toEntity(updated))
        }
    }

    fun deleteIncentiveRule(rule: IncentiveRule) {
        val id = IncentiveRuleEngine.toEntity(rule).configId
        viewModelScope.launch {
            repository.deleteSettingConfig(id)
            _snackbarMessage.value = "Skema insentif \"${rule.name}\" dihapus"
        }
    }

    fun exportIncentiveConfigCsv() {
        val rules = _state.value.incentiveRules
        if (rules.isEmpty()) {
            _snackbarMessage.value = "Belum ada pengaturan insentif untuk diekspor"
            return
        }
        viewModelScope.launch {
            val headers = listOf("Nama_Skema", "Status", "Start_Date", "End_Date", "Salesman", "Target_Acuan_Rp", "Tier_Target", "Bonus_KPI")
            val rows = rules.map { r ->
                val tierTxt = r.tiers.joinToString(" | ") { t ->
                    val maxStr = t.maxPct?.let { "-${it.toInt()}%" } ?: "+"
                    val valStr = if (t.isPercentOfOmset) "${t.rewardValue}%" else "Rp ${t.rewardValue.roundToLong()}"
                    "${t.minPct.toInt()}%$maxStr => $valStr"
                }
                val kpiTxt = r.kpiBonuses.joinToString(" | ") { k ->
                    "${k.metricName}>=${k.minTarget}: Rp ${k.bonusRp.roundToLong()}"
                }
                listOf(r.name, if (r.isActive) "AKTIF" else "NONAKTIF", r.startDate, r.endDate, r.salesman.ifBlank { "Semua" }, r.referenceTargetOmset.roundToLong().toString(), tierTxt, kpiTxt)
            }
            repository.exportCsvAndShare("konfigurasi_insentif_m245.csv", headers, rows)
        }
    }

    // ─────────────────────────── NPL SETTING CRUD ───────────────────────────

    fun startCreateNplRule() {
        val (defaultStart, defaultEnd) = inferDefaultDateRange()
        _state.update {
            it.copy(editingNplRule = NplRule(startDate = defaultStart, endDate = defaultEnd))
        }
    }

    fun startEditNplRule(rule: NplRule) {
        _state.update { it.copy(editingNplRule = rule) }
    }

    fun cancelNplRuleEdit() {
        _state.update { it.copy(editingNplRule = null) }
    }

    fun updateEditingNplRule(transform: (NplRule) -> NplRule) {
        _state.update { cur ->
            val current = cur.editingNplRule ?: return@update cur
            cur.copy(editingNplRule = transform(current))
        }
    }

    fun saveEditingNplRule() {
        val draft = _state.value.editingNplRule ?: return
        val cleanName = draft.name.trim()
        if (cleanName.isEmpty()) {
            _snackbarMessage.value = "Nama program NPL wajib diisi"
            return
        }
        if (draft.endDate < draft.startDate) {
            _snackbarMessage.value = "End date tidak boleh lebih awal dari Start date"
            return
        }
        if (draft.targetOa <= 0 && draft.targetRepeatOrder <= 0 && draft.targetCarton <= 0.0) {
            _snackbarMessage.value = "Isi minimal 1 target NPL (OA, Repeat Order, atau Karton)"
            return
        }
        val toSave = draft.copy(name = cleanName, updatedAt = System.currentTimeMillis())
        viewModelScope.launch {
            repository.saveSettingConfig(NplRuleEngine.toEntity(toSave))
            _state.update { it.copy(editingNplRule = null) }
            _snackbarMessage.value = "NPL \"$cleanName\" disimpan dan aktif di Dashboard Executive."
        }
    }

    fun toggleNplRuleActive(rule: NplRule) {
        val updated = rule.copy(isActive = !rule.isActive, updatedAt = System.currentTimeMillis())
        viewModelScope.launch {
            repository.saveSettingConfig(NplRuleEngine.toEntity(updated))
        }
    }

    fun deleteNplRule(rule: NplRule) {
        val id = NplRuleEngine.toEntity(rule).configId
        viewModelScope.launch {
            repository.deleteSettingConfig(id)
            _snackbarMessage.value = "Aturan NPL \"${rule.name}\" dihapus"
        }
    }

    fun exportNplConfigCsv() {
        val rules = _state.value.nplRules
        if (rules.isEmpty()) {
            _snackbarMessage.value = "Belum ada pengaturan NPL untuk diekspor"
            return
        }
        viewModelScope.launch {
            val headers = listOf("Nama_NPL", "Status", "Start_Date", "End_Date", "Salesman", "Divisi", "Subrandname", "SKU", "Target_OA", "Target_RO", "Target_Karton", "Min_Karton_Toko")
            val rows = rules.map { r ->
                listOf(
                    r.name, if (r.isActive) "AKTIF" else "NONAKTIF", r.startDate, r.endDate,
                    r.salesman.ifBlank { "Semua" }, r.divisi.joinToString("; "), r.subbrands.joinToString("; "), r.products.joinToString("; "),
                    r.targetOa.toString(), r.targetRepeatOrder.toString(),
                    String.format(Locale.US, "%.1f", r.targetCarton), String.format(Locale.US, "%.1f", r.minCartonPerOutlet)
                )
            }
            repository.exportCsvAndShare("konfigurasi_npl_m245.csv", headers, rows)
        }
    }

    // ─────────────────────────── PRODUK FOKUS CRUD ───────────────────────────

    fun startCreateFocusRule() {
        val (defaultStart, defaultEnd) = inferDefaultDateRange()
        _state.update {
            it.copy(editingFocusRule = FocusProductRule(startDate = defaultStart, endDate = defaultEnd))
        }
    }

    fun startEditFocusRule(rule: FocusProductRule) {
        _state.update { it.copy(editingFocusRule = rule) }
    }

    fun cancelFocusRuleEdit() {
        _state.update { it.copy(editingFocusRule = null) }
    }

    fun updateEditingFocusRule(transform: (FocusProductRule) -> FocusProductRule) {
        _state.update { cur ->
            val current = cur.editingFocusRule ?: return@update cur
            cur.copy(editingFocusRule = transform(current))
        }
    }

    fun saveEditingFocusRule() {
        val draft = _state.value.editingFocusRule ?: return
        val cleanName = draft.name.trim()
        if (cleanName.isEmpty()) {
            _snackbarMessage.value = "Nama Produk Fokus wajib diisi"
            return
        }
        if (draft.endDate < draft.startDate) {
            _snackbarMessage.value = "End date tidak boleh lebih awal dari Start date"
            return
        }
        if (draft.targetOmset <= 0.0 && draft.targetCarton <= 0.0 && draft.targetOa <= 0) {
            _snackbarMessage.value = "Isi minimal 1 target (Omset, Karton, atau OA)"
            return
        }
        val toSave = draft.copy(name = cleanName, updatedAt = System.currentTimeMillis())
        viewModelScope.launch {
            repository.saveSettingConfig(FocusProductRuleEngine.toEntity(toSave))
            _state.update { it.copy(editingFocusRule = null) }
            _snackbarMessage.value = "Produk Fokus \"$cleanName\" disimpan dan aktif di Dashboard Executive."
        }
    }

    fun toggleFocusRuleActive(rule: FocusProductRule) {
        val updated = rule.copy(isActive = !rule.isActive, updatedAt = System.currentTimeMillis())
        viewModelScope.launch {
            repository.saveSettingConfig(FocusProductRuleEngine.toEntity(updated))
        }
    }

    fun deleteFocusRule(rule: FocusProductRule) {
        val id = FocusProductRuleEngine.toEntity(rule).configId
        viewModelScope.launch {
            repository.deleteSettingConfig(id)
            _snackbarMessage.value = "Produk Fokus \"${rule.name}\" dihapus"
        }
    }

    fun exportFocusConfigCsv() {
        val rules = _state.value.focusRules
        if (rules.isEmpty()) {
            _snackbarMessage.value = "Belum ada pengaturan Produk Fokus untuk diekspor"
            return
        }
        viewModelScope.launch {
            val headers = listOf("Nama_Fokus", "Status", "Start_Date", "End_Date", "Salesman", "Divisi", "Subrandname", "SKU", "Target_Omset", "Target_Karton", "Target_OA")
            val rows = rules.map { r ->
                listOf(
                    r.name, if (r.isActive) "AKTIF" else "NONAKTIF", r.startDate, r.endDate,
                    r.salesman.ifBlank { "Semua" }, r.divisi.joinToString("; "), r.subbrands.joinToString("; "), r.products.joinToString("; "),
                    r.targetOmset.roundToLong().toString(), String.format(Locale.US, "%.1f", r.targetCarton), r.targetOa.toString()
                )
            }
            repository.exportCsvAndShare("konfigurasi_produk_fokus_m245.csv", headers, rows)
        }
    }

    // ─────────────────────────── PROGRAM BERJALAN CRUD ───────────────────────────

    fun startCreateProgramRule() {
        val (defaultStart, defaultEnd) = inferDefaultDateRange()
        _state.update {
            it.copy(editingProgramRule = PromoProgramRule(startDate = defaultStart, endDate = defaultEnd))
        }
    }

    fun startEditProgramRule(rule: PromoProgramRule) {
        _state.update { it.copy(editingProgramRule = rule) }
    }

    fun cancelProgramRuleEdit() {
        _state.update { it.copy(editingProgramRule = null) }
    }

    fun updateEditingProgramRule(transform: (PromoProgramRule) -> PromoProgramRule) {
        _state.update { cur ->
            val current = cur.editingProgramRule ?: return@update cur
            cur.copy(editingProgramRule = transform(current))
        }
    }

    fun saveEditingProgramRule() {
        val draft = _state.value.editingProgramRule ?: return
        val cleanName = draft.name.trim()
        if (cleanName.isEmpty()) {
            _snackbarMessage.value = "Nama Program Berjalan wajib diisi"
            return
        }
        if (draft.endDate < draft.startDate) {
            _snackbarMessage.value = "End date tidak boleh lebih awal dari Start date"
            return
        }
        if (draft.strata.none { it.minValue > 0.0 }) {
            _snackbarMessage.value = "Tambahkan minimal 1 strata dengan ambang minimal > 0"
            return
        }
        val toSave = draft.copy(name = cleanName, updatedAt = System.currentTimeMillis())
        viewModelScope.launch {
            repository.saveSettingConfig(PromoProgramRuleEngine.toEntity(toSave))
            _state.update { it.copy(editingProgramRule = null) }
            _snackbarMessage.value = "Program \"$cleanName\" disimpan dan aktif di Dashboard Executive."
        }
    }

    fun toggleProgramRuleActive(rule: PromoProgramRule) {
        val updated = rule.copy(isActive = !rule.isActive, updatedAt = System.currentTimeMillis())
        viewModelScope.launch {
            repository.saveSettingConfig(PromoProgramRuleEngine.toEntity(updated))
        }
    }

    fun deleteProgramRule(rule: PromoProgramRule) {
        val id = PromoProgramRuleEngine.toEntity(rule).configId
        viewModelScope.launch {
            repository.deleteSettingConfig(id)
            _snackbarMessage.value = "Program \"${rule.name}\" dihapus"
        }
    }

    fun exportProgramConfigCsv() {
        val rules = _state.value.programRules
        if (rules.isEmpty()) {
            _snackbarMessage.value = "Belum ada pengaturan Program Berjalan untuk diekspor"
            return
        }
        viewModelScope.launch {
            val headers = listOf("Nama_Program", "Status", "Start_Date", "End_Date", "Salesman", "Channel", "Tipe_Outlet", "Basis_Strata", "Strata_Reward")
            val rows = rules.map { r ->
                val strataTxt = r.strata.joinToString(" | ") { s ->
                    "${s.label} (>=${s.minValue.roundToLong()}): ${s.rewardDisplayText()}"
                }
                listOf(
                    r.name, if (r.isActive) "AKTIF" else "NONAKTIF", r.startDate, r.endDate,
                    r.salesman.ifBlank { "Semua" }, r.channels.joinToString("; "), r.outletTypes.joinToString("; "),
                    r.basisUnit.label, strataTxt
                )
            }
            repository.exportCsvAndShare("konfigurasi_program_berjalan_m245.csv", headers, rows)
        }
    }

    /**
     * Ekspor laporan gabungan Dashboard Executive (Target, Insentif, NPL, Produk Fokus & Program Berjalan).
     */
    fun exportExecutiveAchievementCsv() {
        val summary = _state.value.executiveSummary
        if (summary.totalCommercialActiveCount == 0) {
            _snackbarMessage.value = "Belum ada aturan komersial aktif untuk diekspor"
            return
        }
        viewModelScope.launch {
            val headers = listOf(
                "Modul", "Nama_Aturan", "Start_Date", "End_Date", "HK", "Salesman",
                "Ringkasan_Target", "Ringkasan_Realisasi", "Capaian_Pct_Atau_Payout", "Keterangan"
            )
            val rows = ArrayList<List<String>>()
            for (ev in summary.activeOmsetEvals + summary.activeProductivityEvals) {
                val r = ev.rule
                rows.add(
                    listOf(
                        "TARGET (${r.type.label})",
                        r.name, r.startDate, r.endDate, "${ev.hkRealized}/${ev.targetHk}",
                        r.salesman.ifBlank { "Semua" },
                        if (r.type == TargetType.OMSET) "Omset ${r.targetOmset.roundToLong()}" else "${r.productivityMetrics.size} KPI",
                        if (r.type == TargetType.OMSET) "Omset ${ev.omsetAchievement.actual.roundToLong()}" else "Avg ${String.format(Locale.US, "%.1f%%", ev.overallProductivityPct)}",
                        String.format(Locale.US, "%.1f%%", ev.primaryPct),
                        ev.primaryBand.name
                    )
                )
            }
            for (ev in summary.activeIncentiveEvals) {
                rows.add(
                    listOf(
                        "INSENTIF",
                        ev.rule.name, ev.rule.startDate, ev.rule.endDate, "${ev.hkRealized}/${ev.targetHk}",
                        ev.rule.salesman.ifBlank { "Semua" },
                        "${ev.rule.tiers.size} Tier + ${ev.rule.kpiBonuses.size} KPI",
                        "${ev.qualifiedSalesmenCount}/${ev.totalSalesmenCount} salesman lolos",
                        "Rp ${ev.totalPayoutRp.roundToLong()}",
                        "Tier Rp ${ev.totalTierPayoutRp.roundToLong()} | KPI Rp ${ev.totalKpiPayoutRp.roundToLong()}"
                    )
                )
            }
            for (ev in summary.activeNplEvals) {
                rows.add(
                    listOf(
                        "NPL",
                        ev.rule.name, ev.rule.startDate, ev.rule.endDate, "${ev.hkRealized}/${ev.targetHk}",
                        ev.rule.salesman.ifBlank { "Semua" },
                        "OA ${ev.rule.targetOa} | RO ${ev.rule.targetRepeatOrder} | Ctn ${String.format(Locale.US, "%.1f", ev.rule.targetCarton)}",
                        "OA ${ev.actualOa} | RO ${ev.actualRepeatOrder} | Ctn ${String.format(Locale.US, "%.1f", ev.actualCarton)}",
                        String.format(Locale.US, "%.1f%%", ev.overallPct),
                        "Cov DMP ${String.format(Locale.US, "%.1f%%", ev.coverageDmpPct)} | Sisa ${ev.remainingDmpOutlets} toko"
                    )
                )
            }
            for (ev in summary.activeFocusEvals) {
                rows.add(
                    listOf(
                        "PRODUK FOKUS",
                        ev.rule.name, ev.rule.startDate, ev.rule.endDate, "${ev.hkRealized}/${ev.targetHk}",
                        ev.rule.salesman.ifBlank { "Semua" },
                        "Oms ${ev.rule.targetOmset.roundToLong()} | Ctn ${String.format(Locale.US, "%.1f", ev.rule.targetCarton)} | OA ${ev.rule.targetOa}",
                        "Oms ${ev.omsetAchievement.actual.roundToLong()} | Ctn ${String.format(Locale.US, "%.1f", ev.cartonAchievement.actual)} | OA ${ev.oaAchievement.actual.toInt()}",
                        String.format(Locale.US, "%.1f%%", ev.overallPct),
                        "Share Omset ${String.format(Locale.US, "%.1f%%", ev.contributionSharePct)}"
                    )
                )
            }
            for (ev in summary.activeProgramEvals) {
                rows.add(
                    listOf(
                        "PROGRAM BERJALAN",
                        ev.rule.name, ev.rule.startDate, ev.rule.endDate, "${ev.hkRealized}/${ev.targetHk}",
                        ev.rule.salesman.ifBlank { "Semua" },
                        "${ev.rule.strata.size} Strata (${ev.rule.basisUnit.label})",
                        "${ev.qualifiedOutletsCount} lolos | ${ev.nearMissOutletsCount} hampir lolos",
                        "Klaim Rp ${ev.totalEstimatedClaimRp.roundToLong()}",
                        "Omset Program Rp ${ev.totalProgramOmset.roundToLong()}"
                    )
                )
            }
            repository.exportCsvAndShare("laporan_executive_komersial_m245.csv", headers, rows)
        }
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    private fun inferDefaultDateRange(): Pair<String, String> {
        val validDays = cachedTransactions
            .asSequence()
            .map { it.day.trim() }
            .filter { it.length >= 10 }
            .sorted()
            .toList()
        if (validDays.isNotEmpty()) {
            val latest = validDays.last()
            val monthSummary = HkCalendarEngine.calculateMonthSummary(latest.substring(0, 7), _state.value.hkConfig)
            if (monthSummary.isValidRange) {
                return monthSummary.startDate to monthSummary.endDate
            }
        }
        val todayMonth = HkCalendarEngine.calculateMonthSummary(todayIso().substring(0, 7), _state.value.hkConfig)
        return if (todayMonth.isValidRange) {
            todayMonth.startDate to todayMonth.endDate
        } else {
            val today = todayIso()
            today to today
        }
    }

    private data class SyncBundle(
        val transactions: List<TransactionEntity>,
        val outlets: List<OutletMasterEntity>,
        val configs: List<SettingConfigEntity>,
        val globalFilter: FilterState,
        val localFilter: LocalFilterState
    )

    private data class ComputedSettings(
        val hkConfig: HkCalendarConfig,
        val monthHkSummary: HkRangeSummary,
        val catalog: SharedCatalog,
        val summaries: List<SettingModuleSummary>,
        val rules: List<TargetRule>,
        val incentiveRules: List<IncentiveRule>,
        val nplRules: List<NplRule>,
        val focusRules: List<FocusProductRule>,
        val programRules: List<PromoProgramRule>,
        val evaluations: List<TargetRuleEvaluation>,
        val executiveSummary: ExecutiveDashboardSummary
    )
}
