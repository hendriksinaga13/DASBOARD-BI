package com.example.domain

import com.example.data.local.OutletMasterEntity
import com.example.data.local.TransactionEntity
import com.example.domain.settings.ExecutiveDashboardSummary
import com.example.domain.settings.FocusProductRule
import com.example.domain.settings.NplRule
import com.example.domain.settings.ProgramBasisUnit
import com.example.domain.settings.PromoProgramRule
import com.example.domain.settings.SharedRuleEngine
import com.example.domain.settings.SharedScopeFilter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

data class DailyTargetRuleGapCount(
    val ruleName: String,
    val notOrderedCount: Int
)

data class DailyTargetOutletCard(
    val index: Int,
    val outletKey: String,
    val outletNo: String,
    val outletName: String,
    val rayon: String,
    val tipe: String,
    val isOa: Boolean,
    val headlineTargetRp: Double,
    val daysSinceLastOrder: Int?,
    val lastOrderDateDisplay: String,
    val w5Rp: Double,
    val w13Rp: Double,
    val mtdRp: Double,
    val gapRp: Double,
    val focusDone: Int,
    val focusTotal: Int,
    val focusDetailLabel: String,
    val nplDone: Int,
    val nplTotal: Int,
    val nplDetailLabel: String,
    val progDone: Int,
    val progTotal: Int,
    val progDetailLabel: String
)

data class SalesmanDailyTargetPayload(
    val salesmanName: String,
    val rayonFilter: String,
    val generatedDateLabel: String,
    val periodLabel: String,
    val callOutletCount: Int,
    val targetEc: Double?,
    val targetOmsetRp: Double,
    val oaCount: Int,
    val totalMtdOmsetRp: Double,
    val focusNotYetList: List<DailyTargetRuleGapCount>,
    val nplNotYetList: List<DailyTargetRuleGapCount>,
    val programNotYetList: List<DailyTargetRuleGapCount>,
    val outlets: List<DailyTargetOutletCard>
)

/**
 * Engine otomatis untuk menyusun data Poster Target Harian Salesman (Grid 3-Kolom)
 * berdasarkan pilihan Salesman + Rayon (opsional) langsung dari data LBP, DMP,
 * serta aturan aktif Target, Produk Fokus, NPL, dan Program Berjalan.
 */
object SalesmanDailyTargetEngine {

    /**
     * Mengembalikan daftar Rayon unik milik seorang Salesman (gabungan DMP & LBP).
     */
    fun availableRayonsForSalesman(
        salesmanName: String,
        allMasterOutlets: List<OutletMasterEntity>,
        allTransactions: List<TransactionEntity>
    ): List<String> {
        val target = salesmanName.trim()
        if (target.isEmpty()) return emptyList()
        val set = LinkedHashSet<String>()
        for (o in allMasterOutlets) {
            if (o.salesman.trim().equals(target, ignoreCase = true)) {
                val r = o.rayon.trim()
                if (r.isNotEmpty() && r != "—" && r != "-") set.add(r)
            }
        }
        for (t in allTransactions) {
            if (t.salesman.trim().equals(target, ignoreCase = true)) {
                val r = t.rayon.trim()
                if (r.isNotEmpty() && r != "—" && r != "-") set.add(r)
            }
        }
        return set.sortedBy { it.lowercase(Locale.ROOT) }
    }

