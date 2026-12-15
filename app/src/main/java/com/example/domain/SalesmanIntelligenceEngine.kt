package com.example.domain

import com.example.data.local.OutletMasterEntity
import com.example.data.local.ProductMasterEntity
import com.example.data.local.TransactionEntity
import com.example.domain.settings.DynamicKpiMetric
import com.example.domain.settings.DynamicKpiRuleEngine
import com.example.domain.settings.FocusProductRule
import com.example.domain.settings.HkCalendarConfig
import com.example.domain.settings.HkCalendarEngine
import com.example.domain.settings.IncentiveRule
import com.example.domain.settings.LinkedSettingCategory
import com.example.domain.settings.LinkedSettingTargetEntry
import com.example.domain.settings.MustHaveRule
import com.example.domain.settings.NplRule
import com.example.domain.settings.PromoProgramRule
import com.example.domain.settings.SharedMetricUnit
import com.example.domain.settings.SharedRuleEngine
import com.example.domain.settings.TargetRule
import com.example.domain.settings.TargetType
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

data class SalesmanPortfolioResult(
    val salesmanTable: List<SalesmanPerformanceRow>,
    val teamSummaries: List<SalesmanTeamSummaryRow>,
    val portfolioKpi: SalesmanPortfolioKpi
)

object SalesmanIntelligenceEngine {

    private fun norm(raw: String?): String = raw.orEmpty().trim().lowercase(Locale.ROOT)

    fun classifyReturnStatus(returnPct: Double): ProductReturnStatus = when {
        returnPct >= 5.0 -> ProductReturnStatus.KRITIS
        returnPct >= 2.0 -> ProductReturnStatus.WASPADA
        else -> ProductReturnStatus.NORMAL
    }

    fun classifyPaceStatus(
        hasTarget: Boolean,
        achPct: Double,
        expectedPacePct: Double,
        delta5wPct: Double?
    ): SalesmanPaceStatus {
        if (hasTarget) {
            val safePace = expectedPacePct.coerceIn(1.0, 100.0)
            return when {
                achPct >= 100.0 || achPct >= safePace -> SalesmanPaceStatus.ON_TRACK
                achPct >= safePace * 0.85 -> SalesmanPaceStatus.PERLU_KEJAR
                else -> SalesmanPaceStatus.KRITIS
            }
        }
        return when {
            delta5wPct == null -> SalesmanPaceStatus.STABIL
            delta5wPct >= 5.0 -> SalesmanPaceStatus.NAIK
            delta5wPct <= -5.0 -> SalesmanPaceStatus.TURUN
            else -> SalesmanPaceStatus.STABIL
        }
    }

    private fun resolveHkContext(
        scopedRows: List<TransactionEntity>,
        workingDaysHk: Int,
        hkConfig: HkCalendarConfig
    ): HkContext {
        val periods = LinkedHashSet<String>()
        val activeDays = HashSet<String>()
        var minDay = ""
        var maxDay = ""
        for (r in scopedRows) {
            val p = M245Formatters.normalizeFiscalPeriod(r.periode)
            if (p.isNotEmpty()) periods.add(p)
            val d = r.day.trim()
            if (d.length >= 10) {
                if (r.tt == "F") activeDays.add(d.take(10))
                if (minDay.isEmpty() || d < minDay) minDay = d.take(10)
                if (maxDay.isEmpty() || d > maxDay) maxDay = d.take(10)
            }
        }
        val periodCount = max(1, periods.size)
        val isSinglePeriod = periodCount <= 1
        val totalHk = max(1, workingDaysHk)
        val elapsedHk = if (isSinglePeriod) {
            val calSummary = if (maxDay.length >= 10) {
                HkCalendarEngine.inferCurrentMonthHk(maxDay, hkConfig)
            } else {
                null
            }
            val inferred = if (calSummary != null && calSummary.startDate.length >= 10 && maxDay >= calSummary.startDate) {
                HkCalendarEngine.calculateRange(calSummary.startDate, maxDay, hkConfig).workingDays
            } else {
                activeDays.size
            }
            max(activeDays.size, inferred).coerceIn(1, totalHk)
        } else {
            max(1, activeDays.size)
        }
        val remainingHk = if (isSinglePeriod) max(0, totalHk - elapsedHk) else 0
        val hkPacePct = if (isSinglePeriod) {
            ((elapsedHk.toDouble() / totalHk.toDouble()) * 100.0).coerceIn(1.0, 100.0)
        } else {
            100.0
        }
        return HkContext(
            periodCount = periodCount,
            isSinglePeriod = isSinglePeriod,
            elapsedHk = elapsedHk,
            workingDaysHk = totalHk,
            remainingHk = remainingHk,
            hkPacePct = hkPacePct,
            minDay = minDay,
            maxDay = maxDay
        )
    }

    private data class HkContext(
        val periodCount: Int,
        val isSinglePeriod: Boolean,
        val elapsedHk: Int,
        val workingDaysHk: Int,
        val remainingHk: Int,
        val hkPacePct: Double,
        val minDay: String,
        val maxDay: String
    )

    private fun ruleOverlapsRange(startDate: String, endDate: String, minDay: String, maxDay: String): Boolean {
        if (minDay.isBlank() || maxDay.isBlank()) return true
        val rs = startDate.trim().take(10)
        val re = endDate.trim().take(10)
        if (rs.length < 10 || re.length < 10) return true
        return rs <= maxDay && re >= minDay
    }

    private fun selectApplicableTargetRules(
        salesman: String,
        allActiveRules: List<TargetRule>,
        minDay: String,
        maxDay: String
    ): List<TargetRule> {
        val smNorm = norm(salesman)
        val specific = allActiveRules.filter { it.salesman.isNotBlank() && norm(it.salesman) == smNorm }
        val pool = if (specific.isNotEmpty()) {
            specific
        } else {
            allActiveRules.filter { it.salesman.isBlank() }
        }
        if (pool.isEmpty()) return emptyList()
        val overlapping = pool.filter { ruleOverlapsRange(it.startDate, it.endDate, minDay, maxDay) }
        return if (overlapping.isNotEmpty()) overlapping else pool
    }

    private fun resolvePrimaryTargetOmset(
        rules: List<TargetRule>,
        isSalesmanSpecific: Boolean
    ): Double {
        if (rules.isEmpty()) return 0.0
        val unified = rules.filter { it.type == TargetType.UNIFIED && it.effectiveTotalOmset > 0.0 }
        if (unified.isNotEmpty()) {
            return if (isSalesmanSpecific) unified.sumOf { it.effectiveTotalOmset }
            else unified.first().effectiveTotalOmset
        }
        val omsetRules = rules.filter {
            it.type == TargetType.OMSET &&
                it.effectiveTotalOmset > 0.0 &&
                it.subbrands.isEmpty() &&
                it.products.isEmpty()
        }
        if (omsetRules.isNotEmpty()) {
            return omsetRules.sumOf { it.effectiveTotalOmset }
        }
        val anyOmset = rules.filter { it.type == TargetType.OMSET && it.effectiveTotalOmset > 0.0 }
        return anyOmset.sumOf { it.effectiveTotalOmset }
    }

    private fun evaluateEstimatedIncentive(
        salesman: String,
        actualOmset: Double,
        targetOmset: Double,
        achPct: Double,
        oa: Int,
        ec: Double,
        ipt: Double,
        hhtPct: Double,
        vir: Double,
        qtyCarton: Double,
        repeatOrderCount: Int,
        activeIncentiveRules: List<IncentiveRule>,
        minDay: String,
        maxDay: String
    ): Pair<Double, String> {
        if (activeIncentiveRules.isEmpty()) return 0.0 to ""
        val smNorm = norm(salesman)
        val applicable = activeIncentiveRules.filter { r ->
            (r.salesman.isBlank() || norm(r.salesman) == smNorm)
        }
        if (applicable.isEmpty()) return 0.0 to ""
        val overlapping = applicable.filter { ruleOverlapsRange(it.startDate, it.endDate, minDay, maxDay) }
        val effectiveRules = if (overlapping.isNotEmpty()) overlapping else applicable

        var totalPayout = 0.0
        val labels = ArrayList<String>()

        for (rule in effectiveRules) {
            val effectiveTarget = when {
                targetOmset > 0.0 -> targetOmset
                rule.referenceTargetOmset > 0.0 -> rule.referenceTargetOmset
                else -> 0.0
            }
            val effPct = if (effectiveTarget > 0.0) (actualOmset / effectiveTarget) * 100.0 else achPct
            var tierReward = 0.0
            var tierLabel: String? = null
            if (rule.tiers.isNotEmpty() && effPct > 0.0) {
                val matchedTier = rule.tiers
                    .filter { t -> effPct >= t.minPct && (t.maxPct == null || effPct <= t.maxPct) }
                    .maxByOrNull { it.minPct }
                if (matchedTier != null) {
                    tierReward = if (matchedTier.isPercentOfOmset) {
                        actualOmset * (matchedTier.rewardValue / 100.0)
                    } else {
                        matchedTier.rewardValue
                    }
                    tierLabel = "Tier ≥${matchedTier.minPct.roundToInt()}%"
                }
            }
            var kpiReward = 0.0
            var kpiPassed = 0
            for (kpi in rule.kpiBonuses) {
                val actualVal = when (kpi.metricName.trim().uppercase(Locale.US)) {
                    "OA", "OUTLET AKTIF" -> oa.toDouble()
                    "EC", "EFEKTIF CALL" -> ec
                    "IPT", "ITEM PER TRX" -> ipt
                    "HHT", "HIT RATE", "COVERAGE" -> hhtPct
                    "VIR", "VISIT RATIO" -> vir
                    "KARTON", "CTN", "KTN" -> qtyCarton
                    "RO", "REPEAT ORDER" -> repeatOrderCount.toDouble()
                    else -> 0.0
                }
                if (kpi.minTarget > 0.0 && actualVal >= kpi.minTarget) {
                    kpiReward += kpi.bonusRp
                    kpiPassed++
                }
            }
            val ruleTotal = tierReward + kpiReward
            totalPayout += ruleTotal
            if (ruleTotal > 0.0) {
                val detail = buildString {
                    append(rule.name.ifBlank { "Insentif" })
                    if (!tierLabel.isNullOrBlank()) append(" ($tierLabel)")
                    if (kpiPassed > 0) append(" +$kpiPassed KPI")
                }
                labels.add(detail)
            }
        }
        return totalPayout to labels.joinToString(" · ")
    }

