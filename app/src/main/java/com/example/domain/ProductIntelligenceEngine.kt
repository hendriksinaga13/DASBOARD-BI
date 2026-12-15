package com.example.domain

import com.example.data.local.OutletMasterEntity
import com.example.data.local.ProductMasterEntity
import com.example.data.local.TransactionEntity
import java.util.Locale
import kotlin.math.abs

/**
 * Mesin Analisis Portofolio Produk FMCG (v6.29-native):
 * - Penetrasi OA berbasis Total Master DMP (fallback OA Aktif jika DMP kosong)
 * - Klasifikasi Pareto ABC (80% / 15% / 5%)
 * - Status Momentum Δ vs 5W/Mgg (+5% Naik, -5% Turun) dengan pendamping 13W & LM
 * - Monitoring Retur per SKU (≥2% Waspada, ≥5% Kritis)
 * - Hirarki Divisi -> Subbrand -> SKU
 * - Deteksi SKU Belum Terjual dari Master Produk (mengikuti Coveran Divisi Salesman)
 * - Penanda Program Otomatis (FOKUS, NPL, MUST-HAVE)
 */
object ProductIntelligenceEngine {

    const val RETURN_WARNING_PCT = 2.0
    const val RETURN_CRITICAL_PCT = 5.0
    const val TREND_THRESHOLD_PCT = 5.0

    data class PortfolioResult(
        val productTable: List<ProductContributionRow>,
        val divisionSummaries: List<ProductGroupSummaryRow>,
        val subbrandSummaries: List<ProductGroupSummaryRow>,
        val zeroSalesProducts: List<ZeroSalesProductRow>,
        val portfolioKpi: ProductPortfolioKpi
    )

    fun classifyReturnStatus(returnPct: Double): ProductReturnStatus = when {
        returnPct >= RETURN_CRITICAL_PCT -> ProductReturnStatus.KRITIS
        returnPct >= RETURN_WARNING_PCT -> ProductReturnStatus.WASPADA
        else -> ProductReturnStatus.NORMAL
    }

    fun classifyTrendStatus(delta5wPct: Double?, avg5wOmset: Double, currentOmset: Double): ProductTrendStatus {
        return when {
            delta5wPct == null -> if (avg5wOmset <= 0.0 && currentOmset > 0.0) ProductTrendStatus.BARU else ProductTrendStatus.STABIL
            delta5wPct >= TREND_THRESHOLD_PCT -> ProductTrendStatus.NAIK
            delta5wPct <= -TREND_THRESHOLD_PCT -> ProductTrendStatus.TURUN
            else -> ProductTrendStatus.STABIL
        }
    }