    /**
     * Menghitung cepat jumlah toko kunjungan (CALL) saat pengguna memilih Salesman & Rayon.
     */
    fun countCallOutlets(
        salesmanName: String,
        rayonFilter: String,
        allMasterOutlets: List<OutletMasterEntity>,
        allTransactions: List<TransactionEntity>
    ): Int {
        val targetSm = salesmanName.trim()
        if (targetSm.isEmpty()) return 0
        val targetRayon = rayonFilter.trim()
        val seen = HashSet<String>()

        for (o in allMasterOutlets) {
            if (!o.salesman.trim().equals(targetSm, ignoreCase = true)) continue
            if (targetRayon.isNotEmpty() && !o.rayon.trim().equals(targetRayon, ignoreCase = true)) continue
            val key = normalizeOutletIdentity(o.outletKey, o.outletNo, o.outlet)
            if (key.isNotEmpty()) seen.add(key)
        }
        for (t in allTransactions) {
            if (!t.salesman.trim().equals(targetSm, ignoreCase = true)) continue
            if (targetRayon.isNotEmpty() && !t.rayon.trim().equals(targetRayon, ignoreCase = true)) continue
            val key = normalizeOutletIdentity(t.outletKey, t.outletNo, t.outlet)
            if (key.isNotEmpty()) seen.add(key)
        }
        return seen.size
    }