    fun computePortfolio(
        allRows: List<TransactionEntity>,
        scopedRows: List<TransactionEntity>,
        allMasterOutlets: List<OutletMasterEntity>,
        productMasterList: List<ProductMasterEntity>,
        ruleSet: SalesmanCommercialRuleSet,
        filterState: FilterState,
        salesmanLocal: LocalFilterState,
        workingDaysHk: Int,
        hkConfig: HkCalendarConfig,
        aggregates: Map<String, EntityAggregateMetrics>
    ): SalesmanPortfolioResult {
        val hkCtx = resolveHkContext(scopedRows, workingDaysHk, hkConfig)

        // 1. Index Master DMP outlets per salesman (respecting global + local non-product filters)
        val dmpOutletsBySalesman = HashMap<String, HashSet<String>>()
        val rayonBySalesmanFromDmp = HashMap<String, LinkedHashSet<String>>()
        for (o in allMasterOutlets) {
            if (!UnifiedFilterEngine.matchOutlet(o, filterState, salesmanLocal)) continue
            val sm = o.salesman.trim()
            if (sm.isEmpty() || sm == "—") continue
            val key = o.outletKey.ifBlank { o.outletNo.ifBlank { o.outlet } }.trim()
            if (key.isNotEmpty()) {
                dmpOutletsBySalesman.getOrPut(sm) { HashSet() }.add(key)
            }
            val ry = o.rayon.trim()
            if (ry.isNotEmpty() && ry != "—") {
                rayonBySalesmanFromDmp.getOrPut(sm) { LinkedHashSet() }.add(ry)
            }
        }

        // 2. Aggregate per salesman from scopedRows
        class SmAcc {
            var netOmset = 0.0
            var grossOmset = 0.0
            var returnAmount = 0.0
            var carton = 0.0
            var lines = 0
            val hkDays = HashSet<String>()
            val outlets = HashSet<String>()
            val invoices = HashSet<String>()
            val ecCalls = HashSet<String>()
            val invoiceSkus = HashMap<String, HashSet<String>>()
            val outletInvoiceCount = HashMap<String, HashSet<String>>()
            val salesTeams = HashMap<String, Int>()
            val rayons = LinkedHashSet<String>()
            val divisions = HashMap<String, Double>()
        }

        val accMap = HashMap<String, SmAcc>()
        var totalNetOmset = 0.0
        var totalGross = 0.0
        var totalReturn = 0.0

        for (r in scopedRows) {
            val sm = r.salesman.ifBlank { "—" }
            val acc = accMap.getOrPut(sm) { SmAcc() }
            val netRp = M245AnalyticsEngine.rowOmset(r)
            acc.netOmset += netRp
            totalNetOmset += netRp
            if (r.tt == "F") {
                acc.grossOmset += r.amount
                totalGross += r.amount
            } else {
                val absRet = kotlin.math.abs(r.amount)
                acc.returnAmount += absRet
                totalReturn += absRet
            }
            if (r.netCarton.isFinite()) acc.carton += r.netCarton
            acc.lines++

            val team = r.salesTeam.trim()
            if (team.isNotEmpty() && team != "—") {
                acc.salesTeams[team] = (acc.salesTeams[team] ?: 0) + 1
            }
            val ry = r.rayon.trim()
            if (ry.isNotEmpty() && ry != "—") acc.rayons.add(ry)
            val div = StockCardEngine.cleanDivision(r.divisi)
            if (div.isNotEmpty()) {
                acc.divisions[div] = (acc.divisions[div] ?: 0.0) + netRp
            }

            if (r.tt == "F") {
                val day = r.day.trim()
                val outlet = r.outletKey.trim()
                val inv = r.invoice.trim()
                if (day.isNotEmpty()) acc.hkDays.add(day)
                if (outlet.isNotEmpty()) {
                    acc.outlets.add(outlet)
                    if (day.isNotEmpty()) acc.ecCalls.add("$day|$outlet")
                    if (inv.isNotEmpty()) {
                        acc.outletInvoiceCount.getOrPut(outlet) { HashSet() }.add(inv)
                    }
                }
                if (inv.isNotEmpty()) {
                    acc.invoices.add(inv)
                    val sku = r.pcode.trim().ifEmpty { r.product.trim() }
                    if (sku.isNotEmpty()) {
                        acc.invoiceSkus.getOrPut(inv) { HashSet() }.add(sku)
                    }
                }
            }
        }

        val activeTargets = ruleSet.activeTargetRules
        val activeIncentives = ruleSet.activeIncentiveRules

        // 3. Build enriched SalesmanPerformanceRow list
        val rows = ArrayList<SalesmanPerformanceRow>(accMap.size)
        for ((sm, acc) in accMap) {
            val hkActive = acc.hkDays.size
            val ec = if (hkActive > 0) acc.ecCalls.size.toDouble() / hkActive.toDouble() else 0.0
            val invCount = acc.invoices.size
            val ipt = if (acc.invoiceSkus.isNotEmpty()) {
                acc.invoiceSkus.values.sumOf { it.size }.toDouble() / acc.invoiceSkus.size.toDouble()
            } else 0.0
            val oa = acc.outlets.size
            val vir = if (oa > 0) invCount.toDouble() / oa.toDouble() else 0.0
            val dropSizeRp = if (invCount > 0) acc.netOmset / invCount.toDouble() else 0.0
            val dropSizeCarton = if (invCount > 0) acc.carton / invCount.toDouble() else 0.0
            val returnPct = if (acc.grossOmset > 0.0) (acc.returnAmount / acc.grossOmset) * 100.0 else 0.0
            val returnStatus = classifyReturnStatus(returnPct)

            val dmpSet = dmpOutletsBySalesman[sm].orEmpty()
            val dmpCount = dmpSet.size
            val notYetCount = if (dmpCount > 0) {
                dmpSet.count { it !in acc.outlets }
            } else 0
            val hhtCoveragePct = if (dmpCount > 0) (oa.toDouble() / dmpCount.toDouble()) * 100.0 else 0.0

            val repeatOrderCount = acc.outletInvoiceCount.values.count { it.size >= 2 }

            // Sales team & coverage label
            val primaryTeam = acc.salesTeams.maxByOrNull { it.value }?.key ?: ""
            val topDivs = acc.divisions.entries.sortedByDescending { it.value }.map { StockCardEngine.shortDivisionLabel(it.key).ifEmpty { it.key } }
            val coverageLabel = when {
                topDivs.isEmpty() -> "—"
                topDivs.size <= 2 -> topDivs.joinToString(", ")
                else -> "${topDivs.take(2).joinToString(", ")} +${topDivs.size - 2}"
            }
            val rayonAll = (acc.rayons + rayonBySalesmanFromDmp[sm].orEmpty()).distinct()
            val rayonLabel = when {
                rayonAll.isEmpty() -> "—"
                rayonAll.size <= 2 -> rayonAll.joinToString(", ")
                else -> "${rayonAll.take(2).joinToString(", ")} +${rayonAll.size - 2}"
            }

            // Match Target Rules
            val matchedTargetRules = selectApplicableTargetRules(sm, activeTargets, hkCtx.minDay, hkCtx.maxDay)
            val isSpecificTarget = matchedTargetRules.any { it.salesman.isNotBlank() }
            val targetOmset = resolvePrimaryTargetOmset(matchedTargetRules, isSpecificTarget)
            val hasTarget = targetOmset > 0.0
            val achPct = if (hasTarget) (acc.netOmset / targetOmset) * 100.0 else 0.0
            val gapOmset = if (hasTarget) acc.netOmset - targetOmset else 0.0
            val remainingNeed = if (hasTarget && targetOmset > acc.netOmset) targetOmset - acc.netOmset else 0.0
            val gapPerRemainingHk = if (hasTarget && hkCtx.isSinglePeriod && remainingNeed > 0.0) {
                remainingNeed / max(1, hkCtx.remainingHk).toDouble()
            } else 0.0
            val projectedEom = if (hkCtx.isSinglePeriod && hkActive > 0) {
                (acc.netOmset / hkActive.toDouble()) * hkCtx.workingDaysHk.toDouble()
            } else {
                acc.netOmset / hkCtx.periodCount.toDouble()
            }

            val agg = aggregates[sm]
            val paceStatus = classifyPaceStatus(
                hasTarget = hasTarget,
                achPct = achPct,
                expectedPacePct = hkCtx.hkPacePct,
                delta5wPct = agg?.delta5wPct
            )

            val (estIncentiveRp, _) = evaluateEstimatedIncentive(
                salesman = sm,
                actualOmset = acc.netOmset,
                targetOmset = targetOmset,
                achPct = achPct,
                oa = oa,
                ec = ec,
                ipt = ipt,
                hhtPct = hhtCoveragePct,
                vir = vir,
                qtyCarton = acc.carton,
                repeatOrderCount = repeatOrderCount,
                activeIncentiveRules = activeIncentives,
                minDay = hkCtx.minDay,
                maxDay = hkCtx.maxDay
            )

            rows.add(
                SalesmanPerformanceRow(
                    salesman = sm,
                    omset = acc.netOmset,
                    sharePct = if (totalNetOmset > 0.0) (acc.netOmset / totalNetOmset) * 100.0 else 0.0,
                    qtyCarton = acc.carton,
                    oa = oa,
                    efektifCall = ec,
                    invoices = invCount,
                    lineCount = acc.lines,
                    avg5wOmset = agg?.avg5wOmset ?: 0.0,
                    avg13wOmset = agg?.avg13wOmset ?: 0.0,
                    avgLmOmset = agg?.avgLmOmset ?: 0.0,
                    delta5wPct = agg?.delta5wPct,
                    deltaLmPct = agg?.deltaLmPct,
                    salesTeam = primaryTeam,
                    coverageLabel = coverageLabel,
                    rayonLabel = rayonLabel,
                    grossOmset = acc.grossOmset,
                    returnAmount = acc.returnAmount,
                    returnPct = returnPct,
                    returnStatus = returnStatus,
                    dmpCount = dmpCount,
                    notYetCount = notYetCount,
                    hhtCoveragePct = hhtCoveragePct,
                    ipt = ipt,
                    vir = vir,
                    dropSizeRp = dropSizeRp,
                    dropSizeCarton = dropSizeCarton,
                    hkActiveDays = hkActive,
                    targetOmset = targetOmset,
                    hasTarget = hasTarget,
                    achPct = achPct,
                    gapOmset = gapOmset,
                    gapPerRemainingHk = gapPerRemainingHk,
                    projectedEomOmset = projectedEom,
                    estimatedIncentiveRp = estIncentiveRp,
                    paceStatus = paceStatus
                )
            )
        }

        val sortedRows = rows.sortedByDescending { it.omset }

        // 4. Build Team / Division summary rows for Sub-Tab 2
        val hasRealSalesTeams = sortedRows.any { it.salesTeam.isNotBlank() && it.salesTeam != "—" }
        val grouped = sortedRows.groupBy { r ->
            if (hasRealSalesTeams) {
                r.salesTeam.ifBlank { "Tanpa Tim" }
            } else {
                r.coverageLabel.substringBefore(",").trim().ifBlank { "Umum" }
            }
        }
        val teamSummaries = grouped.entries.map { (groupName, members) ->
            val gOmset = members.sumOf { it.omset }
            val gTarget = members.sumOf { if (it.hasTarget) it.targetOmset else 0.0 }
            val gHasTarget = gTarget > 0.0
            val gAch = if (gHasTarget) (gOmset / gTarget) * 100.0 else 0.0
            val gGross = members.sumOf { it.grossOmset }
            val gRet = members.sumOf { it.returnAmount }
            val gRetPct = if (gGross > 0.0) (gRet / gGross) * 100.0 else 0.0
            val gOa = members.sumOf { it.oa }
            val gDmp = members.sumOf { it.dmpCount }
            val gCov = if (gDmp > 0) (gOa.toDouble() / gDmp.toDouble()) * 100.0 else 0.0
            val gNotYet = members.sumOf { it.notYetCount }
            val gAvgEc = if (members.isNotEmpty()) members.map { it.efektifCall }.average() else 0.0
            val gAvgIpt = if (members.isNotEmpty()) members.map { it.ipt }.average() else 0.0
            val gAvgVir = if (members.isNotEmpty()) members.map { it.vir }.average() else 0.0
            val g5wBase = members.sumOf { it.avg5wOmset }
            val gDelta5w = if (g5wBase > 0.0) {
                val wkPace = if (hkCtx.elapsedHk > 0) (gOmset / hkCtx.elapsedHk.toDouble()) * 6.0 else gOmset
                ((wkPace - g5wBase) / g5wBase) * 100.0
            } else null

            SalesmanTeamSummaryRow(
                groupName = groupName,
                isSalesTeam = hasRealSalesTeams,
                salesmanCount = members.size,
                onTrackCount = members.count { it.paceStatus == SalesmanPaceStatus.ON_TRACK || it.paceStatus == SalesmanPaceStatus.NAIK },
                omset = gOmset,
                sharePct = if (totalNetOmset > 0.0) (gOmset / totalNetOmset) * 100.0 else 0.0,
                targetOmset = gTarget,
                hasTarget = gHasTarget,
                achPct = gAch,
                gapOmset = if (gHasTarget) gOmset - gTarget else 0.0,
                qtyCarton = members.sumOf { it.qtyCarton },
                oaCount = gOa,
                dmpCount = gDmp,
                coverageDmpPct = gCov,
                notYetCount = gNotYet,
                avgEc = gAvgEc,
                avgIpt = gAvgIpt,
                avgVir = gAvgVir,
                returnPct = gRetPct,
                returnStatus = classifyReturnStatus(gRetPct),
                delta5wPct = gDelta5w,
                paceStatus = classifyPaceStatus(gHasTarget, gAch, hkCtx.hkPacePct, gDelta5w)
            )
        }.sortedByDescending { it.omset }

        // 5. Build Team Portfolio KPI
        val totalTargetOmset = sortedRows.sumOf { if (it.hasTarget) it.targetOmset else 0.0 }
        val hasAnyTarget = totalTargetOmset > 0.0
        val teamAchPct = if (hasAnyTarget) (totalNetOmset / totalTargetOmset) * 100.0 else 0.0
        val totalDmp = sortedRows.sumOf { it.dmpCount }
        val totalOa = sortedRows.sumOf { it.oa }
        val teamCovPct = if (totalDmp > 0) (totalOa.toDouble() / totalDmp.toDouble()) * 100.0 else 0.0
        val totalNotYet = sortedRows.sumOf { it.notYetCount }
        val teamRetPct = if (totalGross > 0.0) (totalReturn / totalGross) * 100.0 else 0.0
        val totalInvoices = sortedRows.sumOf { it.invoices }
        val totalCarton = sortedRows.sumOf { it.qtyCarton }

        val portfolioKpi = SalesmanPortfolioKpi(
            activeSalesmanCount = sortedRows.size,
            onTrackCount = sortedRows.count { it.paceStatus == SalesmanPaceStatus.ON_TRACK },
            warningPaceCount = sortedRows.count { it.paceStatus == SalesmanPaceStatus.PERLU_KEJAR },
            criticalPaceCount = sortedRows.count { it.paceStatus == SalesmanPaceStatus.KRITIS },
            fallingTrendCount = sortedRows.count { (it.delta5wPct ?: 0.0) <= -5.0 },
            highReturnSalesmanCount = sortedRows.count { it.returnStatus == ProductReturnStatus.KRITIS },
            noTargetCount = sortedRows.count { !it.hasTarget },
            totalTargetOmset = totalTargetOmset,
            totalActualOmset = totalNetOmset,
            teamAchPct = teamAchPct,
            teamGapOmset = if (hasAnyTarget) totalNetOmset - totalTargetOmset else 0.0,
            hasAnyTarget = hasAnyTarget,
            totalDmpCount = totalDmp,
            totalOaCount = totalOa,
            teamCoverageDmpPct = teamCovPct,
            totalNotYetCount = totalNotYet,
            avgEc = if (sortedRows.isNotEmpty()) sortedRows.map { it.efektifCall }.average() else 0.0,
            avgIpt = if (sortedRows.isNotEmpty()) sortedRows.map { it.ipt }.average() else 0.0,
            avgVir = if (sortedRows.isNotEmpty()) sortedRows.map { it.vir }.average() else 0.0,
            avgDropSizeRp = if (totalInvoices > 0) totalNetOmset / totalInvoices.toDouble() else 0.0,
            avgDropSizeCarton = if (totalInvoices > 0) totalCarton / totalInvoices.toDouble() else 0.0,
            grossOmset = totalGross,
            returnAmount = totalReturn,
            returnPct = teamRetPct,
            returnStatus = classifyReturnStatus(teamRetPct),
            elapsedHk = hkCtx.elapsedHk,
            workingDaysHk = hkCtx.workingDaysHk,
            remainingHk = hkCtx.remainingHk,
            hkPacePct = hkCtx.hkPacePct,
            isSinglePeriodScope = hkCtx.isSinglePeriod,
            totalEstimatedIncentiveRp = sortedRows.sumOf { it.estimatedIncentiveRp }
        )

        return SalesmanPortfolioResult(
            salesmanTable = sortedRows,
            teamSummaries = teamSummaries,
            portfolioKpi = portfolioKpi
        )
    }