    fun computePortfolio(
        allRows: List<TransactionEntity>,
        productScopedRows: List<TransactionEntity>,
        allMasterOutlets: List<OutletMasterEntity>,
        productMasterList: List<ProductMasterEntity>,
        allowedSalesmen: Set<String>,
        filterState: FilterState,
        productLocal: LocalFilterState,
        productAggMap: Map<String, EntityAggregateMetrics>,
        programRules: ProductProgramRuleSet
    ): PortfolioResult {
        val scopedMasterOutlets = resolveScopedMasterOutlets(
            allMasterOutlets = allMasterOutlets,
            allowedSalesmen = allowedSalesmen,
            filterState = filterState,
            productLocal = productLocal
        )
        val dmpBaseCount = scopedMasterOutlets.size

        val periodActiveOutletKeys = HashSet<String>()
        var totalGrossOmset = 0.0
        var totalReturnAmount = 0.0
        var totalNetOmset = 0.0

        for (r in productScopedRows) {
            val oms = M245AnalyticsEngine.rowOmset(r)
            totalNetOmset += oms
            if (r.tt == "F") {
                val g = if (r.amount != 0.0) abs(r.amount) else abs(oms)
                totalGrossOmset += g
                val ok = r.outletKey.trim()
                if (ok.isNotEmpty()) periodActiveOutletKeys.add(ok)
            } else if (r.tt == "R") {
                val ret = if (r.amount != 0.0) abs(r.amount) else abs(oms)
                totalReturnAmount += ret
            }
        }

        val activeOaBaseCount = periodActiveOutletKeys.size
        val usesDmpBasis = dmpBaseCount > 0
        val penetrationDenominator = if (usesDmpBasis) dmpBaseCount else activeOaBaseCount

        val masterByPcode = productMasterList.associateBy { it.pcode.trim().uppercase(Locale.ROOT) }
        val masterByName = productMasterList.associateBy { it.productName.trim().lowercase(Locale.ROOT) }

        class SkuAcc(
            val skuKey: String,
            val pcode: String,
            val product: String,
            val subbrand: String,
            val divisi: String,
            val kemasan: String
        ) {
            var omset = 0.0
            var grossOmset = 0.0
            var returnAmount = 0.0
            var netCarton = 0.0
            var fakturCarton = 0.0
            var lineCount = 0
            var hasFaktur = false
            val fakturOutlets = HashSet<String>()
        }

        val skuMap = HashMap<String, SkuAcc>()
        val activeFakturPcodes = HashSet<String>()
        val activeFakturNames = HashSet<String>()

        for (r in productScopedRows) {
            val skuKey = skuKeyOf(r.pcode, r.product)
            if (skuKey.isEmpty()) continue
            val master = masterByPcode[r.pcode.trim().uppercase(Locale.ROOT)]
                ?: masterByName[r.product.trim().lowercase(Locale.ROOT)]
            val acc = skuMap.getOrPut(skuKey) {
                val cleanDiv = StockCardEngine.cleanDivision(r.divisi)
                    .ifEmpty { StockCardEngine.cleanDivision(master?.divisi) }
                    .ifEmpty { "—" }
                val cleanSub = r.subbrand.trim().takeIf { it.isNotEmpty() && it != "—" }
                    ?: master?.subbrand?.trim()?.takeIf { it.isNotEmpty() && it != "—" }
                    ?: "—"
                val cleanKem = r.kemasan.trim().ifBlank { master?.kemasan?.trim().orEmpty() }
                SkuAcc(
                    skuKey = skuKey,
                    pcode = r.pcode.trim(),
                    product = r.product.trim().ifBlank { master?.productName?.trim().orEmpty().ifBlank { skuKey } },
                    subbrand = cleanSub,
                    divisi = cleanDiv,
                    kemasan = cleanKem
                )
            }
            val oms = M245AnalyticsEngine.rowOmset(r)
            acc.omset += oms
            if (r.netCarton.isFinite()) acc.netCarton += r.netCarton
            acc.lineCount++
            if (r.tt == "F") {
                acc.hasFaktur = true
                val g = if (r.amount != 0.0) abs(r.amount) else abs(oms)
                acc.grossOmset += g
                if (r.qtyCarton.isFinite()) acc.fakturCarton += abs(r.qtyCarton)
                val ok = r.outletKey.trim()
                if (ok.isNotEmpty()) acc.fakturOutlets.add(ok)
                if (r.pcode.isNotBlank()) activeFakturPcodes.add(r.pcode.trim().uppercase(Locale.ROOT))
                if (r.product.isNotBlank()) activeFakturNames.add(r.product.trim().lowercase(Locale.ROOT))
            } else if (r.tt == "R") {
                val ret = if (r.amount != 0.0) abs(r.amount) else abs(oms)
                acc.returnAmount += ret
            }
        }

        val sortedAccs = skuMap.values.sortedByDescending { it.omset }
        val totalPositiveOmset = sortedAccs.sumOf { if (it.omset > 0.0) it.omset else 0.0 }

        var cumulativePositive = 0.0
        var paretoACount = 0
        var paretoAOmset = 0.0

        val productRows = ArrayList<ProductContributionRow>(sortedAccs.size)
        for (acc in sortedAccs) {
            val agg = productAggMap[acc.skuKey]
            val sharePct = if (totalNetOmset > 0.0) (acc.omset / totalNetOmset) * 100.0 else 0.0
            val priorCumPct = if (totalPositiveOmset > 0.0) (cumulativePositive / totalPositiveOmset) * 100.0 else 100.0
            val paretoClass = when {
                acc.omset <= 0.0 -> ParetoClass.C
                priorCumPct < 80.0 -> ParetoClass.A
                priorCumPct < 95.0 -> ParetoClass.B
                else -> ParetoClass.C
            }
            if (acc.omset > 0.0) {
                cumulativePositive += acc.omset
                if (paretoClass == ParetoClass.A) {
                    paretoACount++
                    paretoAOmset += acc.omset
                }
            }
            val cumShareAfter = if (totalPositiveOmset > 0.0) (cumulativePositive / totalPositiveOmset) * 100.0 else 0.0

            val oaCount = acc.fakturOutlets.size
            val penPct = if (penetrationDenominator > 0) (oaCount.toDouble() / penetrationDenominator) * 100.0 else 0.0
            val activePenPct = if (activeOaBaseCount > 0) (oaCount.toDouble() / activeOaBaseCount) * 100.0 else 0.0
            val dropSize = if (oaCount > 0) acc.fakturCarton / oaCount else 0.0
            val retPct = when {
                acc.grossOmset > 0.0 -> (acc.returnAmount / acc.grossOmset) * 100.0
                acc.returnAmount > 0.0 -> 100.0
                else -> 0.0
            }
            val retStatus = classifyReturnStatus(retPct)
            val avg5w = agg?.avg5wOmset ?: 0.0
            val delta5w = agg?.delta5wPct
            val trendStatus = classifyTrendStatus(delta5w, avg5w, acc.omset)
            val tags = matchProgramTags(
                pcode = acc.pcode,
                productName = acc.product,
                subbrand = acc.subbrand,
                divisi = acc.divisi,
                rules = programRules
            )

            productRows.add(
                ProductContributionRow(
                    pcode = acc.pcode,
                    product = acc.product,
                    subbrand = acc.subbrand,
                    divisi = acc.divisi,
                    kemasan = acc.kemasan,
                    qtyCarton = acc.netCarton,
                    omset = acc.omset,
                    sharePct = sharePct,
                    lineCount = acc.lineCount,
                    avg5wOmset = avg5w,
                    avg13wOmset = agg?.avg13wOmset ?: 0.0,
                    avgLmOmset = agg?.avgLmOmset ?: 0.0,
                    delta5wPct = delta5w,
                    deltaLmPct = agg?.deltaLmPct,
                    grossOmset = acc.grossOmset,
                    returnAmount = acc.returnAmount,
                    returnPct = retPct,
                    returnStatus = retStatus,
                    oaCount = oaCount,
                    dmpBaseCount = dmpBaseCount,
                    activeOaBaseCount = activeOaBaseCount,
                    penetrationPct = penPct,
                    activeOaPenetrationPct = activePenPct,
                    usesDmpBasis = usesDmpBasis,
                    dropSizeCarton = dropSize,
                    paretoClass = paretoClass,
                    cumulativeSharePct = cumShareAfter,
                    trendStatus = trendStatus,
                    programTags = tags
                )
            )
        }

        // Division & Subbrand Hierarchy Rollups
        val (_, divisionAggMap) = AggregateBenchmarkEngine.computeWithEntityBreakdown(
            allRows = allRows,
            filteredRows = productScopedRows,
            globalFilter = filterState,
            localFilter = productLocal,
            fakturOnly = false,
            keyExtractor = { StockCardEngine.cleanDivision(it.divisi).ifEmpty { "—" } }
        )
        val (_, subbrandAggMap) = AggregateBenchmarkEngine.computeWithEntityBreakdown(
            allRows = allRows,
            filteredRows = productScopedRows,
            globalFilter = filterState,
            localFilter = productLocal,
            fakturOnly = false,
            keyExtractor = { it.subbrand.trim().ifEmpty { "—" } }
        )

        val divisionSummaries = buildGroupSummaries(
            rows = productScopedRows,
            isDivision = true,
            totalNetOmset = totalNetOmset,
            dmpBaseCount = dmpBaseCount,
            penetrationDenominator = penetrationDenominator,
            usesDmpBasis = usesDmpBasis,
            aggMap = divisionAggMap
        )
        val subbrandSummaries = buildGroupSummaries(
            rows = productScopedRows,
            isDivision = false,
            totalNetOmset = totalNetOmset,
            dmpBaseCount = dmpBaseCount,
            penetrationDenominator = penetrationDenominator,
            usesDmpBasis = usesDmpBasis,
            aggMap = subbrandAggMap
        )

        // Zero-Sales SKUs from Product Master (respecting Salesman Division Coverage + Divisi/Subbrand filters)
        val (zeroSalesProducts, coverageNote) = computeZeroSalesProducts(
            allRows = allRows,
            allMasterOutlets = allMasterOutlets,
            productMasterList = productMasterList,
            activeFakturPcodes = activeFakturPcodes,
            activeFakturNames = activeFakturNames,
            filterState = filterState,
            productLocal = productLocal,
            programRules = programRules
        )

        val activeFakturSkuCount = skuMap.values.count { it.hasFaktur }
        val activeSubbrands = skuMap.values
            .asSequence()
            .filter { it.hasFaktur && it.subbrand.isNotBlank() && it.subbrand != "—" }
            .map { it.subbrand }
            .distinct()
            .count()
        val activeDivisions = skuMap.values
            .asSequence()
            .filter { it.hasFaktur && it.divisi.isNotBlank() && it.divisi != "—" }
            .map { it.divisi }
            .distinct()
            .count()

        val fakturProductRows = productRows.filter { it.oaCount > 0 || it.grossOmset > 0.0 }
        val avgPenetration = if (fakturProductRows.isNotEmpty()) {
            fakturProductRows.sumOf { it.penetrationPct } / fakturProductRows.size
        } else {
            0.0
        }
        val overallReturnPct = when {
            totalGrossOmset > 0.0 -> (totalReturnAmount / totalGrossOmset) * 100.0
            totalReturnAmount > 0.0 -> 100.0
            else -> 0.0
        }
        val paretoASharePct = if (totalPositiveOmset > 0.0) (paretoAOmset / totalPositiveOmset) * 100.0 else 0.0

        val portfolioKpi = ProductPortfolioKpi(
            activeSkuCount = activeFakturSkuCount,
            masterSkuCount = productMasterList.size,
            activeSubbrandCount = activeSubbrands,
            activeDivisionCount = activeDivisions,
            dmpBaseCount = dmpBaseCount,
            activeOaBaseCount = activeOaBaseCount,
            usesDmpBasis = usesDmpBasis,
            avgPenetrationPct = avgPenetration,
            grossOmset = totalGrossOmset,
            returnAmount = totalReturnAmount,
            returnPct = overallReturnPct,
            returnStatus = classifyReturnStatus(overallReturnPct),
            risingSkuCount = productRows.count { it.trendStatus == ProductTrendStatus.NAIK },
            fallingSkuCount = productRows.count { it.trendStatus == ProductTrendStatus.TURUN },
            paretoACount = paretoACount,
            paretoASharePct = paretoASharePct,
            highReturnSkuCount = productRows.count { it.returnStatus == ProductReturnStatus.KRITIS },
            warningReturnSkuCount = productRows.count { it.returnStatus == ProductReturnStatus.WASPADA },
            programSkuCount = productRows.count { it.programTags.isNotEmpty() },
            zeroSalesSkuCount = zeroSalesProducts.size,
            salesmanCoverageNote = coverageNote
        )

        return PortfolioResult(
            productTable = productRows,
            divisionSummaries = divisionSummaries,
            subbrandSummaries = subbrandSummaries,
            zeroSalesProducts = zeroSalesProducts,
            portfolioKpi = portfolioKpi
        )
    }

