package com.example.domain

import com.example.data.local.TransactionEntity
import com.example.domain.settings.DynamicKpiAccent
import com.example.domain.settings.DynamicKpiRule
import com.example.domain.settings.DynamicKpiRuleEngine
import com.example.domain.settings.FocusProductRule
import com.example.domain.settings.MustHaveRule
import com.example.domain.settings.NplRule
import com.example.domain.settings.ProgramBasisUnit
import com.example.domain.settings.PromoProgramRule
import com.example.domain.settings.SharedMetricUnit
import com.example.domain.settings.SharedRuleEngine
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

/**
 * Filter cepat berbasis status PR Misi Komersial di Modul Outlet.
 */
enum class OutletMissionFilter(val label: String) {
    ALL("Semua Misi"),
    ANY_GAP("Ada PR Misi"),
    FOCUS_GAP("Fokus Kurang"),
    NPL_GAP("NPL Kurang"),
    PROGRAM_GAP("Program Kurang"),
    MHS_GAP("MHS Kurang")
}

/**
 * Metadata satu item PR misi yang belum terpenuhi di sebuah outlet.
 * Menyimpan nama aturan/slot beserta cakupan produk/subbrand/divisi untuk analisis Insight lintas pilar.
 */
data class OutletMissionMissingItem(
    val label: String,
    val pitchLabel: String = label,
    val productsNorm: Set<String> = emptySet(),
    val subbrandsNorm: Set<String> = emptySet(),
    val divisiNorm: Set<String> = emptySet(),
    val displayKeywords: Set<String> = emptySet()
)

/**
 * Status satu pilar misi komersial untuk sebuah outlet.
 * Format standar lapangan: "Terpenuhi/Total : Nama Aturan/Slot Belum Tercapai" (atau "-" jika tuntas).
 */
data class OutletMissionPillarStatus(
    val fulfilledCount: Int = 0,
    val totalCount: Int = 0,
    val missingLabels: List<String> = emptyList(),
    val fulfilledLabels: List<String> = emptyList(),
    val missingItems: List<OutletMissionMissingItem> = emptyList()
) {
    val isApplicable: Boolean
        get() = totalCount > 0

    val isComplete: Boolean
        get() = totalCount > 0 && fulfilledCount >= totalCount

    val hasGap: Boolean
        get() = totalCount > 0 && fulfilledCount < totalCount

    val missingCount: Int
        get() = (totalCount - fulfilledCount).coerceAtLeast(0)

    val scoreText: String
        get() = if (totalCount > 0) "$fulfilledCount/$totalCount" else "—"

    val missingText: String
        get() = when {
            totalCount <= 0 -> "—"
            missingLabels.isEmpty() -> "-"
            else -> missingLabels.joinToString(", ")
        }

    fun formatInlineValue(): String =
        if (totalCount <= 0) "—" else "$fulfilledCount/$totalCount : $missingText"

    fun formatLabeled(prefix: String): String =
        if (totalCount <= 0) "$prefix —" else "$prefix $fulfilledCount/$totalCount : $missingText"
}

/**
 * Pilar misi kustom hasil konfigurasi Studio KPI Dinamis untuk satu outlet.
 */
data class OutletDynamicMissionPillar(
    val ruleId: String,
    val title: String,
    val badge: String = "KPI",
    val accentToken: DynamicKpiAccent = DynamicKpiAccent.PRIMARY,
    val status: OutletMissionPillarStatus = OutletMissionPillarStatus()
)

/**
 * Bundel lengkap 4 pilar misi bawaan + pilar KPI Dinamis kustom + Insight kombo otomatis untuk satu outlet:
 * 1. PRODUK FOKUS (berbasis nama aturan FocusProductRule, berlaku untuk semua Tipe Outlet)
 * 2. NPL (berbasis nama aturan NplRule + minCartonPerOutlet, berlaku untuk semua Tipe Outlet)
 * 3. PROGRAM BERJALAN (berbasis nama aturan PromoProgramRule, mengikuti Tipe Outlet & Channel)
 * 4. MUST HAVE SKU (berbasis nama slot MustHaveSlot + minValue/unit, mengikuti Tipe Outlet & Channel)
 * 5+. KPI DINAMIS (berbasis aturan visual dari Studio KPI Dinamis)
 */
data class OutletMissionSummary(
    val mustHave: OutletMissionPillarStatus = OutletMissionPillarStatus(),
    val focus: OutletMissionPillarStatus = OutletMissionPillarStatus(),
    val npl: OutletMissionPillarStatus = OutletMissionPillarStatus(),
    val program: OutletMissionPillarStatus = OutletMissionPillarStatus(),
    val customPillars: List<OutletDynamicMissionPillar> = emptyList(),
    val actionInsight: String = "",
    val comboPillarCount: Int = 0
) {
    val hasAnyApplicable: Boolean
        get() = focus.isApplicable ||
            npl.isApplicable ||
            program.isApplicable ||
            mustHave.isApplicable ||
            customPillars.any { it.status.isApplicable }

    val totalItems: Int
        get() = focus.totalCount +
            npl.totalCount +
            program.totalCount +
            mustHave.totalCount +
            customPillars.sumOf { it.status.totalCount }

    val totalFulfilled: Int
        get() = focus.fulfilledCount +
            npl.fulfilledCount +
            program.fulfilledCount +
            mustHave.fulfilledCount +
            customPillars.sumOf { it.status.fulfilledCount }

    val totalMissing: Int
        get() = (totalItems - totalFulfilled).coerceAtLeast(0)

    val hasPendingMission: Boolean
        get() = focus.hasGap ||
            npl.hasGap ||
            program.hasGap ||
            mustHave.hasGap ||
            customPillars.any { it.status.hasGap }

    val completionPct: Double
        get() = if (totalItems > 0) (totalFulfilled.toDouble() / totalItems.toDouble()) * 100.0 else 100.0

    fun matchesFilter(filter: OutletMissionFilter): Boolean = when (filter) {
        OutletMissionFilter.ALL -> true
        OutletMissionFilter.ANY_GAP -> hasPendingMission
        OutletMissionFilter.FOCUS_GAP -> focus.hasGap
        OutletMissionFilter.NPL_GAP -> npl.hasGap
        OutletMissionFilter.PROGRAM_GAP -> program.hasGap
        OutletMissionFilter.MHS_GAP -> mustHave.hasGap
    }

    fun matchesCustomRuleGap(ruleId: String?): Boolean {
        if (ruleId.isNullOrBlank()) return true
        return customPillars.any { it.ruleId == ruleId && it.status.hasGap }
    }

    companion object {
        val EMPTY = OutletMissionSummary()
    }
}