    fun buildSalesmanProfileDetail(
        row: SalesmanPerformanceRow,
        allRows: List<TransactionEntity>,
        scopedRows: List<TransactionEntity>,
        allMasterOutlets: List<OutletMasterEntity>,
        productMasterList: List<ProductMasterEntity>,
        ruleSet: SalesmanCommercialRuleSet,
        filterState: FilterState,
        salesmanLocal: LocalFilterState,
        workingDaysHk: Int,
        hkConfig: HkCalendarConfig,
        teamKpi: SalesmanPortfolioKpi,
        filterSummary: String
    ): SalesmanProfileDetail {
        val smNorm = norm(row.salesman)
        val smScopedRows = scopedRows.filter { norm(it.salesman) == smNorm }
        val smAllRows = allRows.filter { norm(it.salesman) == smNorm }
        val hkCtx = resolveHkContext(scopedRows.ifEmpty { smScopedRows }, workingDaysHk, hkConfig)

        val matchedTargets = selectApplicableTargetRules(row.salesman, ruleSet.activeTargetRules, hkCtx.minDay, hkCtx.maxDay)

        // 1. Resolve Productivity Targets from TargetRule.productivityMetrics
        val prodTargetByCode = HashMap<String, Double>()
        for (tr in matchedTargets) {
            for (pm in tr.productivityMetrics) {
                if (pm.targetValue <= 0.0) continue
                val key = when (pm.name.trim().uppercase(Locale.US)) {
                    "EC", "EFEKTIF CALL", "EFFECTIVE CALL" -> "EC"
                    "IPT", "ITEM PER TRX", "ITEM/TRX", "SKU/FAKTUR" -> "IPT"
                    "OA", "OUTLET AKTIF", "OUTLET ACTIVE" -> "OA"
                    "HHT", "HIT RATE", "COVERAGE", "COV" -> "HHT"
                    "VIR", "VISIT RATIO", "FREKUENSI", "FREQ" -> "VIR"
                    else -> ""
                }
                if (key.isNotEmpty() && key !in prodTargetByCode) {
                    prodTargetByCode[key] = pm.targetValue
                }
            }
        }

        fun buildQualityRow(
            code: String,
            label: String,
            formulaHint: String,
            actual: Double,
            teamAvg: Double,
            formatValue: (Double) -> String,
            formatGap: (Double) -> String,
            isLowerBetter: Boolean = false
        ): SalesmanQualityMetricRow {
            val tgt = prodTargetByCode[code]
            val hasTgt = tgt != null && tgt > 0.0
            val gap = if (hasTgt) actual - tgt!! else actual - teamAvg
            val ach = if (hasTgt && tgt!! > 0.0) (actual / tgt) * 100.0 else null
            val status = when {
                code == "RETUR" -> when (classifyReturnStatus(actual)) {
                    ProductReturnStatus.KRITIS -> SalesmanPaceStatus.KRITIS
                    ProductReturnStatus.WASPADA -> SalesmanPaceStatus.PERLU_KEJAR
                    ProductReturnStatus.NORMAL -> SalesmanPaceStatus.ON_TRACK
                }
                hasTgt -> {
                    val a = ach ?: 0.0
                    when {
                        a >= 100.0 -> SalesmanPaceStatus.ON_TRACK
                        a >= 85.0 -> SalesmanPaceStatus.PERLU_KEJAR
                        else -> SalesmanPaceStatus.KRITIS
                    }
                }
                teamAvg > 0.0 -> {
                    if (isLowerBetter) {
                        if (actual <= teamAvg) SalesmanPaceStatus.ON_TRACK else SalesmanPaceStatus.PERLU_KEJAR
                    } else {
                        when {
                            actual >= teamAvg -> SalesmanPaceStatus.ON_TRACK
                            actual >= teamAvg * 0.85 -> SalesmanPaceStatus.PERLU_KEJAR
                            else -> SalesmanPaceStatus.KRITIS
                        }
                    }
                }
                else -> SalesmanPaceStatus.STABIL
            }
            return SalesmanQualityMetricRow(
                code = code,
                label = label,
                formulaHint = formulaHint,
                actualValue = actual,
                actualText = formatValue(actual),
                targetValue = tgt,
                targetText = if (hasTgt) formatValue(tgt!!) else "",
                teamAvgValue = teamAvg,
                teamAvgText = formatValue(teamAvg),
                gapValue = gap,
                gapText = formatGap(gap),
                achPct = ach,
                hasTarget = hasTgt,
                isLowerBetter = isLowerBetter,
                status = status
            )
        }

        val qualityMetrics = listOf(
            buildQualityRow(
                code = "EC",
                label = "EC (Efektif Call)",
                formulaHint = "Outlet Faktur / HK",
                actual = row.efektifCall,
                teamAvg = teamKpi.avgEc,
                formatValue = { M245Formatters.fmtDec1(it) },
                formatGap = { String.format(Locale.US, "%+.1f", it) }
            ),
            buildQualityRow(
                code = "IPT",
                label = "IPT (Item / Trx)",
                formulaHint = "SKU Unik / Faktur",
                actual = row.ipt,
                teamAvg = teamKpi.avgIpt,
                formatValue = { M245Formatters.fmtDec1(it) },
                formatGap = { String.format(Locale.US, "%+.1f", it) }
            ),
            buildQualityRow(
                code = "HHT",
                label = "HHT (Coverage DMP)",
                formulaHint = if (row.dmpCount > 0) "${row.oa}/${row.dmpCount} DMP" else "OA ÷ Master DMP",
                actual = row.hhtCoveragePct,
                teamAvg = teamKpi.teamCoverageDmpPct,
                formatValue = { M245Formatters.pct(it) },
                formatGap = { String.format(Locale.US, "%+.1f%%", it) }
            ),
            buildQualityRow(
                code = "VIR",
                label = "VIR (Visit Ratio)",
                formulaHint = "Faktur ÷ OA",
                actual = row.vir,
                teamAvg = teamKpi.avgVir,
                formatValue = { String.format(Locale.US, "%.2fx", it) },
                formatGap = { String.format(Locale.US, "%+.2fx", it) }
            ),
            buildQualityRow(
                code = "OA",
                label = "OA (Outlet Aktif)",
                formulaHint = "Belum beli: ${row.notYetCount} toko",
                actual = row.oa.toDouble(),
                teamAvg = if (teamKpi.activeSalesmanCount > 0) teamKpi.totalOaCount.toDouble() / teamKpi.activeSalesmanCount else 0.0,
                formatValue = { M245Formatters.fmtInt(it.roundToInt()) },
                formatGap = { String.format(Locale.US, "%+d", it.roundToInt()) }
            ),
            buildQualityRow(
                code = "DROP_SIZE",
                label = "Drop Size / Faktur",
                formulaHint = "${M245Formatters.fmtDec1(row.dropSizeCarton)} Ktn / Faktur",
                actual = row.dropSizeRp,
                teamAvg = teamKpi.avgDropSizeRp,
                formatValue = { M245Formatters.compactRp(it, false) },
                formatGap = { (if (it >= 0) "+" else "-") + M245Formatters.compactRp(kotlin.math.abs(it), false) }
            ),
            buildQualityRow(
                code = "RETUR",
                label = "Rasio Retur %",
                formulaHint = "Retur ${M245Formatters.compactRp(row.returnAmount, false)} / Bruto",
                actual = row.returnPct,
                teamAvg = teamKpi.returnPct,
                formatValue = { M245Formatters.pct(it) },
                formatGap = { String.format(Locale.US, "%+.1f%%", it) },
                isLowerBetter = true
            )
        )

        // 2. Build Division / Subbrand / Product Omset & Gap Breakdowns
        val divTargetMap = LinkedHashMap<String, Pair<String, Double>>() // normKey -> (displayName, targetRp)
        val subTargetMap = LinkedHashMap<String, Pair<String, Double>>()
        val prodTargetMap = LinkedHashMap<String, Pair<String, Double>>()

        for (tr in matchedTargets) {
            for (dt in tr.divisionTargets) {
                if (dt.targetOmset <= 0.0) continue
                val clean = StockCardEngine.cleanDivision(dt.division).ifEmpty { dt.division.trim() }
                val k = norm(clean)
                if (k.isNotEmpty()) {
                    val prev = divTargetMap[k]?.second ?: 0.0
                    divTargetMap[k] = clean to (prev + dt.targetOmset)
                }
            }
            if (tr.type == TargetType.OMSET && tr.effectiveTotalOmset > 0.0) {
                when {
                    tr.products.isNotEmpty() -> {
                        val perItem = tr.effectiveTotalOmset / tr.products.size.toDouble()
                        for (p in tr.products) {
                            val k = norm(p)
                            if (k.isNotEmpty()) {
                                val prev = prodTargetMap[k]?.second ?: 0.0
                                prodTargetMap[k] = p.trim() to (prev + perItem)
                            }
                        }
                    }
                    tr.subbrands.isNotEmpty() -> {
                        val perItem = tr.effectiveTotalOmset / tr.subbrands.size.toDouble()
                        for (s in tr.subbrands) {
                            val k = norm(s)
                            if (k.isNotEmpty()) {
                                val prev = subTargetMap[k]?.second ?: 0.0
                                subTargetMap[k] = s.trim() to (prev + perItem)
                            }
                        }
                    }
                    tr.divisi.isNotEmpty() && tr.divisionTargets.isEmpty() -> {
                        val perItem = tr.effectiveTotalOmset / tr.divisi.size.toDouble()
                        for (d in tr.divisi) {
                            val clean = StockCardEngine.cleanDivision(d).ifEmpty { d.trim() }
                            val k = norm(clean)
                            if (k.isNotEmpty()) {
                                val prev = divTargetMap[k]?.second ?: 0.0
                                divTargetMap[k] = clean to (prev + perItem)
                            }
                        }
                    }
                }
            }
        }

        // Compute 5W benchmark maps per Divisi, Subbrand, Produk for this salesman
        val smFilterForBench = salesmanLocal.copy(
            selections = salesmanLocal.selections + (FilterDimension.SALESMAN to setOf(row.salesman))
        )
        val (_, divAgg) = AggregateBenchmarkEngine.computeWithEntityBreakdown(
            allRows = allRows,
            filteredRows = smScopedRows,
            globalFilter = filterState,
            localFilter = smFilterForBench,
            fakturOnly = false,
            keyExtractor = { StockCardEngine.cleanDivision(it.divisi).ifEmpty { "—" } }
        )
        val (_, subAgg) = AggregateBenchmarkEngine.computeWithEntityBreakdown(
            allRows = allRows,
            filteredRows = smScopedRows,
            globalFilter = filterState,
            localFilter = smFilterForBench,
            fakturOnly = false,
            keyExtractor = { it.subbrand.trim().ifEmpty { "—" } }
        )
        val (_, prodAgg) = AggregateBenchmarkEngine.computeWithEntityBreakdown(
            allRows = allRows,
            filteredRows = smScopedRows,
            globalFilter = filterState,
            localFilter = smFilterForBench,
            fakturOnly = false,
            keyExtractor = { it.product.trim().ifEmpty { it.pcode.trim() } }
        )

        class DimAcc(val displayName: String, var code: String = "", var subtitle: String = "") {
            var omset = 0.0
            var gross = 0.0
            var ret = 0.0
            var carton = 0.0
            val outlets = HashSet<String>()
        }

        val divAccMap = LinkedHashMap<String, DimAcc>()
        val subAccMap = LinkedHashMap<String, DimAcc>()
        val prodAccMap = LinkedHashMap<String, DimAcc>()

        for (r in smScopedRows) {
            val rp = M245AnalyticsEngine.rowOmset(r)
            val ctn = if (r.netCarton.isFinite()) r.netCarton else 0.0
            val divName = StockCardEngine.cleanDivision(r.divisi).ifEmpty { "—" }
            val subName = r.subbrand.trim().ifEmpty { "—" }
            val prodName = r.product.trim().ifEmpty { r.pcode.trim().ifEmpty { "—" } }

            val dAcc = divAccMap.getOrPut(norm(divName)) { DimAcc(divName) }
            dAcc.omset += rp
            dAcc.carton += ctn
            if (r.tt == "F") {
                dAcc.gross += r.amount
                if (r.outletKey.isNotBlank()) dAcc.outlets.add(r.outletKey.trim())
            } else {
                dAcc.ret += kotlin.math.abs(r.amount)
            }

            val sAcc = subAccMap.getOrPut(norm(subName)) { DimAcc(subName, subtitle = divName) }
            sAcc.omset += rp
            sAcc.carton += ctn
            if (r.tt == "F") {
                sAcc.gross += r.amount
                if (r.outletKey.isNotBlank()) sAcc.outlets.add(r.outletKey.trim())
            } else {
                sAcc.ret += kotlin.math.abs(r.amount)
            }

            val pAcc = prodAccMap.getOrPut(norm(prodName)) {
                DimAcc(prodName, code = r.pcode.trim(), subtitle = "$divName · $subName")
            }
            pAcc.omset += rp
            pAcc.carton += ctn
            if (r.tt == "F") {
                pAcc.gross += r.amount
                if (r.outletKey.isNotBlank()) pAcc.outlets.add(r.outletKey.trim())
            } else {
                pAcc.ret += kotlin.math.abs(r.amount)
            }
        }

        // Ensure covered divisions & targeted divisions appear even if actual is 0
        val coverage = StockCardEngine.resolveSalesmanDivisionCoverage(
            salesmanName = row.salesman,
            outletKey = "",
            outletName = "",
            transactions = allRows,
            masterOutlets = allMasterOutlets,
            productMaster = productMasterList
        )
        if (coverage.isFiltered) {
            for (covDiv in coverage.coveredDivisions) {
                val clean = StockCardEngine.cleanDivision(covDiv).ifEmpty { covDiv.trim() }
                val k = norm(clean)
                if (k.isNotEmpty() && k !in divAccMap) {
                    divAccMap[k] = DimAcc(clean)
                }
            }
        }
        for ((k, pair) in divTargetMap) {
            if (k !in divAccMap) divAccMap[k] = DimAcc(pair.first)
        }
        for ((k, pair) in subTargetMap) {
            if (k !in subAccMap) subAccMap[k] = DimAcc(pair.first)
        }
        for ((k, pair) in prodTargetMap) {
            if (k !in prodAccMap) prodAccMap[k] = DimAcc(pair.first)
        }

        fun toGapRows(
            accMap: Map<String, DimAcc>,
            targetMap: Map<String, Pair<String, Double>>,
            benchMap: Map<String, EntityAggregateMetrics>
        ): List<SalesmanOmsetGapRow> {
            return accMap.entries.map { (k, acc) ->
                val tgt = targetMap[k]?.second ?: 0.0
                val hasTgt = tgt > 0.0
                val gap = if (hasTgt) acc.omset - tgt else 0.0
                val need = if (hasTgt && tgt > acc.omset) tgt - acc.omset else 0.0
                val gapPerHk = if (hasTgt && hkCtx.isSinglePeriod && need > 0.0) {
                    need / max(1, hkCtx.remainingHk).toDouble()
                } else 0.0
                val ach = if (hasTgt) (acc.omset / tgt) * 100.0 else 0.0
                val retPct = if (acc.gross > 0.0) (acc.ret / acc.gross) * 100.0 else 0.0
                val d5w = benchMap[acc.displayName]?.delta5wPct
                SalesmanOmsetGapRow(
                    name = acc.displayName,
                    code = acc.code,
                    subtitle = acc.subtitle,
                    actualOmset = acc.omset,
                    targetOmset = tgt,
                    hasTarget = hasTgt,
                    gapOmset = gap,
                    gapPerRemainingHk = gapPerHk,
                    achPct = ach,
                    qtyCarton = acc.carton,
                    oaCount = acc.outlets.size,
                    returnPct = retPct,
                    delta5wPct = d5w,
                    paceStatus = classifyPaceStatus(hasTgt, ach, hkCtx.hkPacePct, d5w)
                )
            }.sortedWith(
                compareByDescending<SalesmanOmsetGapRow> { it.hasTarget }
                    .thenByDescending { it.targetOmset }
                    .thenByDescending { it.actualOmset }
            )
        }

        val divisionGaps = toGapRows(divAccMap, divTargetMap, divAgg)
        val subbrandGaps = toGapRows(subAccMap, subTargetMap, subAgg)
        val productGaps = toGapRows(prodAccMap, prodTargetMap, prodAgg)

        // 3. Evaluate Commercial Programs (Produk Fokus, NPL, Must Have SKU, Program Berjalan) for this salesman
        val linkedByKey = HashMap<String, LinkedSettingTargetEntry>()
        for (tr in matchedTargets) {
            for (le in tr.linkedSettingTargets) {
                if (!le.hasAnyTarget) continue
                val lk = "${le.category.key}|${le.ruleId}"
                val prev = linkedByKey[lk]
                linkedByKey[lk] = if (prev == null) {
                    le
                } else {
                    prev.copy(
                        targetOmset = prev.targetOmset + le.targetOmset,
                        targetCarton = prev.targetCarton + le.targetCarton,
                        targetOa = prev.targetOa + le.targetOa,
                        targetEc = prev.targetEc + le.targetEc,
                        targetRepeatOrder = prev.targetRepeatOrder + le.targetRepeatOrder,
                        targetValue = prev.targetValue + le.targetValue
                    )
                }
            }
        }
        val soldPcodes = smScopedRows.filter { it.tt == "F" }.map { it.pcode.trim().uppercase(Locale.ROOT) }.filter { it.isNotEmpty() }.toSet()
        val soldNames = smScopedRows.filter { it.tt == "F" }.map { norm(it.product) }.filter { it.isNotEmpty() }.toSet()

        val programEvals = ArrayList<SalesmanProgramEvalRow>()

        // 3a. Produk Fokus (Single Source of Truth: Target Setting overrides legacy rule numbers; never doubles)
        for (fr in ruleSet.activeFocusRules) {
            if (fr.salesman.isNotBlank() && norm(fr.salesman) != smNorm) continue
            val matched = filterRowsForProductRule(smScopedRows, fr.divisi, fr.subbrands, fr.products)
            val m = computeProgramMetrics(matched)
            val linked = linkedByKey["${LinkedSettingCategory.PRODUK_FOKUS.key}|${fr.id}"]
            val tgtOms = if (linked != null) linked.targetOmset else fr.targetOmset
            val tgtOa = if (linked != null) linked.targetOa.roundToInt() else fr.targetOa
            val tgtEc = linked?.targetEc ?: 0.0
            val tgtCtn = if (linked != null) linked.targetCarton else fr.targetCarton
            val ach = computeCombinedProgramAch(m.omset, tgtOms, m.oa, tgtOa, m.ec, tgtEc, m.carton, tgtCtn)
            val hasTgt = tgtOms > 0.0 || tgtOa > 0 || tgtEc > 0.0 || tgtCtn > 0.0
            val unsold = findUnsoldSkusForRule(fr.divisi, fr.subbrands, fr.products, productMasterList, soldPcodes, soldNames, coverage)
            programEvals.add(
                SalesmanProgramEvalRow(
                    category = SalesmanProgramCategory.PRODUK_FOKUS,
                    ruleId = fr.id,
                    ruleName = fr.name.ifBlank { "Produk Fokus" },
                    actualOmset = m.omset,
                    targetOmset = tgtOms,
                    gapOmset = if (tgtOms > 0.0) m.omset - tgtOms else 0.0,
                    actualOa = m.oa,
                    targetOa = tgtOa,
                    gapOa = if (tgtOa > 0) m.oa - tgtOa else 0,
                    actualEc = m.ec,
                    targetEc = tgtEc,
                    actualCarton = m.carton,
                    targetCarton = tgtCtn,
                    extraSummary = "${M245Formatters.fmtDec1(m.carton)} Ktn · ${m.oa} OA",
                    achPct = ach,
                    hasTarget = hasTgt,
                    paceStatus = classifyPaceStatus(hasTgt, ach, hkCtx.hkPacePct, null),
                    unsoldSkus = unsold
                )
            )
        }

        // 3b. NPL (Single Source of Truth: Target Setting overrides legacy rule numbers; never doubles)
        for (nr in ruleSet.activeNplRules) {
            if (nr.salesman.isNotBlank() && norm(nr.salesman) != smNorm) continue
            val matched = filterRowsForProductRule(smScopedRows, nr.divisi, nr.subbrands, nr.products)
            val m = computeProgramMetrics(matched)
            val linked = linkedByKey["${LinkedSettingCategory.NPL.key}|${nr.id}"]
            val tgtOms = linked?.targetOmset ?: 0.0
            val tgtOa = if (linked != null) linked.targetOa.roundToInt() else nr.targetOa
            val tgtEc = linked?.targetEc ?: 0.0
            val tgtCtn = if (linked != null) linked.targetCarton else nr.targetCarton
            val tgtRo = if (linked != null) linked.targetRepeatOrder else nr.targetRepeatOrder
            val ach = computeCombinedProgramAch(m.omset, tgtOms, m.oa, tgtOa, m.ec, tgtEc, m.carton, tgtCtn)
            val hasTgt = tgtOms > 0.0 || tgtOa > 0 || tgtEc > 0.0 || tgtCtn > 0.0 || tgtRo > 0
            val unsold = findUnsoldSkusForRule(nr.divisi, nr.subbrands, nr.products, productMasterList, soldPcodes, soldNames, coverage)
            val roText = if (tgtRo > 0) "RO ${m.repeatOrder}/$tgtRo" else "RO ${m.repeatOrder}"
            programEvals.add(
                SalesmanProgramEvalRow(
                    category = SalesmanProgramCategory.NPL,
                    ruleId = nr.id,
                    ruleName = nr.name.ifBlank { "NPL" },
                    actualOmset = m.omset,
                    targetOmset = tgtOms,
                    gapOmset = if (tgtOms > 0.0) m.omset - tgtOms else 0.0,
                    actualOa = m.oa,
                    targetOa = tgtOa,
                    gapOa = if (tgtOa > 0) m.oa - tgtOa else 0,
                    actualEc = m.ec,
                    targetEc = tgtEc,
                    actualCarton = m.carton,
                    targetCarton = tgtCtn,
                    extraSummary = "$roText · ${M245Formatters.fmtDec1(m.carton)} Ktn",
                    achPct = ach,
                    hasTarget = hasTgt,
                    paceStatus = classifyPaceStatus(hasTgt, ach, hkCtx.hkPacePct, null),
                    unsoldSkus = unsold
                )
            )
        }

        // 3c. Must Have SKU
        for (mr in ruleSet.activeMustHaveRules) {
            if (mr.salesman.isNotBlank() && norm(mr.salesman) != smNorm) continue
            val slotProds = mr.slots.flatMap { it.products }.toSet()
            val slotSubs = mr.slots.flatMap { it.subbrands }.toSet()
            val matched = filterRowsForProductRule(smScopedRows, emptySet(), slotSubs, slotProds)
            val m = computeProgramMetrics(matched)
            val fulfilledSlots = mr.slots.count { slot ->
                val sMatched = filterRowsForProductRule(smScopedRows, emptySet(), slot.subbrands, slot.products)
                sMatched.any { it.tt == "F" }
            }
            val reqSlots = max(1, mr.slots.size)
            val compliancePct = (fulfilledSlots.toDouble() / reqSlots.toDouble()) * 100.0
            val ach = if (mr.targetCompliancePct > 0.0) (compliancePct / mr.targetCompliancePct) * 100.0 else compliancePct
            val unsold = findUnsoldSkusForRule(emptySet(), slotSubs, slotProds, productMasterList, soldPcodes, soldNames, coverage)
            programEvals.add(
                SalesmanProgramEvalRow(
                    category = SalesmanProgramCategory.MUST_HAVE,
                    ruleId = mr.id,
                    ruleName = mr.name.ifBlank { "Must Have SKU" },
                    actualOmset = m.omset,
                    actualOa = m.oa,
                    actualCarton = m.carton,
                    extraSummary = "Slot terpenuhi $fulfilledSlots/$reqSlots (${M245Formatters.pct(compliancePct)})",
                    achPct = ach,
                    hasTarget = true,
                    paceStatus = classifyPaceStatus(true, ach, 100.0, null),
                    unsoldSkus = unsold
                )
            )
        }

        // 3d. Program Berjalan
        for (pr in ruleSet.activePromoRules) {
            if (pr.salesman.isNotBlank() && norm(pr.salesman) != smNorm) continue
            val matched = filterRowsForProductRule(smScopedRows, pr.divisi, pr.subbrands, pr.products)
            val m = computeProgramMetrics(matched)
            val linked = linkedByKey["${LinkedSettingCategory.PROGRAM_BERJALAN.key}|${pr.id}"]
            val tgtOms = linked?.targetOmset ?: 0.0
            val tgtOa = linked?.targetOa?.roundToInt() ?: 0
            val tgtEc = linked?.targetEc ?: 0.0
            val tgtCtn = linked?.targetCarton ?: 0.0
            val ach = computeCombinedProgramAch(m.omset, tgtOms, m.oa, tgtOa, m.ec, tgtEc, m.carton, tgtCtn)
            val hasTgt = tgtOms > 0.0 || tgtOa > 0 || tgtEc > 0.0 || tgtCtn > 0.0
            programEvals.add(
                SalesmanProgramEvalRow(
                    category = SalesmanProgramCategory.PROGRAM_BERJALAN,
                    ruleId = pr.id,
                    ruleName = pr.name.ifBlank { "Program Berjalan" },
                    actualOmset = m.omset,
                    targetOmset = tgtOms,
                    gapOmset = if (tgtOms > 0.0) m.omset - tgtOms else 0.0,
                    actualOa = m.oa,
                    targetOa = tgtOa,
                    gapOa = if (tgtOa > 0) m.oa - tgtOa else 0,
                    actualEc = m.ec,
                    targetEc = tgtEc,
                    actualCarton = m.carton,
                    extraSummary = "${m.oa} OA ikut · ${M245Formatters.fmtDec1(m.carton)} Ktn",
                    achPct = ach,
                    hasTarget = hasTgt,
                    paceStatus = classifyPaceStatus(hasTgt, ach, hkCtx.hkPacePct, null)
                )
            )
        }

        // 3e. KPI Dinamis (Studio KPI — single source of truth via Target Setting)
        for (dr in ruleSet.activeDynamicKpiRules) {
            if (!dr.showInSalesmanIntel) continue
            if (dr.salesman.isNotBlank() && norm(dr.salesman) != smNorm) continue
            val eval = DynamicKpiRuleEngine.evaluateRule(
                rule = dr,
                allTransactions = smScopedRows,
                masterOutlets = allMasterOutlets,
                catalog = com.example.domain.settings.SharedCatalog(),
                hkConfig = hkConfig,
                activeTargetRules = matchedTargets,
                overrideSalesman = row.salesman
            )
            val hasTgt = eval.targetValue > 0.0
            val ach = if (hasTgt) eval.achievement.pct else eval.overallPct
            val actualTxt = DynamicKpiRuleEngine.formatMetricValue(dr.primaryMetric, eval.actualValue)
            val targetTxt = if (hasTgt) " / ${DynamicKpiRuleEngine.formatMetricValue(dr.primaryMetric, eval.targetValue)}" else ""
            val qualifyTxt = "${eval.qualifiedOutletsCount}/${eval.baseOutletCount} toko lulus"
            programEvals.add(
                SalesmanProgramEvalRow(
                    category = SalesmanProgramCategory.DYNAMIC_KPI,
                    ruleId = dr.id,
                    ruleName = dr.name.ifBlank { "KPI Dinamis" },
                    actualOmset = eval.actualOmset,
                    targetOmset = if (dr.primaryMetric == DynamicKpiMetric.OMSET_RP) eval.targetValue else 0.0,
                    gapOmset = if (dr.primaryMetric == DynamicKpiMetric.OMSET_RP && hasTgt) eval.actualOmset - eval.targetValue else 0.0,
                    actualOa = eval.actualOa,
                    targetOa = if (dr.primaryMetric == DynamicKpiMetric.OA || dr.primaryMetric == DynamicKpiMetric.QUALIFIED_OUTLETS) eval.targetValue.roundToInt() else 0,
                    gapOa = if ((dr.primaryMetric == DynamicKpiMetric.OA || dr.primaryMetric == DynamicKpiMetric.QUALIFIED_OUTLETS) && hasTgt) {
                        eval.actualValue.roundToInt() - eval.targetValue.roundToInt()
                    } else 0,
                    actualEc = eval.actualEc,
                    targetEc = if (dr.primaryMetric == DynamicKpiMetric.EC) eval.targetValue else 0.0,
                    actualCarton = eval.actualCarton,
                    targetCarton = if (dr.primaryMetric == DynamicKpiMetric.CARTON) eval.targetValue else 0.0,
                    extraSummary = "${dr.primaryMetric.label}: $actualTxt$targetTxt · $qualifyTxt",
                    achPct = ach,
                    hasTarget = hasTgt,
                    paceStatus = classifyPaceStatus(hasTgt, ach, hkCtx.hkPacePct, null)
                )
            )
        }

        // 4. Period 4-4-5 Trend (from allRows for this salesman so user sees full trend across periods)
        val periodMap = HashMap<String, Double>()
        for (r in smAllRows) {
            val p = M245Formatters.normalizeFiscalPeriod(r.periode)
            if (p.isNotEmpty()) {
                periodMap[p] = (periodMap[p] ?: 0.0) + M245AnalyticsEngine.rowOmset(r)
            }
        }
        val periodTrend = periodMap.entries
            .sortedWith(
                compareBy<Map.Entry<String, Double>> {
                    it.key.removePrefix("P").toIntOrNull() ?: Int.MAX_VALUE
                }.thenBy { it.key }
            )
            .takeLast(8)
            .map { (p, v) -> TrendPoint(key = p, label = p, value = v) }

        // 5. Outlets Bought vs Unbought (DMP)
        val (_, outletBenchMap) = AggregateBenchmarkEngine.computeWithEntityBreakdown(
            allRows = allRows,
            filteredRows = smScopedRows,
            globalFilter = filterState,
            localFilter = smFilterForBench,
            fakturOnly = false,
            keyExtractor = { it.outletKey.trim() }
        )

        class OutAcc(val key: String, val no: String, val name: String, val rayon: String, val tipe: String) {
            var omset = 0.0
            var carton = 0.0
            val invoices = HashSet<String>()
            var lastDay = ""
        }
        val boughtMap = LinkedHashMap<String, OutAcc>()
        for (r in smScopedRows) {
            val key = r.outletKey.trim()
            if (key.isEmpty()) continue
            val acc = boughtMap.getOrPut(key) {
                OutAcc(
                    key = key,
                    no = r.outletNo.trim(),
                    name = r.outlet.ifBlank { key },
                    rayon = r.rayon.ifBlank { "—" },
                    tipe = r.tipe.ifBlank { "—" }
                )
            }
            acc.omset += M245AnalyticsEngine.rowOmset(r)
            if (r.netCarton.isFinite()) acc.carton += r.netCarton
            if (r.tt == "F" && r.invoice.isNotBlank()) acc.invoices.add(r.invoice.trim())
            if (r.day.trim() > acc.lastDay) acc.lastDay = r.day.trim()
        }
        val boughtOutlets = boughtMap.values.map { acc ->
            SalesmanOutletDetailRow(
                outletKey = acc.key,
                outletNo = acc.no,
                outletName = acc.name,
                rayon = acc.rayon,
                tipe = acc.tipe,
                omset = acc.omset,
                qtyCarton = acc.carton,
                invoiceCount = acc.invoices.size,
                delta5wPct = outletBenchMap[acc.key]?.delta5wPct,
                lastOrderDate = acc.lastDay,
                isActiveBuyer = true
            )
        }.sortedByDescending { it.omset }

        val boughtKeys = boughtMap.keys
        val seenUnbought = HashSet<String>()
        val unboughtOutlets = ArrayList<SalesmanOutletDetailRow>()
        for (o in allMasterOutlets) {
            if (norm(o.salesman) != smNorm) continue
            if (!UnifiedFilterEngine.matchOutlet(o, filterState, salesmanLocal)) continue
            val key = o.outletKey.ifBlank { o.outletNo.ifBlank { o.outlet } }.trim()
            if (key.isEmpty() || key in boughtKeys || !seenUnbought.add(key)) continue
            unboughtOutlets.add(
                SalesmanOutletDetailRow(
                    outletKey = key,
                    outletNo = o.outletNo.trim(),
                    outletName = o.outlet.ifBlank { key },
                    rayon = o.rayon.ifBlank { "—" },
                    tipe = o.tipe.ifBlank { "—" },
                    isActiveBuyer = false
                )
            )
        }
        unboughtOutlets.sortWith(compareBy<SalesmanOutletDetailRow> { it.rayon }.thenBy { it.outletName })

        // 6. Incentive label detail
        val repeatOrderCount = smScopedRows.filter { it.tt == "F" && it.outletKey.isNotBlank() && it.invoice.isNotBlank() }
            .groupBy { it.outletKey.trim() }
            .values
            .count { list -> list.map { it.invoice.trim() }.distinct().size >= 2 }
        val (estIncentiveRp, incentiveDetail) = evaluateEstimatedIncentive(
            salesman = row.salesman,
            actualOmset = row.omset,
            targetOmset = row.targetOmset,
            achPct = row.achPct,
            oa = row.oa,
            ec = row.efektifCall,
            ipt = row.ipt,
            hhtPct = row.hhtCoveragePct,
            vir = row.vir,
            qtyCarton = row.qtyCarton,
            repeatOrderCount = repeatOrderCount,
            activeIncentiveRules = ruleSet.activeIncentiveRules,
            minDay = hkCtx.minDay,
            maxDay = hkCtx.maxDay
        )

        return SalesmanProfileDetail(
            salesman = row.salesman,
            salesTeam = row.salesTeam,
            coverageLabel = row.coverageLabel,
            rayonLabel = row.rayonLabel,
            filterSummary = filterSummary,
            isSinglePeriodScope = hkCtx.isSinglePeriod,
            periodCount = hkCtx.periodCount,
            row = row,
            elapsedHk = hkCtx.elapsedHk,
            workingDaysHk = hkCtx.workingDaysHk,
            remainingHk = hkCtx.remainingHk,
            hkPacePct = hkCtx.hkPacePct,
            projectedEomOmset = row.projectedEomOmset,
            avgPerPeriodOmset = row.omset / hkCtx.periodCount.toDouble(),
            estimatedIncentiveRp = estIncentiveRp,
            incentiveDetailLabel = incentiveDetail,
            qualityMetrics = qualityMetrics,
            divisionGaps = divisionGaps,
            subbrandGaps = subbrandGaps,
            productGaps = productGaps,
            programEvals = programEvals,
            periodTrend = periodTrend,
            unboughtOutlets = unboughtOutlets,
            boughtOutlets = boughtOutlets
        )
    }