    private fun buildGroupSummaries(
        rows: List<TransactionEntity>,
        isDivision: Boolean,
        totalNetOmset: Double,
        dmpBaseCount: Int,
        penetrationDenominator: Int,
        usesDmpBasis: Boolean,
        aggMap: Map<String, EntityAggregateMetrics>
    ): List<ProductGroupSummaryRow> {
        class GroupAcc(val name: String) {
            var omset = 0.0
            var grossOmset = 0.0
            var returnAmount = 0.0
            var carton = 0.0
            var lineCount = 0
            val skus = HashSet<String>()
            val outlets = HashSet<String>()
        }

        val map = HashMap<String, GroupAcc>()
        for (r in rows) {
            val key = if (isDivision) {
                StockCardEngine.cleanDivision(r.divisi).ifEmpty { "—" }
            } else {
                r.subbrand.trim().ifEmpty { "—" }
            }
            val acc = map.getOrPut(key) { GroupAcc(key) }
            val oms = M245AnalyticsEngine.rowOmset(r)
            acc.omset += oms
            if (r.netCarton.isFinite()) acc.carton += r.netCarton
            acc.lineCount++
            if (r.tt == "F") {
                val g = if (r.amount != 0.0) abs(r.amount) else abs(oms)
                acc.grossOmset += g
                val skuKey = skuKeyOf(r.pcode, r.product)
                if (skuKey.isNotEmpty()) acc.skus.add(skuKey)
                val ok = r.outletKey.trim()
                if (ok.isNotEmpty()) acc.outlets.add(ok)
            } else if (r.tt == "R") {
                val ret = if (r.amount != 0.0) abs(r.amount) else abs(oms)
                acc.returnAmount += ret
            }
        }

        val list = map.values.map { acc ->
            val agg = aggMap[acc.name]
            val sharePct = if (totalNetOmset > 0.0) (acc.omset / totalNetOmset) * 100.0 else 0.0
            val oaCount = acc.outlets.size
            val penPct = if (penetrationDenominator > 0) (oaCount.toDouble() / penetrationDenominator) * 100.0 else 0.0
            val retPct = when {
                acc.grossOmset > 0.0 -> (acc.returnAmount / acc.grossOmset) * 100.0
                acc.returnAmount > 0.0 -> 100.0
                else -> 0.0
            }
            val avg5w = agg?.avg5wOmset ?: 0.0
            val delta5w = agg?.delta5wPct
            ProductGroupSummaryRow(
                name = acc.name,
                isDivision = isDivision,
                divisionOrder = if (isDivision) StockCardEngine.extractDivisionNumber(acc.name) else Int.MAX_VALUE,
                activeSkuCount = acc.skus.size,
                omset = acc.omset,
                sharePct = sharePct,
                qtyCarton = acc.carton,
                grossOmset = acc.grossOmset,
                returnAmount = acc.returnAmount,
                returnPct = retPct,
                returnStatus = classifyReturnStatus(retPct),
                oaCount = oaCount,
                dmpBaseCount = dmpBaseCount,
                penetrationPct = penPct,
                usesDmpBasis = usesDmpBasis,
                avg5wOmset = avg5w,
                avgLmOmset = agg?.avgLmOmset ?: 0.0,
                delta5wPct = delta5w,
                trendStatus = classifyTrendStatus(delta5w, avg5w, acc.omset),
                lineCount = acc.lineCount
            )
        }

        return if (isDivision) {
            list.sortedWith(
                compareBy<ProductGroupSummaryRow> { it.divisionOrder }
                    .thenByDescending { it.omset }
            )
        } else {
            list.sortedByDescending { it.omset }
        }
    }

