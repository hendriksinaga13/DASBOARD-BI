package com.example.domain

import com.example.data.local.OutletFollowUpEntity
import com.example.data.local.OutletMasterEntity
import com.example.data.local.TransactionEntity
import com.example.domain.settings.ExecutiveDashboardSummary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

enum class SalesmanReportScope(val code: String, val label: String) {
    SINGLE("SINGLE", "Per Salesman"),
    TEAM("TEAM", "Rekap Tim");

    companion object {
        fun fromCode(code: String?): SalesmanReportScope =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: SINGLE
    }
}

enum class SalesmanReportSection(
    val code: String,
    val label: String,
    val shortLabel: String,
    val description: String
) {
    KPI_SUMMARY(
        code = "KPI",
        label = "Ringkasan KPI & Produktivitas",
        shortLabel = "KPI",
        description = "Omset, Karton, OA, Coverage, EC/HK, IPT, Retur & Faktur"
    ),
    TARGET_BENCHMARK(
        code = "TARGET",
        label = "Target, Insentif & Benchmark 5W/13W/LM",
        shortLabel = "Target & 5W",
        description = "Pencapaian target komersial, estimasi insentif & perbandingan 5W/13W/LM"
    ),
    TEAM_TABLE(
        code = "TEAM",
        label = "Tabel Performa Tim / Peringkat",
        shortLabel = "Tabel Tim",
        description = "Tabel rekap seluruh salesman atau peringkat kontribusi terhadap tim"
    ),
    ACTIVE_OUTLETS(
        code = "OUTLET_AKTIF",
        label = "Tabel Rincian Outlet Aktif",
        shortLabel = "Outlet Aktif",
        description = "Daftar toko bertransaksi lengkap dengan omset, karton, faktur & gap"
    ),
    NOT_YET_OUTLETS(
        code = "OUTLET_BELUM",
        label = "Tabel Rincian Outlet Belum Beli",
        shortLabel = "Belum Beli",
        description = "Daftar prioritas follow-up outlet belum transaksi & potensi target"
    ),
    PRODUCT_TABLE(
        code = "PRODUK",
        label = "Tabel Rincian Produk / SKU",
        shortLabel = "Rincian SKU",
        description = "Kontribusi per SKU (karton, omset, share % & jumlah outlet pembeli)"
    ),
    INVOICE_DETAIL(
        code = "FAKTUR",
        label = "Rincian Transaksi / Faktur",
        shortLabel = "Faktur",
        description = "Daftar faktur & retur terbaru beserta tanggal, toko, karton & nilai"
    )
}

enum class SalesmanReportPreset(
    val label: String,
    val sections: Set<SalesmanReportSection>
) {
    RINGKAS_WA(
        label = "Ringkas WA",
        sections = setOf(
            SalesmanReportSection.KPI_SUMMARY,
            SalesmanReportSection.TARGET_BENCHMARK,
            SalesmanReportSection.NOT_YET_OUTLETS
        )
    ),
    KEJAR_TARGET(
        label = "Kejar Target & Outlet",
        sections = setOf(
            SalesmanReportSection.KPI_SUMMARY,
            SalesmanReportSection.TARGET_BENCHMARK,
            SalesmanReportSection.TEAM_TABLE,
            SalesmanReportSection.ACTIVE_OUTLETS,
            SalesmanReportSection.NOT_YET_OUTLETS
        )
    ),
    LENGKAP(
        label = "Lengkap (Semua Tabel)",
        sections = SalesmanReportSection.entries.toSet()
    )
}

data class SalesmanReportConfig(
    val scope: SalesmanReportScope = SalesmanReportScope.SINGLE,
    val salesmanName: String = "",
    val rayonFilter: String = "",
    val title: String = "",
    val supervisorNote: String = "",
    val format: ShareReportFormat = ShareReportFormat.IMAGE_PNG,
    val useDailyTargetPoster: Boolean = true,
    val selectedSections: Set<SalesmanReportSection> = SalesmanReportPreset.LENGKAP.sections
)

data class SalesmanReportTargetSummary(
    val hasTarget: Boolean = false,
    val targetOmset: Double = 0.0,
    val actualOmset: Double = 0.0,
    val achievementPct: Double = 0.0,
    val gapOmset: Double = 0.0,
    val estimatedIncentiveRp: Double = 0.0,
    val avg5wOmset: Double = 0.0,
    val avg13wOmset: Double = 0.0,
    val avgLmOmset: Double = 0.0,
    val delta5wPct: Double? = null,
    val deltaLmPct: Double? = null,
    val rankInTeam: Int = 0,
    val totalTeamCount: Int = 0,
    val contributionPct: Double = 0.0,
    val dmpCount: Int = 0
)

data class SalesmanReportTeamRow(
    val rank: Int,
    val salesman: String,
    val omset: Double,
    val sharePct: Double,
    val qtyCarton: Double,
    val oa: Int,
    val efektifCall: Double,
    val invoices: Int,
    val avg5wOmset: Double,
    val avg13wOmset: Double,
    val avgLmOmset: Double,
    val targetPct: Double?
)