    private data class ProgMetrics(
        val omset: Double,
        val carton: Double,
        val oa: Int,
        val ec: Double,
        val repeatOrder: Int
    )

    private fun filterRowsForProductRule(
        rows: List<TransactionEntity>,
        divisi: Set<String>,
        subbrands: Set<String>,
        products: Set<String>
    ): List<TransactionEntity> {
        val normDivs = divisi.map { norm(StockCardEngine.cleanDivision(it).ifEmpty { it }) }.filter { it.isNotEmpty() }.toSet()
        val normSubs = subbrands.map { norm(it) }.filter { it.isNotEmpty() }.toSet()
        val normProds = products.map { norm(it) }.filter { it.isNotEmpty() }.toSet()
        return rows.filter { r ->
            val dOk = normDivs.isEmpty() || norm(StockCardEngine.cleanDivision(r.divisi).ifEmpty { r.divisi }) in normDivs
            val sOk = normSubs.isEmpty() || norm(r.subbrand) in normSubs
            val pOk = normProds.isEmpty() || norm(r.product) in normProds || norm(r.pcode) in normProds
            dOk && sOk && pOk
        }
    }

    private fun computeProgramMetrics(rows: List<TransactionEntity>): ProgMetrics {
        var omset = 0.0
        var carton = 0.0
        val hkDays = HashSet<String>()
        val outlets = HashSet<String>()
        val calls = HashSet<String>()
        val invPerOutlet = HashMap<String, HashSet<String>>()
        for (r in rows) {
            omset += M245AnalyticsEngine.rowOmset(r)
            if (r.netCarton.isFinite()) carton += r.netCarton
            if (r.tt == "F") {
                val d = r.day.trim()
                val o = r.outletKey.trim()
                if (d.isNotEmpty()) hkDays.add(d)
                if (o.isNotEmpty()) {
                    outlets.add(o)
                    if (d.isNotEmpty()) calls.add("$d|$o")
                    if (r.invoice.isNotBlank()) invPerOutlet.getOrPut(o) { HashSet() }.add(r.invoice.trim())
                }
            }
        }
        val ec = if (hkDays.isNotEmpty()) calls.size.toDouble() / hkDays.size.toDouble() else 0.0
        val ro = invPerOutlet.values.count { it.size >= 2 }
        return ProgMetrics(omset = omset, carton = carton, oa = outlets.size, ec = ec, repeatOrder = ro)
    }