/**
 * Mesin evaluasi Checklist Misi per Outlet & Sintesis Insight Kombo Lintas Pilar.
 *
 * Prinsip evaluasi mengikuti 100% konfigurasi di menu Pengaturan:
 * 1. Produk Fokus: 1 aturan aktif = 1 item bernama `rule.name` (bukan nama SKU mentah).
 *    Terpenuhi bila outlet memiliki faktur sah pada cakupan aturan tersebut.
 * 2. NPL: 1 aturan aktif = 1 item bernama `rule.name` (bukan nama SKU mentah).
 *    Terpenuhi bila volume karton faktur mencapai `minCartonPerOutlet` (atau >0 bila 0).
 * 3. Program Berjalan: 1 aturan aktif (cocok Tipe/Channel/Salesman) = 1 item bernama `rule.name`.
 *    Terpenuhi bila capaian Omset/Karton mencapai minimal strata pertama (atau >0 bila tanpa strata).
 * 4. Must Have SKU: tiap slot pada aturan aktif (cocok Tipe/Channel/Salesman) = 1 item bernama slot
 *    (`slot.displayTitle`), terpenuhi bila metrik faktur sesuai `slot.unit` mencapai `slot.minValue`.
 */
object OutletMissionEngine {

    private enum class MissionPillarKind(val displayName: String, val priorityWeight: Int) {
        FOCUS("Produk Fokus", 5),
        NPL("NPL", 4),
        DYNAMIC("KPI Dinamis", 3),
        PROGRAM("Program Berjalan", 2),
        MUST_HAVE("Must Have SKU", 1)
    }

    private val BOILERPLATE_PREFIXES = listOf(
        "produk fokus ",
        "fokus produk ",
        "fokus ",
        "new produk launching ",
        "new product launching ",
        "npl ",
        "program berjalan ",
        "program ",
        "promo ",
        "pkt retail ",
        "pkt grosir ",
        "pkt semi grosir ",
        "pkt ",
        "paket retail ",
        "paket grosir ",
        "paket ",
        "must have sku ",
        "must have ",
        "mhs "
    )

    private val STOP_TOKENS = setOf(
        "produk", "fokus", "npl", "program", "berjalan", "promo", "pkt", "paket",
        "retail", "grosir", "semi", "must", "have", "sku", "mhs", "q1", "q2", "q3", "q4",
        "bln", "bulan", "all", "gt", "mt", "dan", "yang", "untuk", "display", "khusus",
        "target", "bonus", "diskon", "strata", "tier", "new", "launching", "item"
    )

