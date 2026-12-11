package com.example.domain

import com.example.data.local.CompetitorSurveyEntity
import com.example.data.local.OutletMasterEntity
import com.example.data.local.RayonAliasEntity
import com.example.data.local.TransactionEntity
import java.util.Locale
import kotlin.math.abs

data class RayonDistributionRow(
    val rayon: String,
    val omset: Double,
    val carton: Double,
    val oaCount: Int,
    val masterCount: Int,
    val notYetCount: Int,
    val salesmanCount: Int,
    val surveyCount: Int,
    val fallbackTxCount: Int,
    val txCount: Int
)

data class RayonVariantFinding(
    val canonicalRayon: String,
    val rawVariants: List<String>,
    val totalRows: Int,
    val isAutoMergedByCase: Boolean
)

data class RayonConflictFinding(
    val outletKey: String,
    val outletName: String,
    val salesman: String,
    val lbpRayon: String,
    val dmpRayon: String,
    val txCount: Int,
    val omset: Double
)

data class RayonUnmappedFinding(
    val source: String, // "LBP", "DMP", "LBP+DMP"
    val outletName: String,
    val salesman: String,
    val kabupaten: String,
    val txCount: Int,
    val omset: Double
)

data class RayonAuditReport(
    val healthScorePct: Double = 100.0,
    val canonicalRayonCount: Int = 0,
    val totalTxCount: Int = 0,
    val totalMasterCount: Int = 0,
    val totalSurveyCount: Int = 0,
    val fallbackFromDmpTxCount: Int = 0,
    val fallbackFromSalesmanTxCount: Int = 0,
    val unmappedTxCount: Int = 0,
    val unmappedMasterCount: Int = 0,
    val unmappedSurveyCount: Int = 0,
    val distribution: List<RayonDistributionRow> = emptyList(),
    val variantGroups: List<RayonVariantFinding> = emptyList(),
    val lbpDmpConflicts: List<RayonConflictFinding> = emptyList(),
    val unmappedEntities: List<RayonUnmappedFinding> = emptyList(),
    val aliasUsageCounts: Map<String, Int> = emptyMap(),
    val allRawRayonLabels: List<String> = emptyList(),
    val allCanonicalRayonLabels: List<String> = emptyList()
) {
    val totalFallbackCount: Int
        get() = fallbackFromDmpTxCount + fallbackFromSalesmanTxCount

    val totalIssueCount: Int
        get() = lbpDmpConflicts.size +
            variantGroups.count { !it.isAutoMergedByCase } +
            (if (unmappedTxCount > 0 || unmappedMasterCount > 0) 1 else 0)

    val totalFindingsBadgeCount: Int
        get() = lbpDmpConflicts.size + variantGroups.size + unmappedEntities.size
}

data class NormalizedRayonDataset(
    val transactions: List<TransactionEntity>,
    val masterOutlets: List<OutletMasterEntity>,
    val surveys: List<CompetitorSurveyEntity>,
    val auditReport: RayonAuditReport,
    val canonicalByNormalizedKey: Map<String, String>
)

/**
 * Mesin Tunggal Normalisasi, Fallback Berjenjang (LBP -> DMP -> Salesman),
 * Pemetaan Alias DB, dan Audit Kesehatan Filter Rayon.
 */
object RayonNormalizationEngine {

    private val multiSpaceRegex = Regex("\\s+")
    private val blankTokens = setOf("", "-", "—", "–", "--", "n/a", "na", "null", "none", "kosong", "(kosong)")

    fun cleanDisplay(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val collapsed = raw.trim().replace(multiSpaceRegex, " ")
        return if (collapsed.lowercase(Locale.ROOT) in blankTokens) "" else collapsed
    }

    fun normalizeKey(raw: String?): String =
        cleanDisplay(raw).lowercase(Locale.ROOT)

    fun isMissing(raw: String?): Boolean = normalizeKey(raw).isEmpty()

    /**
     * Resolusi ringan untuk menyamakan seleksi FilterState (atau Filter Preset)
     * agar selalu menunjuk ke nama Rayon kanonik terkini.
     */
    fun resolveSelectionSet(
        selectedRayons: Set<String>,
        aliases: List<RayonAliasEntity>,
        canonicalByNormalizedKey: Map<String, String>
    ): Set<String> {
        if (selectedRayons.isEmpty()) return emptySet()
        val aliasMap = aliases.associate { normalizeKey(it.rawKey) to cleanDisplay(it.canonicalRayon) }
        val result = LinkedHashSet<String>()
        for (raw in selectedRayons) {
            val k = normalizeKey(raw)
            if (k.isEmpty()) continue
            val mapped = aliasMap[k]?.takeIf { it.isNotEmpty() }
                ?: canonicalByNormalizedKey[k]
                ?: cleanDisplay(raw)
            if (mapped.isNotEmpty()) result.add(mapped)
        }
        return result
    }