    private fun computeCombinedProgramAch(
        actualOmset: Double,
        targetOmset: Double,
        actualOa: Int,
        targetOa: Int,
        actualEc: Double,
        targetEc: Double,
        actualCarton: Double,
        targetCarton: Double
    ): Double {
        val parts = ArrayList<Double>()
        if (targetOmset > 0.0) parts.add((actualOmset / targetOmset) * 100.0)
        if (targetOa > 0) parts.add((actualOa.toDouble() / targetOa.toDouble()) * 100.0)
        if (targetEc > 0.0) parts.add((actualEc / targetEc) * 100.0)
        if (targetCarton > 0.0) parts.add((actualCarton / targetCarton) * 100.0)
        return if (parts.isEmpty()) 0.0 else parts.average()
    }

    private fun findUnsoldSkusForRule(
        divisi: Set<String>,
        subbrands: Set<String>,
        products: Set<String>,
        productMasterList: List<ProductMasterEntity>,
        soldPcodes: Set<String>,
        soldNames: Set<String>,
        coverage: SalesmanDivisionCoverage
    ): List<String> {
        val result = LinkedHashSet<String>()
        if (products.isNotEmpty()) {
            for (p in products) {
                val pNorm = norm(p)
                if (pNorm.isNotEmpty() && pNorm !in soldNames && p.trim().uppercase(Locale.ROOT) !in soldPcodes) {
                    result.add(p.trim())
                }
            }
        } else if (productMasterList.isNotEmpty() && (divisi.isNotEmpty() || subbrands.isNotEmpty())) {
            val normDivs = divisi.map { norm(StockCardEngine.cleanDivision(it).ifEmpty { it }) }.filter { it.isNotEmpty() }.toSet()
            val normSubs = subbrands.map { norm(it) }.filter { it.isNotEmpty() }.toSet()
            for (pm in productMasterList) {
                if (coverage.isFiltered && !coverage.matchesDivision(pm.divisi)) continue
                val dOk = normDivs.isEmpty() || norm(StockCardEngine.cleanDivision(pm.divisi).ifEmpty { pm.divisi }) in normDivs
                val sOk = normSubs.isEmpty() || norm(pm.subbrand) in normSubs
                if (!dOk || !sOk) continue
                val pc = pm.pcode.trim().uppercase(Locale.ROOT)
                val nm = norm(pm.productName)
                if ((pc.isEmpty() || pc !in soldPcodes) && (nm.isEmpty() || nm !in soldNames)) {
                    result.add(pm.productName.trim().ifBlank { pm.pcode.trim() })
                }
            }
        }
        return result.take(12)
    }