    fun evaluateForOutlets(
        outlets: List<OutletMonitoringRow>,
        allRows: List<TransactionEntity>,
        filteredRows: List<TransactionEntity>,
        commercialRules: SalesmanCommercialRuleSet
    ): Map<String, OutletMissionSummary> {
        if (outlets.isEmpty()) return emptyMap()

        val activeFocus = commercialRules.activeFocusRules
        val activeNpl = commercialRules.activeNplRules
        val activePromo = commercialRules.activePromoRules
        val activeMustHave = commercialRules.activeMustHaveRules.filter { it.slots.isNotEmpty() }
        val activeDynamic = commercialRules.activeDynamicKpiRules.filter { it.showInOutletMission }

        if (activeFocus.isEmpty() && activeNpl.isEmpty() && activePromo.isEmpty() && activeMustHave.isEmpty() && activeDynamic.isEmpty()) {
            return emptyMap()
        }

        // Jendela tanggal aktif dari filteredRows agar periode historis tidak tercampur
        var minFilteredDay = ""
        var maxFilteredDay = ""
        for (r in filteredRows) {
            val d = r.day.trim()
            if (d.isEmpty()) continue
            if (minFilteredDay.isEmpty() || d < minFilteredDay) minFilteredDay = d
            if (maxFilteredDay.isEmpty() || d > maxFilteredDay) maxFilteredDay = d
        }

        // Kelompokkan transaksi berdasarkan outletKey untuk lookup cepat O(1)
        val outletKeySet = outlets.mapTo(HashSet(outlets.size)) { it.key }
        val allTxByOutlet = HashMap<String, MutableList<TransactionEntity>>(outlets.size)
        val filteredTxByOutlet = HashMap<String, MutableList<TransactionEntity>>(outlets.size)

        for (r in allRows) {
            val key = r.outletNo.trim().ifEmpty { r.outlet.trim() }
            if (key.isEmpty() || key !in outletKeySet) continue
            allTxByOutlet.getOrPut(key) { ArrayList() }.add(r)
        }
        for (r in filteredRows) {
            val key = r.outletNo.trim().ifEmpty { r.outlet.trim() }
            if (key.isEmpty() || key !in outletKeySet) continue
            filteredTxByOutlet.getOrPut(key) { ArrayList() }.add(r)
        }

        // 1. Produk Fokus: 1 aturan = 1 item bernama rule.name (bukan dipecah menjadi nama barang/SKU)
        val normFocus = activeFocus.map { rule ->
            val ruleLabel = cleanRuleDisplayName(
                ruleName = rule.name,
                subbrands = rule.subbrands,
                products = rule.products,
                divisi = rule.divisi,
                fallback = "Produk Fokus"
            )
            val pitchLabel = extractPitchLabel(ruleLabel, rule.subbrands, rule.products)
            PreparedRuleItem(
                label = ruleLabel,
                pitchLabel = pitchLabel,
                startDate = rule.startDate,
                endDate = rule.endDate,
                salesmanNorm = norm(rule.salesman),
                divisiNorm = normSet(rule.divisi),
                subbrandsNorm = normSet(rule.subbrands),
                productsNorm = normSet(rule.products),
                displayKeywords = extractKeywords(ruleLabel, rule.subbrands),
                minCartonPerOutlet = 0.0,
                useRuleDates = shouldUseRuleDateWindow(rule.startDate, rule.endDate, minFilteredDay, maxFilteredDay)
            )
        }

        // 2. NPL: 1 aturan = 1 item bernama rule.name + minCartonPerOutlet dari pengaturan NPL
        val normNpl = activeNpl.map { rule ->
            val ruleLabel = cleanRuleDisplayName(
                ruleName = rule.name,
                subbrands = rule.subbrands,
                products = rule.products,
                divisi = rule.divisi,
                fallback = "NPL"
            )
            val pitchLabel = extractPitchLabel(ruleLabel, rule.subbrands, rule.products)
            PreparedRuleItem(
                label = ruleLabel,
                pitchLabel = pitchLabel,
                startDate = rule.startDate,
                endDate = rule.endDate,
                salesmanNorm = norm(rule.salesman),
                divisiNorm = normSet(rule.divisi),
                subbrandsNorm = normSet(rule.subbrands),
                productsNorm = normSet(rule.products),
                displayKeywords = extractKeywords(ruleLabel, rule.subbrands),
                minCartonPerOutlet = rule.minCartonPerOutlet,
                useRuleDates = shouldUseRuleDateWindow(rule.startDate, rule.endDate, minFilteredDay, maxFilteredDay)
            )
        }

        // 3. Program Berjalan: 1 aturan = 1 item bernama rule.name
        val normPromo = activePromo.map { rule ->
            val ruleLabel = shortMissionLabel(rule.name.ifBlank { "Program" })
            val pitchLabel = extractPitchLabel(ruleLabel, rule.subbrands, rule.products)
            PreparedPromoRule(
                rule = rule,
                label = ruleLabel,
                pitchLabel = pitchLabel,
                salesmanNorm = norm(rule.salesman),
                channelsNorm = normSet(rule.channels),
                typesNorm = normSet(rule.outletTypes),
                divisiNorm = normSet(rule.divisi),
                subbrandsNorm = normSet(rule.subbrands),
                productsNorm = normSet(rule.products),
                displayKeywords = extractKeywords(ruleLabel, rule.subbrands),
                sortedStrata = rule.strata.filter { it.minValue > 0.0 }.sortedBy { it.minValue },
                useRuleDates = shouldUseRuleDateWindow(rule.startDate, rule.endDate, minFilteredDay, maxFilteredDay)
            )
        }

        // 4. Must Have SKU: tiap slot bernama slot.displayTitle
        val normMustHave = activeMustHave.map { rule ->
            PreparedMustHaveRule(
                rule = rule,
                salesmanNorm = norm(rule.salesman),
                channelsNorm = normSet(rule.channels),
                typesNorm = normSet(rule.outletTypes),
                useRuleDates = shouldUseRuleDateWindow(rule.startDate, rule.endDate, minFilteredDay, maxFilteredDay),
                slots = rule.slots.map { slot ->
                    val slotLabel = shortMissionLabel(slot.displayTitle)
                    val pitchLabel = extractPitchLabel(slotLabel, slot.subbrands, slot.products)
                    PreparedSlot(
                        label = slotLabel,
                        pitchLabel = pitchLabel,
                        productsNorm = normSet(slot.products),
                        subbrandsNorm = normSet(slot.subbrands),
                        displayKeywords = extractKeywords(slotLabel, slot.subbrands),
                        unit = slot.unit.sharedUnit,
                        minValue = slot.minValue
                    )
                }
            )
        }

        // 5. KPI Dinamis (Studio KPI): tiap aturan aktif dengan showInOutletMission = true menjadi 1 pilar mandiri
        val normDynamic = activeDynamic.map { rule ->
            val ruleLabel = cleanRuleDisplayName(
                ruleName = rule.name,
                subbrands = rule.subbrands,
                products = rule.products,
                divisi = rule.divisi,
                fallback = "KPI Dinamis"
            )
            val pitchLabel = extractPitchLabel(ruleLabel, rule.subbrands, rule.products)
            PreparedDynamicKpiRule(
                rule = rule,
                label = ruleLabel,
                pitchLabel = pitchLabel,
                salesmanNorm = norm(rule.salesman),
                channelsNorm = normSet(rule.channels),
                typesNorm = normSet(rule.outletTypes),
                divisiNorm = normSet(rule.divisi),
                subbrandsNorm = normSet(rule.subbrands),
                productsNorm = normSet(rule.products),
                displayKeywords = extractKeywords(ruleLabel, rule.subbrands),
                useRuleDates = shouldUseRuleDateWindow(rule.startDate, rule.endDate, minFilteredDay, maxFilteredDay)
            )
        }

        val result = HashMap<String, OutletMissionSummary>(outlets.size)

        for (outlet in outlets) {
            val smNorm = norm(outlet.salesman)
            val chNorm = norm(outlet.channel)
            val tpNorm = norm(outlet.tipe)
            val outletAllTx = allTxByOutlet[outlet.key].orEmpty()
            val outletFilteredTx = filteredTxByOutlet[outlet.key].orEmpty()

            val focusStatus = evaluateFocusOrNpl(
                rules = normFocus,
                smNorm = smNorm,
                outletAllTx = outletAllTx,
                outletFilteredTx = outletFilteredTx
            )
            val nplStatus = evaluateFocusOrNpl(
                rules = normNpl,
                smNorm = smNorm,
                outletAllTx = outletAllTx,
                outletFilteredTx = outletFilteredTx
            )
            val promoStatus = evaluatePromo(
                rules = normPromo,
                smNorm = smNorm,
                chNorm = chNorm,
                tpNorm = tpNorm,
                outletAllTx = outletAllTx,
                outletFilteredTx = outletFilteredTx
            )
            val mhsStatus = evaluateMustHave(
                rules = normMustHave,
                smNorm = smNorm,
                chNorm = chNorm,
                tpNorm = tpNorm,
                outletAllTx = outletAllTx,
                outletFilteredTx = outletFilteredTx
            )
            val customPillars = evaluateDynamicKpis(
                rules = normDynamic,
                smNorm = smNorm,
                chNorm = chNorm,
                tpNorm = tpNorm,
                outletAllTx = outletAllTx,
                outletFilteredTx = outletFilteredTx
            )

            val baseSummary = OutletMissionSummary(
                mustHave = mhsStatus,
                focus = focusStatus,
                npl = nplStatus,
                program = promoStatus,
                customPillars = customPillars
            )
            val (insightText, comboCount) = synthesizeInsight(baseSummary, outlet.gapOms)
            result[outlet.key] = baseSummary.copy(
                actionInsight = insightText,
                comboPillarCount = comboCount
            )
        }

        return result
    }