data class SalesmanReportOutletRow(
    val outletNo: String,
    val name: String,
    val salesman: String,
    val rayon: String,
    val tipe: String,
    val omset: Double,
    val target: Double,
    val gap: Double,
    val carton: Double,
    val invoices: Int,
    val lastOrderDate: String,
    val followUpStatus: String,
    val isPriority: Boolean,
    val note: String
)

data class SalesmanReportProductRow(
    val product: String,
    val subbrand: String,
    val divisi: String,
    val qtyCarton: Double,
    val omset: Double,
    val sharePct: Double,
    val oaCount: Int,
    val lineCount: Int
)

data class SalesmanReportInvoiceRow(
    val day: String,
    val invoice: String,
    val outlet: String,
    val salesman: String,
    val tt: String,
    val qtyCarton: Double,
    val total: Double,
    val skuLines: Int
)

data class SalesmanReportPayload(
    val scope: SalesmanReportScope,
    val targetSalesmanName: String,
    val displaySubject: String,
    val rayonLabel: String,
    val salesTeamLabel: String,
    val title: String,
    val generatedAtLabel: String,
    val periodFilterSummary: String,
    val hkSummary: String,
    val supervisorNote: String,
    val totalOmset: Double,
    val totalCarton: Double,
    val oaCount: Int,
    val masterOutletCount: Int,
    val coveragePct: Double,
    val notYetCount: Int,
    val efektifCall: Double,
    val avgIpt: Double,
    val retRatePct: Double,
    val grossReturnRp: Double,
    val invoiceCount: Int,
    val hkActiveDays: Int,
    val workingDaysHk: Int,
    val kpiItems: List<ShareKpiItem>,
    val targetSummary: SalesmanReportTargetSummary,
    val teamRows: List<SalesmanReportTeamRow>,
    val activeOutlets: List<SalesmanReportOutletRow>,
    val notYetOutlets: List<SalesmanReportOutletRow>,
    val productRows: List<SalesmanReportProductRow>,
    val invoiceRows: List<SalesmanReportInvoiceRow>
)

object SalesmanReportBuilder {

    fun defaultTitle(scope: SalesmanReportScope, salesmanName: String, uiState: DashboardUiState): String {
        val active = uiState.filterState.activeMonths.sorted()
        val periodTag = when {
            active.size == 1 -> M245Formatters.formatMonthLabel(active.first())
            active.size in 2..3 -> active.joinToString("-") { M245Formatters.formatMonthLabel(it) }
            active.size > 3 -> "${active.size} Periode"
            uiState.computed.allMonths.size == 1 -> M245Formatters.formatMonthLabel(uiState.computed.allMonths.first())
            else -> SimpleDateFormat("dd MMM yyyy", Locale("id", "ID")).format(Date())
        }
        return if (scope == SalesmanReportScope.SINGLE && salesmanName.isNotBlank()) {
            "Laporan Salesman · $salesmanName ($periodTag)"
        } else {
            "Laporan Rekap Tim Salesman · $periodTag"
        }
    }