    fun buildPayload(
        salesmanName: String,
        rayonFilter: String,
        allMasterOutlets: List<OutletMasterEntity>,
        allTransactions: List<TransactionEntity>,
        uiState: DashboardUiState,
        executiveSummary: ExecutiveDashboardSummary
    ): SalesmanDailyTargetPayload {
        val sm = salesmanName.trim().ifBlank {
            uiState.computed.salesmanTable.firstOrNull()?.salesman.orEmpty().ifBlank { "SALESMAN" }
        }
        val cleanRayon = rayonFilter.trim()
        val idLocale = Locale("id", "ID")
        val nowDate = Date()
        val generatedDateLabel = SimpleDateFormat("dd MMM yyyy", idLocale).format(nowDate)

        // 1. Auto-collect outlets belonging to selected Salesman (+ optional Rayon)
        val outletMap = LinkedHashMap<String, MutableOutletSeed>()
        for (o in allMasterOutlets) {
            if (!o.salesman.trim().equals(sm, ignoreCase = true)) continue
            if (cleanRayon.isNotEmpty() && !o.rayon.trim().equals(cleanRayon, ignoreCase = true)) continue
            val idKey = normalizeOutletIdentity(o.outletKey, o.outletNo, o.outlet)
            if (idKey.isEmpty()) continue
            outletMap.putIfAbsent(
                idKey,
                MutableOutletSeed(
                    identityKey = idKey,
                    rawOutletKey = o.outletKey.trim(),
                    outletNo = o.outletNo.trim(),
                    outletName = o.outlet.trim().ifBlank { o.outletNo.trim().ifBlank { idKey } },
                    rayon = o.rayon.trim().ifBlank { "—" },
                    tipe = o.tipe.trim().ifBlank { "—" },
                    channel = o.channel.trim().ifBlank { "—" }
                )
            )
        }

        // Union with transactions for this salesman (+ optional rayon) so active stores never get omitted
        val smAllTx = ArrayList<TransactionEntity>()
        for (t in allTransactions) {
            if (!t.salesman.trim().equals(sm, ignoreCase = true)) continue
            smAllTx.add(t)
            if (cleanRayon.isNotEmpty() && !t.rayon.trim().equals(cleanRayon, ignoreCase = true)) continue
            val idKey = normalizeOutletIdentity(t.outletKey, t.outletNo, t.outlet)
            if (idKey.isEmpty()) continue
            val existing = outletMap[idKey]
            if (existing == null) {
                outletMap[idKey] = MutableOutletSeed(
                    identityKey = idKey,
                    rawOutletKey = t.outletKey.trim(),
                    outletNo = t.outletNo.trim(),
                    outletName = t.outlet.trim().ifBlank { t.outletNo.trim().ifBlank { idKey } },
                    rayon = t.rayon.trim().ifBlank { "—" },
                    tipe = t.tipe.trim().ifBlank { "—" },
                    channel = t.channel.trim().ifBlank { "—" }
                )
            } else {
                if (existing.rayon == "—" && t.rayon.isNotBlank()) existing.rayon = t.rayon.trim()
                if (existing.tipe == "—" && t.tipe.isNotBlank()) existing.tipe = t.tipe.trim()
                if (existing.channel == "—" && t.channel.isNotBlank()) existing.channel = t.channel.trim()
            }
        }

        // Map monitoring targets from existing DashboardComputedData if present
        val monitoringByIdentity = HashMap<String, OutletMonitoringRow>()
        for (row in uiState.computed.outletRowsSemua) {
            val idKey = normalizeOutletIdentity(row.key, row.outletNo, row.name)
            if (idKey.isNotEmpty()) monitoringByIdentity[idKey] = row
        }

        // 2. Determine reference dates & active MTD period
        val activeMonths = uiState.filterState.activeMonths
        val latestMonth = uiState.computed.allMonths.lastOrNull()
        val effectiveMtdMonths: Set<String> = when {
            activeMonths.isNotEmpty() -> activeMonths
            !latestMonth.isNullOrBlank() -> setOf(latestMonth)
            else -> emptySet()
        }
        val periodLabel = when {
            effectiveMtdMonths.size == 1 -> M245Formatters.formatMonthLabel(effectiveMtdMonths.first())
            effectiveMtdMonths.size in 2..3 -> effectiveMtdMonths.sorted().joinToString("-") {
                M245Formatters.formatMonthLabel(it)
            }
            effectiveMtdMonths.size > 3 -> "${effectiveMtdMonths.size} Periode"
            else -> generatedDateLabel
        }

        // Reference date for W5 (35d), W13 (91d), and "X hari lalu"
        var maxTxEpochMillis = 0L
        for (t in smAllTx) {
            val ms = parseIsoDateMillis(t.day)
            if (ms > maxTxEpochMillis) maxTxEpochMillis = ms
        }
        val todayMillis = stripTimeMillis(nowDate.time)
        val refEpochMillis = if (maxTxEpochMillis > 0L) max(todayMillis, maxTxEpochMillis) else todayMillis
        val anchorRollingMillis = if (maxTxEpochMillis > 0L) maxTxEpochMillis else todayMillis
        // Use unified AggregateBenchmarkEngine (data-driven Periode-Week + 4-4-5 fallback) for 5W & 13W
        val mtdRowsForAnchor = smAllTx.filter { t ->
            effectiveMtdMonths.isEmpty() ||
                t.periode.trim() in effectiveMtdMonths ||
                (t.day.length >= 7 && t.day.substring(0, 7) in effectiveMtdMonths)
        }
        val benchAnchor = AggregateBenchmarkEngine.resolveAnchor(
            allRows = allTransactions,
            filteredRows = mtdRowsForAnchor.ifEmpty { smAllTx },
            globalFilter = uiState.filterState
        )
        val anchorYear = benchAnchor?.activeYear ?: java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
        val w5Keys = benchAnchor?.w5Keys.orEmpty()
        val w13Keys = benchAnchor?.w13Keys.orEmpty()
        val w5Divisor = max(1, w5Keys.size).toDouble()
        val w13Divisor = max(1, w13Keys.size).toDouble()
        val periodTargetWeeks = (benchAnchor?.activePeriodExpectedWeeks ?: 4).coerceAtLeast(1).toDouble()

        // 3. Aggregate per-outlet transactions for W5, W13, MTD, Last Order
        val outletTxMap = HashMap<String, MutableOutletTxStats>()
        val targetIdentitySet = outletMap.keys
        for (t in smAllTx) {
            val idKey = normalizeOutletIdentity(t.outletKey, t.outletNo, t.outlet)
            if (idKey !in targetIdentitySet) continue
            val stats = outletTxMap.getOrPut(idKey) { MutableOutletTxStats() }
            val txMillis = parseIsoDateMillis(t.day)
            val amt = M245CanonicalMath.netOmset(t)

            val inMtd = if (effectiveMtdMonths.isEmpty()) {
                true
            } else {
                t.periode.trim() in effectiveMtdMonths ||
                    (t.day.length >= 7 && t.day.substring(0, 7) in effectiveMtdMonths)
            }
            if (inMtd) {
                stats.mtdOmset += amt
                if (t.tt == "F" && amt > 0.0) {
                    stats.hasMtdFaktur = true
                }
            }
            val wk = AggregateBenchmarkEngine.weekKeyOf(t, anchorYear)
            if (wk != null) {
                if (wk in w5Keys) {
                    stats.w5Sum += amt
                }
                if (wk in w13Keys) {
                    stats.w13Sum += amt
                }
            }
            if (txMillis > 0L && t.tt == "F" && txMillis > stats.lastOrderMillis) {
                stats.lastOrderMillis = txMillis
                stats.lastOrderIso = t.day.trim()
            }
        }

        // 4. Evaluate Active Focus Product Rules, NPL Rules, and Program Berjalan Rules
        val activeFocusRules: List<FocusProductRule> = executiveSummary.activeFocusEvals
            .map { it.rule }
            .filter { it.isActive && (it.salesman.isBlank() || it.salesman.equals(sm, ignoreCase = true)) }

        val activeNplRules: List<NplRule> = executiveSummary.activeNplEvals
            .map { it.rule }
            .filter { it.isActive && (it.salesman.isBlank() || it.salesman.equals(sm, ignoreCase = true)) }

        val activeProgramRules: List<PromoProgramRule> = executiveSummary.activeProgramEvals
            .map { it.rule }
            .filter { it.isActive && (it.salesman.isBlank() || it.salesman.equals(sm, ignoreCase = true)) }

        // Precompute ordered outlet identity sets per rule
        val focusOrderedByRule: List<Pair<FocusProductRule, Set<String>>> = activeFocusRules.map { rule ->
            val matched = SharedRuleEngine.filterTransactionsByScope(
                transactions = smAllTx,
                scope = SharedScopeFilter(
                    startDate = rule.startDate,
                    endDate = rule.endDate,
                    salesmen = setOf(sm),
                    divisi = rule.divisi,
                    subbrands = rule.subbrands,
                    products = rule.products
                )
            )
            val orderedIds = HashSet<String>()
            for (r in matched) {
                if (r.tt == "F" && (r.total > 0.0 || r.netCarton > 0.0)) {
                    val idKey = normalizeOutletIdentity(r.outletKey, r.outletNo, r.outlet)
                    if (idKey in targetIdentitySet) orderedIds.add(idKey)
                }
            }
            rule to orderedIds
        }

        val nplOrderedByRule: List<Pair<NplRule, Set<String>>> = activeNplRules.map { rule ->
            val matched = SharedRuleEngine.filterTransactionsByScope(
                transactions = smAllTx,
                scope = SharedScopeFilter(
                    startDate = rule.startDate,
                    endDate = rule.endDate,
                    salesmen = setOf(sm),
                    divisi = rule.divisi,
                    subbrands = rule.subbrands,
                    products = rule.products
                )
            )
            val ctnByOutlet = HashMap<String, Double>()
            for (r in matched) {
                if (r.tt != "F") continue
                val idKey = normalizeOutletIdentity(r.outletKey, r.outletNo, r.outlet)
                if (idKey !in targetIdentitySet) continue
                val ctn = if (r.netCarton.isFinite()) abs(r.netCarton) else 0.0
                ctnByOutlet[idKey] = (ctnByOutlet[idKey] ?: 0.0) + ctn
            }
            val minReq = if (rule.minCartonPerOutlet > 0.0) rule.minCartonPerOutlet else 0.0001
            val qualifiedIds = ctnByOutlet.entries
                .filter { it.value >= minReq }
                .map { it.key }
                .toSet()
            rule to qualifiedIds
        }

        val progOrderedByRule: List<Pair<PromoProgramRule, Set<String>>> = activeProgramRules.map { rule ->
            val matched = SharedRuleEngine.filterTransactionsByScope(
                transactions = smAllTx,
                scope = SharedScopeFilter(
                    startDate = rule.startDate,
                    endDate = rule.endDate,
                    salesmen = setOf(sm),
                    divisi = rule.divisi,
                    subbrands = rule.subbrands,
                    products = rule.products,
                    channels = rule.channels,
                    outletTypes = rule.outletTypes
                )
            )
            val basisByOutlet = HashMap<String, Double>()
            for (r in matched) {
                val idKey = normalizeOutletIdentity(r.outletKey, r.outletNo, r.outlet)
                if (idKey !in targetIdentitySet) continue
                val add = when (rule.basisUnit) {
                    ProgramBasisUnit.OMSET_RP -> if (r.total.isFinite()) r.total else 0.0
                    ProgramBasisUnit.CARTON -> if (r.netCarton.isFinite()) r.netCarton else 0.0
                }
                basisByOutlet[idKey] = (basisByOutlet[idKey] ?: 0.0) + add
            }
            val minTier = rule.strata.filter { it.minValue > 0.0 }.minOfOrNull { it.minValue } ?: 0.0001
            val qualifiedIds = basisByOutlet.entries
                .filter { it.value >= minTier }
                .map { it.key }
                .toSet()
            rule to qualifiedIds
        }

        // 5. Build Summary Cards: Not-Yet Ordered counts across the Call list
        val totalCall = outletMap.size
        val focusNotYetList = focusOrderedByRule.map { (rule, orderedSet) ->
            DailyTargetRuleGapCount(
                ruleName = rule.name.ifBlank { rule.subbrands.firstOrNull() ?: rule.products.firstOrNull() ?: "Fokus" },
                notOrderedCount = max(0, totalCall - orderedSet.size)
            )
        }
        val nplNotYetList = nplOrderedByRule.map { (rule, orderedSet) ->
            DailyTargetRuleGapCount(
                ruleName = rule.name.ifBlank { rule.products.firstOrNull() ?: "NPL" },
                notOrderedCount = max(0, totalCall - orderedSet.size)
            )
        }
        val programNotYetList = progOrderedByRule.map { (rule, orderedSet) ->
            DailyTargetRuleGapCount(
                ruleName = rule.name.ifBlank { "Program" },
                notOrderedCount = max(0, totalCall - orderedSet.size)
            )
        }

        // 6. Build Outlet Cards
        val rawCards = outletMap.values.map { seed ->
            val stats = outletTxMap[seed.identityKey] ?: MutableOutletTxStats()
            val mon = monitoringByIdentity[seed.identityKey]
            val mtdRp = max(0.0, stats.mtdOmset)
            val isOa = stats.hasMtdFaktur || mtdRp > 0.0
            val w5Weekly = if (w5Keys.isNotEmpty()) max(0.0, stats.w5Sum / w5Divisor) else 0.0
            val w13Weekly = if (w13Keys.isNotEmpty()) max(0.0, stats.w13Sum / w13Divisor) else 0.0

            val monTarget = mon?.tgtOms?.takeIf { it.isFinite() && it > 0.0 } ?: 0.0
            val baselineTarget = max(w13Weekly * periodTargetWeeks, w5Weekly * periodTargetWeeks)
            val headlineTarget = when {
                monTarget > 0.0 -> monTarget
                baselineTarget > 0.0 -> baselineTarget
                else -> mtdRp
            }
            val gapRp = if (headlineTarget > 0.0) mtdRp - headlineTarget else 0.0

            val daysAgo = if (stats.lastOrderMillis > 0L) {
                val diff = TimeUnit.MILLISECONDS.toDays(max(0L, refEpochMillis - stats.lastOrderMillis)).toInt()
                diff
            } else {
                null
            }
            val lastOrderDisplay = if (stats.lastOrderMillis > 0L) {
                SimpleDateFormat("dd/MM/yyyy", Locale.US).format(Date(stats.lastOrderMillis))
            } else {
                ""
            }

            // Focus per outlet
            val focusTotal = focusOrderedByRule.size
            val focusMissing = ArrayList<String>()
            val focusHit = ArrayList<String>()
            for ((rule, orderedSet) in focusOrderedByRule) {
                val shortName = rule.name.ifBlank { rule.subbrands.firstOrNull() ?: "Fokus" }
                if (seed.identityKey in orderedSet) focusHit.add(shortName) else focusMissing.add(shortName)
            }
            val focusDetail = formatRuleItemsSummary(focusHit, focusMissing)

            // NPL per outlet
            val nplTotal = nplOrderedByRule.size
            val nplMissing = ArrayList<String>()
            val nplHit = ArrayList<String>()
            for ((rule, orderedSet) in nplOrderedByRule) {
                val shortName = rule.name.ifBlank { rule.products.firstOrNull() ?: "NPL" }
                if (seed.identityKey in orderedSet) nplHit.add(shortName) else nplMissing.add(shortName)
            }
            val nplDetail = formatRuleItemsSummary(nplHit, nplMissing)

            // Program per outlet
            val progTotal = progOrderedByRule.size
            val progMissing = ArrayList<String>()
            val progHit = ArrayList<String>()
            for ((rule, orderedSet) in progOrderedByRule) {
                val shortName = rule.name.ifBlank { "Program" }
                if (seed.identityKey in orderedSet) progHit.add(shortName) else progMissing.add(shortName)
            }
            val progDetail = formatRuleItemsSummary(progHit, progMissing)

            DailyTargetOutletCard(
                index = 0,
                outletKey = seed.rawOutletKey.ifBlank { seed.identityKey },
                outletNo = seed.outletNo,
                outletName = seed.outletName,
                rayon = seed.rayon,
                tipe = seed.tipe,
                isOa = isOa,
                headlineTargetRp = headlineTarget,
                daysSinceLastOrder = daysAgo,
                lastOrderDateDisplay = lastOrderDisplay,
                w5Rp = w5Weekly,
                w13Rp = w13Weekly,
                mtdRp = mtdRp,
                gapRp = gapRp,
                focusDone = focusHit.size,
                focusTotal = focusTotal,
                focusDetailLabel = focusDetail,
                nplDone = nplHit.size,
                nplTotal = nplTotal,
                nplDetailLabel = nplDetail,
                progDone = progHit.size,
                progTotal = progTotal,
                progDetailLabel = progDetail
            )
        }

        // Order cards cleanly: active/high-potential first, then alphabetical
        val orderedCards = rawCards
            .sortedWith(
                compareByDescending<DailyTargetOutletCard> { it.headlineTargetRp }
                    .thenByDescending { it.mtdRp }
                    .thenBy { it.outletName.lowercase(Locale.ROOT) }
            )
            .mapIndexed { idx, card -> card.copy(index = idx + 1) }

        // 7. Header Target Omset & Target EC
        val sc = executiveSummary.salesmanScorecards.firstOrNull {
            it.salesman.trim().equals(sm, ignoreCase = true)
        }
        val directOmsetTarget = sc?.takeIf { it.hasOmsetTarget && it.targetOmset > 0.0 }?.targetOmset
            ?: executiveSummary.activeOmsetEvals
                .filter { it.rule.salesman.equals(sm, ignoreCase = true) }
                .sumOf { it.rule.effectiveTotalOmset }
        val resolvedTargetOmset = when {
            directOmsetTarget > 0.0 -> directOmsetTarget
            else -> orderedCards.sumOf { it.headlineTargetRp }
        }

        val targetEc: Double? = run {
            val matchingProdRules = executiveSummary.activeProductivityEvals
                .filter {
                    it.rule.salesman.equals(sm, ignoreCase = true) || it.rule.salesman.isBlank()
                }
                .sortedByDescending { it.rule.salesman.equals(sm, ignoreCase = true) }
            matchingProdRules
                .asSequence()
                .flatMap { it.rule.productivityMetrics.asSequence() }
                .firstOrNull { entry ->
                    val n = entry.name.trim().uppercase(Locale.US)
                    (n == "EC" || n == "EFEKTIF CALL" || n == "EFFECTIVE CALL") && entry.targetValue > 0.0
                }
                ?.targetValue
        }

        return SalesmanDailyTargetPayload(
            salesmanName = sm,
            rayonFilter = cleanRayon,
            generatedDateLabel = generatedDateLabel,
            periodLabel = periodLabel,
            callOutletCount = orderedCards.size,
            targetEc = targetEc,
            targetOmsetRp = resolvedTargetOmset,
            oaCount = orderedCards.count { it.isOa },
            totalMtdOmsetRp = orderedCards.sumOf { it.mtdRp },
            focusNotYetList = focusNotYetList,
            nplNotYetList = nplNotYetList,
            programNotYetList = programNotYetList,
            outlets = orderedCards
        )
    }