    /**
     * Menghasilkan kalimat Insight taktis otomatis untuk 1 outlet:
     * 1. Mencari irisan lintas pilar (produk/subbrand/kata kunci yang menyelesaikan ≥2 pilar sekaligus)
     *    atau paket penawaran ringkas (maks 3–4 item) yang mencakup sebanyak mungkin pilar yang masih kurang.
     * 2. Jika hanya 1 pilar yang masih kurang, memprioritaskan penawaran pilar tersebut + menyebut Gap Omset.
     * 3. Jika seluruh misi tuntas, mendorong repeat order untuk menutup Gap Omset atau upsell jika sudah surplus.
     */
    fun synthesizeInsight(
        summary: OutletMissionSummary,
        gapOms: Double
    ): Pair<String, Int> {
        if (!summary.hasAnyApplicable) return "" to 0

        if (!summary.hasPendingMission) {
            return if (gapOms < -500.0) {
                val gapTxt = M245Formatters.compactFieldAmount(gapOms, uppercaseSuffix = true)
                "Semua misi tuntas! Dorong repeat order SKU utama untuk tutup Gap $gapTxt." to 0
            } else {
                "Semua misi & target omset tuntas — jaga stok display dan dorong upsell." to 0
            }
        }

        val entries = ArrayList<PendingEntry>()
        collectPendingEntries(MissionPillarKind.FOCUS, summary.focus, entries)
        collectPendingEntries(MissionPillarKind.NPL, summary.npl, entries)
        collectPendingEntries(MissionPillarKind.PROGRAM, summary.program, entries)
        collectPendingEntries(MissionPillarKind.MUST_HAVE, summary.mustHave, entries)
        for (custom in summary.customPillars) {
            collectPendingEntries(MissionPillarKind.DYNAMIC, custom.status, entries)
        }

        if (entries.isEmpty()) return "" to 0

        val pendingPillars = entries.map { it.pillar }.distinct()

        // Bangun klaster penawaran berdasarkan irisan produk/subbrand/keyword antar pilar
        val clusters = ArrayList<PitchCluster>()
        for (entry in entries) {
            val matchingCluster = clusters.firstOrNull { cluster ->
                cluster.overlapsWith(entry)
            }
            if (matchingCluster != null) {
                matchingCluster.add(entry)
            } else {
                clusters.add(PitchCluster(entry))
            }
        }

        // Urutkan klaster dari yang paling banyak menutup pilar sekaligus, lalu bobot prioritas pilar
        val remainingClusters = clusters.toMutableList()
        val chosenClusters = ArrayList<PitchCluster>(3)
        val coveredPillars = LinkedHashSet<MissionPillarKind>()

        val hasTrueOverlap = clusters.any { it.pillars.size >= 2 }

        while (remainingClusters.isNotEmpty() && chosenClusters.size < 3) {
            val best = remainingClusters.maxWithOrNull(
                compareBy<PitchCluster>(
                    { cluster -> cluster.pillars.count { it !in coveredPillars } },
                    { cluster -> cluster.pillars.size },
                    { cluster -> cluster.pillars.sumOf { it.priorityWeight } }
                )
            ) ?: break

            val newlyCovered = best.pillars.count { it !in coveredPillars }
            if (chosenClusters.isNotEmpty() && newlyCovered == 0 && coveredPillars.size == pendingPillars.size) {
                break
            }
            chosenClusters.add(best)
            coveredPillars.addAll(best.pillars)
            remainingClusters.remove(best)
        }

        val pitchNames = chosenClusters.map { it.bestPitchLabel() }.distinct()
        val pitchPhrase = joinIndonesian(pitchNames)
        val orderedCoveredPillars = MissionPillarKind.entries.filter { it in coveredPillars }
        val pillarPhrase = joinIndonesian(orderedCoveredPillars.map { it.displayName })

        if (orderedCoveredPillars.size >= 2 && (hasTrueOverlap || chosenClusters.size <= 3)) {
            val text = "Tawarkan produk $pitchPhrase maka toko ini akan capai $pillarPhrase sekaligus."
            return text to orderedCoveredPillars.size
        }

        val gapSuffix = if (gapOms < -500.0) {
            val gapTxt = M245Formatters.compactFieldAmount(gapOms, uppercaseSuffix = true)
            " & kejar Gap $gapTxt"
        } else {
            ""
        }
        val text = "Prioritaskan tawarkan $pitchPhrase untuk tuntaskan $pillarPhrase$gapSuffix."
        return text to orderedCoveredPillars.size
    }