    private fun computeZeroSalesProducts(
        allRows: List<TransactionEntity>,
        allMasterOutlets: List<OutletMasterEntity>,
        productMasterList: List<ProductMasterEntity>,
        activeFakturPcodes: Set<String>,
        activeFakturNames: Set<String>,
        filterState: FilterState,
        productLocal: LocalFilterState,
        programRules: ProductProgramRuleSet
    ): Pair<List<ZeroSalesProductRow>, String> {
        if (productMasterList.isEmpty()) return emptyList<ZeroSalesProductRow>() to ""

        val selectedDivisions = (filterState.selections[FilterDimension.DIVISI].orEmpty() +
            productLocal.selections[FilterDimension.DIVISI].orEmpty())
            .map { StockCardEngine.cleanDivision(it).lowercase(Locale.ROOT) }
            .filter { it.isNotEmpty() }
            .toSet()

        val selectedSubbrands = (filterState.selections[FilterDimension.SUBBRAND].orEmpty() +
            productLocal.selections[FilterDimension.SUBBRAND].orEmpty())
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter { it.isNotEmpty() }
            .toSet()

        val selectedProducts = (filterState.selections[FilterDimension.PRODUK].orEmpty() +
            productLocal.selections[FilterDimension.PRODUK].orEmpty())
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter { it.isNotEmpty() }
            .toSet()

        // If filtering by 1 specific salesman (and no explicit division filter), apply Salesman Division Coverage
        val selectedSalesmen = (filterState.selections[FilterDimension.SALESMAN].orEmpty() +
            productLocal.selections[FilterDimension.SALESMAN].orEmpty())
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()

        var activeSalesmanCoverage: SalesmanDivisionCoverage? = null
        var coverageNote = ""
        if (selectedSalesmen.size == 1 && selectedDivisions.isEmpty()) {
            val salesman = selectedSalesmen.first()
            val cov = StockCardEngine.resolveSalesmanDivisionCoverage(
                salesmanName = salesman,
                outletKey = "",
                outletName = "",
                transactions = allRows,
                masterOutlets = allMasterOutlets,
                productMaster = productMasterList
            )
            if (cov.isFiltered) {
                activeSalesmanCoverage = cov
                coverageNote = "Coveran $salesman: ${cov.shortDivisionsLabel}"
            }
        }

        val results = ArrayList<ZeroSalesProductRow>()
        for (pm in productMasterList) {
            val pcodeNorm = pm.pcode.trim().uppercase(Locale.ROOT)
            val nameNorm = pm.productName.trim().lowercase(Locale.ROOT)
            if (pcodeNorm.isEmpty() && nameNorm.isEmpty()) continue
            if (pcodeNorm.isNotEmpty() && pcodeNorm in activeFakturPcodes) continue
            if (nameNorm.isNotEmpty() && nameNorm in activeFakturNames) continue

            val cleanDiv = StockCardEngine.cleanDivision(pm.divisi).ifEmpty { "—" }
            val divKey = cleanDiv.lowercase(Locale.ROOT)
            val cleanSub = pm.subbrand.trim().ifEmpty { "—" }
            val subKey = cleanSub.lowercase(Locale.ROOT)

            if (selectedDivisions.isNotEmpty() && divKey !in selectedDivisions) continue
            if (activeSalesmanCoverage != null && !activeSalesmanCoverage.matchesDivision(pm.divisi)) continue
            if (selectedSubbrands.isNotEmpty() && subKey !in selectedSubbrands) continue
            if (selectedProducts.isNotEmpty() && nameNorm !in selectedProducts) continue

            val tags = matchProgramTags(
                pcode = pm.pcode,
                productName = pm.productName,
                subbrand = cleanSub,
                divisi = cleanDiv,
                rules = programRules
            )
            results.add(
                ZeroSalesProductRow(
                    pcode = pm.pcode.trim(),
                    productName = pm.productName.trim().ifBlank { pm.pcode.trim() },
                    divisi = cleanDiv,
                    divisionOrder = StockCardEngine.extractDivisionNumber(cleanDiv),
                    subbrand = cleanSub,
                    kemasan = pm.kemasan.trim(),
                    unit = pm.unit.trim().ifBlank { "carton" },
                    programTags = tags
                )
            )
        }

        val sorted = results.sortedWith(
            compareByDescending<ZeroSalesProductRow> { it.programTags.isNotEmpty() }
                .thenBy { it.divisionOrder }
                .thenBy { it.productName.lowercase(Locale.ROOT) }
        )
        return sorted to coverageNote
    }