    fun buildPayload(
        allTransactions: List<TransactionEntity>,
        allMasterOutlets: List<OutletMasterEntity>,
        uiState: DashboardUiState,
        executiveSummary: ExecutiveDashboardSummary,
        config: SalesmanReportConfig
    ): SalesmanReportPayload {
        val nowLabel = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")).format(Date())
        val computed = uiState.computed
        val localSalesmanFilter = uiState.localFilters[FilterScope.SALESMAN] ?: LocalFilterState()
        val filteredAllTx = UnifiedFilterEngine.filterTransactions(
            allRows = allTransactions,
            global = uiState.filterState,
            local = localSalesmanFilter,
            allMonths = computed.allMonths
        )
        val filteredAllMaster = UnifiedFilterEngine.filterMasterOutlets(
            outlets = allMasterOutlets,
            global = uiState.filterState,
            local = localSalesmanFilter
        )

        val resolvedSalesman = if (config.scope == SalesmanReportScope.SINGLE) {
            config.salesmanName.trim().ifBlank {
                computed.salesmanTable.firstOrNull()?.salesman.orEmpty()
            }
        } else {
            ""
        }
        val effectiveScope = if (config.scope == SalesmanReportScope.SINGLE && resolvedSalesman.isNotBlank()) {
            SalesmanReportScope.SINGLE
        } else {
            SalesmanReportScope.TEAM
        }

        val cleanRayonFilter = if (effectiveScope == SalesmanReportScope.SINGLE) config.rayonFilter.trim() else ""
        val scopedTx = if (effectiveScope == SalesmanReportScope.SINGLE) {
            filteredAllTx.filter {
                it.salesman.equals(resolvedSalesman, ignoreCase = true) &&
                    (cleanRayonFilter.isEmpty() || it.rayon.trim().equals(cleanRayonFilter, ignoreCase = true))
            }
        } else {
            filteredAllTx
        }
        val scopedMaster = if (effectiveScope == SalesmanReportScope.SINGLE) {
            filteredAllMaster.filter {
                it.salesman.equals(resolvedSalesman, ignoreCase = true) &&
                    (cleanRayonFilter.isEmpty() || it.rayon.trim().equals(cleanRayonFilter, ignoreCase = true))
            }
        } else {
            filteredAllMaster
        }

        val rayonLabel = if (cleanRayonFilter.isNotEmpty()) {
            cleanRayonFilter
        } else {
            scopedTx.asSequence().map { it.rayon.trim() }.filter { it.isNotEmpty() && it != "—" }
                .distinct().take(3).joinToString(", ").ifBlank {
                    scopedMaster.asSequence().map { it.rayon.trim() }.filter { it.isNotEmpty() && it != "—" }
                        .distinct().take(3).joinToString(", ").ifBlank { "Semua Rayon" }
                }
        }
        val salesTeamLabel = scopedTx.asSequence().map { it.salesTeam.trim() }.filter { it.isNotEmpty() && it != "—" }
            .distinct().take(2).joinToString(", ").ifBlank {
                scopedMaster.asSequence().map { it.salesTeam.trim() }.filter { it.isNotEmpty() && it != "—" }
                    .distinct().take(2).joinToString(", ").ifBlank { "Tim Sales M245" }
            }

        // Core KPIs from scoped transactions
        var totalOmset = 0.0
        var totalCarton = 0.0
        var grossF = 0.0
        var grossR = 0.0
        val activeOutletKeys = LinkedHashSet<String>()
        val invoiceSet = LinkedHashSet<String>()
        val activeDays = LinkedHashSet<String>()
        val ecPairs = LinkedHashSet<String>()

        val invoiceSkus = HashMap<String, HashSet<String>>()

        for (r in scopedTx) {
            // Neto omset & carton include returns (canonical standard).
            totalOmset += M245CanonicalMath.netOmset(r)
            val ctn = M245CanonicalMath.netCarton(r)
            if (ctn.isFinite()) totalCarton += ctn
            // Gross faktur vs gross return use the same basis as the dashboard KPI (amount).
            if (M245CanonicalMath.isReturn(r)) {
                grossR += abs(r.amount)
                continue
            }
            grossF += abs(r.amount)
            // Activity metrics (OA, faktur, HK, EC, IPT) only count faktur rows.
            val oKey = M245CanonicalMath.canonicalOutletKey(r)
            if (oKey.isNotBlank()) activeOutletKeys.add(oKey)
            if (M245CanonicalMath.isRealInvoice(r.invoice)) {
                val inv = r.invoice.trim()
                invoiceSet.add(inv)
                val sku = com.example.domain.settings.SharedRuleEngine.skuKeyFor(r)
                if (sku.isNotBlank()) invoiceSkus.getOrPut(inv) { HashSet() }.add(sku)
            }
            if (r.day.isNotBlank()) {
                activeDays.add(r.day)
                if (oKey.isNotBlank()) ecPairs.add("${r.day}|$oKey")
            }
        }

        val hkActive = max(1, activeDays.size)
        val invoiceCount = invoiceSet.size
        val oaCount = activeOutletKeys.size
        val masterCount = scopedMaster.size
        val coveragePct = if (masterCount > 0) (oaCount.toDouble() / masterCount.toDouble()) * 100.0 else 0.0
        val efektifCall = if (activeDays.isNotEmpty()) ecPairs.size.toDouble() / hkActive.toDouble() else 0.0
        // IPT = average number of distinct SKUs per faktur (not raw line count).
        val avgIpt = if (invoiceSkus.isNotEmpty()) invoiceSkus.values.sumOf { it.size }.toDouble() / invoiceSkus.size.toDouble() else 0.0
        val retRatePct = if (grossF > 0.0) (grossR / grossF) * 100.0 else 0.0

        // Team Table & Scorecard integration
        val scorecardBySalesman = executiveSummary.salesmanScorecards.associateBy {
            it.salesman.trim().lowercase(Locale.ROOT)
        }
        val sortedTeam = computed.salesmanTable.sortedByDescending { it.omset }
        val teamRows = sortedTeam.mapIndexed { idx, row ->
            val sc = scorecardBySalesman[row.salesman.trim().lowercase(Locale.ROOT)]
            SalesmanReportTeamRow(
                rank = idx + 1,
                salesman = row.salesman,
                omset = row.omset,
                sharePct = row.sharePct,
                qtyCarton = row.qtyCarton,
                oa = row.oa,
                efektifCall = row.efektifCall,
                invoices = row.invoices,
                avg5wOmset = row.avg5wOmset,
                avg13wOmset = row.avg13wOmset,
                avgLmOmset = row.avgLmOmset,
                targetPct = sc?.takeIf { it.hasOmsetTarget }?.omsetPct
            )
        }

        // Target & 5W/13W/LM summary
        val targetSummary = if (effectiveScope == SalesmanReportScope.SINGLE) {
            val sc = scorecardBySalesman[resolvedSalesman.lowercase(Locale.ROOT)]
            val teamEntry = teamRows.firstOrNull { it.salesman.equals(resolvedSalesman, ignoreCase = true) }
            val smPerf = sortedTeam.firstOrNull { it.salesman.equals(resolvedSalesman, ignoreCase = true) }
            val tgt = sc?.targetOmset ?: 0.0
            val act = if (sc != null && sc.actualOmset > 0.0) sc.actualOmset else totalOmset
            val pct = if (tgt > 0.0) (act / tgt) * 100.0 else 0.0
            SalesmanReportTargetSummary(
                hasTarget = tgt > 0.0,
                targetOmset = tgt,
                actualOmset = act,
                achievementPct = pct,
                gapOmset = act - tgt,
                estimatedIncentiveRp = sc?.estimatedIncentiveRp ?: 0.0,
                avg5wOmset = smPerf?.avg5wOmset ?: sc?.avg5wOmset ?: 0.0,
                avg13wOmset = smPerf?.avg13wOmset ?: sc?.avg13wOmset ?: 0.0,
                avgLmOmset = smPerf?.avgLmOmset ?: sc?.avgLmOmset ?: 0.0,
                delta5wPct = smPerf?.delta5wPct,
                deltaLmPct = smPerf?.deltaLmPct,
                rankInTeam = teamEntry?.rank ?: 0,
                totalTeamCount = teamRows.size,
                contributionPct = teamEntry?.sharePct ?: 0.0,
                dmpCount = sc?.dmpCount ?: masterCount
            )
        } else {
            val bench = computed.salesmanBenchmark
            val tgt = executiveSummary.totalTargetOmset
            val act = if (executiveSummary.totalActualOmset > 0.0) executiveSummary.totalActualOmset else totalOmset
            val pct = if (tgt > 0.0) (act / tgt) * 100.0 else 0.0
            SalesmanReportTargetSummary(
                hasTarget = tgt > 0.0,
                targetOmset = tgt,
                actualOmset = act,
                achievementPct = pct,
                gapOmset = act - tgt,
                estimatedIncentiveRp = executiveSummary.totalEstimatedIncentiveRp,
                avg5wOmset = bench.avg5wOmset ?: 0.0,
                avg13wOmset = bench.avg13wOmset ?: 0.0,
                avgLmOmset = bench.avgLmWeeklyOmset ?: 0.0,
                delta5wPct = bench.delta5wPct,
                deltaLmPct = bench.deltaLmPct,
                rankInTeam = 0,
                totalTeamCount = teamRows.size,
                contributionPct = 100.0,
                dmpCount = masterCount
            )
        }

        // Active & Not-Yet Outlets (enriched with follow-up DB notes & priority)
        val followUps: Map<String, OutletFollowUpEntity> = uiState.outletFollowUps
        val scopedOutletAll = if (effectiveScope == SalesmanReportScope.SINGLE) {
            computed.outletRowsSemua.filter {
                it.salesman.equals(resolvedSalesman, ignoreCase = true) &&
                    (cleanRayonFilter.isEmpty() || it.rayon.trim().equals(cleanRayonFilter, ignoreCase = true))
            }
        } else {
            computed.outletRowsSemua
        }

        val activeOutlets = scopedOutletAll
            .filter { !it.isNotYet }
            .sortedByDescending { it.capaiOms }
            .map { o ->
                val fu = followUps[o.key]
                SalesmanReportOutletRow(
                    outletNo = o.outletNo,
                    name = o.name,
                    salesman = o.salesman,
                    rayon = o.rayon,
                    tipe = o.tipe,
                    omset = o.capaiOms,
                    target = o.tgtOms,
                    gap = o.gapOms,
                    carton = o.capaiCtn,
                    invoices = o.invoiceCount,
                    lastOrderDate = o.lastOrderDate,
                    followUpStatus = fu?.let { OutletFollowUpStatus.fromCode(it.status).label } ?: "",
                    isPriority = fu?.isPriority == true,
                    note = fu?.note.orEmpty()
                )
            }

        val notYetOutlets = scopedOutletAll
            .filter { it.isNotYet }
            .sortedWith(
                compareByDescending<OutletMonitoringRow> { followUps[it.key]?.isPriority == true }
                    .thenByDescending { it.tgtOms }
                    .thenBy { it.name.lowercase(Locale.ROOT) }
            )
            .map { o ->
                val fu = followUps[o.key]
                SalesmanReportOutletRow(
                    outletNo = o.outletNo,
                    name = o.name,
                    salesman = o.salesman,
                    rayon = o.rayon,
                    tipe = o.tipe,
                    omset = 0.0,
                    target = o.tgtOms,
                    gap = o.gapOms,
                    carton = 0.0,
                    invoices = 0,
                    lastOrderDate = o.lastOrderDate,
                    followUpStatus = fu?.let { OutletFollowUpStatus.fromCode(it.status).label } ?: "Belum Beli",
                    isPriority = fu?.isPriority == true,
                    note = fu?.note.orEmpty()
                )
            }

        // Product / SKU breakdown from scopedTx
        val productAgg = LinkedHashMap<String, MutableProductAcc>()
        for (r in scopedTx) {
            val key = r.product.trim().ifBlank { r.pcode.ifBlank { "(Tanpa SKU)" } }
            val acc = productAgg.getOrPut(key) {
                MutableProductAcc(
                    product = key,
                    subbrand = r.subbrand.ifBlank { "—" },
                    divisi = r.divisi.ifBlank { "—" }
                )
            }
            acc.carton += r.netCarton
            acc.omset += r.total
            acc.lines++
            val oKey = r.outletKey.ifBlank { r.outletNo.ifBlank { r.outlet } }
            if (oKey.isNotBlank()) acc.outlets.add(oKey)
        }
        val denomOmset = if (abs(totalOmset) > 0.0001) totalOmset else 1.0
        val productRows = productAgg.values
            .sortedByDescending { it.omset }
            .map { acc ->
                SalesmanReportProductRow(
                    product = acc.product,
                    subbrand = acc.subbrand,
                    divisi = acc.divisi,
                    qtyCarton = acc.carton,
                    omset = acc.omset,
                    sharePct = (acc.omset / denomOmset) * 100.0,
                    oaCount = acc.outlets.size,
                    lineCount = acc.lines
                )
            }

        // Invoice / Transaction detail (grouped by invoice + day + outlet)
        val invAgg = LinkedHashMap<String, MutableInvoiceAcc>()
        for (r in scopedTx) {
            val invKey = "${r.day}|${r.invoice}|${r.outletKey}|${r.tt}"
            val acc = invAgg.getOrPut(invKey) {
                MutableInvoiceAcc(
                    day = r.day,
                    invoice = r.invoice.ifBlank { "-" },
                    outlet = r.outlet.ifBlank { r.outletNo },
                    salesman = r.salesman,
                    tt = r.tt
                )
            }
            acc.carton += r.netCarton
            acc.total += r.total
            acc.lines++
        }
        val invoiceRows = invAgg.values
            .sortedWith(compareByDescending<MutableInvoiceAcc> { it.day }.thenByDescending { it.total })
            .map { acc ->
                SalesmanReportInvoiceRow(
                    day = acc.day,
                    invoice = acc.invoice,
                    outlet = acc.outlet,
                    salesman = acc.salesman,
                    tt = acc.tt,
                    qtyCarton = acc.carton,
                    total = acc.total,
                    skuLines = acc.lines
                )
            }

        val notYetFinalCount = notYetOutlets.size
        val kpiItems = listOf(
            ShareKpiItem(
                label = "Total Omset",
                value = M245Formatters.compactRp(totalOmset),
                sub = M245Formatters.fullRp(totalOmset)
            ),
            ShareKpiItem(
                label = "Total Karton",
                value = M245Formatters.fmtKtn(totalCarton),
                sub = "${M245Formatters.fmtInt(invoiceCount)} Faktur"
            ),
            ShareKpiItem(
                label = "Outlet Aktif (OA)",
                value = M245Formatters.fmtInt(oaCount),
                sub = if (masterCount > 0) {
                    "Cov ${M245Formatters.pct(coveragePct)} ($notYetFinalCount blm beli)"
                } else {
                    "$notYetFinalCount blm beli"
                }
            ),
            ShareKpiItem(
                label = "Efektif Call (EC)",
                value = M245Formatters.fmtDec1(efektifCall),
                sub = "IPT ${M245Formatters.fmtDec1(avgIpt)} · $hkActive HK"
            ),
            ShareKpiItem(
                label = "Retur Rate",
                value = M245Formatters.pct(retRatePct),
                sub = "Retur ${M245Formatters.compactRp(grossR)}"
            ),
            ShareKpiItem(
                label = if (targetSummary.hasTarget) "Capai Target" else "Kontribusi Tim",
                value = if (targetSummary.hasTarget) {
                    M245Formatters.pct(targetSummary.achievementPct)
                } else {
                    M245Formatters.pct(targetSummary.contributionPct)
                },
                sub = if (targetSummary.hasTarget) {
                    "Tgt ${M245Formatters.compactRp(targetSummary.targetOmset)}"
                } else if (targetSummary.rankInTeam > 0) {
                    "Peringkat #${targetSummary.rankInTeam} dari ${targetSummary.totalTeamCount}"
                } else {
                    "${teamRows.size} Salesman aktif"
                }
            )
        )

        val displaySubject = if (effectiveScope == SalesmanReportScope.SINGLE) {
            resolvedSalesman
        } else {
            "Semua Tim (${teamRows.size} Salesman)"
        }

        val resolvedTitle = config.title.trim().ifBlank {
            defaultTitle(effectiveScope, resolvedSalesman, uiState)
        }

        return SalesmanReportPayload(
            scope = effectiveScope,
            targetSalesmanName = if (effectiveScope == SalesmanReportScope.SINGLE) resolvedSalesman else "Semua Tim",
            displaySubject = displaySubject,
            rayonLabel = rayonLabel,
            salesTeamLabel = salesTeamLabel,
            title = resolvedTitle,
            generatedAtLabel = nowLabel,
            periodFilterSummary = ShareReportBuilder.buildFilterSummary(uiState),
            hkSummary = "HK $hkActive/${uiState.workingDaysHk} (${uiState.hkConfig.pattern.shortLabel})",
            supervisorNote = config.supervisorNote.trim(),
            totalOmset = totalOmset,
            totalCarton = totalCarton,
            oaCount = oaCount,
            masterOutletCount = masterCount,
            coveragePct = coveragePct,
            notYetCount = notYetFinalCount,
            efektifCall = efektifCall,
            avgIpt = avgIpt,
            retRatePct = retRatePct,
            grossReturnRp = grossR,
            invoiceCount = invoiceCount,
            hkActiveDays = hkActive,
            workingDaysHk = uiState.workingDaysHk,
            kpiItems = kpiItems,
            targetSummary = targetSummary,
            teamRows = teamRows,
            activeOutlets = activeOutlets,
            notYetOutlets = notYetOutlets,
            productRows = productRows,
            invoiceRows = invoiceRows
        )
    }