    private fun collectPendingEntries(
        pillar: MissionPillarKind,
        status: OutletMissionPillarStatus,
        out: MutableList<PendingEntry>
    ) {
        if (!status.hasGap) return
        if (status.missingItems.isNotEmpty()) {
            for (item in status.missingItems) {
                out.add(PendingEntry(pillar = pillar, item = item))
            }
        } else {
            for (raw in status.missingLabels) {
                val clean = raw.replace(Regex("\\s*\\(-[^)]*\\)$"), "").trim()
                val pitch = stripBoilerplatePrefix(clean)
                out.add(
                    PendingEntry(
                        pillar = pillar,
                        item = OutletMissionMissingItem(
                            label = clean,
                            pitchLabel = pitch,
                            displayKeywords = extractKeywords(clean, emptySet())
                        )
                    )
                )
            }
        }
    }

    private fun evaluateFocusOrNpl(
        rules: List<PreparedRuleItem>,
        smNorm: String,
        outletAllTx: List<TransactionEntity>,
        outletFilteredTx: List<TransactionEntity>
    ): OutletMissionPillarStatus {
        // Produk Fokus & NPL berlaku untuk semua tipe outlet (mengikuti Salesman jika ditentukan di Pengaturan)
        val applicable = rules.filter { r ->
            r.salesmanNorm.isEmpty() || r.salesmanNorm == smNorm
        }
        if (applicable.isEmpty()) return OutletMissionPillarStatus()

        var fulfilled = 0
        var total = 0
        val missing = ArrayList<String>()
        val missingItems = ArrayList<OutletMissionMissingItem>()
        val done = ArrayList<String>()

        for (rule in applicable) {
            total++
            val txs = selectTxWindow(
                allTx = outletAllTx,
                filteredTx = outletFilteredTx,
                startDate = rule.startDate,
                endDate = rule.endDate,
                useRuleDates = rule.useRuleDates
            )
            var sumCarton = 0.0
            var sumOmset = 0.0
            var hasFaktur = false
            for (tx in txs) {
                if (tx.tt != "F") continue
                if (matchesScope(tx, rule.divisiNorm, rule.subbrandsNorm, rule.productsNorm)) {
                    hasFaktur = true
                    if (tx.netCarton.isFinite()) sumCarton += abs(tx.netCarton)
                    else if (tx.qtyCarton.isFinite()) sumCarton += abs(tx.qtyCarton)
                    sumOmset += SharedRuleEngine.extractRowMetric(tx, SharedMetricUnit.RP)
                }
            }
            val passed = if (rule.minCartonPerOutlet > 0.0) {
                sumCarton >= rule.minCartonPerOutlet
            } else {
                hasFaktur && (sumCarton > 0.0 || sumOmset > 0.0)
            }
            if (passed) {
                fulfilled++
                done.add(rule.label)
            } else {
                missing.add(rule.label)
                missingItems.add(
                    OutletMissionMissingItem(
                        label = rule.label,
                        pitchLabel = rule.pitchLabel,
                        productsNorm = rule.productsNorm,
                        subbrandsNorm = rule.subbrandsNorm,
                        divisiNorm = rule.divisiNorm,
                        displayKeywords = rule.displayKeywords
                    )
                )
            }
        }

        return OutletMissionPillarStatus(
            fulfilledCount = fulfilled,
            totalCount = total,
            missingLabels = missing,
            fulfilledLabels = done,
            missingItems = missingItems
        )
    }