    fun formatBriefingWhatsApp(
        detail: SalesmanProfileDetail,
        mode: SalesmanBriefingMode
    ): String {
        val r = detail.row
        val sb = StringBuilder()
        val headerTitle = if (mode == SalesmanBriefingMode.RINGKAS_PAGI) {
            "BRIEFING PAGI SALESMAN"
        } else {
            "EVALUASI & COACHING SALESMAN"
        }
        sb.append("*").append(headerTitle).append("*\n")
        sb.append("Salesman: *").append(detail.salesman).append("*")
        if (detail.salesTeam.isNotBlank()) sb.append(" (").append(detail.salesTeam).append(")")
        sb.append("\n")
        sb.append("Coveran: ").append(detail.coverageLabel).append(" · Rayon: ").append(detail.rayonLabel).append("\n")
        sb.append("Periode: ").append(detail.filterSummary)
        if (detail.isSinglePeriodScope) {
            sb.append(" · HK ").append(detail.elapsedHk).append("/").append(detail.workingDaysHk)
                .append(" (Sisa ").append(detail.remainingHk).append(" HK)")
        }
        sb.append("\n")

        // 1. Target & Pace
        sb.append("\n*1. TARGET & PACE*\n")
        sb.append("• Omset Netto: *").append(M245Formatters.compactRp(r.omset)).append("* (")
            .append(M245Formatters.fmtDec1(r.qtyCarton)).append(" Ktn)\n")
        if (r.hasTarget) {
            val gapSign = if (r.gapOmset >= 0) "+" else "-"
            sb.append("• Target: ").append(M245Formatters.compactRp(r.targetOmset))
                .append(" · Ach *").append(M245Formatters.pct(r.achPct)).append("* [")
                .append(r.paceStatus.label).append("]\n")
            sb.append("• Gap Total: ").append(gapSign).append(M245Formatters.compactRp(kotlin.math.abs(r.gapOmset)))
            if (detail.isSinglePeriodScope && r.gapPerRemainingHk > 0.0) {
                sb.append(" · Butuh *").append(M245Formatters.compactRp(r.gapPerRemainingHk)).append("/HK*")
            }
            sb.append("\n")
            if (mode == SalesmanBriefingMode.EVALUASI_LENGKAP && detail.isSinglePeriodScope) {
                sb.append("• Proyeksi EOM: ").append(M245Formatters.compactRp(detail.projectedEomOmset)).append("\n")
            }
        } else {
            r.delta5wPct?.let {
                sb.append("• Tren vs 5W: *").append(String.format(Locale.US, "%+.1f%%", it)).append("* [")
                    .append(r.paceStatus.label).append("]\n")
            }
        }
        if (mode == SalesmanBriefingMode.EVALUASI_LENGKAP && detail.estimatedIncentiveRp > 0.0) {
            sb.append("• Est. Insentif: *").append(M245Formatters.compactRp(detail.estimatedIncentiveRp)).append("*")
            if (detail.incentiveDetailLabel.isNotBlank()) sb.append(" (").append(detail.incentiveDetailLabel).append(")")
            sb.append("\n")
        }

        // 2. Kualitas Order (EC, IPT, HHT, VIR, Drop Size, Retur)
        sb.append("\n*2. KUALITAS EKSEKUSI*\n")
        sb.append("• Coverage HHT: *").append(M245Formatters.pct(r.hhtCoveragePct)).append("* (")
            .append(r.oa).append("/").append(r.dmpCount).append(" DMP · Belum Beli: ")
            .append(r.notYetCount).append(")\n")
        sb.append("• EC: *").append(M245Formatters.fmtDec1(r.efektifCall))
            .append("* · IPT: *").append(M245Formatters.fmtDec1(r.ipt))
            .append("* · VIR: *").append(String.format(Locale.US, "%.2fx", r.vir)).append("*\n")
        sb.append("• Drop Size: ").append(M245Formatters.compactRp(r.dropSizeRp, false))
            .append(" (").append(M245Formatters.fmtDec1(r.dropSizeCarton)).append(" Ktn)")
        if (r.returnPct >= 2.0 || mode == SalesmanBriefingMode.EVALUASI_LENGKAP) {
            sb.append(" · Retur: *").append(M245Formatters.pct(r.returnPct)).append("*")
        }
        sb.append("\n")

        // 3. Gap Divisi / Subbrand (Evaluasi Lengkap)
        if (mode == SalesmanBriefingMode.EVALUASI_LENGKAP && detail.divisionGaps.isNotEmpty()) {
            sb.append("\n*3. OMSET & GAP PER DIVISI*\n")
            detail.divisionGaps.take(6).forEach { d ->
                sb.append("• ").append(d.name).append(": ").append(M245Formatters.compactRp(d.actualOmset, false))
                if (d.hasTarget) {
                    val sign = if (d.gapOmset >= 0) "+" else "-"
                    sb.append(" / ").append(M245Formatters.compactRp(d.targetOmset, false))
                        .append(" (*").append(M245Formatters.pct(d.achPct)).append("*, Gap ")
                        .append(sign).append(M245Formatters.compactRp(kotlin.math.abs(d.gapOmset), false)).append(")")
                }
                sb.append("\n")
            }
        }

        // 4. NPL & Produk Fokus
        if (detail.programEvals.isNotEmpty()) {
            val secNum = if (mode == SalesmanBriefingMode.EVALUASI_LENGKAP) 4 else 3
            sb.append("\n*").append(secNum).append(". FOKUS, NPL & PROGRAM*\n")
            detail.programEvals.take(6).forEach { p ->
                sb.append("• [").append(p.category.label).append("] ").append(p.ruleName).append(": ")
                if (p.targetOmset > 0.0) {
                    sb.append(M245Formatters.compactRp(p.actualOmset, false))
                        .append("/").append(M245Formatters.compactRp(p.targetOmset, false))
                        .append(" (*").append(M245Formatters.pct(p.achPct)).append("*)")
                } else if (p.targetOa > 0) {
                    sb.append(p.actualOa).append("/").append(p.targetOa).append(" OA (*")
                        .append(M245Formatters.pct(p.achPct)).append("*)")
                } else {
                    sb.append(p.extraSummary)
                }
                if (p.unsoldSkus.isNotEmpty()) {
                    sb.append(" | Belum jalan: ").append(p.unsoldSkus.take(2).joinToString(", "))
                }
                sb.append("\n")
            }
        }

        // 5. Top Outlet Turun (Evaluasi Lengkap)
        if (mode == SalesmanBriefingMode.EVALUASI_LENGKAP) {
            val fallingOutlets = detail.boughtOutlets.filter { (it.delta5wPct ?: 0.0) <= -10.0 }
                .sortedBy { it.delta5wPct ?: 0.0 }
                .take(5)
            if (fallingOutlets.isNotEmpty()) {
                sb.append("\n*OUTLET TURUN (PRIORITAS FOLLOW-UP)*\n")
                fallingOutlets.forEachIndexed { i, o ->
                    sb.append(i + 1).append(". ").append(o.outletName)
                        .append(" (").append(o.rayon).append(") · ")
                        .append(String.format(Locale.US, "%.0f%%", o.delta5wPct ?: 0.0)).append("\n")
                }
            }
        }

        // 6. Top 10 Outlet Belum Beli
        if (detail.unboughtOutlets.isNotEmpty()) {
            sb.append("\n*TARGET KUNJUNGAN — OUTLET BELUM BELI (")
                .append(detail.unboughtOutlets.size).append(")*\n")
            detail.unboughtOutlets.take(10).forEachIndexed { idx, o ->
                sb.append(idx + 1).append(". ").append(o.outletName)
                if (o.rayon.isNotBlank() && o.rayon != "—") sb.append(" — ").append(o.rayon)
                sb.append("\n")
            }
            if (detail.unboughtOutlets.size > 10) {
                sb.append("...dan ").append(detail.unboughtOutlets.size - 10).append(" outlet lainnya di aplikasi.\n")
            }
        }

        sb.append("\nSemangat kejar target hari ini! 💪")
        return sb.toString()
    }
}