    fun buildWhatsAppText(
        payload: SalesmanReportPayload,
        config: SalesmanReportConfig
    ): String {
        val sb = StringBuilder()
        sb.append("*").append(payload.title).append("*\n")
        sb.append("Salesman: *").append(payload.displaySubject).append("* · ").append(payload.rayonLabel).append("\n")
        sb.append("_").append(payload.generatedAtLabel).append(" · ").append(payload.hkSummary).append("_\n")
        sb.append("Filter: ").append(payload.periodFilterSummary).append("\n")

        if (SalesmanReportSection.KPI_SUMMARY in config.selectedSections) {
            sb.append("\n*1. RINGKASAN KPI & PRODUKTIVITAS*\n")
            payload.kpiItems.forEach { k ->
                sb.append("• ").append(k.label).append(": *").append(k.value).append("*")
                if (k.sub.isNotBlank() && k.label != "Total Omset") {
                    sb.append(" (").append(k.sub).append(")")
                }
                sb.append("\n")
            }
        }

        if (SalesmanReportSection.TARGET_BENCHMARK in config.selectedSections) {
            val t = payload.targetSummary
            sb.append("\n*2. TARGET, INSENTIF & BENCHMARK 5W/13W/LM*\n")
            if (t.hasTarget) {
                val gapSign = if (t.gapOmset >= 0) "+" else ""
                sb.append("• Target Omset: ").append(M245Formatters.compactRp(t.actualOmset))
                    .append(" / ").append(M245Formatters.compactRp(t.targetOmset))
                    .append(" (*").append(M245Formatters.pct(t.achievementPct)).append("*, Gap ")
                    .append(gapSign).append(M245Formatters.compactRp(t.gapOmset)).append(")\n")
            }
            if (t.estimatedIncentiveRp > 0.0) {
                sb.append("• Est. Insentif: *").append(M245Formatters.compactRp(t.estimatedIncentiveRp)).append("*\n")
            }
            if (t.avg5wOmset > 0.0 || t.avg13wOmset > 0.0 || t.avgLmOmset > 0.0) {
                sb.append("• Benchmark Mingguan: 5W ").append(M245Formatters.compactRp(t.avg5wOmset))
                    .append(" · 13W ").append(M245Formatters.compactRp(t.avg13wOmset))
                    .append(" · LM ").append(M245Formatters.compactRp(t.avgLmOmset)).append("\n")
            }
            if (t.rankInTeam > 0) {
                sb.append("• Peringkat Tim: *#").append(t.rankInTeam).append("* dari ")
                    .append(t.totalTeamCount).append(" (Kontribusi ")
                    .append(M245Formatters.pct(t.contributionPct)).append(")\n")
            }
        }

        if (SalesmanReportSection.TEAM_TABLE in config.selectedSections && payload.teamRows.isNotEmpty()) {
            sb.append("\n*3. TABEL PERFORMA TIM (TOP ").append(payload.teamRows.take(10).size).append(")*\n")
            payload.teamRows.take(10).forEach { r ->
                val mark = if (payload.scope == SalesmanReportScope.SINGLE &&
                    r.salesman.equals(payload.targetSalesmanName, ignoreCase = true)
                ) " ◀" else ""
                sb.append(r.rank).append(". ").append(r.salesman).append(mark)
                    .append(" — *").append(M245Formatters.compactRp(r.omset)).append("* | ")
                    .append(M245Formatters.fmtKtn(r.qtyCarton)).append(" | ")
                    .append(r.oa).append(" OA | EC ").append(M245Formatters.fmtDec1(r.efektifCall))
                    .append("\n")
            }
        }

        if (SalesmanReportSection.ACTIVE_OUTLETS in config.selectedSections && payload.activeOutlets.isNotEmpty()) {
            sb.append("\n*4. RINCIAN OUTLET AKTIF (").append(payload.activeOutlets.size).append(" Toko)*\n")
            payload.activeOutlets.take(10).forEachIndexed { idx, o ->
                sb.append(idx + 1).append(". ").append(o.name)
                    .append(" — *").append(M245Formatters.compactRp(o.omset)).append("* (")
                    .append(M245Formatters.fmtKtn(o.carton)).append(", ").append(o.invoices).append(" fkt")
                if (o.lastOrderDate.isNotBlank()) {
                    sb.append(", tgl ").append(o.lastOrderDate)
                }
                sb.append(")\n")
            }
            if (payload.activeOutlets.size > 10) {
                sb.append("_…dan ").append(payload.activeOutlets.size - 10).append(" outlet aktif lainnya (lihat PDF/CSV)_\n")
            }
        }

        if (SalesmanReportSection.NOT_YET_OUTLETS in config.selectedSections && payload.notYetOutlets.isNotEmpty()) {
            sb.append("\n*5. PRIORITAS OUTLET BELUM BELI (").append(payload.notYetOutlets.size).append(" Toko)*\n")
            payload.notYetOutlets.take(12).forEachIndexed { idx, o ->
                val star = if (o.isPriority) "★ " else ""
                sb.append(idx + 1).append(". ").append(star).append(o.name)
                    .append(" (").append(o.rayon.ifBlank { o.tipe }).append(")")
                if (o.target > 0.0) {
                    sb.append(" · Potensi *").append(M245Formatters.compactRp(o.target)).append("*")
                }
                if (o.note.isNotBlank()) {
                    sb.append(" · ").append(o.note.take(40))
                }
                sb.append("\n")
            }
            if (payload.notYetOutlets.size > 12) {
                sb.append("_…dan ").append(payload.notYetOutlets.size - 12).append(" outlet belum beli lainnya (lihat PDF/CSV)_\n")
            }
        }

        if (SalesmanReportSection.PRODUCT_TABLE in config.selectedSections && payload.productRows.isNotEmpty()) {
            sb.append("\n*6. RINCIAN PRODUK / SKU TERJUAL (").append(payload.productRows.size).append(" SKU)*\n")
            payload.productRows.take(10).forEachIndexed { idx, p ->
                sb.append(idx + 1).append(". ").append(p.product)
                    .append(" — *").append(M245Formatters.compactRp(p.omset)).append("* | ")
                    .append(M245Formatters.fmtKtn(p.qtyCarton)).append(" | ")
                    .append(p.oaCount).append(" OA (").append(M245Formatters.pct(p.sharePct)).append(")\n")
            }
            if (payload.productRows.size > 10) {
                sb.append("_…dan ").append(payload.productRows.size - 10).append(" SKU lainnya_\n")
            }
        }

        if (SalesmanReportSection.INVOICE_DETAIL in config.selectedSections && payload.invoiceRows.isNotEmpty()) {
            sb.append("\n*7. RINCIAN FAKTUR TERBARU (").append(payload.invoiceRows.size).append(" Faktur)*\n")
            payload.invoiceRows.take(10).forEach { inv ->
                sb.append("• ").append(inv.day).append(" | ").append(inv.invoice)
                    .append(" (").append(inv.tt).append(") · ").append(inv.outlet)
                    .append(" — *").append(M245Formatters.compactRp(inv.total)).append("* (")
                    .append(M245Formatters.fmtKtn(inv.qtyCarton)).append(")\n")
            }
        }

        if (payload.supervisorNote.isNotBlank()) {
            sb.append("\n*ARAHAN SUPERVISOR:*\n")
            sb.append(payload.supervisorNote).append("\n")
        }

        sb.append("\n_Dikirim dari M245 Sales Intelligence_")
        return sb.toString()
    }

