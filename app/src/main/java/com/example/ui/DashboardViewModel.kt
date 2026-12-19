package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.CompetitorSurveyEntity
import com.example.data.local.DailyActivityCategoryEntity
import com.example.data.local.DailyActivityEntity
import com.example.data.local.FilterPresetEntity
import com.example.data.local.InsightActionEntity
import com.example.data.local.M245Database
import com.example.data.local.OutletFollowUpEntity
import com.example.data.local.OutletMasterEntity
import com.example.data.local.ProductMasterEntity
import com.example.data.local.RayonAliasEntity
import com.example.data.local.SalesmanReportLogEntity
import com.example.data.local.SkuRecencySummaryEntity
import com.example.data.local.StockCardEntity
import com.example.data.local.TransactionEntity
import com.example.data.parser.ParseError
import com.example.data.repository.DatasetHydrationPhase
import com.example.data.repository.M245Repository
import com.example.data.repository.M245SharedDatasetCache
import com.example.data.repository.SharedDatasetSnapshot
import com.example.domain.ActivePageExportEngine
import com.example.domain.ActivePageExportFormat
import com.example.domain.AppTab
import com.example.domain.AppThemeMode
import com.example.domain.SettingsHubUiState
import com.example.domain.BusinessInsightItem
import com.example.domain.CompetitorSurveyAnalytics
import com.example.domain.CompetitorSurveyPrefill
import com.example.domain.CompetitorSurveyShareFormatter
import com.example.domain.DailyActivityAnalytics
import com.example.domain.DailyActivityAutoGridRenderer
import com.example.domain.DailyActivityShareConfig
import com.example.domain.DailyActivityShareFormat
import com.example.domain.DailyActivityShareRenderers
import com.example.domain.DailyActivityTone
import com.example.domain.DashboardComputedData
import com.example.domain.DashboardUiState
import com.example.domain.InsightActionStatus
import com.example.domain.InsightEngine
import com.example.domain.InsightShareFormatter
import com.example.domain.SurveyPriceUnit
import com.example.domain.SurveyPromoType
import com.example.domain.SurveyShelfVisibility
import com.example.domain.SurveyStockStatus
import com.example.domain.SurveyThreatLevel
import java.io.File
import com.example.domain.DbImportCategory
import com.example.domain.DbImportMode
import com.example.domain.DimensionPickerRequest
import com.example.domain.ExecutiveFilterType
import com.example.domain.FilterDimension
import com.example.domain.FilterPresetItem
import com.example.domain.FilterScope
import com.example.domain.FilterState
import com.example.domain.FilterStateCodec
import com.example.domain.HomeCommandCenterEngine
import com.example.domain.HomeSubTab
import com.example.domain.LAST_USED_FILTER_PRESET_ID
import com.example.domain.LocalFilterState
import com.example.domain.QuickDateRangePreset
import com.example.domain.M245AnalyticsEngine
import com.example.domain.M245Formatters
import com.example.domain.MorningBriefingEngine
import com.example.domain.OutletDropRiskEngine
import com.example.domain.OutletFollowUpShareFormatter
import com.example.domain.OutletFollowUpStatus
import com.example.domain.OutletHealthFilter
import com.example.domain.OutletMissionFilter
import com.example.domain.OutletMissionPosterRenderer
import com.example.domain.OutletMonitoringRow
import com.example.domain.OutletProfileDetail
import com.example.domain.OutletSortBy
import com.example.domain.OutletTab
import com.example.domain.OutletViewMode
import com.example.domain.DailyActivityPrefill
import com.example.domain.IncomingShareIntentPayload
import com.example.domain.SalesmanCoachingEngine
import com.example.domain.SalesmanViewMode
import com.example.domain.PendingShareBatch
import com.example.domain.ProductContributionRow
import com.example.domain.ProductIntelligenceEngine
import com.example.domain.ProductProgramRuleSet
import com.example.domain.ProductPushEngine
import com.example.domain.ProductQuickFilter
import com.example.domain.ShareDetectedKind
import com.example.domain.ShareImportTarget
import com.example.domain.ShareReceiverMode
import com.example.domain.SharedOutletNoteDraft
import com.example.domain.ProductSortBy
import com.example.domain.ProductTab
import com.example.domain.ProductViewMode
import com.example.domain.PvmDim
import com.example.domain.RayonNormalizationEngine
import com.example.domain.SalesmanBriefingMode
import com.example.domain.SalesmanChartType
import com.example.domain.SalesmanCommercialRuleSet
import com.example.domain.SalesmanDivisionCoverage
import com.example.domain.SalesmanIntelligenceEngine
import com.example.domain.SalesmanPerformanceRow
import com.example.domain.SalesmanProfileDetail
import com.example.domain.SalesmanQuickFilter
import com.example.domain.SalesmanReportBuilder
import com.example.domain.SalesmanReportConfig
import com.example.domain.SalesmanReportPayload
import com.example.domain.SalesmanReportRenderers
import com.example.domain.SalesmanSortCol
import com.example.domain.SalesmanTab
import com.example.domain.SalesmanTeamSummaryRow
import com.example.domain.ShareReportBuilder
import com.example.domain.ShareReportConfig
import com.example.domain.ShareReportFormat
import com.example.domain.ShareReportRenderers
import com.example.domain.SkuProfileDetail
import com.example.domain.StockCardEngine
import com.example.domain.StockCardItem
import com.example.domain.StockCardPrefill
import com.example.domain.StockCardShareRenderer
import com.example.domain.TransTypeFilter
import com.example.domain.TrendMetric
import com.example.domain.TrendMode
import com.example.domain.UnifiedFilterEngine
import com.example.domain.settings.ExecutiveDashboardSummary
import com.example.domain.settings.FocusProductRuleEngine
import com.example.domain.settings.HkCalendarEngine
import com.example.domain.settings.IncentiveRuleEngine
import com.example.domain.settings.MustHaveRuleEngine
import com.example.domain.settings.NplRuleEngine
import com.example.domain.settings.PromoProgramRuleEngine
import com.example.domain.settings.TargetRuleEngine
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class DashboardViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = M245Repository(
        appContext = application.applicationContext,
        dao = M245Database.getInstance(application).dao()
    )

    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    private var cachedTransactions: List<TransactionEntity> = emptyList()
    private var cachedMasterOutlets: List<OutletMasterEntity> = emptyList()
    private var cachedTopRecentSkus: List<SkuRecencySummaryEntity> = emptyList()
    private var cachedRawSurveys: List<CompetitorSurveyEntity> = emptyList()
    private var cachedNormalizedSurveys: List<CompetitorSurveyEntity> = emptyList()
    private var cachedDatasetSnapshot: SharedDatasetSnapshot = SharedDatasetSnapshot()
    private var lastAppliedDatasetVersion: Long = -1L
    private var canonicalRayonByKey: Map<String, String> = emptyMap()
    private var cachedExecutiveSummary: ExecutiveDashboardSummary = ExecutiveDashboardSummary()
    private var cachedCommercialRuleSet: SalesmanCommercialRuleSet = SalesmanCommercialRuleSet()
    private var commercialRulesVersion: Long = 0L
    private var computeJob: Job? = null
    private var insightJob: Job? = null
    private var persistLastFilterJob: Job? = null
    private var activeImportJob: Job? = null
    private var lastImportSourceFileName: String = "impor"
    private var hasRestoredLastFilter: Boolean = false

    // Lazy per-tab memoization caches (small bounded LRU to keep RAM low and tab switching 0ms)
    private var availableOptionsCacheKey: Pair<Long, Set<String>>? = null
    private var availableOptionsCacheValue: Map<FilterDimension, List<String>>? = null
    private val baseContextCache = LinkedHashMap<BaseCacheKey, M245AnalyticsEngine.DashboardBaseContext>(4, 0.75f, true)
    private val overviewSliceCache = LinkedHashMap<OverviewCacheKey, M245AnalyticsEngine.OverviewSliceData>(4, 0.75f, true)
    private val outletSliceCache = LinkedHashMap<OutletCacheKey, M245AnalyticsEngine.OutletSliceData>(4, 0.75f, true)
    private val salesmanSliceCache = LinkedHashMap<SalesmanCacheKey, M245AnalyticsEngine.SalesmanSliceData>(4, 0.75f, true)
    private val productSliceCache = LinkedHashMap<ProductCacheKey, M245AnalyticsEngine.ProductSliceData>(4, 0.75f, true)

    private fun <K, V> LinkedHashMap<K, V>.putBounded(key: K, value: V, maxEntries: Int = 4) {
        this[key] = value
        while (size > maxEntries) {
            val eldest = keys.firstOrNull() ?: break
            remove(eldest)
        }
    }

    private fun clearAnalyticsCaches() {
        availableOptionsCacheKey = null
        availableOptionsCacheValue = null
        baseContextCache.clear()
        overviewSliceCache.clear()
        outletSliceCache.clear()
        salesmanSliceCache.clear()
        productSliceCache.clear()
    }

    init {
        // 1. Shared Progressive Normalized Dataset (single Room reader shared with SettingsViewModel)
        viewModelScope.launch {
            repository.sharedDatasetFlow.collectLatest { snap ->
                cachedDatasetSnapshot = snap

                // Stage 1 initial skeleton phase
                if (snap.hydrationPhase == DatasetHydrationPhase.IDLE ||
                    snap.hydrationPhase == DatasetHydrationPhase.LOADING_ACTIVE
                ) {
                    _uiState.update {
                        it.copy(
                            isInitialLoading = true,
                            isHydratingHistory = false,
                            hydrationProgress = snap.hydrationProgress,
                            hydratedRowCount = snap.loadedTxCount,
                            totalHydrationRowCount = snap.totalTxCount
                        )
                    }
                    return@collectLatest
                }

                // Stage 2 background progress tick (same datasetVersion -> update progress pill only, zero recompute!)
                if (snap.datasetVersion == lastAppliedDatasetVersion) {
                    _uiState.update {
                        it.copy(
                            isInitialLoading = false,
                            isHydratingHistory = snap.isHydratingHistory,
                            hydrationProgress = snap.hydrationProgress,
                            hydratedRowCount = snap.loadedTxCount,
                            totalHydrationRowCount = snap.totalTxCount
                        )
                    }
                    return@collectLatest
                }

                lastAppliedDatasetVersion = snap.datasetVersion
                clearAnalyticsCaches()

                val txs = snap.transactions
                val outlets = snap.masterOutlets
                cachedTransactions = txs
                cachedMasterOutlets = outlets
                canonicalRayonByKey = snap.canonicalRayonByKey

                val normSurveys = withContext(Dispatchers.Default) {
                    M245SharedDatasetCache.normalizeSurveysLightweight(cachedRawSurveys, snap)
                }
                cachedNormalizedSurveys = normSurveys

                val hkConfig = _uiState.value.hkConfig
                val monthHkSummary = HkCalendarEngine.inferCurrentMonthHk(snap.latestDay, hkConfig)
                val effectiveHk = max(1, monthHkSummary.workingDays)

                val allMonths = snap.allKnownMonths

                var restoredFilter: FilterState? = null
                if (!hasRestoredLastFilter && txs.isNotEmpty()) {
                    hasRestoredLastFilter = true
                    val savedLast = repository.getLastUsedFilterPresetOnce()
                    if (savedLast != null) {
                        val decoded = FilterStateCodec.decode(savedLast.payloadJson)
                        val availMap = withContext(Dispatchers.Default) {
                            buildAvailableOptionsQuick(txs, outlets)
                        }
                        restoredFilter = FilterStateCodec.sanitizeAgainstDataset(
                            saved = decoded,
                            allMonths = allMonths,
                            availableOptions = availMap
                        )
                    }
                }

                _uiState.update { cur ->
                    val baseFilter = restoredFilter ?: cur.filterState
                    val aliases = snap.rayonAliases
                    val remappedRayon = baseFilter.selections[FilterDimension.RAYON]?.let { sel ->
                        RayonNormalizationEngine.resolveSelectionSet(
                            selectedRayons = sel,
                            aliases = aliases,
                            canonicalByNormalizedKey = snap.canonicalRayonByKey
                        )
                    }
                    val updatedSelections = if (remappedRayon != null) {
                        baseFilter.selections.toMutableMap().apply {
                            if (remappedRayon.isEmpty()) remove(FilterDimension.RAYON)
                            else put(FilterDimension.RAYON, remappedRayon)
                        }
                    } else {
                        baseFilter.selections
                    }
                    val updatedLocalFilters = cur.localFilters.mapValues { (_, local) ->
                        val localRayon = local.selections[FilterDimension.RAYON]
                        if (localRayon.isNullOrEmpty()) {
                            local
                        } else {
                            val resolved = RayonNormalizationEngine.resolveSelectionSet(
                                selectedRayons = localRayon,
                                aliases = aliases,
                                canonicalByNormalizedKey = snap.canonicalRayonByKey
                            )
                            val nextSel = local.selections.toMutableMap().apply {
                                if (resolved.isEmpty()) remove(FilterDimension.RAYON)
                                else put(FilterDimension.RAYON, resolved)
                            }
                            local.copy(selections = nextSel)
                        }
                    }
                    val cleanedGlobalSelections = updatedSelections.filterKeys {
                        it != FilterDimension.PERIODE && it != FilterDimension.TANGGAL
                    }
                    val validActiveMonths = baseFilter.activeMonths
                        .mapNotNull { M245Formatters.normalizeFiscalPeriod(it).takeIf(String::isNotEmpty) }
                        .filter { allMonths.contains(it) }
                        .toSet()
                    val nextActiveMonths = when {
                        validActiveMonths.isNotEmpty() -> validActiveMonths
                        allMonths.isNotEmpty() -> setOf(allMonths.last())
                        else -> emptySet()
                    }
                    val scopedSurveys = UnifiedFilterEngine.filterSurveys(normSurveys, baseFilter)
                    cur.copy(
                        isInitialLoading = false,
                        isHydratingHistory = snap.isHydratingHistory,
                        hydrationProgress = snap.hydrationProgress,
                        hydratedRowCount = snap.loadedTxCount,
                        totalHydrationRowCount = snap.totalTxCount,
                        workingDaysHk = effectiveHk,
                        currentMonthHkSummary = monthHkSummary,
                        hotMonthsRetention = snap.hotMonthsLimit,
                        rayonAliases = aliases,
                        rayonAuditReport = snap.rayonAuditReport,
                        localFilters = emptyMap(),
                        competitorSurveys = scopedSurveys,
                        competitorSurveySummary = CompetitorSurveyAnalytics.summarize(scopedSurveys),
                        filterState = baseFilter.copy(
                            activeMonths = nextActiveMonths,
                            selections = cleanedGlobalSelections
                        )
                    )
                }
                val activeMonthsNow = _uiState.value.filterState.activeMonths
                if (activeMonthsNow.any { it in snap.coldPeriods }) {
                    M245SharedDatasetCache.requestPeriodsLoaded(activeMonthsNow)
                }
                recomputeDashboard()
            }
        }

        // 2. Decoupled lightweight file metadata observer (never re-reads transactions)
        viewModelScope.launch {
            repository.filesFlow.collectLatest { files ->
                _uiState.update { it.copy(files = files) }
            }
        }

        // 3. Decoupled HK & commercial setting configs observer
        viewModelScope.launch {
            repository.settingConfigsFlow.collectLatest { configs ->
                val hkConfig = HkCalendarEngine.fromEntities(configs)
                val monthHkSummary = HkCalendarEngine.inferCurrentMonthHk(
                    cachedDatasetSnapshot.latestDay,
                    hkConfig
                )
                val effectiveHk = max(1, monthHkSummary.workingDays)
                val hkChanged = _uiState.value.workingDaysHk != effectiveHk

                val parsedRuleSet = withContext(Dispatchers.Default) {
                    SalesmanCommercialRuleSet(
                        targetRules = configs
                            .filter { TargetRuleEngine.isTargetRuleEntity(it) }
                            .mapNotNull { TargetRuleEngine.fromEntity(it) }
                            .sortedByDescending { it.updatedAt },
                        incentiveRules = configs
                            .filter { IncentiveRuleEngine.isIncentiveRuleEntity(it) }
                            .mapNotNull { IncentiveRuleEngine.fromEntity(it) }
                            .sortedByDescending { it.updatedAt },
                        focusRules = configs
                            .filter { FocusProductRuleEngine.isFocusRuleEntity(it) }
                            .mapNotNull { FocusProductRuleEngine.fromEntity(it) }
                            .sortedByDescending { it.updatedAt },
                        nplRules = configs
                            .filter { NplRuleEngine.isNplRuleEntity(it) }
                            .mapNotNull { NplRuleEngine.fromEntity(it) }
                            .sortedByDescending { it.updatedAt },
                        mustHaveRules = configs
                            .filter { MustHaveRuleEngine.isMustHaveRuleEntity(it) }
                            .mapNotNull { MustHaveRuleEngine.fromEntity(it) }
                            .sortedByDescending { it.updatedAt },
                        promoRules = configs
                            .filter { PromoProgramRuleEngine.isProgramRuleEntity(it) }
                            .mapNotNull { PromoProgramRuleEngine.fromEntity(it) }
                            .sortedByDescending { it.updatedAt },
                        dynamicKpiRules = configs
                            .filter { com.example.domain.settings.DynamicKpiRuleEngine.isDynamicKpiRuleEntity(it) }
                            .mapNotNull { com.example.domain.settings.DynamicKpiRuleEngine.fromEntity(it) }
                            .sortedWith(compareBy<com.example.domain.settings.DynamicKpiRule> { it.sortOrder }.thenByDescending { it.updatedAt })
                    )
                }
                val rulesChanged = cachedCommercialRuleSet != parsedRuleSet
                if (rulesChanged) {
                    cachedCommercialRuleSet = parsedRuleSet
                    commercialRulesVersion++
                    outletSliceCache.clear()
                    salesmanSliceCache.clear()
                    productSliceCache.clear()
                }

                _uiState.update {
                    it.copy(
                        hkConfig = hkConfig,
                        workingDaysHk = effectiveHk,
                        currentMonthHkSummary = monthHkSummary
                    )
                }
                val activeTabNow = _uiState.value.activeTab
                val shouldRecompute = (hkChanged || rulesChanged) &&
                    (cachedTransactions.isNotEmpty() || cachedMasterOutlets.isNotEmpty()) &&
                    (activeTabNow == AppTab.OUTLET ||
                        activeTabNow == AppTab.SALESMAN ||
                        activeTabNow == AppTab.MORNING_BRIEFING ||
                        activeTabNow == AppTab.PRODUK ||
                        activeTabNow == AppTab.INSIGHT)
                if (shouldRecompute) {
                    recomputeDashboard()
                }
            }
        }

        // 4. Decoupled Competitor Survey observer (saving a survey NEVER re-normalizes transactions!)
        viewModelScope.launch {
            repository.competitorSurveysFlow.collectLatest { rawSurveys ->
                cachedRawSurveys = rawSurveys
                val snap = cachedDatasetSnapshot
                val filter = _uiState.value.filterState
                val (normSurveys, scopedSurveys, summary) = withContext(Dispatchers.Default) {
                    val norm = M245SharedDatasetCache.normalizeSurveysLightweight(rawSurveys, snap)
                    val scoped = UnifiedFilterEngine.filterSurveys(norm, filter)
                    val sum = CompetitorSurveyAnalytics.summarize(scoped)
                    Triple(norm, scoped, sum)
                }
                cachedNormalizedSurveys = normSurveys
                _uiState.update {
                    it.copy(
                        competitorSurveys = scopedSurveys,
                        competitorSurveySummary = summary
                    )
                }
                if (_uiState.value.activeTab == AppTab.INSIGHT) {
                    recomputeInsights()
                }
            }
        }

        viewModelScope.launch {
            repository.dbTransferLogsFlow.collectLatest { logs ->
                _uiState.update { it.copy(dbTransferLogs = logs) }
            }
        }

        viewModelScope.launch {
            repository.productMasterFlow.collectLatest { products ->
                val changed = _uiState.value.productMasterList != products
                _uiState.update { it.copy(productMasterList = products) }
                if (changed) {
                    productSliceCache.clear()
                    salesmanSliceCache.clear()
                    outletSliceCache.clear()
                    val tab = _uiState.value.activeTab
                    if ((cachedTransactions.isNotEmpty() || cachedMasterOutlets.isNotEmpty()) &&
                        (tab == AppTab.PRODUK || tab == AppTab.SALESMAN || tab == AppTab.OUTLET)
                    ) {
                        recomputeDashboard()
                    }
                }
            }
        }

        viewModelScope.launch {
            repository.stockCardsFlow.collectLatest { cards ->
                val summary = withContext(Dispatchers.Default) {
                    StockCardEngine.summarize(cards)
                }
                _uiState.update {
                    it.copy(
                        stockCards = cards,
                        stockCardSummary = summary
                    )
                }
            }
        }

        viewModelScope.launch {
            repository.settingsFlow.collectLatest { settings ->
                val rawTheme = settings.firstOrNull { it.settingKey == "theme_mode" }?.settingValue
                val parsed = AppThemeMode.fromCode(rawTheme)
                val todayKey = com.example.domain.MorningBriefingEngine.todayDateKey()
                val rawSent = settings.firstOrNull { it.settingKey == "morning_briefing_sent_$todayKey" }?.settingValue.orEmpty()
                val parsedSent = if (rawSent.isBlank()) emptySet() else rawSent.split("\n").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
                val rawNote = settings.firstOrNull { it.settingKey == "morning_briefing_supervisor_note" }?.settingValue.orEmpty()
                val rawEveningSent = settings.firstOrNull { it.settingKey == "evening_recap_sent_$todayKey" }?.settingValue.orEmpty()
                val rawEveningNote = settings.firstOrNull { it.settingKey == "evening_recap_supervisor_note" }?.settingValue.orEmpty()
                _uiState.update { cur ->
                    cur.copy(
                        themeMode = parsed,
                        morningBriefingSentToday = parsedSent,
                        morningBriefingNote = if (cur.morningBriefingNote.isBlank() && rawNote.isNotBlank()) rawNote else cur.morningBriefingNote,
                        eveningRecapSentToday = rawEveningSent == "1" || rawEveningSent.equals("true", ignoreCase = true),
                        eveningRecapNote = if (cur.eveningRecapNote.isBlank() && rawEveningNote.isNotBlank()) rawEveningNote else cur.eveningRecapNote
                    )
                }
            }
        }

        viewModelScope.launch {
            repository.outletFollowUpsFlow.collectLatest { followUps ->
                _uiState.update { it.copy(outletFollowUps = followUps.associateBy { f -> f.outletKey }) }
            }
        }

        viewModelScope.launch {
            repository.insightActionsFlow.collectLatest { actions ->
                _uiState.update { it.copy(insightActions = actions.associateBy { a -> a.insightKey }) }
                recomputeInsights()
            }
        }

        viewModelScope.launch {
            repository.filterPresetsFlow.collectLatest { entities ->
                val items = entities.map { FilterStateCodec.toItem(it) }
                _uiState.update { cur ->
                    val validActiveId = cur.activePresetId?.takeIf { id -> items.any { it.id == id } }
                    cur.copy(
                        filterPresets = items,
                        activePresetId = validActiveId
                    )
                }
            }
        }

        viewModelScope.launch {
            repository.salesmanReportLogsFlow.collectLatest { logs ->
                _uiState.update { it.copy(salesmanReportLogs = logs) }
            }
        }

        viewModelScope.launch {
            repository.dailyActivitiesFlow.collectLatest { activities ->
                val summary = withContext(Dispatchers.Default) {
                    DailyActivityAnalytics.summarize(activities)
                }
                _uiState.update {
                    it.copy(
                        dailyActivities = activities,
                        dailyActivitySummary = summary
                    )
                }
            }
        }

        viewModelScope.launch {
            repository.dailyActivityCategoriesFlow.collectLatest { categories ->
                _uiState.update { it.copy(dailyActivityCategories = categories) }
            }
        }

        // 5. Observe Stage 2 SQLite SKU Recency Rollup for instant O(50) Kartu Stok loading
        viewModelScope.launch {
            repository.topRecentSkusFlow.collectLatest { skus ->
                cachedTopRecentSkus = skus
                _uiState.update { it.copy(skuRecencyCatalog = skus) }
            }
        }

        // Lazy one-time backfill after Room v13 -> v14 upgrade if transactions already exist
        viewModelScope.launch {
            val backfilled = runCatching { repository.ensureRollupsBackfilledIfNeeded() }.getOrDefault(false)
            if (backfilled && _uiState.value.activeTab == AppTab.DATA) {
                refreshDatabaseHealth()
            }
        }
    }

    private fun buildAvailableOptionsQuick(
        txs: List<TransactionEntity>,
        outlets: List<OutletMasterEntity>
    ): Map<FilterDimension, List<String>> {
        val map = LinkedHashMap<FilterDimension, MutableSet<String>>()
        FilterDimension.entries.forEach { map[it] = LinkedHashSet() }
        for (r in txs) {
            for (dim in FilterDimension.entries) {
                val v = dim.extractFromTx(r).trim()
                if (v.isNotEmpty()) map[dim]?.add(v)
            }
        }
        for (o in outlets) {
            for (dim in FilterDimension.entries) {
                if (dim.isTime || dim.isProduct) continue
                val v = dim.extractFromOutlet(o).trim()
                if (v.isNotEmpty()) map[dim]?.add(v)
            }
        }
        return map.mapValues { (_, set) -> set.toList() }
    }

    private fun schedulePersistLastFilter(state: FilterState) {
        persistLastFilterJob?.cancel()
        persistLastFilterJob = viewModelScope.launch {
            delay(350)
            runCatching {
                repository.saveFilterPreset(
                    FilterPresetEntity(
                        presetId = LAST_USED_FILTER_PRESET_ID,
                        name = "Filter Terakhir",
                        isLastUsed = true,
                        payloadJson = FilterStateCodec.encode(state),
                        activeCount = state.activeFilterCount
                    )
                )
            }
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        _uiState.update { it.copy(themeMode = mode) }
        viewModelScope.launch {
            repository.saveThemeMode(mode)
        }
    }

    private fun getOrBuildBaseContext(
        datasetVersion: Long,
        txs: List<TransactionEntity>,
        outlets: List<OutletMasterEntity>,
        filterState: FilterState,
        knownMonths: List<String>
    ): M245AnalyticsEngine.DashboardBaseContext {
        val baseKey = BaseCacheKey(datasetVersion, filterState)
        baseContextCache[baseKey]?.let { return it }

        val optKey = datasetVersion to filterState.activeMonths
        val cachedOpts = if (availableOptionsCacheKey == optKey) availableOptionsCacheValue else null
        val built = M245AnalyticsEngine.buildBaseContext(
            allRows = txs,
            allMasterOutlets = outlets,
            filterState = filterState,
            knownMonths = knownMonths,
            cachedAvailableOptions = cachedOpts
        )
        availableOptionsCacheKey = optKey
        availableOptionsCacheValue = built.availableOptions
        baseContextCache.putBounded(baseKey, built)
        return built
    }

    private fun applyBaseToComputed(
        cur: DashboardComputedData,
        base: M245AnalyticsEngine.DashboardBaseContext
    ): DashboardComputedData = cur.copy(
        allMonths = base.allMonths,
        activePeriodWarnings = base.activePeriodWarnings,
        availableOptions = base.availableOptions,
        filteredRowCount = base.globalFilteredRows.size,
        totalRowCount = base.totalRowCount
    )

    private fun applyOverviewSlice(
        cur: DashboardComputedData,
        slice: M245AnalyticsEngine.OverviewSliceData
    ): DashboardComputedData = cur.copy(
        kpi = slice.kpi,
        overviewBenchmark = slice.overviewBenchmark,
        dailySnapshot = slice.dailySnapshot,
        pvm = slice.pvm,
        comparison = slice.comparison,
        trend = slice.trend,
        channels = slice.channels,
        topSalesmen = slice.topSalesmen,
        topProducts = slice.topProducts,
        regions = slice.regions,
        salesmanScatter = slice.salesmanScatter
    )

    private fun applySalesmanSlice(
        cur: DashboardComputedData,
        slice: M245AnalyticsEngine.SalesmanSliceData
    ): DashboardComputedData = cur.copy(
        salesmanKpi = slice.salesmanKpi,
        salesmanBenchmark = slice.salesmanBenchmark,
        salesmanTable = slice.salesmanTable,
        salesmanTeamSummaries = slice.salesmanTeamSummaries,
        salesmanPortfolioKpi = slice.salesmanPortfolioKpi,
        activeSalesmanCount = slice.activeSalesmanCount
    )

    private fun applyProductSlice(
        cur: DashboardComputedData,
        slice: M245AnalyticsEngine.ProductSliceData
    ): DashboardComputedData = cur.copy(
        productKpi = slice.productKpi,
        productBenchmark = slice.productBenchmark,
        productTable = slice.productTable,
        productDivisionSummaries = slice.productDivisionSummaries,
        productSubbrandSummaries = slice.productSubbrandSummaries,
        zeroSalesProducts = slice.zeroSalesProducts,
        productPortfolioKpi = slice.productPortfolioKpi,
        activeSkuCount = slice.activeSkuCount,
        activeSubbrandCount = slice.activeSubbrandCount
    )

    private fun applyOutletSlice(
        cur: DashboardComputedData,
        slice: M245AnalyticsEngine.OutletSliceData
    ): DashboardComputedData = cur.copy(
        outletKpi = slice.outletKpi,
        outletBenchmark = slice.outletBenchmark,
        outletRowsAktif = slice.outletRowsAktif,
        outletRowsBelum = slice.outletRowsBelum,
        outletRowsSemua = slice.outletRowsSemua,
        notYetOutletsRaw = slice.notYetOutletsRaw
    )

    private fun currentProductProgramRuleSet(): ProductProgramRuleSet = ProductProgramRuleSet(
        focusRules = cachedCommercialRuleSet.focusRules,
        nplRules = cachedCommercialRuleSet.nplRules,
        mustHaveRules = cachedCommercialRuleSet.mustHaveRules
    )

    private fun computeCompleteComputedData(
        state: DashboardUiState,
        datasetVersion: Long,
        txs: List<TransactionEntity>,
        outlets: List<OutletMasterEntity>,
        knownMonths: List<String>
    ): DashboardComputedData {
        if (txs.isEmpty() && outlets.isEmpty()) return DashboardComputedData()
        val base = getOrBuildBaseContext(datasetVersion, txs, outlets, state.filterState, knownMonths)
        val ovLocal = state.localFilters[FilterScope.OVERVIEW] ?: LocalFilterState()
        val outLocal = state.localFilters[FilterScope.OUTLET] ?: LocalFilterState()
        val smLocal = state.localFilters[FilterScope.SALESMAN] ?: LocalFilterState()
        val prodLocal = state.localFilters[FilterScope.PRODUK] ?: LocalFilterState()
        val rulesVer = commercialRulesVersion
        val pmCount = state.productMasterList.size

        val ovKey = OverviewCacheKey(datasetVersion, state.filterState, ovLocal, state.pvmDim, state.trendMode, state.trendMetric)
        val ovSlice = overviewSliceCache[ovKey] ?: M245AnalyticsEngine.computeOverviewSlice(
            base, txs, outlets, state.filterState, ovLocal, state.pvmDim, state.trendMode, state.trendMetric
        ).also { overviewSliceCache.putBounded(ovKey, it) }

        val smKey = SalesmanCacheKey(datasetVersion, state.filterState, smLocal, state.workingDaysHk, rulesVer, pmCount)
        val smSlice = salesmanSliceCache[smKey] ?: M245AnalyticsEngine.computeSalesmanSlice(
            base = base,
            allRows = txs,
            allMasterOutlets = outlets,
            filterState = state.filterState,
            salesmanLocal = smLocal,
            productMasterList = state.productMasterList,
            commercialRules = cachedCommercialRuleSet,
            workingDaysHk = state.workingDaysHk,
            hkConfig = state.hkConfig
        ).also { salesmanSliceCache.putBounded(smKey, it) }

        val prodKey = ProductCacheKey(datasetVersion, state.filterState, prodLocal, rulesVer, pmCount)
        val prodSlice = productSliceCache[prodKey] ?: M245AnalyticsEngine.computeProductSlice(
            base = base,
            allRows = txs,
            filterState = state.filterState,
            productLocal = prodLocal,
            allMasterOutlets = outlets,
            productMasterList = state.productMasterList,
            programRules = currentProductProgramRuleSet()
        ).also { productSliceCache.putBounded(prodKey, it) }

        val outKey = OutletCacheKey(datasetVersion, state.filterState, outLocal, state.workingDaysHk, rulesVer, pmCount)
        val outSlice = outletSliceCache[outKey] ?: M245AnalyticsEngine.computeOutletSlice(
            base = base,
            allRows = txs,
            allMasterOutlets = outlets,
            filterState = state.filterState,
            outletLocal = outLocal,
            workingDaysHk = state.workingDaysHk,
            commercialRules = cachedCommercialRuleSet
        ).also { outletSliceCache.putBounded(outKey, it) }

        var data = applyBaseToComputed(state.computed, base)
        data = applyOverviewSlice(data, ovSlice)
        data = applySalesmanSlice(data, smSlice)
        data = applyProductSlice(data, prodSlice)
        data = applyOutletSlice(data, outSlice)
        return data
    }

    private fun recomputeDashboard(debounceMs: Long = 0L) {
        computeJob?.cancel()
        val snapshotState = _uiState.value
        val datasetVersion = cachedDatasetSnapshot.datasetVersion
        val knownMonths = cachedDatasetSnapshot.allKnownMonths
        val txs = cachedTransactions
        val outlets = cachedMasterOutlets
        val surveys = cachedNormalizedSurveys
        val targetTab = snapshotState.activeTab
        val targetSubTab = snapshotState.homeSubTab
        val rulesVer = commercialRulesVersion
        val pmCount = snapshotState.productMasterList.size

        // Fast 0ms cache hit check when switching tabs with unchanged filter/dataset
        if (debounceMs == 0L && (txs.isNotEmpty() || outlets.isNotEmpty())) {
            val baseKey = BaseCacheKey(datasetVersion, snapshotState.filterState)
            val cachedBase = baseContextCache[baseKey]
            if (cachedBase != null) {
                val hitApplied: DashboardComputedData? = when {
                    targetTab == AppTab.OVERVIEW && targetSubTab == HomeSubTab.OVERVIEW -> {
                        val ovLocal = snapshotState.localFilters[FilterScope.OVERVIEW] ?: LocalFilterState()
                        val key = OverviewCacheKey(datasetVersion, snapshotState.filterState, ovLocal, snapshotState.pvmDim, snapshotState.trendMode, snapshotState.trendMetric)
                        overviewSliceCache[key]?.let { applyOverviewSlice(applyBaseToComputed(snapshotState.computed, cachedBase), it) }
                    }
                    targetTab == AppTab.OUTLET -> {
                        val outLocal = snapshotState.localFilters[FilterScope.OUTLET] ?: LocalFilterState()
                        val key = OutletCacheKey(datasetVersion, snapshotState.filterState, outLocal, snapshotState.workingDaysHk, rulesVer, pmCount)
                        outletSliceCache[key]?.let { applyOutletSlice(applyBaseToComputed(snapshotState.computed, cachedBase), it) }
                    }
                    targetTab == AppTab.SALESMAN || targetTab == AppTab.MORNING_BRIEFING -> {
                        val smLocal = snapshotState.localFilters[FilterScope.SALESMAN] ?: LocalFilterState()
                        val key = SalesmanCacheKey(datasetVersion, snapshotState.filterState, smLocal, snapshotState.workingDaysHk, rulesVer, pmCount)
                        salesmanSliceCache[key]?.let { applySalesmanSlice(applyBaseToComputed(snapshotState.computed, cachedBase), it) }
                    }
                    targetTab == AppTab.PRODUK -> {
                        val prodLocal = snapshotState.localFilters[FilterScope.PRODUK] ?: LocalFilterState()
                        val key = ProductCacheKey(datasetVersion, snapshotState.filterState, prodLocal, rulesVer, pmCount)
                        productSliceCache[key]?.let { applyProductSlice(applyBaseToComputed(snapshotState.computed, cachedBase), it) }
                    }
                    else -> null
                }
                if (hitApplied != null) {
                    _uiState.update { cur ->
                        cur.copy(
                            computed = hitApplied,
                            isComputing = false,
                            computingTabs = cur.computingTabs - targetTab
                        )
                    }
                    return
                }
            }
        }

        computeJob = viewModelScope.launch {
            if (debounceMs > 0L) {
                delay(debounceMs)
            }
            val currentState = _uiState.value
            val activeTabNow = currentState.activeTab
            val homeSubTabNow = currentState.homeSubTab

            _uiState.update {
                it.copy(
                    isComputing = true,
                    computingTabs = it.computingTabs + activeTabNow
                )
            }

            val (nextComputed, filteredSurveys, surveySummary) = withContext(Dispatchers.Default) {
                if (txs.isEmpty() && outlets.isEmpty()) {
                    val scopedSurveys = UnifiedFilterEngine.filterSurveys(surveys, currentState.filterState)
                    return@withContext Triple(
                        DashboardComputedData(),
                        scopedSurveys,
                        CompetitorSurveyAnalytics.summarize(scopedSurveys)
                    )
                }

                val base = getOrBuildBaseContext(
                    datasetVersion = datasetVersion,
                    txs = txs,
                    outlets = outlets,
                    filterState = currentState.filterState,
                    knownMonths = knownMonths
                )
                var merged = applyBaseToComputed(currentState.computed, base)

                // Compute ONLY the active tab slice lazily (other tabs stay untouched until visited)
                when {
                    activeTabNow == AppTab.OVERVIEW && homeSubTabNow == HomeSubTab.OVERVIEW -> {
                        val ovLocal = currentState.localFilters[FilterScope.OVERVIEW] ?: LocalFilterState()
                        val key = OverviewCacheKey(
                            datasetVersion,
                            currentState.filterState,
                            ovLocal,
                            currentState.pvmDim,
                            currentState.trendMode,
                            currentState.trendMetric
                        )
                        val slice = overviewSliceCache[key] ?: M245AnalyticsEngine.computeOverviewSlice(
                            base = base,
                            allRows = txs,
                            allMasterOutlets = outlets,
                            filterState = currentState.filterState,
                            overviewLocal = ovLocal,
                            pvmDim = currentState.pvmDim,
                            trendMode = currentState.trendMode,
                            trendMetric = currentState.trendMetric
                        ).also { overviewSliceCache.putBounded(key, it) }
                        merged = applyOverviewSlice(merged, slice)
                    }
                    activeTabNow == AppTab.OUTLET -> {
                        val outLocal = currentState.localFilters[FilterScope.OUTLET] ?: LocalFilterState()
                        val key = OutletCacheKey(datasetVersion, currentState.filterState, outLocal, currentState.workingDaysHk, commercialRulesVersion, currentState.productMasterList.size)
                        val slice = outletSliceCache[key] ?: M245AnalyticsEngine.computeOutletSlice(
                            base = base,
                            allRows = txs,
                            allMasterOutlets = outlets,
                            filterState = currentState.filterState,
                            outletLocal = outLocal,
                            workingDaysHk = currentState.workingDaysHk,
                            commercialRules = cachedCommercialRuleSet
                        ).also { outletSliceCache.putBounded(key, it) }
                        merged = applyOutletSlice(merged, slice)
                    }
                    activeTabNow == AppTab.SALESMAN || activeTabNow == AppTab.MORNING_BRIEFING -> {
                        val smLocal = currentState.localFilters[FilterScope.SALESMAN] ?: LocalFilterState()
                        val key = SalesmanCacheKey(datasetVersion, currentState.filterState, smLocal, currentState.workingDaysHk, commercialRulesVersion, currentState.productMasterList.size)
                        val slice = salesmanSliceCache[key] ?: M245AnalyticsEngine.computeSalesmanSlice(
                            base = base,
                            allRows = txs,
                            allMasterOutlets = outlets,
                            filterState = currentState.filterState,
                            salesmanLocal = smLocal,
                            productMasterList = currentState.productMasterList,
                            commercialRules = cachedCommercialRuleSet,
                            workingDaysHk = currentState.workingDaysHk,
                            hkConfig = currentState.hkConfig
                        ).also { salesmanSliceCache.putBounded(key, it) }
                        merged = applySalesmanSlice(merged, slice)
                    }
                    activeTabNow == AppTab.PRODUK -> {
                        val prodLocal = currentState.localFilters[FilterScope.PRODUK] ?: LocalFilterState()
                        val key = ProductCacheKey(datasetVersion, currentState.filterState, prodLocal, commercialRulesVersion, currentState.productMasterList.size)
                        val slice = productSliceCache[key] ?: M245AnalyticsEngine.computeProductSlice(
                            base = base,
                            allRows = txs,
                            filterState = currentState.filterState,
                            productLocal = prodLocal,
                            allMasterOutlets = outlets,
                            productMasterList = currentState.productMasterList,
                            programRules = currentProductProgramRuleSet()
                        ).also { productSliceCache.putBounded(key, it) }
                        merged = applyProductSlice(merged, slice)
                    }
                    activeTabNow == AppTab.INSIGHT -> {
                        merged = computeCompleteComputedData(
                            state = currentState,
                            datasetVersion = datasetVersion,
                            txs = txs,
                            outlets = outlets,
                            knownMonths = knownMonths
                        )
                    }
                    else -> {
                        // EXECUTIVE / DAILY_ACTIVITY / STOCK_CARD / SURVEY / DATA / PENGATURAN:
                        // Base context (months + filter options + row counts) is already applied above!
                    }
                }

                val scopedSurveys = UnifiedFilterEngine.filterSurveys(surveys, currentState.filterState)
                val summary = CompetitorSurveyAnalytics.summarize(scopedSurveys)
                Triple(merged, scopedSurveys, summary)
            }

            _uiState.update {
                it.copy(
                    computed = nextComputed,
                    competitorSurveys = filteredSurveys,
                    competitorSurveySummary = surveySummary,
                    isComputing = false,
                    computingTabs = it.computingTabs - activeTabNow
                )
            }

            if (activeTabNow == AppTab.INSIGHT) {
                recomputeInsights()
            }
        }
    }

    fun syncExecutiveSummaryForInsights(summary: ExecutiveDashboardSummary) {
        if (cachedExecutiveSummary == summary) return
        cachedExecutiveSummary = summary
        if (_uiState.value.activeTab == AppTab.INSIGHT) {
            recomputeInsights()
        }
    }

    private fun recomputeInsights() {
        insightJob?.cancel()
        val state = _uiState.value
        if (state.activeTab != AppTab.INSIGHT) return
        val execSummary = cachedExecutiveSummary
        val datasetVersion = cachedDatasetSnapshot.datasetVersion
        val knownMonths = cachedDatasetSnapshot.allKnownMonths
        val txs = cachedTransactions
        val outlets = cachedMasterOutlets

        insightJob = viewModelScope.launch {
            _uiState.update { it.copy(isInsightsComputing = true) }
            val (completeComputed, items, summary) = withContext(Dispatchers.Default) {
                val full = computeCompleteComputedData(
                    state = state,
                    datasetVersion = datasetVersion,
                    txs = txs,
                    outlets = outlets,
                    knownMonths = knownMonths
                )
                val (evaluatedItems, evaluatedSummary) = InsightEngine.evaluate(
                    computed = full,
                    executiveSummary = execSummary,
                    surveys = state.competitorSurveys,
                    savedActions = state.insightActions
                )
                Triple(full, evaluatedItems, evaluatedSummary)
            }
            _uiState.update { cur ->
                val refreshedSelected = cur.selectedInsight?.let { sel ->
                    items.firstOrNull { it.key == sel.key } ?: sel
                }
                cur.copy(
                    computed = completeComputed,
                    insights = items,
                    insightSummary = summary,
                    selectedInsight = refreshedSelected,
                    isInsightsComputing = false
                )
            }
        }
    }

    fun selectTab(tab: AppTab) {
        val prev = _uiState.value.activeTab
        _uiState.update {
            it.copy(
                activeTab = tab,
                selectedOutletKeys = if (tab != AppTab.OUTLET) emptySet() else it.selectedOutletKeys,
                showSelectedOutletsPage = if (tab != AppTab.OUTLET) false else it.showSelectedOutletsPage,
                showBulkOutletStatusDialog = if (tab != AppTab.OUTLET) false else it.showBulkOutletStatusDialog,
                selectedSalesmanNames = if (tab != AppTab.SALESMAN) emptySet() else it.selectedSalesmanNames,
                showSelectedSalesmenPage = if (tab != AppTab.SALESMAN) false else it.showSelectedSalesmenPage,
                selectedSkuKeys = if (tab != AppTab.PRODUK) emptySet() else it.selectedSkuKeys,
                showSelectedSkusPage = if (tab != AppTab.PRODUK) false else it.showSelectedSkusPage,
                selectedInsightKeys = if (tab != AppTab.INSIGHT) emptySet() else it.selectedInsightKeys,
                showSelectedInsightsPage = if (tab != AppTab.INSIGHT) false else it.showSelectedInsightsPage,
                showBulkInsightStatusDialog = if (tab != AppTab.INSIGHT) false else it.showBulkInsightStatusDialog
            )
        }
        if (prev != tab) {
            when (tab) {
                AppTab.OVERVIEW, AppTab.OUTLET, AppTab.SALESMAN, AppTab.MORNING_BRIEFING, AppTab.PRODUK, AppTab.INSIGHT -> {
                    recomputeDashboard(debounceMs = 0L)
                }
                AppTab.DATA -> {
                    refreshDatabaseHealth()
                }
                else -> Unit
            }
        }
    }

    fun setHomeSubTab(subTab: HomeSubTab) {
        val prev = _uiState.value.homeSubTab
        _uiState.update { it.copy(homeSubTab = subTab) }
        if (prev != subTab && subTab == HomeSubTab.OVERVIEW) {
            recomputeDashboard(debounceMs = 0L)
        }
    }

    fun setExecutiveFilterType(type: ExecutiveFilterType) {
        _uiState.update { it.copy(executiveFilterType = type) }
    }

    fun jumpFromHomeToOutletDrop() {
        _uiState.update {
            it.copy(
                activeTab = AppTab.OUTLET,
                outletTab = OutletTab.SEMUA,
                outletHealthFilter = OutletHealthFilter.DROP_30,
                outletSortBy = OutletSortBy.URGENCY_DESC,
                selectedOutletKeys = emptySet(),
                showSelectedOutletsPage = false
            )
        }
        recomputeDashboard(debounceMs = 0L)
    }

    fun jumpFromHomeToOutletNotYet() {
        _uiState.update {
            it.copy(
                activeTab = AppTab.OUTLET,
                outletTab = OutletTab.BELUM,
                outletHealthFilter = OutletHealthFilter.ALL,
                selectedOutletKeys = emptySet(),
                showSelectedOutletsPage = false
            )
        }
        recomputeDashboard(debounceMs = 0L)
    }

    fun jumpFromHomeToSalesmanCritical() {
        _uiState.update {
            it.copy(
                activeTab = AppTab.SALESMAN,
                salesmanTab = SalesmanTab.SALESMAN,
                salesmanQuickFilter = SalesmanQuickFilter.KRITIS,
                selectedSalesmanNames = emptySet(),
                showSelectedSalesmenPage = false
            )
        }
        recomputeDashboard(debounceMs = 0L)
    }

    fun jumpFromHomeToProductFalling() {
        _uiState.update {
            it.copy(
                activeTab = AppTab.PRODUK,
                productTab = ProductTab.SKU,
                productQuickFilter = ProductQuickFilter.TURUN,
                selectedSkuKeys = emptySet(),
                showSelectedSkusPage = false
            )
        }
        recomputeDashboard(debounceMs = 0L)
    }

    fun jumpFromHomeToProductHighReturn() {
        _uiState.update {
            it.copy(
                activeTab = AppTab.PRODUK,
                productTab = ProductTab.SKU,
                productQuickFilter = ProductQuickFilter.RETUR_TINGGI,
                selectedSkuKeys = emptySet(),
                showSelectedSkusPage = false
            )
        }
        recomputeDashboard(debounceMs = 0L)
    }

    fun shareHomeExecutiveSummaryWhatsApp(executiveSummary: ExecutiveDashboardSummary) {
        viewModelScope.launch {
            val state = _uiState.value
            val periodLabel = state.filterState.activeMonths.sorted().joinToString(", ")
                .ifBlank { state.computed.allMonths.lastOrNull().orEmpty() }
            val text = withContext(Dispatchers.Default) {
                val snapshot = HomeCommandCenterEngine.buildSnapshot(
                    computed = state.computed,
                    executiveSummary = executiveSummary,
                    insightSummary = state.insightSummary,
                    workingDaysHk = state.workingDaysHk
                )
                val benchmark = if (executiveSummary.benchmark.avg5wOmset != null) {
                    executiveSummary.benchmark
                } else {
                    state.computed.overviewBenchmark
                }
                HomeCommandCenterEngine.formatHomeExecutiveWhatsApp(
                    snapshot = snapshot,
                    benchmark = benchmark,
                    periodLabel = periodLabel,
                    topInsights = state.insights.take(3)
                )
            }
            repository.sharePlainText(
                subject = "Ringkasan Eksekutif Harian · M245",
                text = text
            )
        }
    }

    fun toggleFilterBar() {
        _uiState.update { it.copy(isFilterExpanded = !it.isFilterExpanded) }
    }

    fun setFilterSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(isFilterExpanded = visible) }
    }

    fun setSearchQuery(query: String) {
        _uiState.update {
            it.copy(
                filterState = it.filterState.copy(query = query),
                activePresetId = null
            )
        }
        schedulePersistLastFilter(_uiState.value.filterState)
        recomputeDashboard(debounceMs = 180L)
    }

    fun setDateRange(from: String, to: String) {
        val cleanFrom = from.trim()
        val cleanTo = to.trim()
        val (safeFrom, safeTo) = if (cleanFrom.isNotEmpty() && cleanTo.isNotEmpty() && cleanFrom > cleanTo) {
            cleanTo to cleanFrom
        } else {
            cleanFrom to cleanTo
        }
        _uiState.update {
            it.copy(
                filterState = it.filterState.copy(fromDate = safeFrom, toDate = safeTo),
                activePresetId = null
            )
        }
        schedulePersistLastFilter(_uiState.value.filterState)
        recomputeDashboard()
    }

    fun clearGlobalDateRange() {
        setDateRange("", "")
    }

    fun applyQuickDateRange(preset: QuickDateRangePreset) {
        val availableDays = _uiState.value.computed.availableOptions[FilterDimension.TANGGAL].orEmpty()
        val (from, to) = FilterStateCodec.resolveQuickDateRange(preset, availableDays)
        setDateRange(from, to)
    }

    fun setTransType(type: TransTypeFilter) {
        _uiState.update {
            it.copy(
                filterState = it.filterState.copy(transType = type),
                activePresetId = null
            )
        }
        schedulePersistLastFilter(_uiState.value.filterState)
        recomputeDashboard()
    }

    fun openDimensionFilter(dim: FilterDimension?, localScope: FilterScope? = null) {
        _uiState.update {
            it.copy(
                dimensionPickerRequest = dim?.let { d -> DimensionPickerRequest(dimension = d, localScope = localScope) }
            )
        }
    }

    fun updateDimensionSelection(
        dim: FilterDimension,
        selected: Set<String>,
        localScope: FilterScope? = null
    ) {
        _uiState.update { cur ->
            if (localScope == null) {
                val nextMap = cur.filterState.selections.toMutableMap()
                if (selected.isEmpty()) nextMap.remove(dim) else nextMap[dim] = selected
                cur.copy(
                    filterState = cur.filterState.copy(selections = nextMap),
                    activePresetId = null,
                    dimensionPickerRequest = null
                )
            } else {
                val existingLocal = cur.localFilters[localScope] ?: LocalFilterState()
                val nextLocalSel = existingLocal.selections.toMutableMap()
                if (selected.isEmpty()) nextLocalSel.remove(dim) else nextLocalSel[dim] = selected
                val updatedLocal = existingLocal.copy(selections = nextLocalSel)
                val nextLocalMap = cur.localFilters.toMutableMap()
                if (updatedLocal.isEmpty) nextLocalMap.remove(localScope) else nextLocalMap[localScope] = updatedLocal
                cur.copy(
                    localFilters = nextLocalMap,
                    dimensionPickerRequest = null
                )
            }
        }
        if (localScope == null) {
            schedulePersistLastFilter(_uiState.value.filterState)
        }
        recomputeDashboard()
    }

    fun removeGlobalDimension(dim: FilterDimension) {
        updateDimensionSelection(dim, emptySet(), localScope = null)
    }

    fun removeLocalDimension(scope: FilterScope, dim: FilterDimension) {
        updateDimensionSelection(dim, emptySet(), localScope = scope)
    }

    fun promoteLocalFilterToGlobal(scope: FilterScope) {
        val local = _uiState.value.localFilters[scope] ?: return
        if (local.isEmpty) return
        _uiState.update { cur ->
            val mergedSelections = cur.filterState.selections.toMutableMap()
            for ((dim, values) in local.selections) {
                if (values.isNotEmpty()) {
                    mergedSelections[dim] = values
                }
            }
            val nextGlobal = cur.filterState.copy(
                query = if (local.query.isNotBlank()) local.query else cur.filterState.query,
                transType = if (local.transType != TransTypeFilter.ALL) local.transType else cur.filterState.transType,
                selections = mergedSelections
            )
            val nextLocalMap = cur.localFilters.toMutableMap().apply { remove(scope) }
            cur.copy(
                filterState = nextGlobal,
                localFilters = nextLocalMap,
                activePresetId = null,
                snackbarMessage = "Filter khusus ${scope.label} disalin ke Filter Global"
            )
        }
        schedulePersistLastFilter(_uiState.value.filterState)
        recomputeDashboard()
    }

    fun resetLocalFilter(scope: FilterScope) {
        _uiState.update { cur ->
            val nextLocalMap = cur.localFilters.toMutableMap()
            nextLocalMap.remove(scope)
            cur.copy(
                localFilters = nextLocalMap,
                snackbarMessage = "Filter khusus ${scope.label} di-reset"
            )
        }
        recomputeDashboard()
    }

    fun resetGlobalFiltersOnly() {
        _uiState.update { cur ->
            val defaultMonths = cur.computed.allMonths.lastOrNull()?.let(::setOf) ?: emptySet()
            cur.copy(
                filterState = FilterState(activeMonths = defaultMonths),
                activePresetId = null,
                snackbarMessage = "Filter Global berhasil di-reset ke bulan aktif terakhir (MTD)"
            )
        }
        schedulePersistLastFilter(_uiState.value.filterState)
        recomputeDashboard()
    }

    fun resetFilters() {
        _uiState.update { cur ->
            val defaultMonths = cur.computed.allMonths.lastOrNull()?.let(::setOf) ?: emptySet()
            cur.copy(
                filterState = FilterState(activeMonths = defaultMonths),
                localFilters = emptyMap(),
                activePresetId = null,
                snackbarMessage = "Seluruh filter berhasil di-reset ke bulan aktif terakhir (MTD)"
            )
        }
        schedulePersistLastFilter(_uiState.value.filterState)
        recomputeDashboard()
    }

    fun saveFilterPreset(rawName: String) {
        val cleanName = rawName.trim()
        if (cleanName.isEmpty()) {
            _uiState.update { it.copy(snackbarMessage = "Masukkan nama preset filter terlebih dahulu") }
            return
        }
        val state = _uiState.value
        val existing = state.filterPresets.firstOrNull {
            it.name.equals(cleanName, ignoreCase = true)
        }
        val id = existing?.id ?: "preset_${System.currentTimeMillis()}"
        val now = System.currentTimeMillis()
        val entity = FilterPresetEntity(
            presetId = id,
            name = cleanName,
            isLastUsed = false,
            payloadJson = FilterStateCodec.encode(state.filterState),
            activeCount = state.filterState.activeFilterCount,
            createdAt = now,
            updatedAt = now
        )
        viewModelScope.launch {
            runCatching {
                repository.saveFilterPreset(entity)
                _uiState.update {
                    it.copy(
                        activePresetId = id,
                        snackbarMessage = if (existing != null) {
                            "Preset \"$cleanName\" diperbarui"
                        } else {
                            "Preset \"$cleanName\" tersimpan"
                        }
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(snackbarMessage = "Gagal menyimpan preset: ${err.message}") }
            }
        }
    }

    fun applyFilterPreset(preset: FilterPresetItem) {
        val cur = _uiState.value
        val sanitized = FilterStateCodec.sanitizeAgainstDataset(
            saved = preset.filterState,
            allMonths = cur.computed.allMonths,
            availableOptions = cur.computed.availableOptions
        )
        _uiState.update {
            it.copy(
                filterState = sanitized,
                activePresetId = preset.id,
                snackbarMessage = "Preset \"${preset.name}\" diterapkan"
            )
        }
        schedulePersistLastFilter(sanitized)
        recomputeDashboard()
    }

    fun deleteFilterPreset(preset: FilterPresetItem) {
        viewModelScope.launch {
            runCatching {
                repository.deleteFilterPreset(preset.id)
                _uiState.update { cur ->
                    cur.copy(
                        activePresetId = if (cur.activePresetId == preset.id) null else cur.activePresetId,
                        snackbarMessage = "Preset \"${preset.name}\" dihapus"
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(snackbarMessage = "Gagal menghapus preset: ${err.message}") }
            }
        }
    }

    fun setShowMonthPicker(show: Boolean) {
        _uiState.update { it.copy(showMonthPicker = show) }
    }

    fun applyActiveMonths(months: Set<String>) {
        if (months.isEmpty()) {
            _uiState.update { it.copy(snackbarMessage = "Pilih minimal 1 bulan/periode") }
            return
        }
        M245SharedDatasetCache.requestPeriodsLoaded(months)
        _uiState.update { cur ->
            cur.copy(
                filterState = cur.filterState.copy(activeMonths = months),
                activePresetId = null,
                showMonthPicker = false
            )
        }
        schedulePersistLastFilter(_uiState.value.filterState)
        recomputeDashboard()
    }

    fun toggleActiveMonth(month: String) {
        val cur = _uiState.value
        val normMonth = M245Formatters.normalizeFiscalPeriod(month)
        if (normMonth.isEmpty()) return
        val wasDateRangeMode = cur.filterState.fromDate.isNotBlank() || cur.filterState.toDate.isNotBlank()
        val current = cur.filterState.activeMonths
        val next = if (wasDateRangeMode) {
            // Returning from Cross-Period Date Range mode: activate the tapped period immediately
            setOf(normMonth)
        } else if (current.contains(normMonth)) {
            if (current.size <= 1) {
                _uiState.update { it.copy(snackbarMessage = "Minimal 1 periode harus tetap aktif") }
                return
            }
            current - normMonth
        } else {
            current + normMonth
        }
        M245SharedDatasetCache.requestPeriodsLoaded(next)
        _uiState.update { state ->
            state.copy(
                filterState = state.filterState.copy(
                    activeMonths = next,
                    fromDate = "",
                    toDate = ""
                ),
                activePresetId = null
            )
        }
        schedulePersistLastFilter(_uiState.value.filterState)
        recomputeDashboard()
    }

    fun toggleAllActiveMonths() {
        val cur = _uiState.value
        val all = cur.computed.allMonths
        if (all.isEmpty()) return
        val wasDateRangeMode = cur.filterState.fromDate.isNotBlank() || cur.filterState.toDate.isNotBlank()
        val allSelected = !wasDateRangeMode && all.all { cur.filterState.activeMonths.contains(it) }
        val next = if (allSelected) {
            setOf(all.last())
        } else {
            all.toSet()
        }
        M245SharedDatasetCache.requestPeriodsLoaded(next)
        _uiState.update { state ->
            state.copy(
                filterState = state.filterState.copy(
                    activeMonths = next,
                    fromDate = "",
                    toDate = ""
                ),
                activePresetId = null
            )
        }
        schedulePersistLastFilter(_uiState.value.filterState)
        recomputeDashboard()
    }


    fun setShowShareReport(show: Boolean) {
        _uiState.update { it.copy(showShareReport = show) }
    }

    fun notifyMessage(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    fun shareReport(
        config: ShareReportConfig,
        executiveSummary: ExecutiveDashboardSummary
    ) {
        val currentState = _uiState.value
        if (currentState.isSharingReport) return
        if (currentState.computed.totalRowCount == 0) {
            _uiState.update { it.copy(snackbarMessage = "Belum ada data penjualan untuk dibagikan") }
            return
        }
        if (config.selectedSections.isEmpty()) {
            _uiState.update { it.copy(snackbarMessage = "Pilih minimal 1 bagian laporan") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSharingReport = true) }
            try {
                val payload = withContext(Dispatchers.Default) {
                    val fullComputed = computeCompleteComputedData(
                        state = currentState,
                        datasetVersion = cachedDatasetSnapshot.datasetVersion,
                        txs = cachedTransactions,
                        outlets = cachedMasterOutlets,
                        knownMonths = cachedDatasetSnapshot.allKnownMonths
                    )
                    ShareReportBuilder.buildPayload(
                        currentState.copy(computed = fullComputed),
                        executiveSummary,
                        config
                    )
                }
                when (config.format) {
                    ShareReportFormat.WHATSAPP_TEXT -> {
                        val text = withContext(Dispatchers.Default) {
                            ShareReportBuilder.buildWhatsAppText(payload, config)
                        }
                        repository.sharePlainText(subject = payload.title, text = text)
                    }
                    ShareReportFormat.PDF -> {
                        val fileName = ShareReportBuilder.buildSafeFileName(payload.title, "pdf")
                        val outFile = withContext(Dispatchers.IO) {
                            ShareReportRenderers.renderPdfFile(
                                outputDir = repository.getExportsDir(),
                                fileName = fileName,
                                payload = payload,
                                config = config
                            )
                        }
                        repository.shareExportedFile(
                            file = outFile,
                            mimeType = ShareReportFormat.PDF.mimeType,
                            subject = payload.title
                        )
                    }
                    ShareReportFormat.IMAGE_PNG -> {
                        val fileName = ShareReportBuilder.buildSafeFileName(payload.title, "png")
                        val outFile = withContext(Dispatchers.IO) {
                            ShareReportRenderers.renderPngFile(
                                outputDir = repository.getExportsDir(),
                                fileName = fileName,
                                payload = payload,
                                config = config
                            )
                        }
                        repository.shareExportedFile(
                            file = outFile,
                            mimeType = ShareReportFormat.IMAGE_PNG.mimeType,
                            subject = payload.title
                        )
                    }
                    ShareReportFormat.CSV -> {
                        val fileName = ShareReportBuilder.buildSafeFileName(payload.title, "csv")
                        val (headers, rows) = withContext(Dispatchers.Default) {
                            ShareReportBuilder.buildCsvData(payload, config)
                        }
                        repository.exportCsvAndShare(fileName, headers, rows)
                    }
                }
                _uiState.update {
                    it.copy(
                        isSharingReport = false,
                        showShareReport = false,
                        snackbarMessage = "Laporan ${config.format.shortLabel} siap dibagikan"
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSharingReport = false,
                        snackbarMessage = "Gagal membuat laporan: ${e.localizedMessage ?: "Kesalahan sistem"}"
                    )
                }
            }
        }
    }

    fun openSalesmanReport(salesmanName: String? = null) {
        _uiState.update {
            it.copy(
                showSalesmanReport = true,
                salesmanReportTarget = salesmanName,
                entityDetail = null
            )
        }
        // The report reads salesman/outlet/product tables that are computed lazily per tab;
        // make sure they reflect the current filters even if those tabs were never visited.
        ensureCompleteComputed()
    }

    private var completeComputeJob: Job? = null

    /**
     * Computes every tab slice for the current filter state in the background and publishes
     * it, so cross-tab consumers (report sheets, profiles) never read stale or empty slices.
     */
    private fun ensureCompleteComputed() {
        val state = _uiState.value
        if (cachedTransactions.isEmpty() && cachedMasterOutlets.isEmpty()) return
        val datasetVersion = cachedDatasetSnapshot.datasetVersion
        val knownMonths = cachedDatasetSnapshot.allKnownMonths
        val txs = cachedTransactions
        val outlets = cachedMasterOutlets
        completeComputeJob?.cancel()
        completeComputeJob = viewModelScope.launch {
            val full = withContext(Dispatchers.Default) {
                computeCompleteComputedData(
                    state = state,
                    datasetVersion = datasetVersion,
                    txs = txs,
                    outlets = outlets,
                    knownMonths = knownMonths
                )
            }
            _uiState.update { cur ->
                if (cur.filterState == state.filterState && cur.localFilters == state.localFilters) {
                    cur.copy(computed = full)
                } else {
                    cur
                }
            }
        }
    }

    fun closeSalesmanReport() {
        _uiState.update {
            it.copy(
                showSalesmanReport = false,
                salesmanReportTarget = null
            )
        }
    }

    fun getAvailableRayonsForSalesman(salesmanName: String): List<String> {
        return com.example.domain.SalesmanDailyTargetEngine.availableRayonsForSalesman(
            salesmanName = salesmanName,
            allMasterOutlets = cachedMasterOutlets,
            allTransactions = cachedTransactions
        )
    }

    fun buildSalesmanDailyTargetPreview(
        salesmanName: String,
        rayonFilter: String,
        executiveSummary: ExecutiveDashboardSummary
    ): com.example.domain.SalesmanDailyTargetPayload {
        return com.example.domain.SalesmanDailyTargetEngine.buildPayload(
            salesmanName = salesmanName,
            rayonFilter = rayonFilter,
            allMasterOutlets = cachedMasterOutlets,
            allTransactions = cachedTransactions,
            uiState = _uiState.value,
            executiveSummary = executiveSummary
        )
    }

    fun buildMorningBriefingSummary(
        executiveSummary: ExecutiveDashboardSummary
    ): com.example.domain.MorningBriefingSummary {
        val currentState = _uiState.value
        return com.example.domain.MorningBriefingEngine.buildSummary(
            allTransactions = cachedTransactions,
            allMasterOutlets = cachedMasterOutlets,
            uiState = currentState,
            executiveSummary = executiveSummary,
            sentSalesmenToday = currentState.morningBriefingSentToday,
            selectedRayonBySalesman = currentState.morningBriefingRayonBySalesman
        )
    }

    fun setMorningBriefingNote(note: String) {
        _uiState.update { it.copy(morningBriefingNote = note) }
        viewModelScope.launch {
            repository.saveMorningBriefingNote(note)
        }
    }

    fun setMorningBriefingSalesmanRayon(salesmanName: String, rayon: String) {
        val cleanSm = salesmanName.trim()
        if (cleanSm.isEmpty()) return
        _uiState.update { cur ->
            val updated = cur.morningBriefingRayonBySalesman.toMutableMap()
            if (rayon.isBlank()) updated.remove(cleanSm) else updated[cleanSm] = rayon.trim()
            cur.copy(morningBriefingRayonBySalesman = updated)
        }
    }

    fun toggleMorningBriefingSent(salesmanName: String) {
        val cleanSm = salesmanName.trim()
        if (cleanSm.isEmpty()) return
        viewModelScope.launch {
            val todayKey = com.example.domain.MorningBriefingEngine.todayDateKey()
            val cur = _uiState.value.morningBriefingSentToday
            val updated = if (cur.any { it.equals(cleanSm, ignoreCase = true) }) {
                cur.filterNot { it.equals(cleanSm, ignoreCase = true) }.toSet()
            } else {
                cur + cleanSm
            }
            _uiState.update { it.copy(morningBriefingSentToday = updated) }
            repository.saveMorningBriefingSentToday(todayKey, updated)
        }
    }

    fun resetMorningBriefingSentToday() {
        viewModelScope.launch {
            val todayKey = com.example.domain.MorningBriefingEngine.todayDateKey()
            _uiState.update {
                it.copy(
                    morningBriefingSentToday = emptySet(),
                    snackbarMessage = "Status kirim briefing hari ini direset"
                )
            }
            repository.saveMorningBriefingSentToday(todayKey, emptySet())
        }
    }

    private suspend fun markMorningBriefingSentInternal(salesmanName: String) {
        val cleanSm = salesmanName.trim()
        if (cleanSm.isEmpty()) return
        val todayKey = com.example.domain.MorningBriefingEngine.todayDateKey()
        val updated = _uiState.value.morningBriefingSentToday + cleanSm
        _uiState.update { it.copy(morningBriefingSentToday = updated) }
        repository.saveMorningBriefingSentToday(todayKey, updated)
    }

    fun sendMorningBriefingPoster(card: com.example.domain.SalesmanBriefingCardData) {
        if (_uiState.value.morningBriefingSendingSalesman != null) return
        viewModelScope.launch {
            _uiState.update { it.copy(morningBriefingSendingSalesman = card.salesmanName) }
            try {
                val note = _uiState.value.morningBriefingNote.trim()
                val posterFile = withContext(Dispatchers.IO) {
                    com.example.domain.SalesmanDailyTargetPosterRenderer.renderPosterPng(
                        outputDir = repository.getExportsDir(),
                        payload = card.dailyTargetPayload,
                        supervisorNote = note
                    )
                }
                val caption = com.example.domain.SalesmanDailyTargetPosterRenderer.buildWhatsAppCaption(
                    payload = card.dailyTargetPayload,
                    supervisorNote = note
                )
                repository.shareAutoGridToWhatsApp(
                    gridPngFile = posterFile,
                    captionText = caption,
                    subject = "Briefing Pagi ${card.salesmanName}",
                    chooserTitle = "Kirim Poster Briefing Pagi ke WhatsApp"
                )
                markMorningBriefingSentInternal(card.salesmanName)
                repository.saveSalesmanReportLog(
                    SalesmanReportLogEntity(
                        scopeType = "SINGLE",
                        salesmanName = card.salesmanName,
                        reportFormat = "BRIEFING_POSTER",
                        title = if (card.selectedRayon.isNotBlank()) {
                            "Briefing Pagi Poster · ${card.salesmanName} (${card.selectedRayon})"
                        } else {
                            "Briefing Pagi Poster · ${card.salesmanName}"
                        },
                        periodSummary = "${card.callOutletCount} Toko · ${card.periodLabel}",
                        sectionsCsv = "MORNING_BRIEFING_POSTER",
                        supervisorNote = note,
                        omsetValue = card.targetOmsetRp,
                        cartonValue = 0.0,
                        oaCount = card.oaCount,
                        notYetCount = card.zeroOrderCount
                    )
                )
                _uiState.update {
                    it.copy(
                        morningBriefingSendingSalesman = null,
                        snackbarMessage = "Poster Briefing ${card.salesmanName} (${card.callOutletCount} toko prioritas) siap dikirim"
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        morningBriefingSendingSalesman = null,
                        snackbarMessage = "Gagal buat poster briefing: ${e.message ?: "error"}"
                    )
                }
            }
        }
    }

    fun sendMorningBriefingText(card: com.example.domain.SalesmanBriefingCardData) {
        if (_uiState.value.morningBriefingSendingSalesman != null) return
        viewModelScope.launch {
            _uiState.update { it.copy(morningBriefingSendingSalesman = card.salesmanName) }
            try {
                val note = _uiState.value.morningBriefingNote.trim()
                val text = withContext(Dispatchers.Default) {
                    com.example.domain.MorningBriefingEngine.formatSalesmanWhatsAppText(
                        card = card,
                        supervisorNote = note
                    )
                }
                repository.sharePlainText(
                    subject = "Briefing Pagi ${card.salesmanName}",
                    text = text
                )
                markMorningBriefingSentInternal(card.salesmanName)
                repository.saveSalesmanReportLog(
                    SalesmanReportLogEntity(
                        scopeType = "SINGLE",
                        salesmanName = card.salesmanName,
                        reportFormat = "BRIEFING_WA",
                        title = if (card.selectedRayon.isNotBlank()) {
                            "Briefing Pagi WA · ${card.salesmanName} (${card.selectedRayon})"
                        } else {
                            "Briefing Pagi WA · ${card.salesmanName}"
                        },
                        periodSummary = "${card.callOutletCount} Toko · ${card.periodLabel}",
                        sectionsCsv = "MORNING_BRIEFING_WA",
                        supervisorNote = note,
                        omsetValue = card.targetOmsetRp,
                        cartonValue = 0.0,
                        oaCount = card.oaCount,
                        notYetCount = card.zeroOrderCount
                    )
                )
                _uiState.update {
                    it.copy(
                        morningBriefingSendingSalesman = null,
                        snackbarMessage = "Teks Briefing WA ${card.salesmanName} siap dikirim"
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        morningBriefingSendingSalesman = null,
                        snackbarMessage = "Gagal bagikan briefing WA: ${e.message ?: "error"}"
                    )
                }
            }
        }
    }

    fun shareTeamMorningBriefingRecap(summary: com.example.domain.MorningBriefingSummary) {
        viewModelScope.launch {
            try {
                val note = _uiState.value.morningBriefingNote.trim()
                val text = withContext(Dispatchers.Default) {
                    com.example.domain.MorningBriefingEngine.formatTeamBriefingRecapWhatsApp(
                        summary = summary,
                        supervisorNote = note
                    )
                }
                repository.sharePlainText(
                    subject = "Rekap Briefing Pagi Tim · ${summary.dateDisplay}",
                    text = text
                )
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(snackbarMessage = "Gagal bagikan rekap tim: ${e.message ?: "error"}")
                }
            }
        }
    }

    fun openDailyHub(tab: com.example.domain.DailyHubTab) {
        _uiState.update { it.copy(dailyHubTab = tab) }
        selectTab(AppTab.MORNING_BRIEFING)
    }

    fun setDailyHubTab(tab: com.example.domain.DailyHubTab) {
        _uiState.update { it.copy(dailyHubTab = tab) }
    }

    fun buildEveningRecapSummary(
        executiveSummary: ExecutiveDashboardSummary,
        morningBriefingSummary: com.example.domain.MorningBriefingSummary
    ): com.example.domain.EveningRecapSummary {
        val currentState = _uiState.value
        return com.example.domain.EveningRecapEngine.buildSummary(
            uiState = currentState,
            executiveSummary = executiveSummary,
            morningBriefingSummary = morningBriefingSummary,
            isSentToday = currentState.eveningRecapSentToday
        )
    }

    fun setEveningRecapNote(note: String) {
        _uiState.update { it.copy(eveningRecapNote = note) }
        viewModelScope.launch {
            repository.saveEveningRecapNote(note)
        }
    }

    fun setEveningRecapOptions(options: com.example.domain.EveningRecapOptions) {
        _uiState.update { it.copy(eveningRecapOptions = options) }
    }

    fun toggleEveningRecapSentToday() {
        viewModelScope.launch {
            val todayKey = com.example.domain.MorningBriefingEngine.todayDateKey()
            val next = !_uiState.value.eveningRecapSentToday
            _uiState.update { it.copy(eveningRecapSentToday = next) }
            repository.saveEveningRecapSentToday(todayKey, next)
        }
    }

    fun sendEveningRecapWhatsAppText(summary: com.example.domain.EveningRecapSummary) {
        if (_uiState.value.isSendingEveningRecap) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSendingEveningRecap = true) }
            try {
                val note = _uiState.value.eveningRecapNote.trim()
                val options = _uiState.value.eveningRecapOptions
                val text = withContext(Dispatchers.Default) {
                    com.example.domain.EveningRecapEngine.formatBossWhatsAppText(
                        summary = summary,
                        supervisorNote = note,
                        options = options
                    )
                }
                repository.sharePlainText(
                    subject = "Laporan Evaluasi Sore · ${summary.dateDisplay}",
                    text = text
                )
                val todayKey = com.example.domain.MorningBriefingEngine.todayDateKey()
                repository.saveEveningRecapSentToday(todayKey, true)
                repository.saveSalesmanReportLog(
                    SalesmanReportLogEntity(
                        scopeType = "ALL_TEAM",
                        salesmanName = "SEMUA TIM",
                        reportFormat = "EVENING_RECAP_WA",
                        title = "Evaluasi Sore Atasan (Teks WA) · ${summary.dateDisplay}",
                        periodSummary = "${summary.periodLabel} · ${summary.totalSalesmen} Salesman",
                        sectionsCsv = "EVENING_BOSS_RECAP_WA",
                        supervisorNote = note,
                        omsetValue = summary.mtdOmsetRp,
                        cartonValue = summary.cartonTotal,
                        oaCount = summary.oaCount,
                        notYetCount = summary.behindSalesmenCount
                    )
                )
                _uiState.update {
                    it.copy(
                        isSendingEveningRecap = false,
                        eveningRecapSentToday = true,
                        snackbarMessage = "Laporan Evaluasi Sore (Teks WA) siap dikirim ke Atasan"
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSendingEveningRecap = false,
                        snackbarMessage = "Gagal kirim teks Evaluasi Sore: ${e.message ?: "error"}"
                    )
                }
            }
        }
    }

    fun sendEveningRecapPosterPng(summary: com.example.domain.EveningRecapSummary) {
        if (_uiState.value.isSendingEveningRecap) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSendingEveningRecap = true) }
            try {
                val note = _uiState.value.eveningRecapNote.trim()
                val options = _uiState.value.eveningRecapOptions
                val posterFile = withContext(Dispatchers.IO) {
                    com.example.domain.EveningRecapPosterRenderer.renderPosterPng(
                        outputDir = repository.getExportsDir(),
                        summary = summary,
                        supervisorNote = note,
                        options = options
                    )
                }
                val caption = com.example.domain.EveningRecapEngine.buildPosterCaption(
                    summary = summary,
                    supervisorNote = note
                )
                repository.shareAutoGridToWhatsApp(
                    gridPngFile = posterFile,
                    captionText = caption,
                    subject = "Poster Evaluasi Sore · ${summary.dateDisplay}",
                    chooserTitle = "Kirim Poster Evaluasi Sore ke WhatsApp Atasan"
                )
                val todayKey = com.example.domain.MorningBriefingEngine.todayDateKey()
                repository.saveEveningRecapSentToday(todayKey, true)
                repository.saveSalesmanReportLog(
                    SalesmanReportLogEntity(
                        scopeType = "ALL_TEAM",
                        salesmanName = "SEMUA TIM",
                        reportFormat = "EVENING_RECAP_POSTER",
                        title = "Evaluasi Sore Atasan (Poster PNG) · ${summary.dateDisplay}",
                        periodSummary = "${summary.periodLabel} · ${summary.totalSalesmen} Salesman",
                        sectionsCsv = "EVENING_BOSS_RECAP_POSTER",
                        supervisorNote = note,
                        omsetValue = summary.mtdOmsetRp,
                        cartonValue = summary.cartonTotal,
                        oaCount = summary.oaCount,
                        notYetCount = summary.behindSalesmenCount
                    )
                )
                _uiState.update {
                    it.copy(
                        isSendingEveningRecap = false,
                        eveningRecapSentToday = true,
                        snackbarMessage = "Poster Eksekutif Evaluasi Sore siap dikirim ke Atasan"
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSendingEveningRecap = false,
                        snackbarMessage = "Gagal buat poster Evaluasi Sore: ${e.message ?: "error"}"
                    )
                }
            }
        }
    }

    fun buildSalesmanReportPayload(
        config: SalesmanReportConfig,
        executiveSummary: ExecutiveDashboardSummary
    ): SalesmanReportPayload {
        return SalesmanReportBuilder.buildPayload(
            allTransactions = cachedTransactions,
            allMasterOutlets = cachedMasterOutlets,
            uiState = _uiState.value,
            executiveSummary = executiveSummary,
            config = config
        )
    }

    fun exportSalesmanReport(
        config: SalesmanReportConfig,
        executiveSummary: ExecutiveDashboardSummary
    ) {
        if (_uiState.value.isExportingSalesmanReport) return
        viewModelScope.launch {
            _uiState.update { it.copy(isExportingSalesmanReport = true) }
            try {
                val currentState = _uiState.value
                val payload = withContext(Dispatchers.Default) {
                    SalesmanReportBuilder.buildPayload(
                        allTransactions = cachedTransactions,
                        allMasterOutlets = cachedMasterOutlets,
                        uiState = currentState,
                        executiveSummary = executiveSummary,
                        config = config
                    )
                }
                val isDailyPosterMode = config.scope == com.example.domain.SalesmanReportScope.SINGLE &&
                    config.format == ShareReportFormat.IMAGE_PNG &&
                    config.useDailyTargetPoster

                if (isDailyPosterMode) {
                    val dailyPayload = withContext(Dispatchers.Default) {
                        com.example.domain.SalesmanDailyTargetEngine.buildPayload(
                            salesmanName = payload.targetSalesmanName,
                            rayonFilter = config.rayonFilter,
                            allMasterOutlets = cachedMasterOutlets,
                            allTransactions = cachedTransactions,
                            uiState = currentState,
                            executiveSummary = executiveSummary
                        )
                    }
                    val posterFile = withContext(Dispatchers.IO) {
                        com.example.domain.SalesmanDailyTargetPosterRenderer.renderPosterPng(
                            outputDir = repository.getExportsDir(),
                            payload = dailyPayload,
                            supervisorNote = config.supervisorNote
                        )
                    }
                    val caption = com.example.domain.SalesmanDailyTargetPosterRenderer.buildWhatsAppCaption(
                        payload = dailyPayload,
                        supervisorNote = config.supervisorNote
                    )
                    repository.shareAutoGridToWhatsApp(
                        gridPngFile = posterFile,
                        captionText = caption,
                        subject = "Target Harian ${dailyPayload.salesmanName}",
                        chooserTitle = "Kirim Poster Target Harian ke Salesman"
                    )
                    repository.saveSalesmanReportLog(
                        SalesmanReportLogEntity(
                            scopeType = payload.scope.code,
                            salesmanName = dailyPayload.salesmanName,
                            reportFormat = "POSTER_TARGET",
                            title = if (dailyPayload.rayonFilter.isNotBlank()) {
                                "Poster Target Harian · ${dailyPayload.salesmanName} (${dailyPayload.rayonFilter})"
                            } else {
                                "Poster Target Harian · ${dailyPayload.salesmanName}"
                            },
                            periodSummary = "${dailyPayload.callOutletCount} Toko · ${dailyPayload.periodLabel}",
                            sectionsCsv = "POSTER_TARGET_HARIAN",
                            supervisorNote = config.supervisorNote.trim(),
                            omsetValue = dailyPayload.targetOmsetRp,
                            cartonValue = payload.totalCarton,
                            oaCount = dailyPayload.oaCount,
                            notYetCount = max(0, dailyPayload.callOutletCount - dailyPayload.oaCount)
                        )
                    )
                    _uiState.update {
                        it.copy(
                            isExportingSalesmanReport = false,
                            snackbarMessage = "Poster Target Harian ${dailyPayload.salesmanName} (${dailyPayload.callOutletCount} toko) siap dikirim ke WA"
                        )
                    }
                    return@launch
                }

                when (config.format) {
                    ShareReportFormat.WHATSAPP_TEXT -> {
                        val text = withContext(Dispatchers.Default) {
                            SalesmanReportBuilder.buildWhatsAppText(payload, config)
                        }
                        repository.sharePlainText(subject = payload.title, text = text)
                    }
                    ShareReportFormat.PDF -> {
                        val fileName = SalesmanReportBuilder.buildSafeFileName(payload, "pdf")
                        val outFile = withContext(Dispatchers.IO) {
                            SalesmanReportRenderers.renderPdfFile(
                                outputDir = repository.getExportsDir(),
                                fileName = fileName,
                                payload = payload,
                                config = config
                            )
                        }
                        repository.shareExportedFile(
                            file = outFile,
                            mimeType = ShareReportFormat.PDF.mimeType,
                            subject = payload.title
                        )
                    }
                    ShareReportFormat.IMAGE_PNG -> {
                        val fileName = SalesmanReportBuilder.buildSafeFileName(payload, "png")
                        val outFile = withContext(Dispatchers.IO) {
                            SalesmanReportRenderers.renderPngFile(
                                outputDir = repository.getExportsDir(),
                                fileName = fileName,
                                payload = payload,
                                config = config
                            )
                        }
                        repository.shareExportedFile(
                            file = outFile,
                            mimeType = ShareReportFormat.IMAGE_PNG.mimeType,
                            subject = payload.title
                        )
                    }
                    ShareReportFormat.CSV -> {
                        val fileName = SalesmanReportBuilder.buildSafeFileName(payload, "csv")
                        val (headers, rows) = withContext(Dispatchers.Default) {
                            SalesmanReportBuilder.buildCsvData(payload, config)
                        }
                        repository.exportCsvAndShare(fileName, headers, rows)
                    }
                }
                repository.saveSalesmanReportLog(
                    SalesmanReportLogEntity(
                        scopeType = payload.scope.code,
                        salesmanName = payload.targetSalesmanName,
                        reportFormat = config.format.name,
                        title = payload.title,
                        periodSummary = payload.periodFilterSummary,
                        sectionsCsv = config.selectedSections.joinToString(",") { it.code },
                        supervisorNote = payload.supervisorNote,
                        omsetValue = payload.totalOmset,
                        cartonValue = payload.totalCarton,
                        oaCount = payload.oaCount,
                        notYetCount = payload.notYetCount
                    )
                )
                _uiState.update {
                    it.copy(
                        isExportingSalesmanReport = false,
                        snackbarMessage = "Laporan ${config.format.shortLabel} (${payload.displaySubject}) siap dibagikan & tersimpan di riwayat"
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isExportingSalesmanReport = false,
                        snackbarMessage = "Gagal ekspor laporan salesman: ${e.localizedMessage ?: "Kesalahan sistem"}"
                    )
                }
            }
        }
    }

    fun deleteSalesmanReportLog(id: Long) {
        viewModelScope.launch {
            repository.deleteSalesmanReportLog(id)
            _uiState.update { it.copy(snackbarMessage = "Riwayat laporan dihapus") }
        }
    }

    fun setPvmDim(dim: PvmDim) {
        _uiState.update { it.copy(pvmDim = dim) }
        recomputeDashboard()
    }

    fun setTrendMode(mode: TrendMode) {
        _uiState.update { it.copy(trendMode = mode) }
        recomputeDashboard()
    }

    fun setTrendMetric(metric: TrendMetric) {
        _uiState.update { it.copy(trendMetric = metric) }
        recomputeDashboard()
    }

    fun setSalesmanChartType(type: SalesmanChartType) {
        _uiState.update { it.copy(salesmanChartType = type) }
    }

    fun setOutletTab(tab: OutletTab) {
        _uiState.update { it.copy(outletTab = tab) }
    }

    fun setOutletViewMode(mode: OutletViewMode) {
        _uiState.update { it.copy(outletViewMode = mode) }
    }

    fun setOutletSortBy(sortBy: OutletSortBy) {
        _uiState.update { it.copy(outletSortBy = sortBy) }
    }

    fun setOutletHealthFilter(filter: OutletHealthFilter) {
        _uiState.update { it.copy(outletHealthFilter = filter) }
    }

    fun setOutletMissionFilter(filter: OutletMissionFilter) {
        _uiState.update { it.copy(outletMissionFilter = filter, selectedCustomMissionRuleId = null) }
    }

    fun setSelectedCustomMissionRule(ruleId: String?) {
        _uiState.update { cur ->
            val nextId = if (cur.selectedCustomMissionRuleId == ruleId) null else ruleId
            cur.copy(
                selectedCustomMissionRuleId = nextId,
                outletMissionFilter = if (nextId != null) OutletMissionFilter.ALL else cur.outletMissionFilter
            )
        }
    }

    fun setOutletSearchQuery(query: String) {
        _uiState.update { it.copy(outletSearchQuery = query) }
    }

    fun shareOutletMissionImages(
        rows: List<OutletMonitoringRow>,
        onlyPendingMission: Boolean = false
    ) {
        if (_uiState.value.isSharingOutletMissionImages) return
        val targetRows = if (onlyPendingMission) {
            rows.filter { row ->
                val m = row.mission
                m.hasAnyApplicable && m.totalFulfilled < m.totalItems
            }
        } else {
            rows
        }
        if (targetRows.isEmpty()) {
            _uiState.update {
                it.copy(
                    snackbarMessage = if (onlyPendingMission) {
                        "Semua outlet pada tampilan ini sudah tuntas misi atau belum memiliki aturan"
                    } else {
                        "Tidak ada outlet untuk diekspor menjadi Kartu Misi"
                    }
                )
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSharingOutletMissionImages = true) }
            runCatching {
                val state = _uiState.value
                val title = buildOutletMissionExportTitle(state, onlyPendingMission)
                val filterSummary = buildScopeFilterSummary(state, FilterScope.OUTLET)
                val result = withContext(Dispatchers.IO) {
                    OutletMissionPosterRenderer.renderPages(
                        outputDir = repository.getExportsDir(),
                        title = title,
                        filterSummary = filterSummary,
                        rows = targetRows,
                        followUps = state.outletFollowUps
                    )
                }
                repository.shareExportedFiles(
                    files = result.files,
                    mimeType = "image/png",
                    subject = title,
                    chooserTitle = "Bagikan Kartu Misi Outlet HD"
                )
                title to result
            }.onSuccess { (title, result) ->
                val pageWord = if (result.pageCount > 1) "${result.pageCount} gambar HD" else "1 gambar HD"
                _uiState.update {
                    it.copy(
                        isSharingOutletMissionImages = false,
                        snackbarMessage = "$title siap dibagikan ($pageWord · ${result.outletCount} toko)"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isSharingOutletMissionImages = false,
                        snackbarMessage = "Gagal membuat Kartu Misi HD: ${err.message ?: "error"}"
                    )
                }
            }
        }
    }

    private fun buildOutletMissionExportTitle(
        state: DashboardUiState,
        onlyPendingMission: Boolean
    ): String {
        val baseLabel = when {
            onlyPendingMission -> "Kartu Misi Outlet Belum Tuntas"
            state.outletHealthFilter == OutletHealthFilter.PRIORITAS -> "Kartu Misi Outlet Prioritas"
            state.outletTab == OutletTab.BELUM -> "Kartu Misi Outlet Belum Transaksi"
            state.outletTab == OutletTab.AKTIF -> "Kartu Misi Outlet Aktif"
            else -> "Kartu Misi Per Outlet"
        }
        val customRuleLabel = state.selectedCustomMissionRuleId?.let { cid ->
            cachedCommercialRuleSet.activeDynamicKpiRules.firstOrNull { it.id == cid }?.name
        }
        val missionTag = when {
            onlyPendingMission -> ""
            !customRuleLabel.isNullOrBlank() -> " · $customRuleLabel"
            state.outletMissionFilter != OutletMissionFilter.ALL -> " · ${state.outletMissionFilter.label}"
            else -> ""
        }
        return "$baseLabel$missionTag"
    }

    private fun buildScopeFilterSummary(state: DashboardUiState, scope: FilterScope): String {
        val parts = mutableListOf<String>()
        val months = state.filterState.activeMonths
            .sortedWith { a, b -> M245AnalyticsEngine.comparePeriods(a, b) }
        if (months.isNotEmpty()) {
            parts.add(
                if (months.size <= 3) months.joinToString(", ") { M245Formatters.formatMonthLabel(it) }
                else "${months.size} Periode"
            )
        }
        val local = state.localFilters[scope]
        val mergedSelections = LinkedHashMap<FilterDimension, Set<String>>()
        state.filterState.selections.forEach { (k, v) -> if (v.isNotEmpty()) mergedSelections[k] = v }
        local?.selections?.forEach { (k, v) -> if (v.isNotEmpty()) mergedSelections[k] = v }
        for ((dim, values) in mergedSelections) {
            val valText = if (values.size <= 2) values.joinToString(", ") else "${values.size} dipilih"
            parts.add("${dim.label}: $valText")
        }
        return if (parts.isEmpty()) "Semua Data Aktif" else parts.joinToString(" · ")
    }

    // ===================== SALESMAN INTELLIGENCE HANDLERS =====================

    fun setSalesmanTab(tab: SalesmanTab) {
        _uiState.update {
            it.copy(
                salesmanTab = tab,
                selectedSalesmanNames = if (tab != SalesmanTab.SALESMAN) emptySet() else it.selectedSalesmanNames,
                showSelectedSalesmenPage = if (tab != SalesmanTab.SALESMAN) false else it.showSelectedSalesmenPage
            )
        }
    }

    fun setSalesmanViewMode(mode: SalesmanViewMode) {
        _uiState.update { it.copy(salesmanViewMode = mode) }
    }

    fun startSalesmanSelection(salesmanName: String) {
        _uiState.update { cur ->
            cur.copy(selectedSalesmanNames = cur.selectedSalesmanNames + salesmanName)
        }
    }

    fun toggleSalesmanSelection(salesmanName: String) {
        _uiState.update { cur ->
            val next = if (salesmanName in cur.selectedSalesmanNames) {
                cur.selectedSalesmanNames - salesmanName
            } else {
                cur.selectedSalesmanNames + salesmanName
            }
            cur.copy(
                selectedSalesmanNames = next,
                showSelectedSalesmenPage = if (next.isEmpty()) false else cur.showSelectedSalesmenPage
            )
        }
    }

    fun selectAllOrClearSalesmen(visibleNames: List<String>) {
        _uiState.update { cur ->
            val allSelected = visibleNames.isNotEmpty() && visibleNames.all { it in cur.selectedSalesmanNames }
            val next = if (allSelected) emptySet() else visibleNames.toSet()
            cur.copy(
                selectedSalesmanNames = next,
                showSelectedSalesmenPage = if (next.isEmpty()) false else cur.showSelectedSalesmenPage
            )
        }
    }

    fun clearSalesmanSelection() {
        _uiState.update { cur ->
            cur.copy(
                selectedSalesmanNames = emptySet(),
                showSelectedSalesmenPage = false
            )
        }
    }

    fun setShowSelectedSalesmenPage(show: Boolean) {
        _uiState.update { cur ->
            if (show && cur.selectedSalesmanNames.isEmpty()) cur
            else cur.copy(showSelectedSalesmenPage = show)
        }
    }

    fun shareSingleSalesmanCoachingWhatsApp(row: SalesmanPerformanceRow) {
        viewModelScope.launch {
            val state = _uiState.value
            val isSinglePeriod = state.computed.salesmanPortfolioKpi.isSinglePeriodScope
            val periodLabel = state.filterState.activeMonths.sorted().joinToString(", ")
                .ifBlank { state.computed.allMonths.lastOrNull().orEmpty() }
            val text = withContext(Dispatchers.Default) {
                val followUps = state.outletFollowUps
                val urgentOutlets = state.computed.outletRowsSemua
                    .filter { it.salesman.equals(row.salesman, ignoreCase = true) }
                    .map { o -> o to OutletDropRiskEngine.assess(o, followUps[o.key]) }
                    .filter { (o, risk) -> o.isNotYet || risk.isUrgent }
                    .sortedWith(
                        compareByDescending<Pair<OutletMonitoringRow, com.example.domain.OutletDropRiskAssessment>> { it.second.urgencyScore }
                            .thenBy { it.first.gapOms }
                    )
                    .map { it.first }
                    .take(3)
                SalesmanCoachingEngine.formatSingleSalesmanCoachingWhatsApp(
                    row = row,
                    isSinglePeriodScope = isSinglePeriod,
                    periodLabel = periodLabel,
                    urgentOutlets = urgentOutlets
                )
            }
            repository.sharePlainText(
                subject = "Coaching Salesman · ${row.salesman}",
                text = text
            )
        }
    }

    fun shareSelectedSalesmenRankingWhatsApp(rows: List<SalesmanPerformanceRow>) {
        if (rows.isEmpty()) return
        viewModelScope.launch {
            val state = _uiState.value
            val isSinglePeriod = state.computed.salesmanPortfolioKpi.isSinglePeriodScope
            val periodLabel = state.filterState.activeMonths.sorted().joinToString(", ")
                .ifBlank { state.computed.allMonths.lastOrNull().orEmpty() }
            val text = withContext(Dispatchers.Default) {
                SalesmanCoachingEngine.formatSelectedSalesmenRankingWhatsApp(
                    rows = rows,
                    isSinglePeriodScope = isSinglePeriod,
                    periodLabel = periodLabel
                )
            }
            repository.sharePlainText(
                subject = "Rekap & Coaching ${rows.size} Salesman Terpilih",
                text = text
            )
        }
    }

    fun exportSelectedSalesmenCsv(rows: List<SalesmanPerformanceRow>) {
        if (rows.isEmpty()) {
            _uiState.update { it.copy(snackbarMessage = "Tidak ada salesman terpilih untuk diekspor") }
            return
        }
        viewModelScope.launch {
            val (headers, csvRows) = withContext(Dispatchers.Default) {
                SalesmanCoachingEngine.buildSelectedSalesmenCsv(rows)
            }
            repository.exportCsvAndShare("salesman_terpilih_${rows.size}.csv", headers, csvRows)
        }
    }

    fun jumpToSalesmanUrgentOutlets(salesmanName: String) {
        val clean = salesmanName.trim()
        if (clean.isEmpty() || clean == "—") return
        val currentLocal = _uiState.value.localFilters[FilterScope.OUTLET] ?: LocalFilterState()
        val updatedLocal = currentLocal.copy(
            selections = currentLocal.selections + (FilterDimension.SALESMAN to setOf(clean))
        )
        _uiState.update { cur ->
            cur.copy(
                activeTab = AppTab.OUTLET,
                localFilters = cur.localFilters + (FilterScope.OUTLET to updatedLocal),
                outletTab = OutletTab.SEMUA,
                outletHealthFilter = OutletHealthFilter.ALL,
                outletSortBy = OutletSortBy.URGENCY_DESC,
                selectedSalesmanNames = emptySet(),
                showSelectedSalesmenPage = false,
                snackbarMessage = "Menampilkan toko Drop & Belum Beli milik $clean"
            )
        }
        recomputeDashboard(debounceMs = 0L)
    }

    fun saveQuickSalesmanCoachingActivity(
        row: SalesmanPerformanceRow,
        focusPoint: String,
        note: String,
        isDone: Boolean
    ) {
        viewModelScope.launch {
            val cleanFocus = focusPoint.trim().ifBlank { "Evaluasi & Coaching Salesman" }
            val cleanNote = note.trim()
            val detailText = buildString {
                append("Fokus: $cleanFocus")
                append(" · Omset ${M245Formatters.compactRp(row.omset)}")
                if (row.hasTarget) {
                    append(" (Ach ${M245Formatters.pct(row.achPct)})")
                }
                if (row.notYetCount > 0) {
                    append(" · ${row.notYetCount} toko belum beli")
                }
            }
            val activity = DailyActivityEntity(
                activityDate = MorningBriefingEngine.todayDateKey(),
                activityTime = StockCardEngine.nowTimeHm(),
                categoryCode = "COACHING_SALES",
                categoryLabel = "Coaching Salesman",
                title = "Coaching ${row.salesman} · $cleanFocus",
                details = detailText,
                resultText = cleanNote.ifBlank { "Coaching $cleanFocus selesai disampaikan ke ${row.salesman}" },
                resultStatus = if (isDone) "SELESAI" else "TINDAK_LANJUT",
                salesman = row.salesman,
                rayon = row.rayonLabel.takeIf { it != "—" }.orEmpty(),
                resultOutcome = if (isDone) "Coaching Selesai" else "Perlu Follow-Up"
            )
            repository.saveDailyActivity(activity)
            _uiState.update {
                it.copy(snackbarMessage = "Hasil coaching ${row.salesman} tersimpan ke Aktivitas Harian")
            }
        }
    }

    fun setSalesmanQuickFilter(filter: SalesmanQuickFilter) {
        _uiState.update { it.copy(salesmanQuickFilter = filter) }
    }

    fun toggleSalesmanSort(col: SalesmanSortCol) {
        _uiState.update { cur ->
            if (cur.salesmanSortCol == col) {
                cur.copy(salesmanSortDesc = !cur.salesmanSortDesc)
            } else {
                cur.copy(salesmanSortCol = col, salesmanSortDesc = true)
            }
        }
    }

    fun setSalesmanSearchQuery(query: String) {
        _uiState.update { it.copy(salesmanSearchQuery = query) }
    }

    fun openSalesmanProfile(row: SalesmanPerformanceRow) {
        viewModelScope.launch {
            val state = _uiState.value
            val smLocal = state.localFilters[FilterScope.SALESMAN] ?: LocalFilterState()
            val filterSummary = buildScopeFilterSummary(state, FilterScope.SALESMAN)
            val detail = withContext(Dispatchers.Default) {
                val scopedRows = UnifiedFilterEngine.filterTransactions(
                    allRows = cachedTransactions,
                    global = state.filterState,
                    local = smLocal
                )
                SalesmanIntelligenceEngine.buildSalesmanProfileDetail(
                    row = row,
                    allRows = cachedTransactions,
                    scopedRows = scopedRows,
                    allMasterOutlets = cachedMasterOutlets,
                    productMasterList = state.productMasterList,
                    ruleSet = cachedCommercialRuleSet,
                    filterState = state.filterState,
                    salesmanLocal = smLocal,
                    workingDaysHk = state.workingDaysHk,
                    hkConfig = state.hkConfig,
                    teamKpi = state.computed.salesmanPortfolioKpi,
                    filterSummary = filterSummary
                )
            }
            _uiState.update { it.copy(selectedSalesmanProfile = detail) }
        }
    }

    fun closeSalesmanProfile() {
        _uiState.update { it.copy(selectedSalesmanProfile = null) }
    }

    fun shareSalesmanBriefingWhatsApp(
        detail: SalesmanProfileDetail,
        mode: SalesmanBriefingMode
    ) {
        viewModelScope.launch {
            val text = withContext(Dispatchers.Default) {
                SalesmanIntelligenceEngine.formatBriefingWhatsApp(detail, mode)
            }
            repository.sharePlainText(
                subject = "Briefing Salesman · ${detail.salesman}",
                text = text
            )
        }
    }

    fun drillDownSalesmanTeamOrDivision(teamRow: SalesmanTeamSummaryRow) {
        val cleanName = teamRow.groupName.trim()
        if (cleanName.isEmpty() || cleanName == "—" || cleanName == "-") return
        val dim = if (teamRow.isSalesTeam) FilterDimension.SALES_TEAM else FilterDimension.DIVISI
        _uiState.update { it.copy(salesmanTab = SalesmanTab.SALESMAN) }
        updateDimensionSelection(dim = dim, selected = setOf(cleanName), localScope = FilterScope.SALESMAN)
    }

    // ===================== PRODUCT INTELLIGENCE HANDLERS =====================

    fun setProductTab(tab: ProductTab) {
        _uiState.update {
            it.copy(
                productTab = tab,
                selectedSkuKeys = if (tab != ProductTab.SKU) emptySet() else it.selectedSkuKeys,
                showSelectedSkusPage = if (tab != ProductTab.SKU) false else it.showSelectedSkusPage
            )
        }
    }

    fun setProductViewMode(mode: ProductViewMode) {
        _uiState.update { it.copy(productViewMode = mode) }
    }

    fun setProductSortBy(sortBy: ProductSortBy) {
        _uiState.update { it.copy(productSortBy = sortBy) }
    }

    fun setProductQuickFilter(filter: ProductQuickFilter) {
        _uiState.update { it.copy(productQuickFilter = filter) }
    }

    fun setProductSearchQuery(query: String) {
        _uiState.update { it.copy(productSearchQuery = query) }
    }

    fun startSkuSelection(skuKey: String) {
        val clean = skuKey.trim()
        if (clean.isEmpty()) return
        _uiState.update { cur ->
            cur.copy(selectedSkuKeys = cur.selectedSkuKeys + clean)
        }
    }

    fun toggleSkuSelection(skuKey: String) {
        val clean = skuKey.trim()
        if (clean.isEmpty()) return
        _uiState.update { cur ->
            val updated = if (clean in cur.selectedSkuKeys) {
                cur.selectedSkuKeys - clean
            } else {
                cur.selectedSkuKeys + clean
            }
            cur.copy(
                selectedSkuKeys = updated,
                showSelectedSkusPage = if (updated.isEmpty()) false else cur.showSelectedSkusPage
            )
        }
    }

    fun selectAllOrClearSkus(visibleKeys: List<String>) {
        val cleanVisible = visibleKeys.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        _uiState.update { cur ->
            val allSelected = cleanVisible.isNotEmpty() && cleanVisible.all { it in cur.selectedSkuKeys }
            val updated = if (allSelected) emptySet() else cur.selectedSkuKeys + cleanVisible
            cur.copy(
                selectedSkuKeys = updated,
                showSelectedSkusPage = if (updated.isEmpty()) false else cur.showSelectedSkusPage
            )
        }
    }

    fun clearSkuSelection() {
        _uiState.update { cur ->
            cur.copy(
                selectedSkuKeys = emptySet(),
                showSelectedSkusPage = false
            )
        }
    }

    fun setShowSelectedSkusPage(show: Boolean) {
        _uiState.update { cur ->
            cur.copy(
                showSelectedSkusPage = show && cur.selectedSkuKeys.isNotEmpty()
            )
        }
    }

    fun shareSingleSkuPushWhatsApp(row: ProductContributionRow) {
        viewModelScope.launch {
            val state = _uiState.value
            val prodLocal = state.localFilters[FilterScope.PRODUK] ?: LocalFilterState()
            val periodLabel = state.filterState.activeMonths.sorted().joinToString(", ")
                .ifBlank { state.computed.allMonths.lastOrNull().orEmpty() }
            val text = withContext(Dispatchers.Default) {
                val allowedSalesmen = cachedTransactions
                    .asSequence()
                    .filter { UnifiedFilterEngine.matchTransaction(it, state.filterState, prodLocal) }
                    .map { it.salesman.trim() }
                    .filter { it.isNotEmpty() }
                    .toSet()
                val detail = ProductIntelligenceEngine.buildSkuProfileDetail(
                    skuRow = row,
                    allRows = cachedTransactions,
                    allMasterOutlets = cachedMasterOutlets,
                    allowedSalesmen = allowedSalesmen,
                    filterState = state.filterState,
                    productLocal = prodLocal
                )
                ProductPushEngine.formatSingleSkuPushWhatsApp(
                    row = row,
                    periodLabel = periodLabel,
                    unboughtOutlets = detail.unboughtOutlets
                )
            }
            repository.sharePlainText(
                subject = "Dorongan Jualan SKU · ${row.product}",
                text = text
            )
        }
    }

    fun shareSelectedSkusPushWhatsApp(rows: List<ProductContributionRow>) {
        if (rows.isEmpty()) return
        viewModelScope.launch {
            val state = _uiState.value
            val periodLabel = state.filterState.activeMonths.sorted().joinToString(", ")
                .ifBlank { state.computed.allMonths.lastOrNull().orEmpty() }
            val text = withContext(Dispatchers.Default) {
                ProductPushEngine.formatSelectedSkusPushWhatsApp(
                    rows = rows,
                    periodLabel = periodLabel
                )
            }
            repository.sharePlainText(
                subject = "Paket Dorongan ${rows.size} SKU Terpilih",
                text = text
            )
        }
    }

    fun exportSelectedSkusCsv(rows: List<ProductContributionRow>) {
        if (rows.isEmpty()) {
            _uiState.update { it.copy(snackbarMessage = "Tidak ada SKU terpilih untuk diekspor") }
            return
        }
        viewModelScope.launch {
            val (headers, csvRows) = withContext(Dispatchers.Default) {
                ProductPushEngine.buildSelectedSkusCsv(rows)
            }
            repository.exportCsvAndShare("sku_terpilih_${rows.size}.csv", headers, csvRows)
        }
    }

    fun saveQuickSkuPushActivity(
        row: ProductContributionRow,
        focusPoint: String,
        note: String,
        isDone: Boolean
    ) {
        viewModelScope.launch {
            val cleanFocus = focusPoint.trim().ifBlank { "Dorong Distribusi / Buka OA" }
            val cleanNote = note.trim()
            val basisLabel = if (row.usesDmpBasis) "DMP" else "OA"
            val detailText = buildString {
                append("Fokus: $cleanFocus")
                if (row.pcode.isNotBlank()) append(" · PCode ${row.pcode}")
                append(" · Omset ${M245Formatters.compactRp(row.omset)}")
                append(" · Penetrasi $basisLabel ${M245Formatters.pct(row.penetrationPct)} (${row.oaCount} OA)")
                if (row.returnPct > 0.0) {
                    append(" · Retur ${M245Formatters.pct(row.returnPct)}")
                }
            }
            val activity = DailyActivityEntity(
                activityDate = MorningBriefingEngine.todayDateKey(),
                activityTime = StockCardEngine.nowTimeHm(),
                categoryCode = "DORONG_PRODUK",
                categoryLabel = "Dorongan Produk",
                title = "Dorong ${row.product} · $cleanFocus",
                details = detailText,
                resultText = cleanNote.ifBlank { "Instruksi dorongan ${row.product} ($cleanFocus) disampaikan ke tim salesman" },
                resultStatus = if (isDone) "SELESAI" else "TINDAK_LANJUT",
                resultOutcome = if (isDone) "Instruksi Tersampaikan" else "Perlu Kawal Distribusi"
            )
            repository.saveDailyActivity(activity)
            _uiState.update {
                it.copy(snackbarMessage = "Instruksi dorongan ${row.product} tersimpan ke Aktivitas Harian")
            }
        }
    }

    fun openSkuProfile(row: ProductContributionRow) {
        viewModelScope.launch {
            val state = _uiState.value
            val prodLocal = state.localFilters[FilterScope.PRODUK] ?: LocalFilterState()
            val detail = withContext(Dispatchers.Default) {
                val allowedSalesmen = cachedTransactions
                    .asSequence()
                    .filter { UnifiedFilterEngine.matchTransaction(it, state.filterState, prodLocal) }
                    .map { it.salesman.trim() }
                    .filter { it.isNotEmpty() }
                    .toSet()
                ProductIntelligenceEngine.buildSkuProfileDetail(
                    skuRow = row,
                    allRows = cachedTransactions,
                    allMasterOutlets = cachedMasterOutlets,
                    allowedSalesmen = allowedSalesmen,
                    filterState = state.filterState,
                    productLocal = prodLocal
                )
            }
            _uiState.update { it.copy(selectedSkuProfile = detail) }
        }
    }

    fun closeSkuProfile() {
        _uiState.update { it.copy(selectedSkuProfile = null) }
    }

    fun shareSkuTargetWhatsApp(detail: SkuProfileDetail) {
        viewModelScope.launch {
            val text = withContext(Dispatchers.Default) {
                ProductIntelligenceEngine.formatSkuTargetWhatsApp(detail)
            }
            repository.sharePlainText(
                subject = "Target Distribusi SKU · ${detail.row.product}",
                text = text
            )
        }
    }

    fun drillDownProductDivision(division: String) {
        val clean = division.trim()
        if (clean.isEmpty() || clean == "—") return
        _uiState.update { it.copy(productTab = ProductTab.SKU) }
        updateDimensionSelection(
            dim = FilterDimension.DIVISI,
            selected = setOf(clean),
            localScope = FilterScope.PRODUK
        )
    }

    fun drillDownProductSubbrand(subbrand: String) {
        val clean = subbrand.trim()
        if (clean.isEmpty() || clean == "—") return
        _uiState.update { it.copy(productTab = ProductTab.SKU) }
        updateDimensionSelection(
            dim = FilterDimension.SUBBRAND,
            selected = setOf(clean),
            localScope = FilterScope.PRODUK
        )
    }

    fun openEntityDetail(dim: FilterDimension, value: String) {
        viewModelScope.launch {
            val detail = withContext(Dispatchers.Default) {
                M245AnalyticsEngine.buildEntityDetail(cachedTransactions, dim, value)
            }
            _uiState.update { it.copy(entityDetail = detail) }
        }
    }

    fun openOutletDetail(outletKeyOrName: String) {
        viewModelScope.launch {
            val monitoringRows = _uiState.value.computed.outletRowsSemua
            val profile = withContext(Dispatchers.Default) {
                M245AnalyticsEngine.buildOutletProfileDetail(
                    allRows = cachedTransactions,
                    masterOutlets = cachedMasterOutlets,
                    monitoringRows = monitoringRows,
                    outletKeyOrName = outletKeyOrName
                )
            }
            _uiState.update { it.copy(selectedOutletProfile = profile) }
        }
    }

    fun closeOutletProfile() {
        _uiState.update { it.copy(selectedOutletProfile = null) }
    }

    fun toggleOutletPriority(row: OutletMonitoringRow) {
        viewModelScope.launch {
            val existing = _uiState.value.outletFollowUps[row.key]
            val nextPriority = !(existing?.isPriority == true)
            val nextStatus = when {
                existing != null && existing.status != OutletFollowUpStatus.NONE.code -> existing.status
                nextPriority -> OutletFollowUpStatus.PRIORITAS.code
                else -> OutletFollowUpStatus.NONE.code
            }
            val entity = OutletFollowUpEntity(
                outletKey = row.key,
                outletNo = row.outletNo,
                outletName = row.name,
                salesman = row.salesman,
                status = nextStatus,
                isPriority = nextPriority,
                note = existing?.note.orEmpty(),
                nextVisitDate = existing?.nextVisitDate.orEmpty()
            )
            repository.saveOutletFollowUp(entity)
            _uiState.update {
                it.copy(
                    snackbarMessage = if (nextPriority) {
                        "${row.name} ditandai Prioritas kunjungan"
                    } else {
                        "Tanda prioritas dihapus dari ${row.name}"
                    }
                )
            }
        }
    }

    fun toggleSelectedOutletPriority(profile: OutletProfileDetail) {
        viewModelScope.launch {
            val existing = _uiState.value.outletFollowUps[profile.key]
            val nextPriority = !(existing?.isPriority == true)
            val nextStatus = when {
                existing != null && existing.status != OutletFollowUpStatus.NONE.code -> existing.status
                nextPriority -> OutletFollowUpStatus.PRIORITAS.code
                else -> OutletFollowUpStatus.NONE.code
            }
            val entity = OutletFollowUpEntity(
                outletKey = profile.key,
                outletNo = profile.outletNo,
                outletName = profile.name,
                salesman = profile.salesman,
                status = nextStatus,
                isPriority = nextPriority,
                note = existing?.note.orEmpty(),
                nextVisitDate = existing?.nextVisitDate.orEmpty()
            )
            repository.saveOutletFollowUp(entity)
        }
    }

    fun saveOutletFollowUp(
        profile: OutletProfileDetail,
        status: OutletFollowUpStatus,
        isPriority: Boolean,
        note: String,
        nextVisitDate: String
    ) {
        viewModelScope.launch {
            val effectivePriority = isPriority || status == OutletFollowUpStatus.PRIORITAS
            val entity = OutletFollowUpEntity(
                outletKey = profile.key,
                outletNo = profile.outletNo,
                outletName = profile.name,
                salesman = profile.salesman,
                status = status.code,
                isPriority = effectivePriority,
                note = note,
                nextVisitDate = nextVisitDate
            )
            repository.saveOutletFollowUp(entity)
            _uiState.update {
                it.copy(snackbarMessage = "Catatan kunjungan tersimpan untuk ${profile.name}")
            }
        }
    }

    fun saveQuickOutletAction(
        row: OutletMonitoringRow,
        status: OutletFollowUpStatus,
        isPriority: Boolean,
        note: String,
        alsoLogToDailyActivity: Boolean
    ) {
        viewModelScope.launch {
            val existing = _uiState.value.outletFollowUps[row.key]
            val effectivePriority = isPriority || status == OutletFollowUpStatus.PRIORITAS
            val cleanNote = note.trim()
            val entity = OutletFollowUpEntity(
                outletKey = row.key,
                outletNo = row.outletNo,
                outletName = row.name,
                salesman = row.salesman,
                status = status.code,
                isPriority = effectivePriority,
                note = cleanNote,
                nextVisitDate = existing?.nextVisitDate.orEmpty()
            )
            repository.saveOutletFollowUp(entity)

            if (alsoLogToDailyActivity) {
                val risk = OutletDropRiskEngine.assess(row, entity)
                val actStatus = when (status) {
                    OutletFollowUpStatus.SELESAI, OutletFollowUpStatus.DIKUNJUNGI -> "SELESAI"
                    else -> "TINDAK_LANJUT"
                }
                val activity = DailyActivityEntity(
                    activityDate = MorningBriefingEngine.todayDateKey(),
                    activityTime = StockCardEngine.nowTimeHm(),
                    categoryCode = "SUPERVISOR_CALL",
                    categoryLabel = "Kunjungan Outlet",
                    title = "Follow-Up ${row.name}",
                    details = buildString {
                        append(risk.primaryReason)
                        if (row.gapOms < 0.0) {
                            append(" · Gap ${M245Formatters.compactRp(row.gapOms, false)}")
                        }
                    },
                    resultText = cleanNote.ifBlank { "Status kunjungan: ${status.label}" },
                    resultStatus = actStatus,
                    salesman = row.salesman.takeIf { it != "—" }.orEmpty(),
                    outletKey = row.key,
                    outletName = row.name,
                    outletChannel = row.channel.takeIf { it != "—" }.orEmpty(),
                    rayon = row.rayon.takeIf { it != "—" }.orEmpty(),
                    resultOutcome = status.label
                )
                repository.saveDailyActivity(activity)
            }

            _uiState.update {
                it.copy(
                    snackbarMessage = if (alsoLogToDailyActivity) {
                        "${row.name} tersimpan (${status.label}) & masuk Aktivitas Harian"
                    } else {
                        "${row.name} diperbarui (${status.label})"
                    }
                )
            }
        }
    }

    // ── Multi-Select Outlet Mode & Bulk Actions ──────────────────────────────

    fun startOutletSelection(outletKey: String) {
        _uiState.update { cur ->
            cur.copy(selectedOutletKeys = cur.selectedOutletKeys + outletKey)
        }
    }

    fun toggleOutletSelection(outletKey: String) {
        _uiState.update { cur ->
            val next = if (outletKey in cur.selectedOutletKeys) {
                cur.selectedOutletKeys - outletKey
            } else {
                cur.selectedOutletKeys + outletKey
            }
            cur.copy(
                selectedOutletKeys = next,
                showSelectedOutletsPage = if (next.isEmpty()) false else cur.showSelectedOutletsPage,
                showBulkOutletStatusDialog = if (next.isEmpty()) false else cur.showBulkOutletStatusDialog
            )
        }
    }

    fun selectAllOrClearOutlets(visibleKeys: List<String>) {
        if (visibleKeys.isEmpty()) return
        _uiState.update { cur ->
            val allSelected = visibleKeys.all { it in cur.selectedOutletKeys }
            val next = if (allSelected) emptySet() else (cur.selectedOutletKeys + visibleKeys)
            cur.copy(
                selectedOutletKeys = next,
                showSelectedOutletsPage = if (next.isEmpty()) false else cur.showSelectedOutletsPage
            )
        }
    }

    fun clearOutletSelection() {
        _uiState.update {
            it.copy(
                selectedOutletKeys = emptySet(),
                showSelectedOutletsPage = false,
                showBulkOutletStatusDialog = false
            )
        }
    }

    fun setShowSelectedOutletsPage(show: Boolean) {
        _uiState.update { cur ->
            if (show && cur.selectedOutletKeys.isEmpty()) cur
            else cur.copy(showSelectedOutletsPage = show)
        }
    }

    fun setShowBulkOutletStatusDialog(show: Boolean) {
        _uiState.update { cur ->
            if (show && cur.selectedOutletKeys.isEmpty()) cur
            else cur.copy(showBulkOutletStatusDialog = show)
        }
    }

    fun applyBulkOutletFollowUp(
        rows: List<OutletMonitoringRow>,
        status: OutletFollowUpStatus,
        isPriority: Boolean,
        note: String
    ) {
        if (rows.isEmpty()) return
        viewModelScope.launch {
            val cleanNote = note.trim()
            val effectivePriority = isPriority || status == OutletFollowUpStatus.PRIORITAS
            val existingMap = _uiState.value.outletFollowUps
            rows.forEach { row ->
                val prev = existingMap[row.key]
                val mergedNote = when {
                    cleanNote.isBlank() -> prev?.note.orEmpty()
                    prev?.note.isNullOrBlank() -> cleanNote
                    prev!!.note.contains(cleanNote, ignoreCase = true) -> prev.note
                    else -> "${prev.note} · $cleanNote"
                }
                repository.saveOutletFollowUp(
                    OutletFollowUpEntity(
                        outletKey = row.key,
                        outletNo = row.outletNo,
                        outletName = row.name,
                        salesman = row.salesman,
                        status = status.code,
                        isPriority = effectivePriority,
                        note = mergedNote,
                        nextVisitDate = prev?.nextVisitDate.orEmpty()
                    )
                )
            }
            _uiState.update {
                it.copy(
                    showBulkOutletStatusDialog = false,
                    snackbarMessage = "${rows.size} outlet diperbarui (${status.label}${if (effectivePriority) " · Prioritas" else ""})"
                )
            }
        }
    }

    fun shareSingleOutletInstructionWhatsApp(row: OutletMonitoringRow) {
        viewModelScope.launch {
            try {
                val state = _uiState.value
                val followUp = state.outletFollowUps[row.key]
                val periodLabel = when {
                    state.filterState.fromDate.isNotBlank() || state.filterState.toDate.isNotBlank() ->
                        FilterStateCodec.formatDateRangeChip(state.filterState.fromDate, state.filterState.toDate)
                    state.filterState.activeMonths.isNotEmpty() ->
                        M245Formatters.formatActivePeriodsSummary(state.filterState.activeMonths)
                    else -> ""
                }
                val text = withContext(Dispatchers.Default) {
                    OutletDropRiskEngine.formatSalesmanOutletFollowUpWhatsApp(
                        row = row,
                        followUp = followUp,
                        periodLabel = periodLabel
                    )
                }
                repository.sharePlainText(
                    subject = "Tindak Lanjut ${row.name} (${row.salesman})",
                    text = text
                )
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(snackbarMessage = "Gagal bagikan instruksi WA: ${e.message ?: "error"}")
                }
            }
        }
    }

    fun shareOutletFollowUpWhatsApp(rows: List<OutletMonitoringRow>) {
        viewModelScope.launch {
            if (rows.isEmpty()) {
                _uiState.update { it.copy(snackbarMessage = "Tidak ada daftar outlet untuk dibagikan") }
                return@launch
            }
            val state = _uiState.value
            val tabLabel = when {
                state.outletHealthFilter == OutletHealthFilter.PRIORITAS -> "Prioritas Kunjungan"
                state.outletTab == OutletTab.BELUM -> "Belum Transaksi"
                state.outletTab == OutletTab.AKTIF -> "Outlet Aktif"
                else -> "Semua Outlet"
            }
            val periodSummary = state.filterState.activeMonths
                .sortedWith { a, b -> M245AnalyticsEngine.comparePeriods(a, b) }
                .takeLast(3)
                .joinToString(", ") { M245Formatters.formatMonthLabel(it) }
            val text = withContext(Dispatchers.Default) {
                OutletFollowUpShareFormatter.formatListForWhatsApp(
                    tabLabel = tabLabel,
                    rows = rows,
                    followUps = state.outletFollowUps,
                    periodSummary = periodSummary
                )
            }
            repository.sharePlainText("Follow-Up Outlet M245 · $tabLabel", text)
        }
    }

    fun shareSingleOutletWhatsApp(profile: OutletProfileDetail) {
        viewModelScope.launch {
            val followUp = _uiState.value.outletFollowUps[profile.key]
            val text = withContext(Dispatchers.Default) {
                OutletFollowUpShareFormatter.formatSingleOutletForWhatsApp(profile, followUp)
            }
            repository.sharePlainText("Follow-Up Outlet · ${profile.name}", text)
        }
    }

    fun openNewSurveyForm(prefill: CompetitorSurveyPrefill? = null) {
        _uiState.update {
            it.copy(
                showSurveyForm = true,
                editingSurvey = null,
                surveyPrefill = prefill
            )
        }
    }

    fun openEditSurveyForm(survey: CompetitorSurveyEntity) {
        _uiState.update {
            it.copy(
                showSurveyForm = true,
                editingSurvey = survey,
                surveyPrefill = null
            )
        }
    }

    fun dismissSurveyForm() {
        _uiState.update {
            it.copy(
                showSurveyForm = false,
                editingSurvey = null,
                surveyPrefill = null
            )
        }
    }

    fun saveCompetitorSurvey(survey: CompetitorSurveyEntity) {
        viewModelScope.launch {
            repository.saveCompetitorSurvey(survey)
            _uiState.update {
                it.copy(
                    showSurveyForm = false,
                    editingSurvey = null,
                    surveyPrefill = null,
                    snackbarMessage = if (survey.id == 0L) {
                        "Survey ${survey.competitorBrand} di ${survey.outletName} tersimpan"
                    } else {
                        "Survey ${survey.competitorBrand} diperbarui"
                    }
                )
            }
        }
    }

    fun deleteCompetitorSurvey(survey: CompetitorSurveyEntity) {
        viewModelScope.launch {
            repository.deleteCompetitorSurvey(survey.id, survey.photoPath)
            _uiState.update {
                it.copy(snackbarMessage = "Survey ${survey.competitorBrand} dihapus")
            }
        }
    }

    fun createCameraPhotoTarget(): Pair<File, Uri> = repository.createCameraPhotoTarget()

    fun importSurveyGalleryPhoto(uri: Uri, onResult: (String) -> Unit) {
        viewModelScope.launch {
            try {
                val path = repository.importCompressedSurveyPhoto(uri)
                onResult(path)
            } catch (e: Exception) {
                onResult("")
                _uiState.update {
                    it.copy(snackbarMessage = "Gagal memuat foto: ${e.localizedMessage ?: "File tidak valid"}")
                }
            }
        }
    }

    fun finalizeSurveyCameraPhoto(rawFile: File, onResult: (String) -> Unit) {
        viewModelScope.launch {
            try {
                val path = repository.compressCapturedCameraPhoto(rawFile)
                onResult(path)
            } catch (e: Exception) {
                onResult("")
                _uiState.update {
                    it.copy(snackbarMessage = "Gagal memproses foto kamera: ${e.localizedMessage ?: "Kesalahan sistem"}")
                }
            }
        }
    }

    fun shareSingleSurveyWhatsApp(survey: CompetitorSurveyEntity) {
        viewModelScope.launch {
            try {
                val text = withContext(Dispatchers.Default) {
                    CompetitorSurveyShareFormatter.formatSingleForWhatsApp(survey)
                }
                val rawPhotoFile = if (survey.photoPath.isNotBlank()) File(survey.photoPath) else null
                if (rawPhotoFile != null && rawPhotoFile.exists() && rawPhotoFile.length() > 0L) {
                    val stampedFile = withContext(Dispatchers.IO) {
                        com.example.domain.PhotoAuthenticityStampRenderer.renderStampedStandalonePhoto(
                            outDir = repository.getExportsDir(),
                            sourcePhotoPath = rawPhotoFile.absolutePath,
                            stampData = com.example.domain.PhotoStampData(
                                lat = survey.gpsLat,
                                lng = survey.gpsLng,
                                accuracyMeters = survey.gpsAccuracyMeters,
                                altitudeMeters = survey.gpsAltitudeMeters,
                                compassDegrees = survey.compassDegrees,
                                address = survey.gpsAddress.ifBlank {
                                    listOf(survey.outletName, survey.rayon, survey.kabupaten)
                                        .filter { it.isNotBlank() && it != "—" }
                                        .joinToString(", ")
                                },
                                capturedAt = survey.gpsCapturedAt.takeIf { it > 0L } ?: survey.updatedAt,
                                fallbackIsoDate = survey.surveyDate,
                                contextLabel = survey.outletName.ifBlank { survey.competitorBrand }
                            ),
                            filePrefix = "survey_proof_${survey.id}"
                        )
                    }
                    repository.shareAutoGridToWhatsApp(
                        gridPngFile = stampedFile,
                        captionText = text,
                        subject = "Survey Kompetitor · ${survey.competitorBrand}",
                        chooserTitle = "Bagikan Survey Kompetitor + Foto GPS"
                    )
                } else {
                    repository.sharePlainText(
                        subject = "Survey Kompetitor · ${survey.competitorBrand}",
                        text = text
                    )
                }
            } catch (e: Exception) {
                val text = CompetitorSurveyShareFormatter.formatSingleForWhatsApp(survey)
                repository.shareTextWithOptionalImage(
                    subject = "Survey Kompetitor · ${survey.competitorBrand}",
                    text = text,
                    photoPath = survey.photoPath
                )
            }
        }
    }

    fun shareSurveyRecapWhatsApp(surveys: List<CompetitorSurveyEntity>) {
        viewModelScope.launch {
            if (surveys.isEmpty()) {
                _uiState.update { it.copy(snackbarMessage = "Belum ada data survey untuk dibagikan") }
                return@launch
            }
            val text = withContext(Dispatchers.Default) {
                val summary = CompetitorSurveyAnalytics.summarize(surveys)
                CompetitorSurveyShareFormatter.formatRecapForWhatsApp(surveys, summary)
            }
            repository.sharePlainText("Rekap Survey Kompetitor M245", text)
        }
    }

    fun exportCompetitorSurveyCsv(surveys: List<CompetitorSurveyEntity>) {
        viewModelScope.launch {
            if (surveys.isEmpty()) {
                _uiState.update { it.copy(snackbarMessage = "Belum ada data survey untuk diekspor") }
                return@launch
            }
            val headers = listOf(
                "Tanggal", "NoOutlet", "NamaOutlet", "Salesman", "Rayon", "Kabupaten",
                "BrandKompetitor", "ProdukKompetitor", "ProdukKitaRef",
                "HargaKompetitor", "HargaKita", "SelisihRp", "SelisihPct", "Satuan",
                "JenisPromo", "DetailPromo", "StatusStok", "DisplayRak",
                "TingkatAncaman", "Catatan", "AdaFoto"
            )
            val rows = surveys.map { s ->
                val gapRp = CompetitorSurveyAnalytics.priceGapRp(s.competitorPrice, s.ownPrice)
                val gapPct = CompetitorSurveyAnalytics.priceGapPct(s.competitorPrice, s.ownPrice)
                listOf(
                    s.surveyDate,
                    s.outletNo,
                    s.outletName,
                    s.salesman,
                    s.rayon,
                    s.kabupaten,
                    s.competitorBrand,
                    s.competitorProduct,
                    s.ownProductRef,
                    s.competitorPrice.roundToLong().toString(),
                    s.ownPrice.roundToLong().toString(),
                    gapRp?.roundToLong()?.toString().orEmpty(),
                    gapPct?.let { String.format(Locale.US, "%.1f", it) }.orEmpty(),
                    SurveyPriceUnit.fromCode(s.priceUnit).label,
                    SurveyPromoType.fromCode(s.promoType).label,
                    s.promoDetail,
                    SurveyStockStatus.fromCode(s.stockStatus).label,
                    SurveyShelfVisibility.fromCode(s.shelfVisibility).label,
                    SurveyThreatLevel.fromCode(s.threatLevel).label,
                    s.notes,
                    if (s.photoPath.isNotBlank()) "YA" else "TIDAK"
                )
            }
            repository.exportCsvAndShare("survey_kompetitor_m245.csv", headers, rows)
        }
    }

    fun openInsightDetail(item: BusinessInsightItem) {
        _uiState.update { it.copy(selectedInsight = item) }
    }

    fun closeInsightDetail() {
        _uiState.update { it.copy(selectedInsight = null) }
    }

    fun saveInsightAction(
        item: BusinessInsightItem,
        status: InsightActionStatus,
        note: String
    ) {
        viewModelScope.launch {
            repository.saveInsightAction(
                InsightActionEntity(
                    insightKey = item.key,
                    category = item.category.code,
                    severity = item.severity.code,
                    title = item.title,
                    status = status.code,
                    note = note
                )
            )
            _uiState.update {
                it.copy(
                    selectedInsight = null,
                    snackbarMessage = "Status insight '${item.title}' disimpan (${status.label})"
                )
            }
        }
    }

    fun quickToggleInsightDone(item: BusinessInsightItem) {
        viewModelScope.launch {
            val nextStatus = if (item.status == InsightActionStatus.DONE) {
                InsightActionStatus.OPEN
            } else {
                InsightActionStatus.DONE
            }
            repository.saveInsightAction(
                InsightActionEntity(
                    insightKey = item.key,
                    category = item.category.code,
                    severity = item.severity.code,
                    title = item.title,
                    status = nextStatus.code,
                    note = item.note
                )
            )
            _uiState.update {
                it.copy(
                    snackbarMessage = if (nextStatus == InsightActionStatus.DONE) {
                        "Insight ditandai Selesai"
                    } else {
                        "Insight dibuka kembali"
                    }
                )
            }
        }
    }

    fun quickCycleInsightStatus(item: BusinessInsightItem) {
        viewModelScope.launch {
            val nextStatus = when (item.status) {
                InsightActionStatus.OPEN -> InsightActionStatus.IN_PROGRESS
                InsightActionStatus.IN_PROGRESS -> InsightActionStatus.DONE
                InsightActionStatus.DONE, InsightActionStatus.DISMISSED -> InsightActionStatus.OPEN
            }
            repository.saveInsightAction(
                InsightActionEntity(
                    insightKey = item.key,
                    category = item.category.code,
                    severity = item.severity.code,
                    title = item.title,
                    status = nextStatus.code,
                    note = item.note
                )
            )
            _uiState.update {
                it.copy(snackbarMessage = "Status insight diubah ke ${nextStatus.label}")
            }
        }
    }

    fun startInsightSelection(key: String) {
        val clean = key.trim()
        if (clean.isEmpty()) return
        _uiState.update { cur ->
            cur.copy(selectedInsightKeys = cur.selectedInsightKeys + clean)
        }
    }

    fun toggleInsightSelection(key: String) {
        val clean = key.trim()
        if (clean.isEmpty()) return
        _uiState.update { cur ->
            val updated = if (clean in cur.selectedInsightKeys) {
                cur.selectedInsightKeys - clean
            } else {
                cur.selectedInsightKeys + clean
            }
            cur.copy(
                selectedInsightKeys = updated,
                showSelectedInsightsPage = if (updated.isEmpty()) false else cur.showSelectedInsightsPage,
                showBulkInsightStatusDialog = if (updated.isEmpty()) false else cur.showBulkInsightStatusDialog
            )
        }
    }

    fun selectAllOrClearInsights(visibleKeys: List<String>) {
        val cleanVisible = visibleKeys.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        _uiState.update { cur ->
            val allSelected = cleanVisible.isNotEmpty() && cleanVisible.all { it in cur.selectedInsightKeys }
            val updated = if (allSelected) emptySet() else cur.selectedInsightKeys + cleanVisible
            cur.copy(
                selectedInsightKeys = updated,
                showSelectedInsightsPage = if (updated.isEmpty()) false else cur.showSelectedInsightsPage,
                showBulkInsightStatusDialog = if (updated.isEmpty()) false else cur.showBulkInsightStatusDialog
            )
        }
    }

    fun clearInsightSelection() {
        _uiState.update { cur ->
            cur.copy(
                selectedInsightKeys = emptySet(),
                showSelectedInsightsPage = false,
                showBulkInsightStatusDialog = false
            )
        }
    }

    fun setShowSelectedInsightsPage(show: Boolean) {
        _uiState.update { cur ->
            cur.copy(showSelectedInsightsPage = show && cur.selectedInsightKeys.isNotEmpty())
        }
    }

    fun setShowBulkInsightStatusDialog(show: Boolean) {
        _uiState.update { cur ->
            cur.copy(showBulkInsightStatusDialog = show && cur.selectedInsightKeys.isNotEmpty())
        }
    }

    fun bulkUpdateInsightStatus(
        items: List<BusinessInsightItem>,
        status: InsightActionStatus,
        note: String
    ) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            val cleanNote = note.trim()
            for (item in items) {
                repository.saveInsightAction(
                    InsightActionEntity(
                        insightKey = item.key,
                        category = item.category.code,
                        severity = item.severity.code,
                        title = item.title,
                        status = status.code,
                        note = cleanNote.ifBlank { item.note }
                    )
                )
            }
            _uiState.update {
                it.copy(
                    showBulkInsightStatusDialog = false,
                    snackbarMessage = "${items.size} insight diubah ke ${status.label}"
                )
            }
        }
    }

    fun shareSelectedInsightsBriefingWhatsApp(items: List<BusinessInsightItem>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            val state = _uiState.value
            val periodLabel = state.filterState.activeMonths
                .sortedWith { a, b -> M245AnalyticsEngine.comparePeriods(a, b) }
                .takeLast(3)
                .joinToString(", ") { M245Formatters.formatMonthLabel(it) }
            val text = withContext(Dispatchers.Default) {
                InsightShareFormatter.formatSelectedBriefingWhatsApp(
                    items = items,
                    periodLabel = periodLabel
                )
            }
            repository.sharePlainText("Briefing ${items.size} Insight Terpilih · M245", text)
        }
    }

    fun exportSelectedInsightsCsv(items: List<BusinessInsightItem>) {
        if (items.isEmpty()) {
            _uiState.update { it.copy(snackbarMessage = "Tidak ada insight terpilih untuk diekspor") }
            return
        }
        viewModelScope.launch {
            val (headers, rows) = withContext(Dispatchers.Default) {
                InsightShareFormatter.buildSelectedCsv(items)
            }
            repository.exportCsvAndShare("insight_terpilih_${items.size}.csv", headers, rows)
        }
    }

    fun saveQuickInsightDailyActivity(
        item: BusinessInsightItem,
        note: String,
        markDone: Boolean
    ) {
        viewModelScope.launch {
            val cleanNote = note.trim()
            val activity = DailyActivityEntity(
                activityDate = MorningBriefingEngine.todayDateKey(),
                activityTime = StockCardEngine.nowTimeHm(),
                categoryCode = "TINDAK_INSIGHT",
                categoryLabel = "Tindak Lanjut Insight",
                title = "[${item.category.label}] ${item.title}",
                details = "Dampak: ${item.metricBadge} · ${item.recommendation}",
                resultText = cleanNote.ifBlank { "Tindak lanjut insight ${item.title} telah dicatat" },
                resultStatus = if (markDone) "SELESAI" else "TINDAK_LANJUT",
                resultOutcome = if (markDone) "Insight Selesai" else "Sedang Diproses"
            )
            repository.saveDailyActivity(activity)
            val nextStatus = if (markDone) InsightActionStatus.DONE else InsightActionStatus.IN_PROGRESS
            repository.saveInsightAction(
                InsightActionEntity(
                    insightKey = item.key,
                    category = item.category.code,
                    severity = item.severity.code,
                    title = item.title,
                    status = nextStatus.code,
                    note = cleanNote.ifBlank { item.note }
                )
            )
            _uiState.update {
                it.copy(snackbarMessage = "Tindak lanjut insight tersimpan ke Aktivitas Harian (${nextStatus.label})")
            }
        }
    }

    fun shareSingleInsightWhatsApp(item: BusinessInsightItem) {
        viewModelScope.launch {
            val text = withContext(Dispatchers.Default) {
                InsightShareFormatter.formatSingleForWhatsApp(item)
            }
            repository.sharePlainText("Insight M245 · ${item.title}", text)
        }
    }

    fun shareInsightBriefingWhatsApp(items: List<BusinessInsightItem>) {
        viewModelScope.launch {
            if (items.isEmpty()) {
                _uiState.update { it.copy(snackbarMessage = "Belum ada insight untuk dibagikan") }
                return@launch
            }
            val state = _uiState.value
            val periodLabel = state.filterState.activeMonths
                .sortedWith { a, b -> M245AnalyticsEngine.comparePeriods(a, b) }
                .takeLast(3)
                .joinToString(", ") { M245Formatters.formatMonthLabel(it) }
            val text = withContext(Dispatchers.Default) {
                InsightShareFormatter.formatBriefingForWhatsApp(
                    items = items,
                    summary = state.insightSummary,
                    periodLabel = periodLabel
                )
            }
            repository.sharePlainText("Executive Insight Briefing M245", text)
        }
    }

    fun exportInsightsCsv(items: List<BusinessInsightItem>) {
        viewModelScope.launch {
            if (items.isEmpty()) {
                _uiState.update { it.copy(snackbarMessage = "Belum ada insight untuk diekspor") }
                return@launch
            }
            val headers = listOf(
                "Prioritas", "Kategori", "Judul", "Dampak", "Analisa",
                "Rekomendasi", "Status", "CatatanTindakLanjut"
            )
            val rows = items.map { it ->
                listOf(
                    it.severity.label,
                    it.category.label,
                    it.title,
                    it.metricBadge,
                    it.description,
                    it.recommendation,
                    it.status.label,
                    it.note
                )
            }
            repository.exportCsvAndShare("insight_briefing_m245.csv", headers, rows)
        }
    }

    fun closeEntityDetail() {
        _uiState.update { it.copy(entityDetail = null) }
    }

    fun applyEntityDetailAsFilter(dim: FilterDimension, value: String) {
        _uiState.update { cur ->
            val nextMap = cur.filterState.selections.toMutableMap()
            nextMap[dim] = setOf(value)
            cur.copy(
                filterState = cur.filterState.copy(selections = nextMap),
                entityDetail = null,
                snackbarMessage = "Filter diterapkan: ${dim.label} = $value"
            )
        }
        recomputeDashboard()
    }

    fun applyOutletQueryFilter(outletName: String) {
        _uiState.update { cur ->
            cur.copy(
                filterState = cur.filterState.copy(query = outletName),
                entityDetail = null,
                selectedOutletProfile = null,
                snackbarMessage = "Filter pencarian: $outletName"
            )
        }
        recomputeDashboard()
    }

    fun cancelActiveImport() {
        val job = activeImportJob ?: return
        if (job.isActive) {
            _uiState.update {
                it.copy(
                    canCancelImport = false,
                    importProgressText = "Membatalkan impor & membersihkan data sementara…"
                )
            }
            job.cancel(CancellationException("Impor dibatalkan oleh pengguna"))
        }
    }

    fun importFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        if (activeImportJob?.isActive == true) {
            _uiState.update { it.copy(snackbarMessage = "Proses impor lain sedang berjalan") }
            return
        }
        activeImportJob = viewModelScope.launch {
            if (uris.size == 1 && runCatching { repository.isDatabaseFileUri(uris.first()) }.getOrDefault(false)) {
                inspectDatabaseUri(uris.first())
                return@launch
            }
            _uiState.update {
                it.copy(
                    isImporting = true,
                    canCancelImport = true,
                    importProgressText = "Menyiapkan streaming impor…",
                    lastImportDuplicatesSkipped = 0,
                    lastImportRowsPerSec = 0
                )
            }
            val allErrors = ArrayList<ParseError>()
            var okCount = 0
            var totalDuplicates = 0
            var lastRate = 0
            val messages = ArrayList<String>()

            try {
                for (uri in uris) {
                    if (!isActive) throw CancellationException("Impor dibatalkan oleh pengguna")
                    try {
                        if (repository.isDatabaseFileUri(uri)) {
                            val inspection = repository.inspectDatabaseUri(uri)
                            _uiState.update {
                                it.copy(
                                    isImporting = false,
                                    canCancelImport = false,
                                    importProgressText = "",
                                    dbImportInspection = inspection
                                )
                            }
                            return@launch
                        }
                        val summary = repository.importDocumentUri(
                            uri = uri,
                            onProgress = { progressText ->
                                _uiState.update { cur -> cur.copy(importProgressText = progressText) }
                            },
                            isCancelled = { !coroutineContext.isActive }
                        )
                        okCount++
                        totalDuplicates += summary.duplicateCount
                        if (summary.rowsPerSec > 0) lastRate = summary.rowsPerSec
                        lastImportSourceFileName = summary.fileName
                        allErrors.addAll(summary.errors)
                        val dupText = if (summary.duplicateCount > 0) {
                            ", ${M245Formatters.fmtInt(summary.duplicateCount)} duplikat dilewati"
                        } else {
                            ""
                        }
                        messages.add("${summary.fileName} (${summary.fileType}: ${M245Formatters.fmtInt(summary.rowCount)} baris$dupText)")
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (e: Exception) {
                        messages.add("Gagal: ${e.localizedMessage ?: "Format tidak dikenali"}")
                    }
                }

                val updatedHealth = runCatching { repository.inspectDatabaseStorageHealth() }
                    .getOrDefault(_uiState.value.dbStorageHealth)

                _uiState.update { cur ->
                    cur.copy(
                        isImporting = false,
                        canCancelImport = false,
                        importProgressText = "",
                        lastImportDuplicatesSkipped = totalDuplicates,
                        lastImportRowsPerSec = lastRate,
                        dbStorageHealth = updatedHealth,
                        recentParseErrors = allErrors.take(2_000),
                        snackbarMessage = if (okCount > 0) {
                            "Berhasil memuat $okCount file · ${messages.firstOrNull().orEmpty()}"
                        } else {
                            messages.firstOrNull() ?: "Gagal memuat file"
                        }
                    )
                }
            } catch (_: CancellationException) {
                val updatedHealth = runCatching { repository.inspectDatabaseStorageHealth() }
                    .getOrDefault(_uiState.value.dbStorageHealth)
                _uiState.update { cur ->
                    cur.copy(
                        isImporting = false,
                        canCancelImport = false,
                        importProgressText = "",
                        dbStorageHealth = updatedHealth,
                        snackbarMessage = "Impor dibatalkan & data sementara dibersihkan"
                    )
                }
            } finally {
                activeImportJob = null
            }
        }
    }

    fun exportParseErrorsCsv() {
        val errors = _uiState.value.recentParseErrors
        if (errors.isEmpty()) {
            _uiState.update { it.copy(snackbarMessage = "Tidak ada error validasi untuk diekspor") }
            return
        }
        viewModelScope.launch {
            runCatching {
                repository.exportParseErrorsCsvAndShare(errors, lastImportSourceFileName)
            }.onSuccess {
                _uiState.update {
                    it.copy(snackbarMessage = "Ekspor ${M245Formatters.fmtInt(errors.size)} baris error ke CSV siap dibagikan")
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(snackbarMessage = "Gagal ekspor error CSV: ${err.localizedMessage ?: "error"}")
                }
            }
        }
    }

    fun inspectDatabaseUri(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            _uiState.value.dbImportInspection?.let { old ->
                repository.cleanupTempImportFile(old.tempFilePath)
            }
            _uiState.update { it.copy(isInspectingDb = true, dbImportInspection = null) }
            try {
                val inspection = repository.inspectDatabaseUri(uri)
                _uiState.update {
                    it.copy(
                        isInspectingDb = false,
                        dbImportInspection = inspection
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isInspectingDb = false,
                        snackbarMessage = "Gagal membaca DB: ${e.localizedMessage ?: "Format tidak didukung"}"
                    )
                }
            }
        }
    }

    fun dismissDbImportInspection() {
        val current = _uiState.value.dbImportInspection
        if (current != null) {
            repository.cleanupTempImportFile(current.tempFilePath)
        }
        _uiState.update { it.copy(dbImportInspection = null) }
    }

    private var navigateToDataAfterDbImport = false

    fun executeDatabaseImport(
        mode: DbImportMode,
        categories: Set<DbImportCategory>
    ) {
        val inspection = _uiState.value.dbImportInspection ?: return
        if (categories.isEmpty()) {
            _uiState.update { it.copy(snackbarMessage = "Pilih minimal 1 bagian data untuk diimpor") }
            return
        }
        val shouldOpenData = navigateToDataAfterDbImport
        viewModelScope.launch {
            _uiState.update { it.copy(isImporting = true) }
            try {
                val log = repository.executeDatabaseImport(inspection, mode, categories)
                navigateToDataAfterDbImport = false
                val summaryParts = buildList {
                    if (log.transactionCount > 0) add("${log.transactionCount} transaksi")
                    if (log.outletCount > 0) add("${log.outletCount} outlet")
                    if (log.configCount > 0 || log.settingCount > 0) {
                        add("${log.configCount + log.settingCount} setelan/aturan")
                    }
                }.joinToString(", ")
                val updatedHealth = runCatching { repository.inspectDatabaseStorageHealth() }
                    .getOrDefault(_uiState.value.dbStorageHealth)
                _uiState.update {
                    it.copy(
                        isImporting = false,
                        dbImportInspection = null,
                        dbStorageHealth = updatedHealth,
                        activeTab = if (shouldOpenData) AppTab.DATA else it.activeTab,
                        snackbarMessage = "Impor DB (${mode.label}) selesai: ${summaryParts.ifBlank { "data diperbarui" }}"
                    )
                }
            } catch (e: Exception) {
                navigateToDataAfterDbImport = false
                _uiState.update {
                    it.copy(
                        isImporting = false,
                        snackbarMessage = "Gagal impor DB: ${e.localizedMessage ?: "Kesalahan database"}"
                    )
                }
            }
        }
    }

    // ── Android Share Receiver & Open-With Intake ────────────────────────────

    fun handleIncomingShare(payload: IncomingShareIntentPayload) {
        if (!payload.hasContent) return
        // Clean up any previous unconsumed batch staging files
        _uiState.value.pendingShareBatch?.let { prev ->
            repository.cleanupStagedShareFiles(prev.items.map { it.stagedFilePath })
        }

        val initialMode = if (payload.uris.isEmpty() && payload.sharedText.isNotBlank()) {
            ShareReceiverMode.FIELD_MEDIA
        } else {
            ShareReceiverMode.DATA_FILES
        }

        _uiState.update {
            it.copy(
                pendingShareBatch = PendingShareBatch(
                    batchId = payload.batchId,
                    isScanning = payload.uris.isNotEmpty(),
                    mode = initialMode,
                    items = emptyList(),
                    sharedText = payload.sharedText,
                    sharedSubject = payload.sharedSubject,
                    statusMessage = if (payload.uris.isNotEmpty()) {
                        "Memindai ${payload.uris.size} lampiran masuk…"
                    } else {
                        ""
                    }
                )
            )
        }

        if (payload.uris.isEmpty()) return

        viewModelScope.launch {
            val staged = repository.stageAndClassifySharedUris(payload.uris, payload.mimeType)
            val allPhotosOnly = staged.isNotEmpty() && staged.all { it.isFieldPhoto }
            val resolvedMode = if (allPhotosOnly) ShareReceiverMode.FIELD_MEDIA else ShareReceiverMode.DATA_FILES
            _uiState.update { cur ->
                if (cur.pendingShareBatch?.batchId != payload.batchId) cur
                else cur.copy(
                    pendingShareBatch = cur.pendingShareBatch.copy(
                        isScanning = false,
                        mode = resolvedMode,
                        items = staged,
                        statusMessage = ""
                    )
                )
            }
        }
    }

    fun updateStagedShareTarget(itemId: String, newTarget: ShareImportTarget) {
        _uiState.update { cur ->
            val batch = cur.pendingShareBatch ?: return@update cur
            val updatedItems = batch.items.map { item ->
                if (item.id == itemId) item.copy(selectedTarget = newTarget) else item
            }
            cur.copy(pendingShareBatch = batch.copy(items = updatedItems))
        }
    }

    fun removeStagedShareItem(itemId: String) {
        _uiState.update { cur ->
            val batch = cur.pendingShareBatch ?: return@update cur
            val removed = batch.items.firstOrNull { it.id == itemId }
            if (removed != null) {
                repository.cleanupStagedShareFiles(listOf(removed.stagedFilePath))
            }
            val remaining = batch.items.filterNot { it.id == itemId }
            if (remaining.isEmpty() && batch.sharedText.isBlank()) {
                cur.copy(pendingShareBatch = null)
            } else {
                cur.copy(pendingShareBatch = batch.copy(items = remaining))
            }
        }
    }

    fun dismissPendingShareBatch() {
        val batch = _uiState.value.pendingShareBatch ?: return
        repository.cleanupStagedShareFiles(batch.items.map { it.stagedFilePath })
        _uiState.update { it.copy(pendingShareBatch = null) }
    }

    fun confirmStagedShareDataImport() {
        val batch = _uiState.value.pendingShareBatch ?: return
        val validItems = batch.validDataItems
        if (validItems.isEmpty()) {
            _uiState.update { it.copy(snackbarMessage = "Tidak ada file valid untuk diimpor") }
            return
        }

        // Single database backup (.db / .sqlite / .json DB / .sql) -> hand off to ImportDbSheet for Merge/Replace choice
        if (validItems.size == 1 && validItems.first().isDatabaseTarget) {
            val dbItem = validItems.first()
            viewModelScope.launch {
                _uiState.update { it.copy(pendingShareBatch = null, isInspectingDb = true) }
                try {
                    val stagedFile = File(dbItem.stagedFilePath)
                    val inspection = repository.inspectStagedDatabaseFile(stagedFile, dbItem.displayName)
                    repository.cleanupStagedShareFiles(batch.items.map { it.stagedFilePath })
                    navigateToDataAfterDbImport = true
                    _uiState.update {
                        it.copy(
                            isInspectingDb = false,
                            dbImportInspection = inspection
                        )
                    }
                } catch (e: Exception) {
                    repository.cleanupStagedShareFiles(batch.items.map { it.stagedFilePath })
                    _uiState.update {
                        it.copy(
                            isInspectingDb = false,
                            snackbarMessage = "Gagal memindai DB '${dbItem.displayName}': ${e.localizedMessage ?: "Format tidak valid"}"
                        )
                    }
                }
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    pendingShareBatch = null,
                    isImporting = true,
                    importProgressText = "Memulai impor ${validItems.size} file dari Share…"
                )
            }
            val allErrors = ArrayList<ParseError>()
            val summaries = ArrayList<String>()
            var okCount = 0
            var deferredDbItem: com.example.domain.StagedShareItem? = null

            for (item in validItems) {
                val file = File(item.stagedFilePath)
                try {
                    when (item.selectedTarget) {
                        ShareImportTarget.AUTO_LBP_DMP -> {
                            val res = repository.importStagedDocumentFile(
                                stagedFile = file,
                                displayName = item.displayName,
                                onProgress = { prog ->
                                    _uiState.update { cur -> cur.copy(importProgressText = prog) }
                                }
                            )
                            okCount++
                            allErrors.addAll(res.errors)
                            summaries.add("${res.fileName} (${res.fileType}: ${res.rowCount} baris)")
                        }
                        ShareImportTarget.PRODUCT_MASTER -> {
                            _uiState.update { cur -> cur.copy(importProgressText = "Memuat Master Produk ${item.displayName}…") }
                            val res = repository.importStagedProductMasterFile(file, item.displayName)
                            okCount++
                            allErrors.addAll(res.errors)
                            summaries.add("${res.fileName} (Produk: ${res.rowCount} SKU)")
                        }
                        ShareImportTarget.DYNAMIC_KPI_TEMPLATE -> {
                            _uiState.update { cur -> cur.copy(importProgressText = "Memuat Template KPI ${item.displayName}…") }
                            val count = repository.importStagedDynamicKpiTemplateFile(file)
                            okCount++
                            summaries.add("${item.displayName} ($count aturan KPI)")
                        }
                        ShareImportTarget.DATABASE_BACKUP -> {
                            if (deferredDbItem == null) {
                                deferredDbItem = item
                            }
                        }
                        else -> Unit
                    }
                } catch (e: Exception) {
                    summaries.add("Gagal ${item.displayName}: ${e.localizedMessage ?: "Format tidak dikenali"}")
                }
            }

            // If batch also included a DB backup alongside tabular files, inspect it after tabular imports finish
            var dbInspection: com.example.domain.DbImportInspection? = null
            if (deferredDbItem != null) {
                runCatching {
                    dbInspection = repository.inspectStagedDatabaseFile(
                        File(deferredDbItem.stagedFilePath),
                        deferredDbItem.displayName
                    )
                    navigateToDataAfterDbImport = true
                }.onFailure { err ->
                    summaries.add("Gagal DB ${deferredDbItem.displayName}: ${err.localizedMessage ?: "Tidak valid"}")
                }
            }

            repository.cleanupStagedShareFiles(batch.items.map { it.stagedFilePath })
            val updatedHealth = runCatching { repository.inspectDatabaseStorageHealth() }
                .getOrDefault(_uiState.value.dbStorageHealth)

            _uiState.update { cur ->
                cur.copy(
                    isImporting = false,
                    importProgressText = "",
                    activeTab = AppTab.DATA,
                    dbStorageHealth = updatedHealth,
                    dbImportInspection = dbInspection ?: cur.dbImportInspection,
                    recentParseErrors = allErrors.take(100),
                    snackbarMessage = if (okCount > 0) {
                        "Share berhasil diimpor ($okCount file) · ${summaries.firstOrNull().orEmpty()}"
                    } else {
                        summaries.firstOrNull() ?: "Tidak ada file yang berhasil diimpor"
                    }
                )
            }
        }
    }

    fun routeStagedShareToDailyActivity() {
        val batch = _uiState.value.pendingShareBatch ?: return
        viewModelScope.launch {
            val savedPhotoPaths = ArrayList<String>()
            for (photo in batch.photoItems.take(com.example.domain.DAILY_ACTIVITY_MAX_PHOTOS)) {
                runCatching {
                    val saved = repository.copyStagedPhotoToDailyActivity(File(photo.stagedFilePath))
                    savedPhotoPaths.add(saved)
                }
            }
            repository.cleanupStagedShareFiles(batch.items.map { it.stagedFilePath })
            val prefillTitle = batch.sharedSubject.ifBlank {
                batch.sharedText.lineSequence().firstOrNull { it.isNotBlank() }?.take(60).orEmpty()
            }
            _uiState.update { cur ->
                cur.copy(
                    pendingShareBatch = null,
                    activeTab = AppTab.DAILY_ACTIVITY,
                    showDailyActivityForm = true,
                    editingDailyActivity = null,
                    dailyActivityPrefillCategory = null,
                    dailyActivityPrefill = DailyActivityPrefill(
                        title = prefillTitle,
                        details = batch.sharedText,
                        photoPaths = savedPhotoPaths
                    )
                )
            }
        }
    }

    fun routeStagedShareToCompetitorSurvey() {
        val batch = _uiState.value.pendingShareBatch ?: return
        viewModelScope.launch {
            val savedPhoto = batch.photoItems.firstOrNull()?.let { photo ->
                runCatching { repository.copyStagedPhotoToSurvey(File(photo.stagedFilePath)) }.getOrDefault("")
            }.orEmpty()
            repository.cleanupStagedShareFiles(batch.items.map { it.stagedFilePath })
            val combinedNotes = listOf(batch.sharedSubject, batch.sharedText)
                .filter { it.isNotBlank() }
                .joinToString("\n")
            _uiState.update { cur ->
                cur.copy(
                    pendingShareBatch = null,
                    activeTab = AppTab.SURVEY,
                    showSurveyForm = true,
                    editingSurvey = null,
                    surveyPrefill = CompetitorSurveyPrefill(
                        notes = combinedNotes,
                        photoPath = savedPhoto
                    )
                )
            }
        }
    }

    fun routeStagedShareToOutletNote() {
        val batch = _uiState.value.pendingShareBatch ?: return
        val combinedText = listOf(batch.sharedSubject, batch.sharedText)
            .filter { it.isNotBlank() }
            .joinToString(" — ")
            .ifBlank {
                if (batch.photoItems.isNotEmpty()) {
                    "Kiriman foto lapangan (${batch.photoItems.first().displayName})"
                } else {
                    ""
                }
            }
        repository.cleanupStagedShareFiles(batch.items.map { it.stagedFilePath })
        _uiState.update { cur ->
            cur.copy(
                pendingShareBatch = null,
                activeTab = AppTab.OUTLET,
                sharedOutletNoteDraft = SharedOutletNoteDraft(noteText = combinedText)
            )
        }
    }

    fun dismissSharedOutletNoteDraft() {
        _uiState.update { it.copy(sharedOutletNoteDraft = null) }
    }

    fun exportDatabaseBackup() {
        viewModelScope.launch {
            _uiState.update { it.copy(isExportingDb = true) }
            try {
                val log = repository.exportDatabaseBackupAndShare()
                _uiState.update {
                    it.copy(
                        isExportingDb = false,
                        snackbarMessage = "Backup ${log.fileName} siap dibagikan (${log.transactionCount} transaksi, ${log.outletCount} outlet)"
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isExportingDb = false,
                        snackbarMessage = "Gagal membuat backup DB: ${e.localizedMessage ?: "Kesalahan sistem"}"
                    )
                }
            }
        }
    }

    fun loadDemoData() {
        viewModelScope.launch {
            _uiState.update { it.copy(isImporting = true) }
            try {
                val summaries = repository.loadDemoDataset()
                val totalRows = summaries.sumOf { it.rowCount }
                _uiState.update {
                    it.copy(
                        isImporting = false,
                        activeTab = AppTab.OVERVIEW,
                        snackbarMessage = "Data contoh 3 periode dimuat ($totalRows baris LBP + DMP)"
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isImporting = false,
                        snackbarMessage = "Gagal memuat data contoh: ${e.localizedMessage}"
                    )
                }
            }
        }
    }

    fun deleteFile(fileName: String) {
        viewModelScope.launch {
            repository.removeFile(fileName)
            val health = runCatching { repository.inspectDatabaseStorageHealth() }
                .getOrDefault(_uiState.value.dbStorageHealth)
            _uiState.update {
                it.copy(
                    dbStorageHealth = health,
                    snackbarMessage = "File $fileName dihapus dari database lokal"
                )
            }
        }
    }

    fun resetDatabase() {
        viewModelScope.launch {
            repository.clearAll()
            val health = runCatching { repository.inspectDatabaseStorageHealth() }
                .getOrDefault(_uiState.value.dbStorageHealth)
            // Reset every filter scope & transient selection, not only the global filter,
            // so no stale local filter / detail sheet points at deleted data.
            _uiState.update {
                it.copy(
                    filterState = FilterState(),
                    localFilters = emptyMap(),
                    recentParseErrors = emptyList(),
                    selectedInsight = null,
                    entityDetail = null,
                    insights = emptyList(),
                    dbStorageHealth = health,
                    snackbarMessage = "Database lokal berhasil dibersihkan & dikompresi"
                )
            }
        }
    }

    fun refreshDatabaseHealth() {
        viewModelScope.launch {
            runCatching { repository.ensureRollupsBackfilledIfNeeded() }
            val health = runCatching { repository.inspectDatabaseStorageHealth() }.getOrNull() ?: return@launch
            _uiState.update { it.copy(dbStorageHealth = health) }
        }
    }

    fun rebuildDatabaseRollups() {
        val st = _uiState.value
        if (st.isRebuildingRollups || st.isArchivingOldMonths || st.isOptimizingDb || st.isImporting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRebuildingRollups = true) }
            runCatching {
                val stats = repository.rebuildRollupTables()
                val health = repository.inspectDatabaseStorageHealth()
                stats to health
            }.onSuccess { (stats, health) ->
                _uiState.update {
                    it.copy(
                        isRebuildingRollups = false,
                        dbStorageHealth = health,
                        snackbarMessage = "Tabel rekap cepat diperbarui: ${M245Formatters.fmtInt(stats.monthlyRowCount)} bulanan · ${M245Formatters.fmtInt(stats.weeklyRowCount)} mingguan · ${M245Formatters.fmtInt(stats.skuRecencyCount)} SKU (${stats.durationMs} ms)"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isRebuildingRollups = false,
                        snackbarMessage = "Gagal menyusun tabel rekap: ${err.message ?: "error"}"
                    )
                }
            }
        }
    }

    fun setHotMonthsRetention(months: Int) {
        viewModelScope.launch {
            val saved = runCatching { repository.saveHotMonthsRetention(months) }.getOrDefault(months.coerceIn(1, 24))
            val health = runCatching { repository.inspectDatabaseStorageHealth() }
                .getOrDefault(_uiState.value.dbStorageHealth)
            _uiState.update {
                it.copy(
                    hotMonthsRetention = saved,
                    dbStorageHealth = health,
                    snackbarMessage = "Batas memori RAM diatur ke $saved bulan terbaru (bulan lama pakai Rollup SQLite)"
                )
            }
        }
    }

    fun checkDatabaseIntegrity() {
        val st = _uiState.value
        if (st.isCheckingIntegrity || st.isOptimizingDb || st.isImporting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingIntegrity = true) }
            runCatching {
                val report = repository.checkDatabaseIntegrity()
                val health = repository.inspectDatabaseStorageHealth()
                report to health
            }.onSuccess { (report, health) ->
                _uiState.update {
                    it.copy(
                        isCheckingIntegrity = false,
                        dbStorageHealth = health.copy(
                            integrityOk = report.isOk,
                            integritySummary = report.summary
                        ),
                        snackbarMessage = report.summary
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isCheckingIntegrity = false,
                        snackbarMessage = "Gagal cek integritas: ${err.localizedMessage ?: "error"}"
                    )
                }
            }
        }
    }

    fun archiveSinglePeriod(periode: String) {
        val st = _uiState.value
        if (st.isArchivingOldMonths || st.isOptimizingDb || st.isRebuildingRollups || st.isImporting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isArchivingOldMonths = true) }
            runCatching {
                repository.archiveSinglePeriod(periode)
            }.onSuccess { res ->
                _uiState.update {
                    it.copy(
                        isArchivingOldMonths = false,
                        dbStorageHealth = res.health,
                        snackbarMessage = "Periode $periode direkap permanen ke Rollup SQLite (${res.durationMs} ms)"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isArchivingOldMonths = false,
                        snackbarMessage = "Gagal mengarsipkan $periode: ${err.localizedMessage ?: "error"}"
                    )
                }
            }
        }
    }

    fun deletePeriodData(periode: String) {
        val st = _uiState.value
        if (st.isArchivingOldMonths || st.isOptimizingDb || st.isRebuildingRollups || st.isImporting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isOptimizingDb = true) }
            runCatching {
                repository.deletePeriodData(periode)
            }.onSuccess { res ->
                val savedText = if (res.reclaimedBytes > 1024L) {
                    " · hemat ${formatDbSizeCompact(res.reclaimedBytes)}"
                } else {
                    ""
                }
                _uiState.update {
                    it.copy(
                        isOptimizingDb = false,
                        dbStorageHealth = res.health,
                        snackbarMessage = "Periode $periode dihapus & database dikompresi$savedText"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isOptimizingDb = false,
                        snackbarMessage = "Gagal menghapus $periode: ${err.localizedMessage ?: "error"}"
                    )
                }
            }
        }
    }

    fun archiveOldPeriods(keepHotMonths: Int = _uiState.value.hotMonthsRetention) {
        val st = _uiState.value
        if (st.isArchivingOldMonths || st.isOptimizingDb || st.isRebuildingRollups || st.isImporting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isArchivingOldMonths = true) }
            runCatching {
                repository.archiveOldPeriods(keepHotMonths = keepHotMonths)
            }.onSuccess { res ->
                val msg = if (res.archivedPeriods.isEmpty()) {
                    "Semua periode masih dalam batas $keepHotMonths bulan terakhir — tidak ada bulan lama untuk diarsipkan"
                } else {
                    val savedText = if (res.reclaimedBytes > 1024L) {
                        " · hemat ${formatDbSizeCompact(res.reclaimedBytes)}"
                    } else {
                        " · DB aktif ${formatDbSizeCompact(res.afterBytes)}"
                    }
                    "${res.archivedPeriods.size} bulan lama direkap ke ringkasan bulanan (detail transaksi tetap utuh)$savedText"
                }
                _uiState.update {
                    it.copy(
                        isArchivingOldMonths = false,
                        dbStorageHealth = res.health,
                        snackbarMessage = msg
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isArchivingOldMonths = false,
                        snackbarMessage = "Gagal mengarsipkan bulan lama: ${err.message ?: "error"}"
                    )
                }
            }
        }
    }

    fun optimizeDatabase() {
        val st = _uiState.value
        if (st.isOptimizingDb || st.isArchivingOldMonths || st.isRebuildingRollups || st.isImporting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isOptimizingDb = true) }
            runCatching {
                repository.optimizeDatabase()
            }.onSuccess { res ->
                val msg = if (res.reclaimedBytes > 1024L) {
                    "Database dikompresi (VACUUM): hemat ${formatDbSizeCompact(res.reclaimedBytes)} · ukuran aktif ${formatDbSizeCompact(res.afterBytes)}"
                } else {
                    "Database sudah optimal (${formatDbSizeCompact(res.afterBytes)} · WAL terkompresi)"
                }
                _uiState.update {
                    it.copy(
                        isOptimizingDb = false,
                        dbStorageHealth = res.health,
                        snackbarMessage = msg
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isOptimizingDb = false,
                        snackbarMessage = "Gagal mengoptimalkan database: ${err.message ?: "error"}"
                    )
                }
            }
        }
    }

    private fun formatDbSizeCompact(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        return when {
            safe >= 1024L * 1024L -> String.format(Locale("id", "ID"), "%.1f MB", safe / (1024.0 * 1024.0))
            safe >= 1024L -> String.format(Locale("id", "ID"), "%.0f KB", safe / 1024.0)
            else -> "$safe B"
        }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun exportFilteredTransactionsCsv() {
        viewModelScope.launch {
            val state = _uiState.value
            val activeMonths = state.filterState.activeMonths
            val filtered = withContext(Dispatchers.Default) {
                cachedTransactions.filter { r ->
                    (activeMonths.isEmpty() || activeMonths.contains(r.periode.trim())) &&
                        M245AnalyticsEngine.matchTransaction(r, state.filterState)
                }
            }
            if (filtered.isEmpty()) {
                _uiState.update { it.copy(snackbarMessage = "Tidak ada data transaksi untuk diekspor") }
                return@launch
            }
            val headers = listOf(
                "Tanggal", "Periode", "Week", "Faktur", "TRANSTYPE",
                "Salesman", "Outlet", "NoOutlet", "Rayon", "Kabupaten", "Kecamatan",
                "Pcode", "Produk", "Kemasan", "Subbrand", "Divisi",
                "QtyPCS", "QtyKarton", "HargaBruto", "TotalNet"
            )
            val rows = filtered.map { r ->
                listOf(
                    r.day, r.periode, r.week, r.invoice, r.tt,
                    r.salesman, r.outlet, r.outletNo, r.rayon, r.kabupaten, r.kecamatan,
                    r.pcode, r.product, r.kemasan, r.subbrand, r.divisi,
                    r.netQty.roundToLong().toString(),
                    String.format(Locale.US, "%.3f", r.netCarton),
                    r.amount.roundToLong().toString(),
                    r.total.roundToLong().toString()
                )
            }
            repository.exportCsvAndShare("transaksi_filter.csv", headers, rows)
        }
    }

    fun exportSalesmanCsv() {
        viewModelScope.launch {
            val list = _uiState.value.computed.salesmanTable
            if (list.isEmpty()) {
                _uiState.update { it.copy(snackbarMessage = "Tidak ada data salesman untuk diekspor") }
                return@launch
            }
            val headers = listOf(
                "Salesman", "Omset", "Avg5W_Oms", "Avg13W_Oms", "AvgLM_Oms",
                "QtyKarton", "OA", "EfektifCall", "Faktur", "Baris", "KontribusiPct"
            )
            val rows = list.map { r ->
                listOf(
                    r.salesman,
                    r.omset.roundToLong().toString(),
                    r.avg5wOmset.roundToLong().toString(),
                    r.avg13wOmset.roundToLong().toString(),
                    r.avgLmOmset.roundToLong().toString(),
                    String.format(Locale.US, "%.2f", r.qtyCarton),
                    r.oa.toString(),
                    String.format(Locale.US, "%.2f", r.efektifCall),
                    r.invoices.toString(),
                    r.lineCount.toString(),
                    String.format(Locale.US, "%.2f", r.sharePct)
                )
            }
            repository.exportCsvAndShare("ringkasan_salesman.csv", headers, rows)
        }
    }

    fun exportOutletMonitoringCsv(overrideRows: List<OutletMonitoringRow>? = null) {
        viewModelScope.launch {
            val state = _uiState.value
            val list = overrideRows ?: when (state.outletTab) {
                OutletTab.AKTIF -> state.computed.outletRowsAktif
                OutletTab.BELUM -> state.computed.outletRowsBelum
                OutletTab.SEMUA -> state.computed.outletRowsSemua
            }
            if (list.isEmpty()) {
                _uiState.update { it.copy(snackbarMessage = "Tidak ada data outlet di tab ini") }
                return@launch
            }
            val followUps = state.outletFollowUps
            val headers = listOf(
                "NoOutlet", "NamaOutlet", "Salesman", "Rayon", "Kabupaten", "Tipe",
                "Status", "Kesehatan", "Prioritas", "StatusFollowUp", "CatatanKunjungan",
                "JadwalKunjungan", "TglOrderTerakhir",
                "Avg5W_Oms", "Avg13W_Oms", "AvgLM_Oms", "TGT_Bulanan_Oms", "Capai_Oms", "Gap_Oms",
                "Avg5W_Ctn", "Avg13W_Ctn", "AvgLM_Ctn", "TGT_Bulanan_Ctn", "Capai_Ctn", "Gap_Ctn"
            )
            val rows = list.map { o ->
                val f = followUps[o.key]
                listOf(
                    o.outletNo, o.name, o.salesman, o.rayon, o.kabupaten, o.tipe,
                    if (o.isNotYet) "BELUM" else "AKTIF",
                    o.healthStatus.label,
                    if (f?.isPriority == true) "YA" else "TIDAK",
                    OutletFollowUpStatus.fromCode(f?.status).label,
                    f?.note.orEmpty(),
                    f?.nextVisitDate.orEmpty(),
                    o.lastOrderDate,
                    o.avg5wOms.roundToLong().toString(),
                    o.avg13wOms.roundToLong().toString(),
                    o.avgLmOms.roundToLong().toString(),
                    o.tgtOms.roundToLong().toString(),
                    o.capaiOms.roundToLong().toString(),
                    o.gapOms.roundToLong().toString(),
                    String.format(Locale.US, "%.2f", o.avg5wCtn),
                    String.format(Locale.US, "%.2f", o.avg13wCtn),
                    String.format(Locale.US, "%.2f", o.avgLmCtn),
                    String.format(Locale.US, "%.2f", o.tgtCtn),
                    String.format(Locale.US, "%.2f", o.capaiCtn),
                    String.format(Locale.US, "%.2f", o.gapCtn)
                )
            }
            val fileName = if (state.outletTab == OutletTab.BELUM) {
                "outlet_belum_transaksi.csv"
            } else {
                "monitoring_outlet.csv"
            }
            repository.exportCsvAndShare(fileName, headers, rows)
        }
    }

    fun exportProductCsv() {
        viewModelScope.launch {
            val list = _uiState.value.computed.productTable
            if (list.isEmpty()) {
                _uiState.update { it.copy(snackbarMessage = "Tidak ada data produk untuk diekspor") }
                return@launch
            }
            val headers = listOf(
                "Pcode", "Produk", "Subbrand", "Divisi", "Kemasan",
                "QtyKarton", "Omset", "Avg5W_Oms", "Avg13W_Oms", "AvgLM_Oms", "KontribusiPct", "Baris"
            )
            val rows = list.map { p ->
                listOf(
                    p.pcode, p.product, p.subbrand, p.divisi, p.kemasan,
                    String.format(Locale.US, "%.2f", p.qtyCarton),
                    p.omset.roundToLong().toString(),
                    p.avg5wOmset.roundToLong().toString(),
                    p.avg13wOmset.roundToLong().toString(),
                    p.avgLmOmset.roundToLong().toString(),
                    String.format(Locale.US, "%.2f", p.sharePct),
                    p.lineCount.toString()
                )
            }
            repository.exportCsvAndShare("ringkasan_produk.csv", headers, rows)
        }
    }

    fun setShowRayonAudit(show: Boolean) {
        _uiState.update { it.copy(showRayonAudit = show) }
    }

    fun applySingleRayonFilter(rayon: String) {
        val cleaned = RayonNormalizationEngine.cleanDisplay(rayon)
        if (cleaned.isEmpty()) return
        val canonical = canonicalRayonByKey[RayonNormalizationEngine.normalizeKey(cleaned)] ?: cleaned
        _uiState.update { cur ->
            val nextSelections = cur.filterState.selections.toMutableMap()
            nextSelections[FilterDimension.RAYON] = setOf(canonical)
            val nextFilter = cur.filterState.copy(selections = nextSelections)
            schedulePersistLastFilter(nextFilter)
            cur.copy(
                filterState = nextFilter,
                activePresetId = null,
                showRayonAudit = false,
                snackbarMessage = "Filter Global Rayon diterapkan: $canonical"
            )
        }
        recomputeDashboard()
    }

    fun saveRayonAlias(rawLabel: String, canonicalRayon: String, note: String = "") {
        val cleanRaw = RayonNormalizationEngine.cleanDisplay(rawLabel)
        val cleanCanonical = RayonNormalizationEngine.cleanDisplay(canonicalRayon)
        val rawKey = RayonNormalizationEngine.normalizeKey(cleanRaw)
        if (rawKey.isEmpty() || cleanCanonical.isEmpty()) {
            _uiState.update { it.copy(snackbarMessage = "Isi nama Rayon asal dan Rayon baku terlebih dahulu") }
            return
        }
        if (rawKey == RayonNormalizationEngine.normalizeKey(cleanCanonical)) {
            _uiState.update { it.copy(snackbarMessage = "Nama asal dan Rayon baku sudah sama") }
            return
        }
        viewModelScope.launch {
            runCatching {
                repository.saveRayonAlias(
                    RayonAliasEntity(
                        rawKey = rawKey,
                        rawLabel = cleanRaw,
                        canonicalRayon = cleanCanonical,
                        note = note.trim()
                    )
                )
            }.onSuccess {
                _uiState.update {
                    it.copy(snackbarMessage = "Alias Rayon disimpan: \"$cleanRaw\" -> \"$cleanCanonical\"")
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(snackbarMessage = "Gagal menyimpan alias Rayon: ${err.message ?: "error"}")
                }
            }
        }
    }

    fun deleteRayonAlias(rawKey: String) {
        if (rawKey.isBlank()) return
        viewModelScope.launch {
            runCatching {
                repository.deleteRayonAlias(rawKey)
            }.onSuccess {
                _uiState.update { it.copy(snackbarMessage = "Aturan alias Rayon dihapus") }
            }
        }
    }

    fun exportRayonAuditCsv() {
        viewModelScope.launch {
            val report = _uiState.value.rayonAuditReport
            if (report.totalTxCount == 0 && report.totalMasterCount == 0) {
                _uiState.update { it.copy(snackbarMessage = "Belum ada data untuk diekspor ke CSV Audit Rayon") }
                return@launch
            }
            val (headers, rows) = withContext(Dispatchers.Default) {
                RayonNormalizationEngine.buildAuditCsvData(report)
            }
            repository.exportCsvAndShare("audit_rayon_m245.csv", headers, rows)
        }
    }

    fun openNewDailyActivityForm(prefillCategoryCode: String? = null) {
        _uiState.update {
            it.copy(
                showDailyActivityForm = true,
                editingDailyActivity = null,
                dailyActivityPrefillCategory = prefillCategoryCode
            )
        }
    }

    fun openEditDailyActivityForm(activity: DailyActivityEntity) {
        _uiState.update {
            it.copy(
                showDailyActivityForm = true,
                editingDailyActivity = activity,
                dailyActivityPrefillCategory = activity.categoryCode
            )
        }
    }

    fun closeDailyActivityForm() {
        _uiState.update {
            it.copy(
                showDailyActivityForm = false,
                editingDailyActivity = null,
                dailyActivityPrefillCategory = null,
                dailyActivityPrefill = null
            )
        }
    }

    fun saveDailyActivity(activity: DailyActivityEntity, removedPhotoPaths: List<String> = emptyList()) {
        viewModelScope.launch {
            runCatching {
                repository.saveDailyActivity(activity)
                if (removedPhotoPaths.isNotEmpty()) {
                    repository.deleteDailyActivityPhotoFiles(removedPhotoPaths)
                }
            }.onSuccess {
                _uiState.update {
                    it.copy(
                        showDailyActivityForm = false,
                        editingDailyActivity = null,
                        dailyActivityPrefillCategory = null,
                        snackbarMessage = if (activity.id == 0L) {
                            "Daily Activity disimpan: ${activity.title}"
                        } else {
                            "Daily Activity diperbarui: ${activity.title}"
                        }
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(snackbarMessage = "Gagal menyimpan Daily Activity: ${err.message ?: "error"}")
                }
            }
        }
    }

    fun saveAndQuickShareDailyActivity(
        activity: DailyActivityEntity,
        removedPhotoPaths: List<String> = emptyList()
    ) {
        viewModelScope.launch {
            runCatching {
                repository.saveDailyActivity(activity)
                if (removedPhotoPaths.isNotEmpty()) {
                    repository.deleteDailyActivityPhotoFiles(removedPhotoPaths)
                }
            }.onSuccess {
                _uiState.update {
                    it.copy(
                        showDailyActivityForm = false,
                        editingDailyActivity = null,
                        dailyActivityPrefillCategory = null
                    )
                }
                quickAutoShareDailyActivity(
                    activities = listOf(activity),
                    scopeLabel = DailyActivityAnalytics.formatDateIndo(activity.activityDate)
                )
            }.onFailure { err ->
                _uiState.update {
                    it.copy(snackbarMessage = "Gagal menyimpan Daily Activity: ${err.message ?: "error"}")
                }
            }
        }
    }

    fun deleteDailyActivity(activity: DailyActivityEntity) {
        viewModelScope.launch {
            val photos = DailyActivityAnalytics.parsePhotoPaths(activity.photoPathsJson)
            runCatching {
                repository.deleteDailyActivity(activity.id, photos)
            }.onSuccess {
                _uiState.update { it.copy(snackbarMessage = "Aktivitas \"${activity.title}\" dihapus") }
            }
        }
    }

    fun addCustomDailyActivityCategory(
        label: String,
        tone: DailyActivityTone,
        onCreated: (String) -> Unit = {}
    ) {
        val clean = label.trim()
        if (clean.isEmpty()) return
        val code = DailyActivityAnalytics.buildCustomCategoryCode(clean)
        viewModelScope.launch {
            runCatching {
                repository.saveDailyActivityCategory(
                    DailyActivityCategoryEntity(
                        code = code,
                        label = clean,
                        colorTone = tone.code
                    )
                )
            }.onSuccess {
                onCreated(code)
                _uiState.update { it.copy(snackbarMessage = "Kategori baru ditambahkan: $clean") }
            }
        }
    }

    fun deleteCustomDailyActivityCategory(code: String) {
        if (code.isBlank()) return
        viewModelScope.launch {
            runCatching {
                repository.deleteDailyActivityCategory(code)
            }.onSuccess {
                _uiState.update { it.copy(snackbarMessage = "Kategori kustom dihapus") }
            }
        }
    }

    fun createDailyActivityCameraTarget(): Pair<File, Uri> = repository.createDailyActivityCameraTarget()

    fun importDailyActivityGalleryPhotos(uris: List<Uri>, onDone: (List<String>) -> Unit) {
        viewModelScope.launch {
            val saved = mutableListOf<String>()
            var failCount = 0
            for (uri in uris) {
                runCatching {
                    repository.importCompressedDailyActivityPhoto(uri)
                }.onSuccess { path ->
                    saved.add(path)
                }.onFailure {
                    failCount++
                }
            }
            onDone(saved)
            if (failCount > 0) {
                _uiState.update { it.copy(snackbarMessage = "$failCount foto gagal diimpor") }
            }
        }
    }

    fun finalizeDailyActivityCameraPhoto(rawFile: File, onDone: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                repository.compressDailyActivityCameraPhoto(rawFile)
            }.onSuccess { path ->
                onDone(path)
            }.onFailure { err ->
                onDone("")
                _uiState.update {
                    it.copy(snackbarMessage = "Gagal memproses foto kamera: ${err.message ?: "error"}")
                }
            }
        }
    }

    fun openDailyActivityShare(
        activities: List<DailyActivityEntity>,
        scopeLabel: String,
        singleActivityId: Long? = null
    ) {
        if (activities.isEmpty()) {
            _uiState.update { it.copy(snackbarMessage = "Belum ada aktivitas untuk dibagikan ke atasan") }
            return
        }
        _uiState.update {
            it.copy(
                showDailyActivityShare = true,
                dailyActivityShareList = activities,
                dailyActivityShareScopeLabel = scopeLabel,
                dailyActivityShareSingleId = singleActivityId
            )
        }
    }

    fun quickAutoShareDailyActivity(
        activities: List<DailyActivityEntity>,
        scopeLabel: String
    ) {
        if (activities.isEmpty()) {
            _uiState.update { it.copy(snackbarMessage = "Belum ada aktivitas untuk dibagikan") }
            return
        }
        val single = activities.singleOrNull()
        val config = DailyActivityShareConfig(
            format = DailyActivityShareFormat.AUTO_GRID_WA,
            reportTitle = if (single != null) {
                "Daily Activity: ${single.categoryLabel}"
            } else {
                "Daily Activity Supervisor"
            },
            dateScopeLabel = scopeLabel,
            includePhotos = true,
            includeGpsMapsLink = true,
            compactFormat = true,
            singleActivityId = single?.id
        )
        shareDailyActivityReport(config, activities)
    }

    fun openTodayDailyActivityShare() {
        val all = _uiState.value.dailyActivities
        if (all.isEmpty()) {
            _uiState.update { it.copy(snackbarMessage = "Catat minimal 1 Daily Activity terlebih dahulu") }
            return
        }
        val today = DailyActivityAnalytics.todayIso()
        val todayList = all.filter { it.activityDate == today }
        if (todayList.isNotEmpty()) {
            quickAutoShareDailyActivity(
                activities = todayList,
                scopeLabel = "Hari Ini · ${DailyActivityAnalytics.formatDateIndo(today)}"
            )
        } else {
            val latestDate = all.first().activityDate
            val latestList = all.filter { it.activityDate == latestDate }
            quickAutoShareDailyActivity(
                activities = latestList,
                scopeLabel = DailyActivityAnalytics.formatDateIndo(latestDate)
            )
        }
    }

    fun closeDailyActivityShare() {
        _uiState.update {
            it.copy(
                showDailyActivityShare = false,
                dailyActivityShareSingleId = null
            )
        }
    }

    fun shareDailyActivityReport(
        config: DailyActivityShareConfig,
        activities: List<DailyActivityEntity>
    ) {
        if (activities.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSharingDailyActivity = true) }
            runCatching {
                val stamp = java.text.SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(java.util.Date())
                when (config.format) {
                    DailyActivityShareFormat.AUTO_GRID_WA -> {
                        val text = withContext(Dispatchers.Default) {
                            DailyActivityAutoGridRenderer.buildAutomaticShareText(activities, config)
                        }
                        val outFile = File(repository.getExportsDir(), "daily_grid_gps_$stamp.png")
                        withContext(Dispatchers.IO) {
                            DailyActivityAutoGridRenderer.renderAutoPhotoGridPng(outFile, activities, config)
                        }
                        repository.shareAutoGridToWhatsApp(
                            gridPngFile = outFile,
                            captionText = text,
                            subject = config.reportTitle.ifBlank { "Daily Activity Supervisor" }
                        )
                    }

                    DailyActivityShareFormat.WHATSAPP_TEXT_PHOTOS -> {
                        val text = withContext(Dispatchers.Default) {
                            DailyActivityShareRenderers.buildWhatsAppText(activities, config)
                        }
                        val photos = if (config.includePhotos) {
                            DailyActivityShareRenderers.collectExistingPhotoPaths(activities)
                        } else {
                            emptyList()
                        }
                        repository.shareTextWithMultipleImages(
                            subject = config.reportTitle.ifBlank { "Laporan Daily Activity Supervisor" },
                            text = text,
                            photoPaths = photos
                        )
                    }

                    DailyActivityShareFormat.PDF_DOCUMENT -> {
                        val outFile = File(repository.getExportsDir(), "daily_activity_spv_$stamp.pdf")
                        withContext(Dispatchers.IO) {
                            DailyActivityShareRenderers.renderPdfReport(outFile, activities, config)
                        }
                        repository.shareExportedFile(
                            file = outFile,
                            mimeType = "application/pdf",
                            subject = config.reportTitle.ifBlank { "Laporan Daily Activity Supervisor" }
                        )
                    }

                    DailyActivityShareFormat.PNG_CARD -> {
                        val outFile = File(repository.getExportsDir(), "daily_activity_spv_$stamp.png")
                        withContext(Dispatchers.IO) {
                            DailyActivityShareRenderers.renderPngReportCard(outFile, activities, config)
                        }
                        repository.shareExportedFile(
                            file = outFile,
                            mimeType = "image/png",
                            subject = config.reportTitle.ifBlank { "Laporan Daily Activity Supervisor" }
                        )
                    }
                }
            }.onSuccess {
                _uiState.update {
                    it.copy(
                        isSharingDailyActivity = false,
                        showDailyActivityShare = false,
                        snackbarMessage = if (config.format == DailyActivityShareFormat.AUTO_GRID_WA) {
                            "Foto Grid GPS + teks otomatis siap dikirim ke WA (teks juga disalin)"
                        } else {
                            it.snackbarMessage
                        }
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isSharingDailyActivity = false,
                        snackbarMessage = "Gagal menyiapkan laporan Daily Activity: ${err.message ?: "error"}"
                    )
                }
            }
        }
    }

    // ===================== PRODUCT MASTER IMPORT & CRUD =====================

    fun importProductMasterUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isImporting = true) }
            var totalRows = 0
            var successFiles = 0
            val errors = mutableListOf<String>()
            for (uri in uris) {
                runCatching {
                    repository.importProductMasterUri(uri)
                }.onSuccess { summary ->
                    totalRows += summary.rowCount
                    successFiles++
                }.onFailure { err ->
                    errors.add(err.localizedMessage ?: "File produk gagal dibaca")
                }
            }
            val msg = when {
                successFiles > 0 && errors.isEmpty() ->
                    "Berhasil impor $totalRows produk dari $successFiles file"
                successFiles > 0 ->
                    "Impor $totalRows produk selesai (${errors.size} file gagal)"
                else ->
                    "Gagal impor produk: ${errors.firstOrNull() ?: "format tidak didukung"}"
            }
            _uiState.update { it.copy(isImporting = false, snackbarMessage = msg) }
        }
    }

    fun saveProductMaster(product: ProductMasterEntity) {
        viewModelScope.launch {
            runCatching {
                repository.saveProductMaster(product)
            }.onSuccess {
                _uiState.update { it.copy(snackbarMessage = "Produk ${product.productName} tersimpan") }
            }.onFailure { err ->
                _uiState.update { it.copy(snackbarMessage = "Gagal menyimpan produk: ${err.message ?: "error"}") }
            }
        }
    }

    fun deleteProductMaster(pcode: String) {
        viewModelScope.launch {
            repository.deleteProductMaster(pcode)
            _uiState.update { it.copy(snackbarMessage = "Produk dihapus dari master") }
        }
    }

    fun clearProductMaster() {
        viewModelScope.launch {
            repository.clearProductMaster()
            _uiState.update { it.copy(snackbarMessage = "Seluruh master produk dibersihkan") }
        }
    }

    // ===================== KARTU STOK OUTLET & EXPORT FOTO WA =====================

    fun openCreateStockCard(prefill: StockCardPrefill? = null) {
        _uiState.update {
            it.copy(
                showStockCardForm = true,
                editingStockCard = null,
                stockCardPrefill = prefill
            )
        }
    }

    fun openEditStockCard(card: StockCardEntity) {
        _uiState.update {
            it.copy(
                showStockCardForm = true,
                editingStockCard = card,
                stockCardPrefill = null
            )
        }
    }

    fun dismissStockCardForm() {
        _uiState.update {
            it.copy(
                showStockCardForm = false,
                editingStockCard = null,
                stockCardPrefill = null
            )
        }
    }

    fun resolveSalesmanDivisionCoverage(
        salesmanName: String,
        outletKey: String,
        outletName: String
    ): SalesmanDivisionCoverage {
        return StockCardEngine.resolveSalesmanDivisionCoverage(
            salesmanName = salesmanName,
            outletKey = outletKey,
            outletName = outletName,
            transactions = cachedTransactions,
            masterOutlets = cachedMasterOutlets,
            productMaster = _uiState.value.productMasterList
        )
    }

    fun computeSuggestedStockItems(
        outletKey: String,
        outletName: String,
        salesmanName: String = ""
    ): List<StockCardItem> {
        val coverage = if (salesmanName.isNotBlank()) {
            resolveSalesmanDivisionCoverage(salesmanName, outletKey, outletName)
        } else {
            SalesmanDivisionCoverage()
        }
        return StockCardEngine.buildSuggestedItemsFromRollup(
            outletKey = outletKey,
            outletName = outletName,
            skuRecencyRollup = cachedTopRecentSkus,
            transactions = cachedTransactions,
            productMaster = _uiState.value.productMasterList,
            coverage = coverage
        )
    }

    fun enrichManualStockItem(
        outletKey: String,
        outletName: String,
        pcode: String,
        productName: String,
        divisi: String,
        unit: String
    ): StockCardItem {
        return StockCardEngine.enrichManualItem(
            outletKey = outletKey,
            outletName = outletName,
            pcode = pcode,
            productName = productName,
            divisi = divisi,
            unit = unit,
            transactions = cachedTransactions,
            productMaster = _uiState.value.productMasterList
        )
    }

    fun saveStockCard(card: StockCardEntity, exportToWaAfterSave: Boolean = false) {
        viewModelScope.launch {
            runCatching {
                val savedId = repository.saveStockCard(card)
                val persisted = if (card.id == 0L) card.copy(id = savedId) else card
                persisted
            }.onSuccess { persisted ->
                _uiState.update {
                    it.copy(
                        showStockCardForm = false,
                        editingStockCard = null,
                        stockCardPrefill = null,
                        snackbarMessage = if (!exportToWaAfterSave) {
                            "Kartu Stok ${persisted.outletName} tersimpan"
                        } else null
                    )
                }
                if (exportToWaAfterSave) {
                    exportStockCardToWhatsApp(persisted)
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(snackbarMessage = "Gagal menyimpan Kartu Stok: ${err.message ?: "error"}")
                }
            }
        }
    }

    fun deleteStockCard(card: StockCardEntity) {
        viewModelScope.launch {
            val photoPaths = StockCardEngine.resolvePhotoMeta(card).map { it.path }
            repository.deleteStockCard(card.id, photoPaths)
            _uiState.update { it.copy(snackbarMessage = "Kartu Stok ${card.outletName} dihapus") }
        }
    }

    fun createStockCardCameraTarget(): Pair<File, Uri> = repository.createStockCardCameraTarget()

    fun finalizeStockCardCameraPhoto(rawFile: File, onDone: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                repository.compressStockCardCameraPhoto(rawFile)
            }.onSuccess { path ->
                onDone(path)
            }.onFailure { err ->
                onDone("")
                _uiState.update {
                    it.copy(snackbarMessage = "Gagal memproses foto kamera: ${err.message ?: "error"}")
                }
            }
        }
    }

    fun importStockCardGalleryPhotos(uris: List<Uri>, onDone: (List<String>) -> Unit) {
        viewModelScope.launch {
            val saved = mutableListOf<String>()
            var failed = 0
            for (uri in uris) {
                runCatching {
                    repository.importCompressedStockCardPhoto(uri)
                }.onSuccess { path ->
                    saved.add(path)
                }.onFailure {
                    failed++
                }
            }
            onDone(saved)
            if (failed > 0) {
                _uiState.update { it.copy(snackbarMessage = "$failed foto gagal diimpor") }
            }
        }
    }

    fun exportStockCardToWhatsApp(card: StockCardEntity) {
        viewModelScope.launch {
            _uiState.update { it.copy(isExportingStockCard = true) }
            runCatching {
                val skuCount = withContext(Dispatchers.Default) {
                    StockCardEngine.parseItems(card.itemsJson).size
                }
                val caption = withContext(Dispatchers.Default) {
                    StockCardShareRenderer.buildWhatsAppCaption(card)
                }
                val pngPages = withContext(Dispatchers.IO) {
                    StockCardShareRenderer.generateStockCardPngPages(repository.getExportsDir(), card)
                }
                repository.shareAutoGridPagesToWhatsApp(
                    pngFiles = pngPages,
                    captionText = caption,
                    subject = "Kartu Stok · ${card.outletName}",
                    chooserTitle = "Kirim Kartu Stok ke WhatsApp"
                )
                skuCount to pngPages.size
            }.onSuccess { (skuCount, pageCount) ->
                val msg = if (pageCount > 1) {
                    "Kartu Stok ($skuCount SKU) dipecah $pageCount halaman HD siap kirim ke WA (teks disalin)"
                } else {
                    "Foto Tabel Kartu Stok ($skuCount SKU) siap dikirim ke WA (teks juga disalin)"
                }
                _uiState.update {
                    it.copy(
                        isExportingStockCard = false,
                        snackbarMessage = msg
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isExportingStockCard = false,
                        snackbarMessage = "Gagal export Kartu Stok: ${err.message ?: "error"}"
                    )
                }
            }
        }
    }

    fun shareActivePage(
        format: ActivePageExportFormat,
        settingsState: SettingsHubUiState
    ) {
        val snapshot = _uiState.value
        if (snapshot.isSharingReport) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSharingReport = true) }
            runCatching {
                val completeComputed = withContext(Dispatchers.Default) {
                    if (cachedTransactions.isEmpty() && cachedMasterOutlets.isEmpty()) {
                        snapshot.computed
                    } else {
                        computeCompleteComputedData(
                            state = snapshot,
                            datasetVersion = cachedDatasetSnapshot.datasetVersion,
                            txs = cachedTransactions,
                            outlets = cachedMasterOutlets,
                            knownMonths = cachedDatasetSnapshot.allKnownMonths
                        )
                    }
                }
                if (snapshot.activeTab == AppTab.OUTLET && format == ActivePageExportFormat.IMAGE_PNG) {
                    val filteredOutlets = withContext(Dispatchers.Default) {
                        ActivePageExportEngine.resolveFilteredOutletRows(snapshot, completeComputed)
                    }
                    if (filteredOutlets.isEmpty()) {
                        _uiState.update {
                            it.copy(
                                isSharingReport = false,
                                snackbarMessage = "Tidak ada data outlet untuk diekspor menjadi Kartu Misi"
                            )
                        }
                        return@launch
                    }
                    val missionTitle = buildOutletMissionExportTitle(snapshot, onlyPendingMission = false)
                    val filterSummary = buildScopeFilterSummary(snapshot, FilterScope.OUTLET)
                    val posterResult = withContext(Dispatchers.IO) {
                        OutletMissionPosterRenderer.renderPages(
                            outputDir = repository.getExportsDir(),
                            title = missionTitle,
                            filterSummary = filterSummary,
                            rows = filteredOutlets,
                            followUps = snapshot.outletFollowUps
                        )
                    }
                    repository.shareExportedFiles(
                        files = posterResult.files,
                        mimeType = format.mimeType,
                        subject = missionTitle,
                        chooserTitle = "Bagikan $missionTitle (${format.label})"
                    )
                    val pageWord = if (posterResult.pageCount > 1) "${posterResult.pageCount} gambar HD" else "1 gambar HD"
                    _uiState.update {
                        it.copy(
                            isSharingReport = false,
                            snackbarMessage = "$missionTitle siap dibagikan ($pageWord · ${posterResult.outletCount} toko)"
                        )
                    }
                    return@launch
                }

                val doc = withContext(Dispatchers.Default) {
                    ActivePageExportEngine.buildDocument(
                        uiState = snapshot,
                        settingsState = settingsState,
                        computed = completeComputed
                    )
                }
                val output = withContext(Dispatchers.IO) {
                    ActivePageExportEngine.renderToFiles(
                        outputDir = repository.getExportsDir(),
                        doc = doc,
                        format = format
                    )
                }
                repository.shareExportedFiles(
                    files = output.files,
                    mimeType = format.mimeType,
                    subject = doc.title,
                    chooserTitle = "Bagikan ${doc.title} (${format.label})"
                )
                doc.title to output
            }.onSuccess { (title, output) ->
                val message = if (format == ActivePageExportFormat.IMAGE_PNG) {
                    val pageSummary = if (output.pageCount > 1) {
                        "${output.pageCount} gambar HD"
                    } else {
                        "1 gambar HD"
                    }
                    "$title siap dibagikan ($pageSummary · ${output.rowCount} baris · ${output.columnCount} kolom)"
                } else {
                    "$title siap dibagikan (${format.label})"
                }
                _uiState.update {
                    it.copy(
                        isSharingReport = false,
                        snackbarMessage = message
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isSharingReport = false,
                        snackbarMessage = "Gagal menyiapkan ${format.label}: ${err.message ?: "error"}"
                    )
                }
            }
        }
    }

    private data class BaseCacheKey(
        val datasetVersion: Long,
        val filterState: FilterState
    )

    private data class OverviewCacheKey(
        val datasetVersion: Long,
        val filterState: FilterState,
        val localFilter: LocalFilterState,
        val pvmDim: PvmDim,
        val trendMode: TrendMode,
        val trendMetric: TrendMetric
    )

    private data class OutletCacheKey(
        val datasetVersion: Long,
        val filterState: FilterState,
        val localFilter: LocalFilterState,
        val workingDaysHk: Int,
        val commercialRulesVersion: Long,
        val productMasterCount: Int
    )

    private data class SalesmanCacheKey(
        val datasetVersion: Long,
        val filterState: FilterState,
        val localFilter: LocalFilterState,
        val workingDaysHk: Int,
        val commercialRulesVersion: Long,
        val productMasterCount: Int
    )

    private data class ProductCacheKey(
        val datasetVersion: Long,
        val filterState: FilterState,
        val localFilter: LocalFilterState,
        val commercialRulesVersion: Long,
        val productMasterCount: Int
    )
}
