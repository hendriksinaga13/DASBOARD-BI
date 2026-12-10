package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.M245Database
import com.example.data.local.OutletMasterEntity
import com.example.data.local.TransactionEntity
import com.example.data.parser.ParseError
import com.example.data.repository.M245Repository
import com.example.domain.AppTab
import com.example.domain.DashboardComputedData
import com.example.domain.DashboardUiState
import com.example.domain.DimensionPickerRequest
import com.example.domain.ExecutiveFilterType
import com.example.domain.FilterDimension
import com.example.domain.FilterScope
import com.example.domain.FilterState
import com.example.domain.HomeSubTab
import com.example.domain.LocalFilterState
import com.example.domain.M245AnalyticsEngine
import com.example.domain.OutletTab
import com.example.domain.PvmDim
import com.example.domain.SalesmanChartType
import com.example.domain.TransTypeFilter
import com.example.domain.TrendMetric
import com.example.domain.TrendMode
import com.example.domain.settings.HkCalendarEngine
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToLong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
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
    private var computeJob: Job? = null

    init {
        viewModelScope.launch {
            combine(
                repository.filesFlow,
                repository.transactionsFlow,
                repository.masterOutletsFlow,
                repository.settingConfigsFlow
            ) { files, txs, outlets, configs ->
                Quad(files, txs, outlets, configs)
            }.collectLatest { (files, txs, outlets, configs) ->
                cachedTransactions = txs
                cachedMasterOutlets = outlets

                val hkConfig = HkCalendarEngine.fromEntities(configs)
                val latestDay = txs.asSequence()
                    .map { it.day.trim() }
                    .filter { it.length >= 10 }
                    .maxOrNull()
                val monthHkSummary = HkCalendarEngine.inferCurrentMonthHk(latestDay, hkConfig)
                val effectiveHk = max(1, monthHkSummary.workingDays)

                val allMonths = txs.asSequence()
                    .map { it.periode.trim() }
                    .filter { it.isNotEmpty() }
                    .distinct()
                    .sortedWith { a, b -> M245AnalyticsEngine.comparePeriods(a, b) }
                    .toList()

                _uiState.update { cur ->
                    val validActiveMonths = cur.filterState.activeMonths
                        .filter { allMonths.contains(it) }
                        .toSet()
                    val nextActiveMonths = when {
                        validActiveMonths.isNotEmpty() -> validActiveMonths
                        allMonths.isNotEmpty() -> allMonths.toSet()
                        else -> emptySet()
                    }
                    cur.copy(
                        files = files,
                        workingDaysHk = effectiveHk,
                        hkConfig = hkConfig,
                        currentMonthHkSummary = monthHkSummary,
                        filterState = cur.filterState.copy(activeMonths = nextActiveMonths)
                    )
                }
                recomputeDashboard()
            }
        }
    }

    private fun recomputeDashboard() {
        computeJob?.cancel()
        val snapshotState = _uiState.value
        val txs = cachedTransactions
        val outlets = cachedMasterOutlets

        computeJob = viewModelScope.launch {
            _uiState.update { it.copy(isComputing = true) }
            val computed: DashboardComputedData = withContext(Dispatchers.Default) {
                M245AnalyticsEngine.computeDashboard(
                    allRows = txs,
                    allMasterOutlets = outlets,
                    filterState = snapshotState.filterState,
                    localFilters = snapshotState.localFilters,
                    workingDaysHk = snapshotState.workingDaysHk,
                    pvmDim = snapshotState.pvmDim,
                    trendMode = snapshotState.trendMode,
                    trendMetric = snapshotState.trendMetric
                )
            }
            _uiState.update { it.copy(computed = computed, isComputing = false) }
        }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun setHomeSubTab(subTab: HomeSubTab) {
        _uiState.update { it.copy(homeSubTab = subTab) }
    }

    fun setExecutiveFilterType(type: ExecutiveFilterType) {
        _uiState.update { it.copy(executiveFilterType = type) }
    }

    fun toggleFilterBar() {
        _uiState.update { it.copy(isFilterExpanded = !it.isFilterExpanded) }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(filterState = it.filterState.copy(query = query)) }
        recomputeDashboard()
    }

    fun setDateRange(from: String, to: String) {
        _uiState.update {
            it.copy(filterState = it.filterState.copy(fromDate = from.trim(), toDate = to.trim()))
        }
        recomputeDashboard()
    }

    fun setTransType(type: TransTypeFilter) {
        _uiState.update { it.copy(filterState = it.filterState.copy(transType = type)) }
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

    fun resetFilters() {
        _uiState.update { cur ->
            cur.copy(
                filterState = FilterState(activeMonths = cur.computed.allMonths.toSet()),
                localFilters = emptyMap(),
                snackbarMessage = "Seluruh filter global & khusus berhasil di-reset"
            )
        }
        recomputeDashboard()
    }

    fun setShowMonthPicker(show: Boolean) {
        _uiState.update { it.copy(showMonthPicker = show) }
    }

    fun applyActiveMonths(months: Set<String>) {
        if (months.isEmpty()) {
            _uiState.update { it.copy(snackbarMessage = "Pilih minimal 1 bulan/periode") }
            return
        }
        _uiState.update { cur ->
            cur.copy(
                filterState = cur.filterState.copy(activeMonths = months),
                showMonthPicker = false
            )
        }
        recomputeDashboard()
    }

    fun setShowQuickActions(show: Boolean) {
        _uiState.update { it.copy(showQuickActions = show) }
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

    fun openEntityDetail(dim: FilterDimension, value: String) {
        viewModelScope.launch {
            val detail = withContext(Dispatchers.Default) {
                M245AnalyticsEngine.buildEntityDetail(cachedTransactions, dim, value)
            }
            _uiState.update { it.copy(entityDetail = detail) }
        }
    }

    fun openOutletDetail(outletNameOrNo: String) {
        viewModelScope.launch {
            val detail = withContext(Dispatchers.Default) {
                M245AnalyticsEngine.buildOutletEntityDetail(cachedTransactions, outletNameOrNo)
            }
            _uiState.update { it.copy(entityDetail = detail) }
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
                snackbarMessage = "Filter pencarian: $outletName"
            )
        }
        recomputeDashboard()
    }

    fun importFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isImporting = true) }
            val allErrors = ArrayList<ParseError>()
            var okCount = 0
            val messages = ArrayList<String>()

            for (uri in uris) {
                try {
                    val summary = repository.importDocumentUri(uri)
                    okCount++
                    allErrors.addAll(summary.errors)
                    messages.add("${summary.fileName} (${summary.fileType}: ${summary.rowCount} baris)")
                } catch (e: Exception) {
                    messages.add("Gagal: ${e.localizedMessage ?: "Format tidak dikenali"}")
                }
            }

            _uiState.update { cur ->
                cur.copy(
                    isImporting = false,
                    recentParseErrors = allErrors.take(100),
                    snackbarMessage = if (okCount > 0) {
                        "Berhasil memuat $okCount file · ${messages.firstOrNull().orEmpty()}"
                    } else {
                        messages.firstOrNull() ?: "Gagal memuat file"
                    }
                )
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
            _uiState.update { it.copy(snackbarMessage = "File $fileName dihapus dari database lokal") }
        }
    }

    fun resetDatabase() {
        viewModelScope.launch {
            repository.clearAll()
            _uiState.update {
                it.copy(
                    filterState = FilterState(),
                    recentParseErrors = emptyList(),
                    snackbarMessage = "Database lokal berhasil dibersihkan"
                )
            }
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

    fun exportOutletMonitoringCsv() {
        viewModelScope.launch {
            val state = _uiState.value
            val list = when (state.outletTab) {
                OutletTab.AKTIF -> state.computed.outletRowsAktif
                OutletTab.BELUM -> state.computed.outletRowsBelum
                OutletTab.SEMUA -> state.computed.outletRowsSemua
            }
            if (list.isEmpty()) {
                _uiState.update { it.copy(snackbarMessage = "Tidak ada data outlet di tab ini") }
                return@launch
            }
            val headers = listOf(
                "NoOutlet", "NamaOutlet", "Salesman", "Rayon", "Tipe", "Status",
                "Avg5W_Oms", "Avg13W_Oms", "AvgLM_Oms", "TGT_Bulanan_Oms", "Capai_Oms", "Gap_Oms",
                "Avg5W_Ctn", "Avg13W_Ctn", "AvgLM_Ctn", "TGT_Bulanan_Ctn", "Capai_Ctn", "Gap_Ctn"
            )
            val rows = list.map { o ->
                listOf(
                    o.outletNo, o.name, o.salesman, o.rayon, o.tipe,
                    if (o.isNotYet) "BELUM" else "AKTIF",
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

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
}