    /**
     * Format ringkas nominal uang seperti gaya poster lapangan: `13jt`, `8.5jt`, `700K`, `0`.
     */
    fun formatPosterCompactRp(value: Double, uppercaseSuffix: Boolean = false): String {
        if (!value.isFinite() || abs(value) < 1.0) return "0"
        val sign = if (value < 0.0) "-" else ""
        val absVal = abs(value)
        return when {
            absVal >= 1_000_000_000.0 -> {
                val n = absVal / 1_000_000_000.0
                "$sign${fmtCleanNum(n)}${if (uppercaseSuffix) "M" else "M"}"
            }
            absVal >= 1_000_000.0 -> {
                val n = absVal / 1_000_000.0
                "$sign${fmtCleanNum(n)}${if (uppercaseSuffix) "JT" else "jt"}"
            }
            absVal >= 1_000.0 -> {
                val n = (absVal / 1_000.0).roundToInt()
                "$sign${n}K"
            }
            else -> "$sign${absVal.roundToInt()}"
        }
    }

    private fun fmtCleanNum(v: Double): String {
        val rounded1 = (v * 10.0).roundToInt() / 10.0
        return if (rounded1 % 1.0 == 0.0) {
            rounded1.toInt().toString()
        } else {
            String.format(Locale.US, "%.1f", rounded1)
        }
    }