    private fun evaluatePromo(
        rules: List<PreparedPromoRule>,
        smNorm: String,
        chNorm: String,
        tpNorm: String,
        outletAllTx: List<TransactionEntity>,
        outletFilteredTx: List<TransactionEntity>
    ): OutletMissionPillarStatus {
        val applicable = rules.filter { r ->
            (r.salesmanNorm.isEmpty() || r.salesmanNorm == smNorm) &&
                (r.channelsNorm.isEmpty() || (chNorm.isNotEmpty() && chNorm in r.channelsNorm)) &&
                (r.typesNorm.isEmpty() || (tpNorm.isNotEmpty() && tpNorm in r.typesNorm))
        }
        if (applicable.isEmpty()) return OutletMissionPillarStatus()

        var fulfilled = 0
        var total = 0
        val missing = ArrayList<String>()
        val missingItems = ArrayList<OutletMissionMissingItem>()
        val done = ArrayList<String>()

        for (rule in applicable) {
            total++
            val txs = selectTxWindow(
                allTx = outletAllTx,
                filteredTx = outletFilteredTx,
                startDate = rule.rule.startDate,
                endDate = rule.rule.endDate,
                useRuleDates = rule.useRuleDates
            )
            var sumOmset = 0.0
            var sumCarton = 0.0
            for (tx in txs) {
                if (!matchesScope(tx, rule.divisiNorm, rule.subbrandsNorm, rule.productsNorm)) continue
                sumOmset += SharedRuleEngine.extractRowMetric(tx, SharedMetricUnit.RP)
                if (tx.netCarton.isFinite()) sumCarton += tx.netCarton
            }
            val basisVal = when (rule.rule.basisUnit) {
                ProgramBasisUnit.OMSET_RP -> max(0.0, sumOmset)
                ProgramBasisUnit.CARTON -> max(0.0, sumCarton)
            }
            val firstTier = rule.sortedStrata.firstOrNull()
            val qualified = if (firstTier != null) {
                basisVal >= firstTier.minValue
            } else {
                basisVal > 0.0
            }
            if (qualified) {
                fulfilled++
                val matchedTier = rule.sortedStrata.lastOrNull { basisVal >= it.minValue }
                val doneLabel = if (matchedTier != null && matchedTier.label.isNotBlank()) {
                    "${rule.label} (${matchedTier.label})"
                } else {
                    rule.label
                }
                done.add(doneLabel)
            } else {
                val missLabel = if (firstTier != null && basisVal > 0.0) {
                    val gap = max(0.0, firstTier.minValue - basisVal)
                    val gapText = when (rule.rule.basisUnit) {
                        ProgramBasisUnit.OMSET_RP -> M245Formatters.compactRp(gap)
                        ProgramBasisUnit.CARTON -> M245Formatters.fmtKtn(gap)
                    }
                    "${rule.label} (-$gapText)"
                } else {
                    rule.label
                }
                missing.add(missLabel)
                missingItems.add(
                    OutletMissionMissingItem(
                        label = rule.label,
                        pitchLabel = rule.pitchLabel,
                        productsNorm = rule.productsNorm,
                        subbrandsNorm = rule.subbrandsNorm,
                        divisiNorm = rule.divisiNorm,
                        displayKeywords = rule.displayKeywords
                    )
                )
            }
        }

        return OutletMissionPillarStatus(
            fulfilledCount = fulfilled,
            totalCount = total,
            missingLabels = missing,
            fulfilledLabels = done,
            missingItems = missingItems
        )
    }

    private fun evaluateMustHave(
        rules: List<PreparedMustHaveRule>,
        smNorm: String,
        chNorm: String,
        tpNorm: String,
        outletAllTx: List<TransactionEntity>,
        outletFilteredTx: List<TransactionEntity>
    ): OutletMissionPillarStatus {
        val applicable = rules.filter { r ->
            (r.salesmanNorm.isEmpty() || r.salesmanNorm == smNorm) &&
                (r.channelsNorm.isEmpty() || (chNorm.isNotEmpty() && chNorm in r.channelsNorm)) &&
                (r.typesNorm.isEmpty() || (tpNorm.isNotEmpty() && tpNorm in r.typesNorm))
        }
        if (applicable.isEmpty()) return OutletMissionPillarStatus()

        var fulfilled = 0
        var total = 0
        val missing = ArrayList<String>()
        val missingItems = ArrayList<OutletMissionMissingItem>()
        val done = ArrayList<String>()

        for (rule in applicable) {
            val txs = selectTxWindow(
                allTx = outletAllTx,
                filteredTx = outletFilteredTx,
                startDate = rule.rule.startDate,
                endDate = rule.rule.endDate,
                useRuleDates = rule.useRuleDates
            )
            for (slot in rule.slots) {
                total++
                var actual = 0.0
                for (tx in txs) {
                    if (tx.tt != "F") continue
                    if (matchesSlot(tx, slot)) {
                        actual += SharedRuleEngine.extractRowMetric(tx, slot.unit)
                    }
                }
                val passed = if (slot.minValue > 0.0) actual >= slot.minValue else actual > 0.0
                if (passed) {
                    fulfilled++
                    done.add(slot.label)
                } else {
                    missing.add(slot.label)
                    missingItems.add(
                        OutletMissionMissingItem(
                            label = slot.label,
                            pitchLabel = slot.pitchLabel,
                            productsNorm = slot.productsNorm,
                            subbrandsNorm = slot.subbrandsNorm,
                            divisiNorm = emptySet(),
                            displayKeywords = slot.displayKeywords
                        )
                    )
                }
            }
        }

        return OutletMissionPillarStatus(
            fulfilledCount = fulfilled,
            totalCount = total,
            missingLabels = missing,
            fulfilledLabels = done,
            missingItems = missingItems
        )
    }