    fun buildCsvData(
        payload: SalesmanReportPayload,
        config: SalesmanReportConfig
    ): Pair<List<String>, List<List<String>>> {
        val headers = listOf(
            "Bagian",
            "Kode / Rank",
            "Nama / Item",
            "Salesman / Subbrand",
            "Rayon / Tipe",
            "Omset (Rp)",
            "Target / 5W (Rp)",
            "Gap / Share",
            "Karton",
            "OA / Faktur",
            "Keterangan / Status"
        )
        val rows = mutableListOf<List<String>>()

        rows.add(
            listOf(
                "HEADER",
                payload.scope.code,
                payload.title,
                payload.displaySubject,
                payload.rayonLabel,
                fmtPlain(payload.totalOmset),
                fmtPlain(payload.targetSummary.targetOmset),
                M245Formatters.pct(payload.targetSummary.achievementPct),
                fmtPlain(payload.totalCarton),
                "${payload.oaCount} OA / ${payload.invoiceCount} Fkt",
                "${payload.generatedAtLabel} | ${payload.periodFilterSummary}"
            )
        )
        if (payload.supervisorNote.isNotBlank()) {
            rows.add(
                listOf("ARAHAN", "SUPERVISOR", payload.supervisorNote, payload.displaySubject, "", "", "", "", "", "", "")
            )
        }

        if (SalesmanReportSection.KPI_SUMMARY in config.selectedSections) {
            payload.kpiItems.forEach { k ->
                rows.add(listOf("KPI", "", k.label, payload.displaySubject, "", k.value, "", "", "", "", k.sub))
            }
        }

        if (SalesmanReportSection.TARGET_BENCHMARK in config.selectedSections) {
            val t = payload.targetSummary
            rows.add(
                listOf(
                    "TARGET_5W",
                    if (t.rankInTeam > 0) "#${t.rankInTeam}" else "TIM",
                    payload.displaySubject,
                    payload.salesTeamLabel,
                    payload.rayonLabel,
                    fmtPlain(t.actualOmset),
                    fmtPlain(t.targetOmset),
                    M245Formatters.pct(t.achievementPct),
                    fmtPlain(payload.totalCarton),
                    "${t.dmpCount} DMP",
                    "5W=${M245Formatters.compactRp(t.avg5wOmset)} | 13W=${M245Formatters.compactRp(t.avg13wOmset)} | LM=${M245Formatters.compactRp(t.avgLmOmset)} | Insentif=${M245Formatters.compactRp(t.estimatedIncentiveRp)}"
                )
            )
        }

        if (SalesmanReportSection.TEAM_TABLE in config.selectedSections) {
            payload.teamRows.forEach { r ->
                rows.add(
                    listOf(
                        "TABEL_TIM",
                        "#${r.rank}",
                        r.salesman,
                        payload.salesTeamLabel,
                        payload.rayonLabel,
                        fmtPlain(r.omset),
                        fmtPlain(r.avg5wOmset),
                        M245Formatters.pct(r.sharePct),
                        fmtPlain(r.qtyCarton),
                        "${r.oa} OA / ${r.invoices} Fkt",
                        "EC=${M245Formatters.fmtDec1(r.efektifCall)} | 13W=${M245Formatters.compactRp(r.avg13wOmset)} | LM=${M245Formatters.compactRp(r.avgLmOmset)}"
                    )
                )
            }
        }

        if (SalesmanReportSection.ACTIVE_OUTLETS in config.selectedSections) {
            payload.activeOutlets.forEach { o ->
                rows.add(
                    listOf(
                        "OUTLET_AKTIF",
                        o.outletNo,
                        o.name,
                        o.salesman,
                        "${o.rayon} / ${o.tipe}",
                        fmtPlain(o.omset),
                        fmtPlain(o.target),
                        fmtPlain(o.gap),
                        fmtPlain(o.carton),
                        "${o.invoices} Fkt",
                        listOfNotNull(
                            o.lastOrderDate.takeIf { it.isNotBlank() }?.let { "Last: $it" },
                            o.followUpStatus.takeIf { it.isNotBlank() },
                            o.note.takeIf { it.isNotBlank() }
                        ).joinToString(" | ")
                    )
                )
            }
        }

        if (SalesmanReportSection.NOT_YET_OUTLETS in config.selectedSections) {
            payload.notYetOutlets.forEach { o ->
                rows.add(
                    listOf(
                        "OUTLET_BELUM_BELI",
                        o.outletNo,
                        o.name,
                        o.salesman,
                        "${o.rayon} / ${o.tipe}",
                        "0",
                        fmtPlain(o.target),
                        fmtPlain(o.gap),
                        "0",
                        if (o.isPriority) "PRIORITAS" else "BELUM",
                        listOfNotNull(
                            o.followUpStatus.takeIf { it.isNotBlank() },
                            o.note.takeIf { it.isNotBlank() }
                        ).joinToString(" | ")
                    )
                )
            }
        }

        if (SalesmanReportSection.PRODUCT_TABLE in config.selectedSections) {
            payload.productRows.forEach { p ->
                rows.add(
                    listOf(
                        "RINCIAN_SKU",
                        p.divisi,
                        p.product,
                        p.subbrand,
                        "",
                        fmtPlain(p.omset),
                        "",
                        M245Formatters.pct(p.sharePct),
                        fmtPlain(p.qtyCarton),
                        "${p.oaCount} OA / ${p.lineCount} baris",
                        ""
                    )
                )
            }
        }

        if (SalesmanReportSection.INVOICE_DETAIL in config.selectedSections) {
            payload.invoiceRows.forEach { inv ->
                rows.add(
                    listOf(
                        "RINCIAN_FAKTUR",
                        inv.invoice,
                        inv.outlet,
                        inv.salesman,
                        inv.day,
                        fmtPlain(inv.total),
                        "",
                        inv.tt,
                        fmtPlain(inv.qtyCarton),
                        "${inv.skuLines} item",
                        if (inv.tt == "R") "Return" else "Faktur"
                    )
                )
            }
        }

        return headers to rows
    }

    fun buildSafeFileName(payload: SalesmanReportPayload, extension: String): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val base = if (payload.scope == SalesmanReportScope.SINGLE) {
            "laporan_sales_${payload.targetSalesmanName}"
        } else {
            "laporan_tim_salesman"
        }
        val slug = base.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(36)
            .ifBlank { "laporan_salesman" }
        return "${slug}_$stamp.$extension"
    }

    private fun fmtPlain(v: Double): String = String.format(Locale.US, "%.2f", v)

    private class MutableProductAcc(
        val product: String,
        val subbrand: String,
        val divisi: String,
        var carton: Double = 0.0,
        var omset: Double = 0.0,
        var lines: Int = 0,
        val outlets: LinkedHashSet<String> = LinkedHashSet()
    )

    private class MutableInvoiceAcc(
        val day: String,
        val invoice: String,
        val outlet: String,
        val salesman: String,
        val tt: String,
        var carton: Double = 0.0,
        var total: Double = 0.0,
        var lines: Int = 0
    )
}