    fun buildSkuProfileDetail(
        skuRow: ProductContributionRow,
        allRows: List<TransactionEntity>,
        allMasterOutlets: List<OutletMasterEntity>,
        allowedSalesmen: Set<String>,
        filterState: FilterState,
        productLocal: LocalFilterState
    ): SkuProfileDetail {
        val targetSkuKey = skuKeyOf(skuRow.pcode, skuRow.product)
        val scopedRows = allRows.filter { r ->
            UnifiedFilterEngine.matchTransaction(r, filterState, productLocal)
        }

        val periodActiveOutletKeys = HashSet<String>()
        for (r in scopedRows) {
            if (r.tt == "F") {
                val ok = r.outletKey.trim()
                if (ok.isNotEmpty()) periodActiveOutletKeys.add(ok)
            }
        }

        // 1. Bought outlets for this SKU within current scoped filter
        class OutletAcc(
            val key: String,
            val outletNo: String,
            val outletName: String,
            val salesman: String,
            val rayon: String,
            val tipe: String
        ) {
            var omset = 0.0
            var carton = 0.0
            val invoices = HashSet<String>()
            var lastDay = ""
        }

        val boughtMap = HashMap<String, OutletAcc>()
        for (r in scopedRows) {
            if (skuKeyOf(r.pcode, r.product) != targetSkuKey) continue
            val ok = r.outletKey.trim().ifEmpty { "${r.outletNo}|${r.outlet}" }
            val acc = boughtMap.getOrPut(ok) {
                OutletAcc(
                    key = ok,
                    outletNo = r.outletNo.trim(),
                    outletName = r.outlet.trim().ifBlank { ok },
                    salesman = r.salesman.trim().ifBlank { "—" },
                    rayon = r.rayon.trim().ifBlank { "—" },
                    tipe = r.tipe.trim().ifBlank { "—" }
                )
            }
            acc.omset += M245AnalyticsEngine.rowOmset(r)
            if (r.netCarton.isFinite()) acc.carton += r.netCarton
            if (r.tt == "F") {
                if (r.invoice.isNotBlank()) acc.invoices.add(r.invoice.trim())
                if (r.day.isNotBlank() && r.day > acc.lastDay) acc.lastDay = r.day
            }
        }

        val boughtOutlets = boughtMap.values
            .filter { it.invoices.isNotEmpty() || it.omset > 0.0 }
            .map { acc ->
                SkuOutletBoughtRow(
                    outletKey = acc.key,
                    outletNo = acc.outletNo,
                    outletName = acc.outletName,
                    salesman = acc.salesman,
                    rayon = acc.rayon,
                    tipe = acc.tipe,
                    omset = acc.omset,
                    qtyCarton = acc.carton,
                    invoiceCount = acc.invoices.size,
                    lastOrderDate = acc.lastDay
                )
            }
            .sortedByDescending { it.omset }

        val boughtKeySet = boughtOutlets.map { it.outletKey }.toHashSet()
        val boughtNoSet = boughtOutlets.map { it.outletNo.trim().lowercase(Locale.ROOT) }.filter { it.isNotEmpty() }.toHashSet()

        // 2. Unbought outlets from Scoped Master DMP (fallback: other period-active outlets if DMP empty)
        val scopedMasterOutlets = resolveScopedMasterOutlets(
            allMasterOutlets = allMasterOutlets,
            allowedSalesmen = allowedSalesmen,
            filterState = filterState,
            productLocal = productLocal
        )
        val usesDmpBasis = scopedMasterOutlets.isNotEmpty()

        val unboughtOutlets = if (usesDmpBasis) {
            scopedMasterOutlets.mapNotNull { m ->
                val ok = m.outletKey.trim()
                val ono = m.outletNo.trim().lowercase(Locale.ROOT)
                if (ok in boughtKeySet || (ono.isNotEmpty() && ono in boughtNoSet)) return@mapNotNull null
                SkuOutletUnboughtRow(
                    outletKey = ok,
                    outletNo = m.outletNo.trim(),
                    outletName = m.outlet.trim().ifBlank { ok },
                    salesman = m.salesman.trim().ifBlank { "—" },
                    rayon = m.rayon.trim().ifBlank { "—" },
                    tipe = m.tipe.trim().ifBlank { "—" },
                    isActiveInPeriod = ok in periodActiveOutletKeys
                )
            }.sortedWith(
                compareByDescending<SkuOutletUnboughtRow> { it.isActiveInPeriod }
                    .thenBy { it.salesman.lowercase(Locale.ROOT) }
                    .thenBy { it.outletName.lowercase(Locale.ROOT) }
            )
        } else {
            val fallbackMap = LinkedHashMap<String, SkuOutletUnboughtRow>()
            for (r in scopedRows) {
                if (r.tt != "F") continue
                val ok = r.outletKey.trim()
                if (ok.isEmpty() || ok in boughtKeySet || ok in fallbackMap) continue
                fallbackMap[ok] = SkuOutletUnboughtRow(
                    outletKey = ok,
                    outletNo = r.outletNo.trim(),
                    outletName = r.outlet.trim().ifBlank { ok },
                    salesman = r.salesman.trim().ifBlank { "—" },
                    rayon = r.rayon.trim().ifBlank { "—" },
                    tipe = r.tipe.trim().ifBlank { "—" },
                    isActiveInPeriod = true
                )
            }
            fallbackMap.values.sortedWith(
                compareBy<SkuOutletUnboughtRow> { it.salesman.lowercase(Locale.ROOT) }
                    .thenBy { it.outletName.lowercase(Locale.ROOT) }
            )
        }

        // 3. Multi-period 4-4-5 trend (ignoring time filters so user sees full P01..P12 trajectory)
        val noTimeGlobal = filterState.copy(
            fromDate = "",
            toDate = "",
            activeMonths = emptySet(),
            selections = filterState.selections.filterKeys { !it.isTime }
        )
        val noTimeLocal = productLocal.copy(
            selections = productLocal.selections.filterKeys { !it.isTime }
        )
        val periodMap = HashMap<String, Double>()
        for (r in allRows) {
            if (skuKeyOf(r.pcode, r.product) != targetSkuKey) continue
            if (!UnifiedFilterEngine.matchTransaction(r, noTimeGlobal, noTimeLocal)) continue
            val p = M245Formatters.normalizeFiscalPeriod(r.periode)
            if (p.isNotEmpty()) {
                periodMap[p] = (periodMap[p] ?: 0.0) + M245AnalyticsEngine.rowOmset(r)
            }
        }
        val periodTrend = periodMap.entries
            .sortedWith { a, b -> M245AnalyticsEngine.comparePeriods(a.key, b.key) }
            .takeLast(8)
            .map { (p, v) -> TrendPoint(key = p, label = M245Formatters.formatMonthLabel(p), value = v) }

        val periodLabel = filterState.activeMonths
            .sortedWith { a, b -> M245AnalyticsEngine.comparePeriods(a, b) }
            .joinToString(", ") { M245Formatters.formatMonthLabel(it) }
            .ifBlank { "Semua Periode" }

        return SkuProfileDetail(
            skuKey = targetSkuKey,
            row = skuRow,
            usesDmpBasis = usesDmpBasis,
            periodTrend = periodTrend,
            boughtOutlets = boughtOutlets,
            unboughtOutlets = unboughtOutlets,
            filterSummary = periodLabel
        )
    }