    private fun evaluateDynamicKpis(
        rules: List<PreparedDynamicKpiRule>,
        smNorm: String,
        chNorm: String,
        tpNorm: String,
        outletAllTx: List<TransactionEntity>,
        outletFilteredTx: List<TransactionEntity>
    ): List<OutletDynamicMissionPillar> {
        if (rules.isEmpty()) return emptyList()
        val out = ArrayList<OutletDynamicMissionPillar>()
        for (prepared in rules) {
            val smOk = prepared.salesmanNorm.isEmpty() || prepared.salesmanNorm == smNorm
            val chOk = prepared.channelsNorm.isEmpty() || (chNorm.isNotEmpty() && chNorm in prepared.channelsNorm)
            val tpOk = prepared.typesNorm.isEmpty() || (tpNorm.isNotEmpty() && tpNorm in prepared.typesNorm)
            if (!smOk || !chOk || !tpOk) continue

            val txs = selectTxWindow(
                allTx = outletAllTx,
                filteredTx = outletFilteredTx,
                startDate = prepared.rule.startDate,
                endDate = prepared.rule.endDate,
                useRuleDates = prepared.useRuleDates
            ).filter { tx ->
                matchesScope(tx, prepared.divisiNorm, prepared.subbrandsNorm, prepared.productsNorm)
            }

            val check = DynamicKpiRuleEngine.evaluateOutletRows(prepared.rule, txs)
            val status = if (check.passed) {
                OutletMissionPillarStatus(
                    fulfilledCount = 1,
                    totalCount = 1,
                    missingLabels = emptyList(),
                    fulfilledLabels = listOf(prepared.label),
                    missingItems = emptyList()
                )
            } else {
                val gapTxt = prepared.rule.outletQualifyRule.formatGap(check.actualMetricValue)
                val missLabel = if (gapTxt.isNotBlank() && check.actualMetricValue > 0.0) {
                    "${prepared.label} (-$gapTxt)"
                } else {
                    "${prepared.label} (${prepared.rule.outletQualifyRule.formatCondition()})"
                }
                OutletMissionPillarStatus(
                    fulfilledCount = 0,
                    totalCount = 1,
                    missingLabels = listOf(missLabel),
                    fulfilledLabels = emptyList(),
                    missingItems = listOf(
                        OutletMissionMissingItem(
                            label = prepared.label,
                            pitchLabel = prepared.pitchLabel,
                            productsNorm = prepared.productsNorm,
                            subbrandsNorm = prepared.subbrandsNorm,
                            divisiNorm = prepared.divisiNorm,
                            displayKeywords = prepared.displayKeywords
                        )
                    )
                )
            }
            out.add(
                OutletDynamicMissionPillar(
                    ruleId = prepared.rule.id,
                    title = prepared.label,
                    badge = prepared.rule.cleanBadge,
                    accentToken = prepared.rule.accentToken,
                    status = status
                )
            )
        }
        return out
    }

    private fun cleanRuleDisplayName(
        ruleName: String,
        subbrands: Set<String>,
        products: Set<String>,
        divisi: Set<String>,
        fallback: String
    ): String {
        val trimmed = ruleName.trim()
        if (trimmed.isNotEmpty()) return shortMissionLabel(trimmed)
        if (subbrands.isNotEmpty()) return shortMissionLabel(subbrands.first())
        if (products.isNotEmpty()) return shortMissionLabel(products.first())
        if (divisi.isNotEmpty()) return shortMissionLabel(divisi.first())
        return fallback
    }

    private fun extractPitchLabel(
        ruleLabel: String,
        subbrands: Set<String>,
        products: Set<String>
    ): String {
        val stripped = stripBoilerplatePrefix(ruleLabel)
        if (stripped.isNotEmpty() && stripped.length <= 28) return stripped
        if (subbrands.size == 1) return shortMissionLabel(subbrands.first())
        if (products.size == 1) return shortMissionLabel(products.first())
        return stripped.ifEmpty { ruleLabel }
    }

    private fun stripBoilerplatePrefix(raw: String): String {
        var cur = raw.trim()
        var changed = true
        while (changed && cur.isNotEmpty()) {
            changed = false
            val low = cur.lowercase(Locale.ROOT)
            for (prefix in BOILERPLATE_PREFIXES) {
                if (low.startsWith(prefix) && cur.length > prefix.length) {
                    cur = cur.substring(prefix.length).trim()
                    changed = true
                    break
                }
            }
        }
        return cur.ifEmpty { raw.trim() }
    }