    fun normalizeAndAudit(
        rawTransactions: List<TransactionEntity>,
        rawMasterOutlets: List<OutletMasterEntity>,
        rawSurveys: List<CompetitorSurveyEntity> = emptyList(),
        aliases: List<RayonAliasEntity> = emptyList()
    ): NormalizedRayonDataset {
        if (rawTransactions.isEmpty() && rawMasterOutlets.isEmpty() && rawSurveys.isEmpty()) {
            return NormalizedRayonDataset(
                transactions = rawTransactions,
                masterOutlets = rawMasterOutlets,
                surveys = rawSurveys,
                auditReport = RayonAuditReport(),
                canonicalByNormalizedKey = emptyMap()
            )
        }

        // 1. Build alias lookup: normalized raw key -> canonical target
        val aliasMap = HashMap<String, String>(aliases.size)
        for (a in aliases) {
            val rk = normalizeKey(a.rawKey.ifBlank { a.rawLabel })
            val target = cleanDisplay(a.canonicalRayon)
            if (rk.isNotEmpty() && target.isNotEmpty()) {
                aliasMap[rk] = target
            }
        }

        // 2. Gather frequency of each raw spelling per normalized key (DMP + LBP + Surveys)
        // to pick the cleanest canonical display label automatically when casing/spacing differs.
        val spellingCountsByKey = HashMap<String, HashMap<String, Int>>()
        val allRawSet = LinkedHashSet<String>()

        fun recordRaw(raw: String) {
            val cleaned = cleanDisplay(raw)
            if (cleaned.isEmpty()) return
            allRawSet.add(cleaned)
            val key = cleaned.lowercase(Locale.ROOT)
            val inner = spellingCountsByKey.getOrPut(key) { HashMap() }
            inner[cleaned] = (inner[cleaned] ?: 0) + 1
        }

        for (o in rawMasterOutlets) recordRaw(o.rayon)
        for (t in rawTransactions) recordRaw(t.rayon)
        for (s in rawSurveys) recordRaw(s.rayon)

        // Choose canonical display label for every normalized key
        val canonicalByKey = HashMap<String, String>(spellingCountsByKey.size + aliasMap.size)
        for ((key, variants) in spellingCountsByKey) {
            val aliasTarget = aliasMap[key]
            if (!aliasTarget.isNullOrBlank()) {
                canonicalByKey[key] = aliasTarget
            } else {
                // Pick the most frequent spelling; tie-break by preferring Title/Mixed case over ALL CAPS
                val best = variants.entries.maxWithOrNull(
                    compareBy<Map.Entry<String, Int>> { it.value }
                        .thenBy { entry ->
                            val s = entry.key
                            val hasLower = s.any { it.isLowerCase() }
                            val hasUpper = s.any { it.isUpperCase() }
                            if (hasLower && hasUpper) 1 else 0
                        }
                        .thenBy { it.key }
                )?.key ?: key
                canonicalByKey[key] = best
            }
        }
        // Also ensure chained alias targets resolve to one consistent casing
        for ((rk, target) in aliasMap) {
            val tk = target.lowercase(Locale.ROOT)
            val finalTarget = aliasMap[tk] ?: canonicalByKey[tk] ?: target
            canonicalByKey[rk] = finalTarget
        }

        val aliasUsageCounts = HashMap<String, Int>()
        fun resolveDirect(raw: String): String {
            val cleaned = cleanDisplay(raw)
            if (cleaned.isEmpty()) return ""
            val key = cleaned.lowercase(Locale.ROOT)
            if (aliasMap.containsKey(key)) {
                aliasUsageCounts[key] = (aliasUsageCounts[key] ?: 0) + 1
            }
            return canonicalByKey[key] ?: cleaned
        }

        // 3. Normalize Master Outlets (DMP) & build lookup indices for fallback
        val dmpRayonByNo = HashMap<String, String>()
        val dmpRayonByKey = HashMap<String, String>()
        val dmpRayonByName = HashMap<String, String>()
        val salesmanRayonVotes = HashMap<String, HashMap<String, Int>>()

        fun voteSalesmanRayon(salesman: String, rayon: String, weight: Int) {
            val smKey = salesman.trim().lowercase(Locale.ROOT)
            if (smKey.isEmpty() || smKey == "—" || rayon.isEmpty()) return
            val votes = salesmanRayonVotes.getOrPut(smKey) { HashMap() }
            votes[rayon] = (votes[rayon] ?: 0) + weight
        }

        var unmappedMasterCount = 0
        val unmappedAcc = LinkedHashMap<String, MutableUnmappedAcc>()

        val normalizedOutlets = ArrayList<OutletMasterEntity>(rawMasterOutlets.size)
        for (o in rawMasterOutlets) {
            val resolved = resolveDirect(o.rayon)
            val finalRayon = resolved.ifBlank { "—" }
            if (resolved.isNotEmpty()) {
                val no = o.outletNo.trim()
                val key = o.outletKey.trim()
                val nmUpper = o.outlet.trim().uppercase(Locale.ROOT)
                if (no.isNotEmpty()) dmpRayonByNo.putIfAbsent(no, resolved)
                if (key.isNotEmpty()) dmpRayonByKey.putIfAbsent(key, resolved)
                if (no.isNotEmpty() && nmUpper.isNotEmpty()) dmpRayonByKey.putIfAbsent("$no|${o.outlet.trim()}", resolved)
                if (nmUpper.isNotEmpty()) dmpRayonByName.putIfAbsent(nmUpper, resolved)
                voteSalesmanRayon(o.salesman, resolved, weight = 3)
            } else {
                unmappedMasterCount++
                val uk = o.outletNo.trim().ifBlank { o.outlet.trim().uppercase(Locale.ROOT) }
                if (uk.isNotEmpty()) {
                    val acc = unmappedAcc.getOrPut(uk) {
                        MutableUnmappedAcc(
                            outletName = o.outlet.ifBlank { o.outletNo },
                            salesman = o.salesman,
                            kabupaten = o.kabupaten
                        )
                    }
                    acc.hasDmp = true
                }
            }
            normalizedOutlets.add(if (o.rayon == finalRayon) o else o.copy(rayon = finalRayon))
        }

        // Also gather salesman rayon votes from LBP rows that DO have a direct rayon
        for (t in rawTransactions) {
            val direct = resolveDirect(t.rayon)
            if (direct.isNotEmpty()) {
                voteSalesmanRayon(t.salesman, direct, weight = 1)
            }
        }

        val dominantSalesmanRayon = HashMap<String, String>(salesmanRayonVotes.size)
        for ((smKey, votes) in salesmanRayonVotes) {
            val best = votes.entries.maxByOrNull { it.value }?.key
            if (!best.isNullOrBlank()) {
                dominantSalesmanRayon[smKey] = best
            }
        }

        // Fill unmapped DMP outlets from Salesman fallback if available
        val finalMasterOutlets = ArrayList<OutletMasterEntity>(normalizedOutlets.size)
        var finalUnmappedMaster = 0
        for (o in normalizedOutlets) {
            if (o.rayon != "—") {
                finalMasterOutlets.add(o)
                continue
            }
            val smFallback = dominantSalesmanRayon[o.salesman.trim().lowercase(Locale.ROOT)]
            if (!smFallback.isNullOrBlank()) {
                finalMasterOutlets.add(o.copy(rayon = smFallback))
                val no = o.outletNo.trim()
                if (no.isNotEmpty()) dmpRayonByNo.putIfAbsent(no, smFallback)
            } else {
                finalUnmappedMaster++
                finalMasterOutlets.add(o)
            }
        }

        // 4. Normalize Transactions (LBP) with LBP -> DMP -> Salesman fallback & detect LBP vs DMP conflicts
        var fallbackFromDmp = 0
        var fallbackFromSalesman = 0
        var unmappedTx = 0
        val conflictAcc = LinkedHashMap<String, MutableConflictAcc>()
        val distAcc = LinkedHashMap<String, MutableDistAcc>()

        val normalizedTransactions = ArrayList<TransactionEntity>(rawTransactions.size)
        for (t in rawTransactions) {
            val direct = resolveDirect(t.rayon)
            val no = t.outletNo.trim()
            val nmUpper = t.outlet.trim().uppercase(Locale.ROOT)
            val dmpRayon = (if (no.isNotEmpty()) dmpRayonByNo[no] else null)
                ?: (if (t.outletKey.isNotBlank()) dmpRayonByKey[t.outletKey.trim()] else null)
                ?: (if (nmUpper.isNotEmpty()) dmpRayonByName[nmUpper] else null)

            var isFallback = false
            val resolved: String = when {
                direct.isNotEmpty() -> {
                    // Check conflict with DMP
                    if (!dmpRayon.isNullOrBlank() && !direct.equals(dmpRayon, ignoreCase = true)) {
                        val ck = "${no.ifBlank { nmUpper }}|$direct|$dmpRayon"
                        val acc = conflictAcc.getOrPut(ck) {
                            MutableConflictAcc(
                                outletKey = no.ifBlank { t.outletKey },
                                outletName = t.outlet.ifBlank { no },
                                salesman = t.salesman,
                                lbpRayon = direct,
                                dmpRayon = dmpRayon
                            )
                        }
                        acc.txCount++
                        acc.omset += if (t.tt == "F") t.amount else -t.amount
                    }
                    direct
                }
                !dmpRayon.isNullOrBlank() -> {
                    fallbackFromDmp++
                    isFallback = true
                    dmpRayon
                }
                else -> {
                    val smRayon = dominantSalesmanRayon[t.salesman.trim().lowercase(Locale.ROOT)]
                    if (!smRayon.isNullOrBlank()) {
                        fallbackFromSalesman++
                        isFallback = true
                        smRayon
                    } else {
                        unmappedTx++
                        val uk = no.ifBlank { nmUpper }
                        if (uk.isNotEmpty()) {
                            val acc = unmappedAcc.getOrPut(uk) {
                                MutableUnmappedAcc(
                                    outletName = t.outlet.ifBlank { no },
                                    salesman = t.salesman,
                                    kabupaten = t.kabupaten
                                )
                            }
                            acc.hasLbp = true
                            acc.txCount++
                            acc.omset += if (t.tt == "F") t.amount else -t.amount
                        }
                        ""
                    }
                }
            }

            val finalRayon = resolved.ifBlank { "—" }
            val updated = if (t.rayon == finalRayon) t else t.copy(rayon = finalRayon)
            normalizedTransactions.add(updated)

            if (resolved.isNotEmpty()) {
                val d = distAcc.getOrPut(resolved) { MutableDistAcc(resolved) }
                d.omset += if (t.tt == "F") t.amount else -t.amount
                if (t.netCarton.isFinite()) d.carton += t.netCarton
                d.txCount++
                if (isFallback) d.fallbackTxCount++
                if (t.tt == "F") {
                    val oId = no.ifBlank { nmUpper }
                    if (oId.isNotEmpty()) d.activeOutlets.add(oId)
                }
                if (t.salesman.isNotBlank() && t.salesman != "—") d.salesmen.add(t.salesman.trim())
            }
        }

        // Accumulate master outlet stats into distribution
        for (o in finalMasterOutlets) {
            if (o.rayon == "—") continue
            val d = distAcc.getOrPut(o.rayon) { MutableDistAcc(o.rayon) }
            val oId = o.outletNo.trim().ifBlank { o.outlet.trim().uppercase(Locale.ROOT) }
            if (oId.isNotEmpty()) d.masterOutlets.add(oId)
            if (o.salesman.isNotBlank() && o.salesman != "—") d.salesmen.add(o.salesman.trim())
        }

        // 5. Normalize Competitor Surveys
        var unmappedSurveys = 0
        val normalizedSurveys = ArrayList<CompetitorSurveyEntity>(rawSurveys.size)
        for (s in rawSurveys) {
            val direct = resolveDirect(s.rayon)
            val resolved = when {
                direct.isNotEmpty() -> direct
                s.outletNo.isNotBlank() && dmpRayonByNo.containsKey(s.outletNo.trim()) ->
                    dmpRayonByNo[s.outletNo.trim()].orEmpty()
                s.outletKey.isNotBlank() && dmpRayonByKey.containsKey(s.outletKey.trim()) ->
                    dmpRayonByKey[s.outletKey.trim()].orEmpty()
                s.outletName.isNotBlank() && dmpRayonByName.containsKey(s.outletName.trim().uppercase(Locale.ROOT)) ->
                    dmpRayonByName[s.outletName.trim().uppercase(Locale.ROOT)].orEmpty()
                else -> dominantSalesmanRayon[s.salesman.trim().lowercase(Locale.ROOT)].orEmpty()
            }
            val finalRayon = resolved.ifBlank { "—" }
            if (resolved.isEmpty()) {
                unmappedSurveys++
            } else {
                val d = distAcc.getOrPut(resolved) { MutableDistAcc(resolved) }
                d.surveyCount++
            }
            normalizedSurveys.add(if (s.rayon == finalRayon) s else s.copy(rayon = finalRayon))
        }

        // 6. Detect Variant Groups (same lowercase key with >1 raw spelling, OR similar compact token like "R1" vs "Rayon 1")
        val variantGroups = ArrayList<RayonVariantFinding>()
        for ((key, variants) in spellingCountsByKey) {
            if (variants.size > 1) {
                val canonical = canonicalByKey[key] ?: variants.keys.first()
                variantGroups.add(
                    RayonVariantFinding(
                        canonicalRayon = canonical,
                        rawVariants = variants.keys.sorted(),
                        totalRows = variants.values.sum(),
                        isAutoMergedByCase = true
                    )
                )
            }
        }
        // Also detect near-duplicate canonical names ignoring separators/leading zeros (e.g. "Rayon 01" vs "Rayon 1", "Rayon-A" vs "Rayon A")
        val canonicalList = distAcc.keys.sorted()
        val fuzzyBuckets = HashMap<String, MutableList<String>>()
        for (c in canonicalList) {
            val sig = fuzzySignature(c)
            if (sig.isNotEmpty()) {
                fuzzyBuckets.getOrPut(sig) { ArrayList() }.add(c)
            }
        }
        for ((_, group) in fuzzyBuckets) {
            if (group.size > 1) {
                val primary = group.maxByOrNull { distAcc[it]?.txCount ?: 0 } ?: group.first()
                variantGroups.add(
                    RayonVariantFinding(
                        canonicalRayon = primary,
                        rawVariants = group.sorted(),
                        totalRows = group.sumOf { distAcc[it]?.txCount ?: 0 },
                        isAutoMergedByCase = false
                    )
                )
            }
        }

        val distribution = distAcc.values
            .map { d ->
                val notYet = d.masterOutlets.count { it !in d.activeOutlets }
                RayonDistributionRow(
                    rayon = d.rayon,
                    omset = d.omset,
                    carton = d.carton,
                    oaCount = d.activeOutlets.size,
                    masterCount = d.masterOutlets.size,
                    notYetCount = notYet,
                    salesmanCount = d.salesmen.size,
                    surveyCount = d.surveyCount,
                    fallbackTxCount = d.fallbackTxCount,
                    txCount = d.txCount
                )
            }
            .sortedByDescending { it.omset }

        val conflicts = conflictAcc.values
            .map { c ->
                RayonConflictFinding(
                    outletKey = c.outletKey,
                    outletName = c.outletName,
                    salesman = c.salesman,
                    lbpRayon = c.lbpRayon,
                    dmpRayon = c.dmpRayon,
                    txCount = c.txCount,
                    omset = c.omset
                )
            }
            .sortedByDescending { abs(it.omset) }

        val unmappedFindings = unmappedAcc.values
            .filter { it.hasLbp || it.hasDmp }
            .map { u ->
                val src = when {
                    u.hasLbp && u.hasDmp -> "LBP+DMP"
                    u.hasLbp -> "LBP"
                    else -> "DMP"
                }
                RayonUnmappedFinding(
                    source = src,
                    outletName = u.outletName,
                    salesman = u.salesman,
                    kabupaten = u.kabupaten,
                    txCount = u.txCount,
                    omset = u.omset
                )
            }
            .sortedWith(compareByDescending<RayonUnmappedFinding> { it.txCount }.thenByDescending { abs(it.omset) })

        val totalRecords = rawTransactions.size + rawMasterOutlets.size
        val mappedRecords = (rawTransactions.size - unmappedTx) + (rawMasterOutlets.size - finalUnmappedMaster)
        val healthPct = if (totalRecords > 0) (mappedRecords.toDouble() / totalRecords.toDouble()) * 100.0 else 100.0

        val report = RayonAuditReport(
            healthScorePct = healthPct.coerceIn(0.0, 100.0),
            canonicalRayonCount = distribution.size,
            totalTxCount = rawTransactions.size,
            totalMasterCount = rawMasterOutlets.size,
            totalSurveyCount = rawSurveys.size,
            fallbackFromDmpTxCount = fallbackFromDmp,
            fallbackFromSalesmanTxCount = fallbackFromSalesman,
            unmappedTxCount = unmappedTx,
            unmappedMasterCount = finalUnmappedMaster,
            unmappedSurveyCount = unmappedSurveys,
            distribution = distribution,
            variantGroups = variantGroups.sortedBy { it.isAutoMergedByCase },
            lbpDmpConflicts = conflicts,
            unmappedEntities = unmappedFindings,
            aliasUsageCounts = aliasUsageCounts,
            allRawRayonLabels = allRawSet.sorted(),
            allCanonicalRayonLabels = canonicalList
        )

        return NormalizedRayonDataset(
            transactions = normalizedTransactions,
            masterOutlets = finalMasterOutlets,
            surveys = normalizedSurveys,
            auditReport = report,
            canonicalByNormalizedKey = canonicalByKey
        )
    }