    fun formatSkuTargetWhatsApp(detail: SkuProfileDetail, maxOutlets: Int = 25): String {
        val r = detail.row
        val sb = StringBuilder()
        sb.appendLine("*TARGET SEBARAN PRODUK (M245)*")
        sb.appendLine("Produk: *${r.product}*")
        if (r.pcode.isNotBlank()) sb.appendLine("PCode: ${r.pcode} · ${r.kemasan.ifBlank { r.divisi }}")
        sb.appendLine("Periode: ${detail.filterSummary}")
        sb.appendLine(
            "Pareto ${r.paretoClass.code} · Omset ${M245Formatters.compactRp(r.omset)} · ${M245Formatters.fmtDec1(r.qtyCarton)} Ktn"
        )
        val basisLabel = if (detail.usesDmpBasis) "DMP" else "OA Aktif"
        sb.appendLine(
            "Distribusi: ${M245Formatters.fmtInt(r.oaCount)}/${M245Formatters.fmtInt(if (detail.usesDmpBasis) r.dmpBaseCount else r.activeOaBaseCount)} $basisLabel (${M245Formatters.pct(r.penetrationPct)})"
        )
        if (r.returnPct >= RETURN_WARNING_PCT) {
            sb.appendLine("Perhatian Retur: ${M245Formatters.pct(r.returnPct)} (${M245Formatters.compactRp(r.returnAmount)})")
        }
        sb.appendLine()
        val totalUnbought = detail.unboughtOutlets.size
        if (totalUnbought == 0) {
            sb.appendLine("Seluruh outlet pada filter ini sudah membeli produk ini.")
        } else {
            val activeUnbought = detail.activeUnboughtCount
            sb.appendLine("*Daftar Outlet Belum Beli ($totalUnbought toko · $activeUnbought aktif):*")
            detail.unboughtOutlets.take(maxOutlets).forEachIndexed { idx, o ->
                val tag = if (o.isActiveInPeriod) "[AKTIF]" else "[DMP]"
                val code = if (o.outletNo.isNotBlank()) "${o.outletNo} " else ""
                sb.appendLine("${idx + 1}. $tag $code${o.outletName} · ${o.salesman} (${o.rayon})")
            }
            if (totalUnbought > maxOutlets) {
                sb.appendLine("... dan ${totalUnbought - maxOutlets} outlet lainnya.")
            }
        }
        return sb.toString().trim()
    }

