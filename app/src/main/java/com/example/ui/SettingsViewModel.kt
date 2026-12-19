package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.M245Database
import com.example.data.local.OutletMasterEntity
import com.example.data.local.ProductMasterEntity
import com.example.data.local.RayonAliasEntity
import com.example.data.local.SettingConfigEntity
import com.example.data.local.TransactionEntity
import com.example.data.repository.DatasetHydrationPhase
import com.example.data.repository.M245Repository
import com.example.data.repository.SharedDatasetSnapshot
import com.example.domain.AggregateBenchmarkEngine
import com.example.domain.FilterState
import com.example.domain.LocalFilterState
import com.example.domain.M245Formatters
import com.example.domain.SettingsHubUiState
import com.example.domain.UnifiedFilterEngine
import com.example.domain.settings.DynamicKpiEvaluation
import com.example.domain.settings.DynamicKpiPreset
import com.example.domain.settings.DynamicKpiRule
import com.example.domain.settings.DynamicKpiRuleEngine
import com.example.domain.settings.ExecutiveDashboardSummary
import com.example.domain.settings.FocusProductRule
import com.example.domain.settings.FocusProductRuleEngine
import com.example.domain.settings.HkCalendarConfig
import com.example.domain.settings.HkCalendarEngine
import com.example.domain.settings.HkDynamicPeriod
import com.example.domain.settings.HkRangeSummary
import com.example.domain.settings.HolidayEntry
import com.example.domain.settings.IncentiveRule
import com.example.domain.settings.IncentiveRuleEngine
import com.example.domain.settings.MustHaveRule
import com.example.domain.settings.MustHaveRuleEngine
import com.example.domain.settings.MustHaveRuleEvaluation
import com.example.domain.settings.MustHaveSlot
import com.example.domain.settings.NplRule
import com.example.domain.settings.NplRuleEngine
import com.example.domain.settings.NplRuleEvaluation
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
import java.io.File
import java.util.Locale
import java.util.UUID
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
    private val _overviewFilter = MutableStateFlow(FilterState() to LocalFilterState())
    private val _isLazyActive = MutableStateFlow(true)

    private var cachedCatalogSignature: Triple<Long, Int, Int>? = null
    private var cachedCatalog: SharedCatalog = SharedCatalog()
    private var lastComputedSignature: SettingsComputeSignature? = null

    init {
        viewModelScope.launch {
            val dataFlow = combine(
                repository.sharedDatasetFlow,
                repository.settingConfigsFlow,
                repository.productMasterFlow
            ) { dataset, configs, prodMaster ->
                DataBundle(dataset, configs, prodMaster)
            }
            combine(
                dataFlow,
                _executiveFilter,
                _overviewFilter,
                _isLazyActive
            ) { data, execFilter, ovFilter, isActive ->
                SyncBundle(
                    dataset = data.dataset,
                    configs = data.configs,
                    productMaster = data.productMaster,
                    globalFilter = execFilter.first,
                    localFilter = execFilter.second,
                    overviewGlobalFilter = ovFilter.first,
                    overviewLocalFilter = ovFilter.second,
                    isLazyActive = isActive
                )
            }.collectLatest { bundle ->
                val normTxs = bundle.dataset.transactions
                val normOutlets = bundle.dataset.masterOutlets

                // While Stage 1 initial load is still in progress, show skeleton and wait
                if (bundle.dataset.hydrationPhase == DatasetHydrationPhase.IDLE ||
                    bundle.dataset.hydrationPhase == DatasetHydrationPhase.LOADING_ACTIVE
                ) {
                    _state.update { if (it.isComputing) it else it.copy(isComputing = true) }
                    return@collectLatest
                }

                val signature = SettingsComputeSignature(
                    datasetVersion = bundle.dataset.datasetVersion,
                    configsHash = bundle.configs.hashCode(),
                    productMasterHash = bundle.productMaster.hashCode(),
                    globalFilter = bundle.globalFilter,
                    localFilter = bundle.localFilter,
                    overviewGlobalFilter = bundle.overviewGlobalFilter,
                    overviewLocalFilter = bundle.overviewLocalFilter
                )

                // Lazy gate: skip heavy rule evaluation when user is on unrelated tabs
                if (!bundle.isLazyActive) {
                    return@collectLatest
                }

                // Cache hit: avoid recomputing if dataset/configs/filters are unchanged
                if (signature == lastComputedSignature) {
                    _state.update { if (it.isComputing) it.copy(isComputing = false) else it }
                    return@collectLatest
                }

                _state.update { it.copy(isComputing = true) }

                val computed = withContext(Dispatchers.Default) {
                    val hkConfig = HkCalendarEngine.fromEntities(bundle.configs)
                    val latestDay = bundle.dataset.latestDay
                    val monthHkSummary = HkCalendarEngine.inferCurrentMonthHk(latestDay, hkConfig)

                    val catalogSig = Triple(
                        bundle.dataset.datasetVersion,
                        bundle.configs.hashCode(),
                        bundle.productMaster.hashCode()
                    )
                    val catalog = if (catalogSig == cachedCatalogSignature) {
                        cachedCatalog
                    } else {
                        SharedRuleEngine.buildCatalog(
                            transactions = normTxs,
                            masterOutlets = normOutlets,
                            savedConfigs = bundle.configs,
                            productMaster = bundle.productMaster
                        ).also {
                            cachedCatalog = it
                            cachedCatalogSignature = catalogSig
                        }
                    }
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
                    val mustHaveRules = bundle.configs
                        .filter { MustHaveRuleEngine.isMustHaveRuleEntity(it) }
                        .mapNotNull { MustHaveRuleEngine.fromEntity(it) }
                        .sortedByDescending { it.updatedAt }
                    val focusRules = bundle.configs
                        .filter { FocusProductRuleEngine.isFocusRuleEntity(it) }
                        .mapNotNull { FocusProductRuleEngine.fromEntity(it) }
                        .sortedByDescending { it.updatedAt }
                    val programRules = bundle.configs
                        .filter { PromoProgramRuleEngine.isProgramRuleEntity(it) }
                        .mapNotNull { PromoProgramRuleEngine.fromEntity(it) }
                        .sortedByDescending { it.updatedAt }
                    val dynamicKpiRules = bundle.configs
                        .filter { DynamicKpiRuleEngine.isDynamicKpiRuleEntity(it) }
                        .mapNotNull { DynamicKpiRuleEngine.fromEntity(it) }
                        .sortedWith(compareBy<DynamicKpiRule> { it.sortOrder }.thenByDescending { it.updatedAt })

                    // Executive uses the exact same unified Global Filter + single AggregateBenchmarkEngine
                    val execScopedNonTimeTx = normTxs.filter { r ->
                        UnifiedFilterEngine.matchTransaction(r, bundle.globalFilter, bundle.localFilter, ignoreTime = true)
                    }
                    val execScopedOutlets = UnifiedFilterEngine.filterMasterOutlets(
                        outlets = normOutlets,
                        global = bundle.globalFilter,
                        local = bundle.localFilter
                    )
                    val execFilteredTx = UnifiedFilterEngine.filterTransactions(
                        allRows = normTxs,
                        global = bundle.globalFilter,
                        local = bundle.localFilter,
                        allMonths = bundle.dataset.allKnownMonths
                    )
                    val (execBenchmark, salesmanAggMap) = AggregateBenchmarkEngine.computeWithEntityBreakdown(
                        allRows = normTxs,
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
                            hkConfig = hkConfig,
                            focusRules = focusRules,
                            nplRules = nplRules,
                            mustHaveRules = mustHaveRules,
                            programRules = programRules,
                            dynamicKpiRules = dynamicKpiRules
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
                    val activeTargetRules = rules.filter { it.isActive }
                    val nplEvals = nplRules.filter { it.isActive }.map { rule ->
                        NplRuleEngine.evaluateRule(
                            rule = rule,
                            allTransactions = execScopedNonTimeTx,
                            masterOutlets = execScopedOutlets,
                            catalog = catalog,
                            hkConfig = hkConfig,
                            activeTargetRules = activeTargetRules
                        )
                    }
                    val mustHaveEvals = mustHaveRules.filter { it.isActive }.map { rule ->
                        MustHaveRuleEngine.evaluateRule(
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
                            hkConfig = hkConfig,
                            activeTargetRules = activeTargetRules
                        )
                    }
                    val programEvals = programRules.filter { it.isActive }.map { rule ->
                        PromoProgramRuleEngine.evaluateRule(
                            rule = rule,
                            allTransactions = execScopedNonTimeTx,
                            hkConfig = hkConfig
                        )
                    }
                    val dynamicKpiEvals = dynamicKpiRules
                        .filter { it.isActive && it.showInExecutive }
                        .map { rule ->
                            DynamicKpiRuleEngine.evaluateRule(
                                rule = rule,
                                allTransactions = execScopedNonTimeTx,
                                masterOutlets = execScopedOutlets,
                                catalog = catalog,
                                hkConfig = hkConfig,
                                activeTargetRules = activeTargetRules
                            )
                        }

                    val overviewNplEvals = if (
                        bundle.overviewGlobalFilter == bundle.globalFilter &&
                        bundle.overviewLocalFilter == bundle.localFilter
                    ) {
                        nplEvals
                    } else {
                        val ovScopedNonTimeTx = normTxs.filter { r ->
                            UnifiedFilterEngine.matchTransaction(
                                r,
                                bundle.overviewGlobalFilter,
                                bundle.overviewLocalFilter,
                                ignoreTime = true
                            )
                        }
                        val ovScopedOutlets = UnifiedFilterEngine.filterMasterOutlets(
                            outlets = normOutlets,
                            global = bundle.overviewGlobalFilter,
                            local = bundle.overviewLocalFilter
                        )
                        nplRules.filter { it.isActive }.map { rule ->
                            NplRuleEngine.evaluateRule(
                                rule = rule,
                                allTransactions = ovScopedNonTimeTx,
                                masterOutlets = ovScopedOutlets,
                                catalog = catalog,
                                hkConfig = hkConfig,
                                activeTargetRules = activeTargetRules
                            )
                        }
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
                        mustHaveEvals = mustHaveEvals,
                        focusEvals = focusEvals,
                        programEvals = programEvals,
                        dynamicKpiEvals = dynamicKpiEvals
                    )
                    ComputedSettings(
                        hkConfig = hkConfig,
                        monthHkSummary = monthHkSummary,
                        catalog = catalog,
                        summaries = summaries,
                        rules = rules,
                        incentiveRules = incentiveRules,
                        nplRules = nplRules,
                        mustHaveRules = mustHaveRules,
                        focusRules = focusRules,
                        programRules = programRules,
                        dynamicKpiRules = dynamicKpiRules,
                        evaluations = evaluations,
                        executiveSummary = executiveSummary,
                        overviewNplEvals = overviewNplEvals
                    )
                }

                lastComputedSignature = signature
                _state.update { cur ->
                    cur.copy(
                        isComputing = false,
                        hkConfig = computed.hkConfig,
                        currentMonthHkSummary = computed.monthHkSummary,
                        catalog = computed.catalog,
                        moduleSummaries = computed.summaries,
                        targetRules = computed.rules,
                        incentiveRules = computed.incentiveRules,
                        nplRules = computed.nplRules,
                        mustHaveRules = computed.mustHaveRules,
                        focusRules = computed.focusRules,
                        programRules = computed.programRules,
                        dynamicKpiRules = computed.dynamicKpiRules,
                        targetRuleEvaluations = computed.evaluations,
                        executiveSummary = computed.executiveSummary,
                        overviewNplEvals = computed.overviewNplEvals
                    )
                }
            }
        }
    }

    fun setLazyActive(active: Boolean) {
        if (_isLazyActive.value != active) {
            _isLazyActive.value = active
        }
    }

    fun syncExecutiveFilter(global: FilterState, local: LocalFilterState) {
        val next = global to local
        if (_executiveFilter.value != next) {
            _executiveFilter.value = next
        }
    }

    fun syncOverviewFilter(global: FilterState, local: LocalFilterState) {
        val next = global to local
        if (_overviewFilter.value != next) {
            _overviewFilter.value = next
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
                editingMustHaveRule = null,
                previewMustHaveEvaluation = null,
                editingFocusRule = null,
                editingProgramRule = null,
                editingDynamicKpiRule = null,
                previewDynamicKpiEvaluation = null
            )
        }
    }

    fun cancelAnyEditor() {
        _state.update {
            it.copy(
                editingTargetRule = null,
                editingIncentiveRule = null,
                editingNplRule = null,
                editingMustHaveRule = null,
                previewMustHaveEvaluation = null,
                editingFocusRule = null,
                editingProgramRule = null,
                editingDynamicKpiRule = null,
                previewDynamicKpiEvaluation = null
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

    fun saveDynamicHkPeriod(
        name: String,
        startDate: String,
        endDate: String,
        manualHkOverride: Int?
    ) {
        val cleanStart = startDate.trim().take(10)
        val cleanEnd = endDate.trim().take(10)
        if (cleanStart.length < 10 || cleanEnd.length < 10) return
        val current = _state.value.hkConfig
        val period = HkDynamicPeriod(
            id = "HKP_${System.currentTimeMillis()}",
            name = name.trim().ifBlank { "$cleanStart – $cleanEnd" },
            startDate = cleanStart,
            endDate = cleanEnd,
            manualHkOverride = manualHkOverride?.takeIf { it > 0 }
        )
        val summary = HkCalendarEngine.calculatePeriodSummary(period, current)
        if (!summary.isValidRange) return
        val updated = current.copy(
            activePeriodId = period.id,
            customPeriods = (listOf(period) + current.customPeriods).distinctBy { it.id }
        )
        viewModelScope.launch {
            repository.saveSettingConfig(HkCalendarEngine.toEntity(updated))
            _snackbarMessage.value = "Periode HK '${period.name}' (${summary.workingDays} HK) disimpan & diaktifkan"
        }
    }

    fun activateDynamicHkPeriod(periodId: String?) {
        val current = _state.value.hkConfig
        val target = periodId?.let { id -> current.customPeriods.firstOrNull { it.id == id } }
        val updated = current.copy(activePeriodId = target?.id)
        viewModelScope.launch {
            repository.saveSettingConfig(HkCalendarEngine.toEntity(updated))
            _snackbarMessage.value = if (target != null) {
                val hk = HkCalendarEngine.calculatePeriodSummary(target, updated).workingDays
                "Periode HK dinamis aktif: ${target.name} ($hk HK)"
            } else {
                "Kembali ke mode HK Otomatis Bulan Kalender"
            }
        }
    }

    fun deleteDynamicHkPeriod(periodId: String) {
        val current = _state.value.hkConfig
        val nextPeriods = current.customPeriods.filterNot { it.id == periodId }
        val nextActive = if (current.activePeriodId == periodId) null else current.activePeriodId
        val updated = current.copy(
            activePeriodId = nextActive,
            customPeriods = nextPeriods
        )
        viewModelScope.launch {
            repository.saveSettingConfig(HkCalendarEngine.toEntity(updated))
            _snackbarMessage.value = "Periode HK dinamis dihapus"
        }
    }

    fun startCreateTargetRule() {
        val (defaultStart, defaultEnd) = inferDefaultDateRange()
        val catalogDivs = _state.value.catalog.divisi.filter { it.isNotBlank() && it != "—" }
        val initialDivs = (if (catalogDivs.isNotEmpty()) catalogDivs else listOf("5", "6", "8", "16"))
            .map { com.example.domain.settings.DivisionTargetEntry(division = it, targetOmset = 0.0) }
        val initialGlobalProd = listOf("EC", "OA", "IPT", "HHT").map {
            com.example.domain.settings.ProductivityMetricEntry(name = it, targetValue = 0.0)
        }
        val draft = TargetRule(
            type = TargetType.UNIFIED,
            name = "",
            startDate = defaultStart,
            endDate = defaultEnd,
            divisionTargets = initialDivs,
            productivityMetrics = initialGlobalProd
        )
        _state.update { it.copy(editingTargetRule = draft) }
    }

    fun startEditTargetRule(rule: TargetRule) {
        val prepared = if (rule.type == TargetType.UNIFIED) {
            val catalogDivs = _state.value.catalog.divisi.filter { it.isNotBlank() && it != "—" }
            val existingDivLower = rule.divisionTargets.map { it.division.trim().lowercase(Locale.ROOT) }.toSet()
            val mergedDivs = rule.divisionTargets +
                (if (rule.divisionTargets.isEmpty()) (if (catalogDivs.isNotEmpty()) catalogDivs else listOf("5", "6", "8", "16")) else emptyList())
                    .filter { it.trim().lowercase(Locale.ROOT) !in existingDivLower }
                    .map { com.example.domain.settings.DivisionTargetEntry(division = it, targetOmset = 0.0) }
            rule.copy(divisionTargets = mergedDivs)
        } else {
            rule
        }
        _state.update { it.copy(editingTargetRule = prepared) }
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
        val autoLabel = buildString {
            append("Target ")
            append(draft.salesman.ifBlank { "Semua Salesman" })
            if (draft.startDate.length >= 7) {
                append(" · ")
                append(draft.startDate.substring(0, 7))
            }
        }
        val cleanName = draft.name.trim().ifBlank {
            if (draft.type == TargetType.UNIFIED) autoLabel else ""
        }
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
        if (draft.type == TargetType.UNIFIED && draft.effectiveTotalOmset <= 0.0 && !draft.hasAnyProductivityTarget) {
            _snackbarMessage.value = "Isi minimal 1 angka Target Omset Divisi atau Produktivitas"
            return
        }

        val syncedTargetOmset = if (draft.type == TargetType.UNIFIED) {
            draft.effectiveTotalOmset
        } else {
            draft.targetOmset
        }
        val toSave = draft.copy(
            name = cleanName,
            targetOmset = syncedTargetOmset,
            updatedAt = System.currentTimeMillis()
        )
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
        val toSave = draft.copy(name = cleanName, updatedAt = System.currentTimeMillis())
        viewModelScope.launch {
            repository.saveSettingConfig(NplRuleEngine.toEntity(toSave))
            _state.update { it.copy(editingNplRule = null) }
            _snackbarMessage.value = "Definisi NPL \"$cleanName\" disimpan. Atur angka target per salesman di Target Setting."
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

    // ─────────────────────────── MUST HAVE SKU CRUD ───────────────────────────

    fun startCreateMustHaveRule() {
        val (defaultStart, defaultEnd) = inferDefaultDateRange()
        val initial = MustHaveRule(
            startDate = defaultStart,
            endDate = defaultEnd,
            slots = listOf(MustHaveSlot()),
            minRequiredSlots = 1,
            targetCompliancePct = 80.0
        )
        _state.update { it.copy(editingMustHaveRule = initial, previewMustHaveEvaluation = null) }
    }

    fun startEditMustHaveRule(rule: MustHaveRule) {
        val normalized = if (rule.slots.isEmpty()) rule.copy(slots = listOf(MustHaveSlot())) else rule
        _state.update { it.copy(editingMustHaveRule = normalized) }
        refreshMustHavePreview(normalized)
    }

    fun cancelMustHaveRuleEdit() {
        _state.update { it.copy(editingMustHaveRule = null, previewMustHaveEvaluation = null) }
    }

    fun updateEditingMustHaveRule(transform: (MustHaveRule) -> MustHaveRule) {
        var nextDraft: MustHaveRule? = null
        _state.update { cur ->
            val current = cur.editingMustHaveRule ?: return@update cur
            val updated = transform(current)
            nextDraft = updated
            cur.copy(editingMustHaveRule = updated)
        }
        nextDraft?.let { refreshMustHavePreview(it) }
    }

    private fun refreshMustHavePreview(draft: MustHaveRule) {
        val hasValidSlots = draft.slots.isNotEmpty() && draft.slots.any {
            it.products.isNotEmpty() || it.subbrands.isNotEmpty()
        }
        if (!hasValidSlots || draft.endDate < draft.startDate) {
            _state.update { it.copy(previewMustHaveEvaluation = null) }
            return
        }
        val dataset = repository.sharedDatasetFlow.value
        val txs = dataset.transactions
        val outlets = dataset.masterOutlets
        val catalog = _state.value.catalog
        val hkConfig = _state.value.hkConfig
        viewModelScope.launch {
            val eval = withContext(Dispatchers.Default) {
                MustHaveRuleEngine.evaluateRule(
                    rule = draft,
                    allTransactions = txs,
                    masterOutlets = outlets,
                    catalog = catalog,
                    hkConfig = hkConfig
                )
            }
            _state.update { cur ->
                if (cur.editingMustHaveRule?.id == draft.id) {
                    cur.copy(previewMustHaveEvaluation = eval)
                } else {
                    cur
                }
            }
        }
    }

    fun saveEditingMustHaveRule() {
        val draft = _state.value.editingMustHaveRule ?: return
        val cleanName = draft.name.trim()
        if (cleanName.isEmpty()) {
            _snackbarMessage.value = "Judul aturan Must Have SKU wajib diisi"
            return
        }
        if (draft.endDate < draft.startDate) {
            _snackbarMessage.value = "End date tidak boleh lebih awal dari Start date"
            return
        }
        if (draft.slots.isEmpty() || draft.slots.any { it.products.isEmpty() && it.subbrands.isEmpty() }) {
            _snackbarMessage.value = "Setiap slot wajib minimal harus memilih SKU/Merge PCode atau Subbrand"
            return
        }
        val toSave = draft.copy(
            name = cleanName,
            minRequiredSlots = draft.effectiveRequiredSlots,
            updatedAt = System.currentTimeMillis()
        )
        viewModelScope.launch {
            repository.saveSettingConfig(MustHaveRuleEngine.toEntity(toSave))
            _state.update { it.copy(editingMustHaveRule = null, previewMustHaveEvaluation = null) }
            _snackbarMessage.value = "Must Have SKU \"$cleanName\" disimpan dan aktif di Dashboard Executive."
        }
    }

    fun toggleMustHaveRuleActive(rule: MustHaveRule) {
        val updated = rule.copy(isActive = !rule.isActive, updatedAt = System.currentTimeMillis())
        viewModelScope.launch {
            repository.saveSettingConfig(MustHaveRuleEngine.toEntity(updated))
        }
    }

    fun deleteMustHaveRule(rule: MustHaveRule) {
        val id = MustHaveRuleEngine.toEntity(rule).configId
        viewModelScope.launch {
            repository.deleteSettingConfig(id)
            _snackbarMessage.value = "Aturan Must Have SKU \"${rule.name}\" dihapus"
        }
    }

    fun exportMustHaveConfigCsv() {
        val rules = _state.value.mustHaveRules
        if (rules.isEmpty()) {
            _snackbarMessage.value = "Belum ada pengaturan Must Have SKU untuk diekspor"
            return
        }
        viewModelScope.launch {
            val headers = listOf(
                "Nama_Aturan", "Status", "Start_Date", "End_Date", "Salesman",
                "Tipe_Outlet", "Channel", "Min_Slot_Lulus", "Total_Slot",
                "Target_Patuh_Pct", "Daftar_Slot_dan_Merge_PCode"
            )
            val rows = rules.map { r ->
                val slotsTxt = r.slots.joinToString(" | ") { s ->
                    val items = (s.products + s.subbrands).joinToString("+")
                    "${s.displayTitle}[$items] >= ${s.minValue} ${s.unit.shortLabel}"
                }
                listOf(
                    r.name, if (r.isActive) "AKTIF" else "NONAKTIF", r.startDate, r.endDate,
                    r.salesman.ifBlank { "Semua" }, r.outletTypes.joinToString("; "), r.channels.joinToString("; "),
                    r.effectiveRequiredSlots.toString(), r.slots.size.toString(),
                    r.targetCompliancePct.roundToLong().toString(), slotsTxt
                )
            }
            repository.exportCsvAndShare("konfigurasi_must_have_sku_m245.csv", headers, rows)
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
        val toSave = draft.copy(name = cleanName, updatedAt = System.currentTimeMillis())
        viewModelScope.launch {
            repository.saveSettingConfig(FocusProductRuleEngine.toEntity(toSave))
            _state.update { it.copy(editingFocusRule = null) }
            _snackbarMessage.value = "Definisi Produk Fokus \"$cleanName\" disimpan. Atur angka target per salesman di Target Setting."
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

    // ─────────────────────────── STUDIO KPI DINAMIS CRUD ───────────────────────────

    fun startCreateDynamicKpiRule(preset: DynamicKpiPreset = DynamicKpiPreset.BLANK) {
        val (defaultStart, defaultEnd) = inferDefaultDateRange()
        val draft = DynamicKpiRuleEngine.createFromPreset(
            preset = preset,
            startDate = defaultStart,
            endDate = defaultEnd
        ).copy(sortOrder = _state.value.dynamicKpiRules.size)
        _state.update { it.copy(editingDynamicKpiRule = draft, previewDynamicKpiEvaluation = null) }
        refreshDynamicKpiPreview(draft)
    }

    fun startEditDynamicKpiRule(rule: DynamicKpiRule) {
        _state.update { it.copy(editingDynamicKpiRule = rule) }
        refreshDynamicKpiPreview(rule)
    }

    fun duplicateDynamicKpiRule(rule: DynamicKpiRule) {
        val copyRule = rule.copy(
            id = "DKPI-${UUID.randomUUID().toString().take(8).uppercase(Locale.ROOT)}",
            name = "${rule.name} (Salinan)",
            sortOrder = _state.value.dynamicKpiRules.size,
            updatedAt = System.currentTimeMillis()
        )
        viewModelScope.launch {
            repository.saveSettingConfig(DynamicKpiRuleEngine.toEntity(copyRule))
            _snackbarMessage.value = "KPI Dinamis \"${copyRule.name}\" berhasil diduplikasi"
        }
    }

    fun cancelDynamicKpiRuleEdit() {
        _state.update { it.copy(editingDynamicKpiRule = null, previewDynamicKpiEvaluation = null) }
    }

    fun updateEditingDynamicKpiRule(transform: (DynamicKpiRule) -> DynamicKpiRule) {
        var nextDraft: DynamicKpiRule? = null
        _state.update { cur ->
            val current = cur.editingDynamicKpiRule ?: return@update cur
            val updated = transform(current)
            nextDraft = updated
            cur.copy(editingDynamicKpiRule = updated)
        }
        nextDraft?.let { refreshDynamicKpiPreview(it) }
    }

    private fun refreshDynamicKpiPreview(draft: DynamicKpiRule) {
        if (draft.endDate < draft.startDate) {
            _state.update { it.copy(previewDynamicKpiEvaluation = null) }
            return
        }
        val dataset = repository.sharedDatasetFlow.value
        val txs = dataset.transactions
        val outlets = dataset.masterOutlets
        val catalog = _state.value.catalog
        val hkConfig = _state.value.hkConfig
        val activeTargetRules = _state.value.targetRules.filter { it.isActive }
        viewModelScope.launch {
            val eval = withContext(Dispatchers.Default) {
                DynamicKpiRuleEngine.evaluateRule(
                    rule = draft,
                    allTransactions = txs,
                    masterOutlets = outlets,
                    catalog = catalog,
                    hkConfig = hkConfig,
                    activeTargetRules = activeTargetRules
                )
            }
            _state.update { cur ->
                if (cur.editingDynamicKpiRule?.id == draft.id) {
                    cur.copy(previewDynamicKpiEvaluation = eval)
                } else {
                    cur
                }
            }
        }
    }

    fun saveEditingDynamicKpiRule() {
        val draft = _state.value.editingDynamicKpiRule ?: return
        val cleanName = draft.name.trim()
        if (cleanName.isEmpty()) {
            _snackbarMessage.value = "Nama KPI Dinamis wajib diisi"
            return
        }
        if (draft.endDate < draft.startDate) {
            _snackbarMessage.value = "End date tidak boleh lebih awal dari Start date"
            return
        }
        val toSave = draft.copy(
            name = cleanName,
            shortBadge = draft.cleanBadge,
            weightPct = draft.weightPct.coerceIn(0.0, 100.0),
            updatedAt = System.currentTimeMillis()
        )
        viewModelScope.launch {
            repository.saveSettingConfig(DynamicKpiRuleEngine.toEntity(toSave))
            _state.update { it.copy(editingDynamicKpiRule = null, previewDynamicKpiEvaluation = null) }
            _snackbarMessage.value = "KPI Dinamis \"$cleanName\" disimpan & otomatis aktif di seluruh layar terpilih."
        }
    }

    fun toggleDynamicKpiRuleActive(rule: DynamicKpiRule) {
        val updated = rule.copy(isActive = !rule.isActive, updatedAt = System.currentTimeMillis())
        viewModelScope.launch {
            repository.saveSettingConfig(DynamicKpiRuleEngine.toEntity(updated))
        }
    }

    fun deleteDynamicKpiRule(rule: DynamicKpiRule) {
        val id = DynamicKpiRuleEngine.toEntity(rule).configId
        viewModelScope.launch {
            repository.deleteSettingConfig(id)
            _snackbarMessage.value = "KPI Dinamis \"${rule.name}\" dihapus"
        }
    }

    fun exportDynamicKpiTemplateJson() {
        val rules = _state.value.dynamicKpiRules
        if (rules.isEmpty()) {
            _snackbarMessage.value = "Belum ada KPI Dinamis untuk diekspor sebagai template JSON"
            return
        }
        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) {
                val jsonText = DynamicKpiRuleEngine.exportRulesToJson(rules)
                File(repository.getExportsDir(), "template_kpi_dinamis_m245.json").apply {
                    writeText(jsonText, Charsets.UTF_8)
                }
            }
            repository.shareExportedFile(
                file = file,
                mimeType = "application/json",
                subject = "Template KPI Dinamis M245 (${rules.size} aturan)",
                chooserTitle = "Bagikan Template KPI Dinamis (.json)"
            )
        }
    }

    fun importDynamicKpiTemplateJson(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            val imported = withContext(Dispatchers.IO) {
                val raw = try {
                    getApplication<Application>().contentResolver
                        .openInputStream(uri)
                        ?.bufferedReader(Charsets.UTF_8)
                        ?.use { it.readText() }
                        .orEmpty()
                } catch (_: Exception) {
                    ""
                }
                DynamicKpiRuleEngine.importRulesFromJson(raw)
            }
            if (imported.isEmpty()) {
                _snackbarMessage.value = "File JSON tidak memuat aturan KPI Dinamis yang valid"
                return@launch
            }
            val now = System.currentTimeMillis()
            imported.forEachIndexed { idx, r ->
                repository.saveSettingConfig(
                    DynamicKpiRuleEngine.toEntity(r.copy(updatedAt = now + idx))
                )
            }
            _snackbarMessage.value = "${imported.size} aturan KPI Dinamis berhasil diimpor dari template JSON"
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
            for (ev in (summary.activeOmsetEvals + summary.activeProductivityEvals).distinctBy { it.rule.id }) {
                val r = ev.rule
                val targetDesc = when (r.type) {
                    TargetType.UNIFIED -> "Omset ${r.effectiveTotalOmset.roundToLong()} + ${r.productivityMetrics.count { it.targetValue > 0.0 }} Global + ${r.linkedSettingTargets.count { it.hasAnyTarget }} Setting"
                    TargetType.OMSET -> "Omset ${r.targetOmset.roundToLong()}"
                    TargetType.PRODUCTIVITY -> "${r.productivityMetrics.size} KPI"
                }
                val actualDesc = when (r.type) {
                    TargetType.UNIFIED -> "Omset ${ev.omsetAchievement.actual.roundToLong()} | Prod ${String.format(Locale.US, "%.1f%%", ev.overallProductivityPct)}"
                    TargetType.OMSET -> "Omset ${ev.omsetAchievement.actual.roundToLong()}"
                    TargetType.PRODUCTIVITY -> "Avg ${String.format(Locale.US, "%.1f%%", ev.overallProductivityPct)}"
                }
                rows.add(
                    listOf(
                        "TARGET (${r.type.label})",
                        r.name, r.startDate, r.endDate, "${ev.hkRealized}/${ev.targetHk}",
                        r.salesman.ifBlank { "Semua" },
                        targetDesc,
                        actualDesc,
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
            for (ev in summary.activeMustHaveEvals) {
                rows.add(
                    listOf(
                        "MUST HAVE SKU",
                        ev.rule.name, ev.rule.startDate, ev.rule.endDate, "${ev.hkRealized}/${ev.targetHk}",
                        ev.rule.salesman.ifBlank { "Semua" },
                        "Min ${ev.rule.effectiveRequiredSlots}/${ev.rule.slots.size} slot | Target ${ev.rule.targetCompliancePct.roundToLong()}%",
                        "${ev.compliantCount}/${ev.baseOutletCount} lolos | ${ev.nearMissCount} hampir lolos",
                        String.format(Locale.US, "%.1f%%", ev.compliancePct),
                        "Rata slot ${String.format(Locale.US, "%.1f", ev.avgFulfilledSlots)}/${ev.rule.slots.size}"
                    )
                )
            }
            for (ev in summary.activeDynamicKpiEvals) {
                val actualTxt = DynamicKpiRuleEngine.formatMetricValue(ev.rule.primaryMetric, ev.actualValue)
                val targetTxt = if (ev.targetValue > 0.0) {
                    DynamicKpiRuleEngine.formatMetricValue(ev.rule.primaryMetric, ev.targetValue)
                } else {
                    "Belum diatur di Target Setting"
                }
                rows.add(
                    listOf(
                        "KPI DINAMIS (${ev.rule.cleanBadge})",
                        ev.rule.name, ev.rule.startDate, ev.rule.endDate, "${ev.hkRealized}/${ev.targetHk}",
                        ev.rule.salesman.ifBlank { "Semua" },
                        "${ev.rule.primaryMetric.label}: $targetTxt",
                        "$actualTxt | Toko lulus ${ev.qualifiedOutletsCount}/${ev.baseOutletCount}",
                        String.format(Locale.US, "%.1f%%", ev.overallPct),
                        "Bobot ${ev.rule.weightPct.roundToLong()}% | Syarat ${ev.rule.outletQualifyRule.formatCondition()}"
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
        _state.value.hkConfig.activePeriod?.let { active ->
            if (active.startDate.length >= 10 && active.endDate.length >= 10) {
                return active.startDate to active.endDate
            }
        }
        val latest = repository.sharedDatasetFlow.value.latestDay
        if (!latest.isNullOrBlank() && latest.length >= 10) {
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

    private data class DataBundle(
        val dataset: SharedDatasetSnapshot,
        val configs: List<SettingConfigEntity>,
        val productMaster: List<ProductMasterEntity>
    )

    private data class SyncBundle(
        val dataset: SharedDatasetSnapshot,
        val configs: List<SettingConfigEntity>,
        val productMaster: List<ProductMasterEntity>,
        val globalFilter: FilterState,
        val localFilter: LocalFilterState,
        val overviewGlobalFilter: FilterState,
        val overviewLocalFilter: LocalFilterState,
        val isLazyActive: Boolean
    )

    private data class SettingsComputeSignature(
        val datasetVersion: Long,
        val configsHash: Int,
        val productMasterHash: Int,
        val globalFilter: FilterState,
        val localFilter: LocalFilterState,
        val overviewGlobalFilter: FilterState,
        val overviewLocalFilter: LocalFilterState
    )

    private data class ComputedSettings(
        val hkConfig: HkCalendarConfig,
        val monthHkSummary: HkRangeSummary,
        val catalog: SharedCatalog,
        val summaries: List<SettingModuleSummary>,
        val rules: List<TargetRule>,
        val incentiveRules: List<IncentiveRule>,
        val nplRules: List<NplRule>,
        val mustHaveRules: List<MustHaveRule>,
        val focusRules: List<FocusProductRule>,
        val programRules: List<PromoProgramRule>,
        val dynamicKpiRules: List<DynamicKpiRule>,
        val evaluations: List<TargetRuleEvaluation>,
        val executiveSummary: ExecutiveDashboardSummary,
        val overviewNplEvals: List<NplRuleEvaluation>
    )
}