    fun buildAuditCsvData(report: RayonAuditReport): Pair<List<String>, List<List<String>>> {
        val headers = listOf(
            "Kategori",
            "Rayon / Sumber",
            "Outlet / Varian",
            "Salesman / Target",
            "Transaksi / OA",
            "Omset (Rp)",
            "Keterangan"
        )
        val rows = mutableListOf<List<String>>()
        rows.add(
            listOf(
                "RINGKASAN",
                "${report.canonicalRayonCount} Rayon Kanonik",
                "Skor Kesehatan ${M245Formatters.pct(report.healthScorePct)}",
                "Fallback DMP=${report.fallbackFromDmpTxCount}, Sales=${report.fallbackFromSalesmanTxCount}",
                "${report.totalTxCount} LBP / ${report.totalMasterCount} DMP",
                "",
                "Konflik=${report.lbpDmpConflicts.size} | Varian=${report.variantGroups.size} | TanpaRayon=${report.unmappedTxCount} tx"
            )
        )
        report.distribution.forEach { d ->
            rows.add(
                listOf(
                    "DISTRIBUSI",
                    d.rayon,
                    "${d.masterCount} DMP (${d.notYetCount} blm beli)",
                    "${d.salesmanCount} Salesman",
                    "${d.oaCount} OA / ${d.txCount} baris",
                    String.format(Locale.US, "%.0f", d.omset),
                    "Karton=${M245Formatters.fmtKtn(d.carton)} | Fallback=${d.fallbackTxCount} | Survey=${d.surveyCount}"
                )
            )
        }
        report.lbpDmpConflicts.forEach { c ->
            rows.add(
                listOf(
                    "KONFLIK_LBP_DMP",
                    "LBP: ${c.lbpRayon} vs DMP: ${c.dmpRayon}",
                    c.outletName,
                    c.salesman,
                    "${c.txCount} baris",
                    String.format(Locale.US, "%.0f", c.omset),
                    "Disarankan buat alias atau samakan ke DMP (${c.dmpRayon})"
                )
            )
        }
        report.variantGroups.forEach { v ->
            rows.add(
                listOf(
                    "VARIAN_NAMA",
                    v.canonicalRayon,
                    v.rawVariants.joinToString(" | "),
                    if (v.isAutoMergedByCase) "Otomatis Disatukan" else "Perlu Alias",
                    "${v.totalRows} baris",
                    "",
                    if (v.isAutoMergedByCase) "Beda huruf besar/kecil atau spasi" else "Penulisan mirip (angka/tanda baca)"
                )
            )
        }
        report.unmappedEntities.forEach { u ->
            rows.add(
                listOf(
                    "TANPA_RAYON",
                    u.source,
                    u.outletName,
                    u.salesman,
                    "${u.txCount} baris",
                    String.format(Locale.US, "%.0f", u.omset),
                    "Kabupaten: ${u.kabupaten}"
                )
            )
        }
        return headers to rows
    }

    private fun fuzzySignature(label: String): String {
        val cleaned = label.lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]"), "")
            .replace(Regex("(?<=\\D)0+(?=\\d)"), "") // "rayon01" -> "rayon1"
        return cleaned
    }

    private class MutableDistAcc(val rayon: String) {
        var omset = 0.0
        var carton = 0.0
        var txCount = 0
        var fallbackTxCount = 0
        var surveyCount = 0
        val activeOutlets = HashSet<String>()
        val masterOutlets = HashSet<String>()
        val salesmen = HashSet<String>()
    }

    private class MutableConflictAcc(
        val outletKey: String,
        val outletName: String,
        val salesman: String,
        val lbpRayon: String,
        val dmpRayon: String
    ) {
        var txCount = 0
        var omset = 0.0
    }

    private class MutableUnmappedAcc(
        val outletName: String,
        val salesman: String,
        val kabupaten: String
    ) {
        var hasLbp = false
        var hasDmp = false
        var txCount = 0
        var omset = 0.0
    }
}