    private fun formatRuleItemsSummary(hit: List<String>, missing: List<String>): String {
        return when {
            missing.isNotEmpty() -> missing.take(4).joinToString(", ") { it.lowercase(Locale.ROOT) }
            hit.isNotEmpty() -> hit.take(3).joinToString(", ")
            else -> "-"
        }
    }

    private fun normalizeOutletIdentity(outletKey: String, outletNo: String, outletName: String): String {
        val raw = outletNo.trim().ifBlank { outletKey.trim().ifBlank { outletName.trim() } }
        return raw.uppercase(Locale.ROOT).replace(Regex("\\s+"), " ")
    }

    private fun parseIsoDateMillis(iso: String): Long {
        val clean = iso.trim()
        if (clean.length < 10) return 0L
        return runCatching {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(clean.substring(0, 10))?.time ?: 0L
        }.getOrDefault(0L)
    }

    private fun stripTimeMillis(ms: Long): Long {
        val dayStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(ms))
        return parseIsoDateMillis(dayStr).takeIf { it > 0L } ?: ms
    }

    private class MutableOutletSeed(
        val identityKey: String,
        val rawOutletKey: String,
        val outletNo: String,
        val outletName: String,
        var rayon: String,
        var tipe: String,
        var channel: String
    )

    private class MutableOutletTxStats(
        var mtdOmset: Double = 0.0,
        var hasMtdFaktur: Boolean = false,
        var w5Sum: Double = 0.0,
        var w13Sum: Double = 0.0,
        var lastOrderMillis: Long = 0L,
        var lastOrderIso: String = ""
    )
}