    private fun resolveScopedMasterOutlets(
        allMasterOutlets: List<OutletMasterEntity>,
        allowedSalesmen: Set<String>,
        filterState: FilterState,
        productLocal: LocalFilterState
    ): List<OutletMasterEntity> {
        if (allMasterOutlets.isEmpty()) return emptyList()
        return allMasterOutlets.filter { o ->
            if (allowedSalesmen.isNotEmpty() && o.salesman.isNotBlank() && !allowedSalesmen.contains(o.salesman)) {
                return@filter false
            }
            UnifiedFilterEngine.matchOutlet(o, filterState, productLocal)
        }
    }

    fun skuKeyOf(pcode: String?, product: String?): String {
        val pc = pcode?.trim().orEmpty()
        if (pc.isNotEmpty()) return pc
        return product?.trim().orEmpty()
    }

    private fun matchProgramTags(
        pcode: String,
        productName: String,
        subbrand: String,
        divisi: String,
        rules: ProductProgramRuleSet
    ): Set<ProductProgramTag> {
        val pcodeKey = pcode.trim().lowercase(Locale.ROOT)
        val prodKey = productName.trim().lowercase(Locale.ROOT)
        val subKey = subbrand.trim().lowercase(Locale.ROOT)
        val divKey = StockCardEngine.cleanDivision(divisi).lowercase(Locale.ROOT)

        fun matchesSet(values: Set<String>, candidate1: String, candidate2: String = ""): Boolean {
            if (values.isEmpty()) return false
            return values.any { v ->
                val clean = v.trim().lowercase(Locale.ROOT)
                clean.isNotEmpty() && (clean == candidate1 || (candidate2.isNotEmpty() && clean == candidate2))
            }
        }

        val tags = LinkedHashSet<ProductProgramTag>()

        for (r in rules.activeFocusRules) {
            val matchProd = matchesSet(r.products, prodKey, pcodeKey)
            val matchSub = r.products.isEmpty() && matchesSet(r.subbrands, subKey)
            val matchDiv = r.products.isEmpty() && r.subbrands.isEmpty() && r.divisi.any {
                StockCardEngine.cleanDivision(it).lowercase(Locale.ROOT) == divKey && divKey.isNotEmpty()
            }
            if (matchProd || matchSub || matchDiv) {
                tags.add(ProductProgramTag.FOKUS)
                break
            }
        }

        for (r in rules.activeNplRules) {
            val matchProd = matchesSet(r.products, prodKey, pcodeKey)
            val matchSub = r.products.isEmpty() && matchesSet(r.subbrands, subKey)
            val matchDiv = r.products.isEmpty() && r.subbrands.isEmpty() && r.divisi.any {
                StockCardEngine.cleanDivision(it).lowercase(Locale.ROOT) == divKey && divKey.isNotEmpty()
            }
            if (matchProd || matchSub || matchDiv) {
                tags.add(ProductProgramTag.NPL)
                break
            }
        }

        outer@ for (r in rules.activeMustHaveRules) {
            for (slot in r.slots) {
                val matchProd = matchesSet(slot.products, prodKey, pcodeKey)
                val matchSub = slot.products.isEmpty() && matchesSet(slot.subbrands, subKey)
                if (matchProd || matchSub) {
                    tags.add(ProductProgramTag.MUST_HAVE)
                    break@outer
                }
            }
        }

        return tags
    }
}