    private fun extractKeywords(label: String, subbrands: Set<String>): Set<String> {
        val out = LinkedHashSet<String>()
        val sources = ArrayList<String>(1 + subbrands.size)
        sources.add(stripBoilerplatePrefix(label))
        sources.addAll(subbrands)
        for (src in sources) {
            val clean = src.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9\\s]"), " ")
            for (tok in clean.split(Regex("\\s+"))) {
                if (tok.length >= 2 && tok !in STOP_TOKENS) {
                    out.add(tok)
                }
            }
        }
        return out
    }

    private fun joinIndonesian(items: List<String>): String = when (items.size) {
        0 -> ""
        1 -> items[0]
        2 -> "${items[0]} dan ${items[1]}"
        else -> "${items.dropLast(1).joinToString(", ")} dan ${items.last()}"
    }

    private fun shouldUseRuleDateWindow(
        startDate: String,
        endDate: String,
        minFilteredDay: String,
        maxFilteredDay: String
    ): Boolean {
        val start = startDate.trim()
        val end = endDate.trim()
        if (start.isEmpty() && end.isEmpty()) return false
        if (minFilteredDay.isEmpty() || maxFilteredDay.isEmpty()) return true
        val overlapsStart = end.isEmpty() || minFilteredDay <= end
        val overlapsEnd = start.isEmpty() || maxFilteredDay >= start
        return overlapsStart && overlapsEnd
    }

    private fun selectTxWindow(
        allTx: List<TransactionEntity>,
        filteredTx: List<TransactionEntity>,
        startDate: String,
        endDate: String,
        useRuleDates: Boolean
    ): List<TransactionEntity> {
        if (!useRuleDates) return filteredTx
        val start = startDate.trim()
        val end = endDate.trim()
        if (start.isEmpty() && end.isEmpty()) return filteredTx
        return allTx.filter { tx ->
            val d = tx.day.trim()
            if (d.isEmpty()) return@filter false
            (start.isEmpty() || d >= start) && (end.isEmpty() || d <= end)
        }
    }

    private fun matchesSlot(tx: TransactionEntity, slot: PreparedSlot): Boolean {
        if (slot.productsNorm.isNotEmpty()) {
            val pcodeN = norm(tx.pcode)
            val prodN = norm(tx.product)
            if (pcodeN in slot.productsNorm || prodN in slot.productsNorm) return true
            val combined = norm("${tx.pcode} - ${tx.product}")
            if (combined in slot.productsNorm) return true
        }
        if (slot.subbrandsNorm.isNotEmpty()) {
            val subN = norm(tx.subbrand)
            if (subN in slot.subbrandsNorm) return true
        }
        return false
    }

    private fun matchesScope(
        tx: TransactionEntity,
        divisiNorm: Set<String>,
        subbrandsNorm: Set<String>,
        productsNorm: Set<String>
    ): Boolean {
        if (divisiNorm.isNotEmpty() && norm(tx.divisi) !in divisiNorm) return false
        if (subbrandsNorm.isNotEmpty() && norm(tx.subbrand) !in subbrandsNorm) return false
        if (productsNorm.isNotEmpty()) {
            val pcodeN = norm(tx.pcode)
            val prodN = norm(tx.product)
            val combined = norm("${tx.pcode} - ${tx.product}")
            if (pcodeN !in productsNorm && prodN !in productsNorm && combined !in productsNorm) {
                return false
            }
        }
        return true
    }

    /**
     * Merapikan label item misi agar ringkas di layar HP & poster WA (menghilangkan prefiks kode PCode seperti "102938 - ").
     */
    fun shortMissionLabel(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return "Item"
        val dashIdx = trimmed.indexOf(" - ")
        if (dashIdx in 1..14) {
            val prefix = trimmed.substring(0, dashIdx).trim()
            val rest = trimmed.substring(dashIdx + 3).trim()
            if (rest.isNotEmpty() && prefix.all { it.isLetterOrDigit() || it == '_' || it == '-' } && prefix.any { it.isDigit() }) {
                return rest
            }
        }
        return trimmed
    }

    private fun norm(s: String?): String =
        SharedRuleEngine.normStr(s)

    private fun normSet(values: Set<String>): Set<String> =
        values.mapNotNull { v ->
            val n = norm(v)
            if (n.isEmpty()) null else n
        }.toSet()

    private data class PendingEntry(
        val pillar: MissionPillarKind,
        val item: OutletMissionMissingItem
    )

    private class PitchCluster(seed: PendingEntry) {
        val entries = ArrayList<PendingEntry>().apply { add(seed) }
        val pillars = LinkedHashSet<MissionPillarKind>().apply { add(seed.pillar) }
        val products = LinkedHashSet<String>().apply { addAll(seed.item.productsNorm) }
        val subbrands = LinkedHashSet<String>().apply { addAll(seed.item.subbrandsNorm) }
        val keywords = LinkedHashSet<String>().apply { addAll(seed.item.displayKeywords) }

        fun overlapsWith(candidate: PendingEntry): Boolean {
            if (candidate.pillar in pillars) return false
            val item = candidate.item
            if (products.isNotEmpty() && item.productsNorm.any { it in products }) return true
            if (subbrands.isNotEmpty() && item.subbrandsNorm.any { it in subbrands }) return true
            if (keywords.isNotEmpty() && item.displayKeywords.any { it in keywords }) return true
            return false
        }

        fun add(entry: PendingEntry) {
            entries.add(entry)
            pillars.add(entry.pillar)
            products.addAll(entry.item.productsNorm)
            subbrands.addAll(entry.item.subbrandsNorm)
            keywords.addAll(entry.item.displayKeywords)
        }

        fun bestPitchLabel(): String {
            // Pilih nama pitch paling ringkas & bersih dari entri dalam klaster (utamakan Fokus/NPL/MHS)
            val ranked = entries.sortedWith(
                compareBy<PendingEntry>(
                    { it.item.pitchLabel.length },
                    { -it.pillar.priorityWeight }
                )
            )
            return ranked.first().item.pitchLabel.ifBlank { ranked.first().item.label }
        }
    }

    private data class PreparedSlot(
        val label: String,
        val pitchLabel: String,
        val productsNorm: Set<String>,
        val subbrandsNorm: Set<String>,
        val displayKeywords: Set<String>,
        val unit: SharedMetricUnit,
        val minValue: Double
    )

    private data class PreparedMustHaveRule(
        val rule: MustHaveRule,
        val salesmanNorm: String,
        val channelsNorm: Set<String>,
        val typesNorm: Set<String>,
        val useRuleDates: Boolean,
        val slots: List<PreparedSlot>
    )

    private data class PreparedRuleItem(
        val label: String,
        val pitchLabel: String,
        val startDate: String,
        val endDate: String,
        val salesmanNorm: String,
        val divisiNorm: Set<String>,
        val subbrandsNorm: Set<String>,
        val productsNorm: Set<String>,
        val displayKeywords: Set<String>,
        val minCartonPerOutlet: Double,
        val useRuleDates: Boolean
    )

    private data class PreparedPromoRule(
        val rule: PromoProgramRule,
        val label: String,
        val pitchLabel: String,
        val salesmanNorm: String,
        val channelsNorm: Set<String>,
        val typesNorm: Set<String>,
        val divisiNorm: Set<String>,
        val subbrandsNorm: Set<String>,
        val productsNorm: Set<String>,
        val displayKeywords: Set<String>,
        val sortedStrata: List<com.example.domain.settings.PromoStrataTier>,
        val useRuleDates: Boolean
    )

    private data class PreparedDynamicKpiRule(
        val rule: DynamicKpiRule,
        val label: String,
        val pitchLabel: String,
        val salesmanNorm: String,
        val channelsNorm: Set<String>,
        val typesNorm: Set<String>,
        val divisiNorm: Set<String>,
        val subbrandsNorm: Set<String>,
        val productsNorm: Set<String>,
        val displayKeywords: Set<String>,
        val useRuleDates: Boolean
    )
}
