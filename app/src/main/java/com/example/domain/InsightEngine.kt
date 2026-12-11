package com.example.domain

import com.example.data.local.CompetitorSurveyEntity
import com.example.data.local.InsightActionEntity
import com.example.domain.settings.ExecutiveDashboardSummary
import java.util.Locale
import kotlin.math.abs

/**
 * Mesin Analisis Insight 100% Offline untuk M245 Sales Intelligence.
 * Mengevaluasi 5 pilar (Penjualan, Outlet, Salesman, Produk, Kompetitor) secara deterministik
 * lalu menggabungkannya dengan status tindak lanjut yang tersimpan di Room DB.
 */
object InsightEngine {

    fun evaluate(
        computed: DashboardComputedData,
        executiveSummary: ExecutiveDashboardSummary,
        surveys: List<CompetitorSurveyEntity>,
        savedActions: Map<String, InsightActionEntity>
    ): Pair<List<BusinessInsightItem>, InsightSummary> {
        val raw = mutableListOf<BusinessInsightItem>()
        val hasSalesData = computed.totalRowCount > 0 && computed.filteredRowCount > 0

        if (hasSalesData) {
            evaluateSalesAndTarget(computed, executiveSummary, raw)
            evaluateOutlets(computed, raw)
            evaluateSalesmen(computed, raw)
            evaluateProducts(computed, raw)
        }
        evaluateCompetitors(surveys, raw)

        val merged = raw
            .distinctBy { it.key }
            .map { item ->
                val saved = savedActions[item.key]
                if (saved != null) {
                    item.copy(
                        status = InsightActionStatus.fromCode(saved.status),
                        note = saved.note,
                        updatedAt = saved.updatedAt
                    )
                } else {
                    item
                }
            }
            .sortedWith(
                compareBy<BusinessInsightItem> {
                    when (it.status) {
                        InsightActionStatus.OPEN -> 0
                        InsightActionStatus.IN_PROGRESS -> 1
                        InsightActionStatus.DONE -> 2
                        InsightActionStatus.DISMISSED -> 3
                    }
                }
                    .thenBy { it.severity.sortRank }
                    .thenByDescending { it.impactScore }
            )

        val active = merged.filter { it.isActive }
        val categoryCounts = InsightCategory.entries.associateWith { cat ->
            active.count { it.category == cat }
        }
        val summary = InsightSummary(
            totalCount = merged.size,
            activeCount = active.size,
            criticalCount = active.count { it.severity == InsightSeverity.KRITIS },
            warningCount = active.count { it.severity == InsightSeverity.PERHATIAN },
            opportunityCount = active.count { it.severity == InsightSeverity.PELUANG },
            inProgressCount = merged.count { it.status == InsightActionStatus.IN_PROGRESS },
            doneCount = merged.count { it.status == InsightActionStatus.DONE },
            categoryCounts = categoryCounts
        )
        return merged to summary
    }

    private fun evaluateSalesAndTarget(
        computed: DashboardComputedData,
        executiveSummary: ExecutiveDashboardSummary,
        out: MutableList<BusinessInsightItem>
    ) {
        val kpi = computed.kpi
        val comp = computed.comparison

        // 1. Return rate spike
        if (kpi.retRate >= 4.0) {
            val isCritical = kpi.retRate >= 8.0
            out.add(
                BusinessInsightItem(
                    key = "sales_return_spike",
                    category = InsightCategory.PENJUALAN,
                    severity = if (isCritical) InsightSeverity.KRITIS else InsightSeverity.PERHATIAN,
                    title = if (isCritical) "Rasio Return Melonjak Tinggi" else "Rasio Return Perlu Diawasi",
                    description = "Total return mencapai ${M245Formatters.compactRp(kpi.grossR)} (${M245Formatters.pct(kpi.retRate)}) dari bruto ${M245Formatters.compactRp(kpi.grossF)}.",
                    metricBadge = "Return ${M245Formatters.pct(kpi.retRate)}",
                    recommendation = "Audit faktur return terbesar (expired, rusak kirim, atau salah order) dan konfirmasi ke salesman terkait.",
                    target = InsightTarget.OverviewTab,
                    impactScore = kpi.grossR + if (isCritical) 5_000_000_000.0 else 1_000_000_000.0
                )
            )
        }

        // 2. Benchmark omset vs Avg 5W
        val delta5w = comp?.delta5wPct
        if (delta5w != null && delta5w <= -10.0) {
            val isCritical = delta5w <= -20.0
            out.add(
                BusinessInsightItem(
                    key = "sales_drop_vs_5w",
                    category = InsightCategory.PENJUALAN,
                    severity = if (isCritical) InsightSeverity.KRITIS else InsightSeverity.PERHATIAN,
                    title = "Laju Omset Mingguan Turun di Bawah Avg 5W",
                    description = "Laju mingguan saat ini ${M245Formatters.compactRp(comp.currentWeekly)} vs rata-rata 5 minggu ${M245Formatters.compactRp(comp.avg5w ?: 0.0)}.",
                    metricBadge = String.format(Locale.US, "%.1f%% vs 5W", delta5w),
                    recommendation = "Dorong repeat order pada outlet besar yang belum beli dan fokuskan SKU kontributor utama minggu ini.",
                    target = InsightTarget.OverviewTab,
                    impactScore = abs(delta5w) * 20_000_000.0
                )
            )
        } else if (delta5w != null && delta5w >= 12.0) {
            out.add(
                BusinessInsightItem(
                    key = "sales_growth_vs_5w",
                    category = InsightCategory.PENJUALAN,
                    severity = InsightSeverity.PELUANG,
                    title = "Momentum Penjualan Tumbuh di Atas Avg 5W",
                    description = "Laju mingguan mencapai ${M245Formatters.compactRp(comp.currentWeekly)}, melampaui rata-rata 5 minggu terakhir.",
                    metricBadge = String.format(Locale.US, "+%.1f%% vs 5W", delta5w),
                    recommendation = "Pertahankan stok SKU pendorong pertumbuhan dan manfaatkan momentum untuk cross-selling produk Must Have.",
                    target = InsightTarget.OverviewTab,
                    impactScore = delta5w * 5_000_000.0
                )
            )
        }

        // 3. Executive Target Pacing Alert
        if (executiveSummary.totalActiveRules > 0 && executiveSummary.totalTargetOmset > 0.0) {
            val ach = executiveSummary.overallOmsetPct
            val hkTotal = executiveSummary.primaryTargetHk.coerceAtLeast(1)
            val hkElapsed = executiveSummary.maxHkRealized.coerceIn(0, hkTotal)
            val expectedPct = (hkElapsed.toDouble() / hkTotal.toDouble()) * 100.0
            if (expectedPct > 15.0 && ach + 10.0 < expectedPct) {
                val gap = (executiveSummary.totalTargetOmset - executiveSummary.totalActualOmset).coerceAtLeast(0.0)
                val remainingHk = (hkTotal - hkElapsed).coerceAtLeast(1)
                val remainingDailyNeeded = gap / remainingHk.toDouble()
                out.add(
                    BusinessInsightItem(
                        key = "sales_target_pacing_lag",
                        category = InsightCategory.PENJUALAN,
                        severity = if (ach + 20.0 < expectedPct) InsightSeverity.KRITIS else InsightSeverity.PERHATIAN,
                        title = "Pencapaian Target Tertinggal dari Laju Hari Kerja",
                        description = "Capai ${M245Formatters.pct(ach)} sementara waktu berjalan sudah ${M245Formatters.pct(expectedPct)} ($hkElapsed/$hkTotal HK). Sisa gap ${M245Formatters.compactRp(gap)}.",
                        metricBadge = "Capai ${M245Formatters.pct(ach)}",
                        recommendation = "Kejar harian ${M245Formatters.compactRp(remainingDailyNeeded)}/HK ($remainingHk HK tersisa) dengan memprioritaskan outlet tier atas dan promo berjalan.",
                        target = InsightTarget.ExecutiveTargetSettings,
                        impactScore = gap + 3_000_000_000.0
                    )
                )
            }
        }

        // 4. PVM Negative Volume Drag
        val pvm = computed.pvm
        if (pvm != null && pvm.totalChange < 0.0 && pvm.volumeEffect < -1_000_000.0) {
            val topDrag = pvm.topMovers.minByOrNull { it.delta }
            out.add(
                BusinessInsightItem(
                    key = "sales_pvm_volume_drag",
                    category = InsightCategory.PENJUALAN,
                    severity = InsightSeverity.PERHATIAN,
                    title = "Penurunan Omset Dipicu Kontraksi Volume (${pvm.dim.label})",
                    description = "Efek volume menekan omset sebesar ${M245Formatters.compactRp(pvm.volumeEffect)} dibanding periode ${pvm.prevPeriode}." +
                        (topDrag?.let { " Penekan terbesar: ${it.name} (${M245Formatters.compactRp(it.delta)})." } ?: ""),
                    metricBadge = M245Formatters.compactRp(pvm.volumeEffect),
                    recommendation = "Cek ketersediaan stok gudang & frekuensi kunjungan untuk ${topDrag?.name ?: "kategori yang turun"}.",
                    target = InsightTarget.OverviewTab,
                    impactScore = abs(pvm.volumeEffect)
                )
            )
        }

        // 5. Trend Anomaly Warning
        if (computed.trend.anomalyCount > 0) {
            out.add(
                BusinessInsightItem(
                    key = "sales_trend_anomaly",
                    category = InsightCategory.PENJUALAN,
                    severity = InsightSeverity.PERHATIAN,
                    title = "Terdeteksi ${computed.trend.anomalyCount} Titik Anomali Penjualan",
                    description = "Pola tren saat ini berarah ${computed.trend.interpretation} dengan ${computed.trend.anomalyCount} lonjakan/penurunan tidak wajar.",
                    metricBadge = "${computed.trend.anomalyCount} Anomali",
                    recommendation = "Periksa tanggal anomali di grafik tren Overview untuk memastikan bukan input retur ganda atau kiriman tertunda.",
                    target = InsightTarget.OverviewTab,
                    impactScore = 250_000_000.0
                )
            )
        }
    }

    private fun evaluateOutlets(
        computed: DashboardComputedData,
        out: MutableList<BusinessInsightItem>
    ) {
        val kpi = computed.outletKpi

        // 1. Low OA Coverage alert
        if (kpi.masterCount >= 10 && kpi.coveragePct < 60.0) {
            val isCritical = kpi.coveragePct < 45.0
            out.add(
                BusinessInsightItem(
                    key = "outlet_low_coverage",
                    category = InsightCategory.OUTLET,
                    severity = if (isCritical) InsightSeverity.KRITIS else InsightSeverity.PERHATIAN,
                    title = "Cakupan Outlet Aktif (OA) Masih ${M245Formatters.pct(kpi.coveragePct)}",
                    description = "${M245Formatters.fmtInt(kpi.notYetCount)} dari ${M245Formatters.fmtInt(kpi.masterCount)} master outlet belum melakukan transaksi pada periode aktif.",
                    metricBadge = "${M245Formatters.fmtInt(kpi.notYetCount)} Belum Beli",
                    recommendation = "Bagikan daftar outlet belum beli ke grup WA salesman dan tandai toko potensial sebagai Prioritas Kunjungan.",
                    target = InsightTarget.OutletNotYetTab,
                    impactScore = kpi.notYetCount * 15_000_000.0
                )
            )
        }

        // 2. Top 3 High-Value Dormant Outlets (belum beli padahal historis 5W/LM tinggi)
        val highValueDormant = computed.outletRowsBelum
            .filter { it.tgtOms > 0.0 || it.avg5wOms > 0.0 || it.avgLmOms > 0.0 }
            .sortedByDescending { maxOf(it.tgtOms, it.avg5wOms, it.avgLmOms) }
            .take(3)

        highValueDormant.forEach { o ->
            val potential = maxOf(o.tgtOms, o.avg5wOms, o.avgLmOms)
            out.add(
                BusinessInsightItem(
                    key = "outlet_dormant_${normalizeKey(o.key)}",
                    category = InsightCategory.OUTLET,
                    severity = InsightSeverity.KRITIS,
                    title = "Outlet Besar Belum Order: ${o.name}",
                    description = "Salesman ${o.salesman} (${o.rayon}). Historis rata-rata ${M245Formatters.compactRp(potential)}/bln namun belum ada transaksi di periode ini.",
                    metricBadge = "Potensi ${M245Formatters.compactRp(potential)}",
                    recommendation = "Jadwalkan kunjungan langsung oleh ${o.salesman}, cek stok toko & apakah kompetitor sedang masuk.",
                    target = InsightTarget.OutletProfile(o.key),
                    impactScore = potential * 2.5
                )
            )
        }

        // 3. Top 2 Active Outlets with Steepest Negative Gap vs Target
        val steepDropOutlets = computed.outletRowsAktif
            .filter { it.tgtOms > 0.0 && it.gapOms < -500_000.0 && it.achievementPct < 65.0 }
            .sortedBy { it.gapOms }
            .take(2)

        steepDropOutlets.forEach { o ->
            out.add(
                BusinessInsightItem(
                    key = "outlet_gap_${normalizeKey(o.key)}",
                    category = InsightCategory.OUTLET,
                    severity = InsightSeverity.PERHATIAN,
                    title = "Order Menurun Tajam: ${o.name}",
                    description = "Baru mencapai ${M245Formatters.compactRp(o.capaiOms)} (${M245Formatters.pct(o.achievementPct)}) dari target ${M245Formatters.compactRp(o.tgtOms)}.",
                    metricBadge = "Gap ${M245Formatters.compactRp(o.gapOms)}",
                    recommendation = "Tinjau SKU yang biasa dibeli di Profil Outlet dan tawarkan paket repeat order ke ${o.salesman}.",
                    target = InsightTarget.OutletProfile(o.key),
                    impactScore = abs(o.gapOms) * 1.5
                )
            )
        }
    }

    private fun evaluateSalesmen(
        computed: DashboardComputedData,
        out: MutableList<BusinessInsightItem>
    ) {
        val list = computed.salesmanTable
        if (list.isEmpty()) return

        // 1. Underperforming Salesmen vs Avg 5W (drop >= 15%)
        list.filter { it.delta5wPct != null && it.delta5wPct <= -15.0 && it.avg5wOmset > 0.0 }
            .sortedBy { it.delta5wPct }
            .take(2)
            .forEach { s ->
                val dropPct = s.delta5wPct ?: 0.0
                out.add(
                    BusinessInsightItem(
                        key = "salesman_drop_${normalizeKey(s.salesman)}",
                        category = InsightCategory.SALESMAN,
                        severity = if (dropPct <= -25.0) InsightSeverity.KRITIS else InsightSeverity.PERHATIAN,
                        title = "Performa Salesman Turun: ${s.salesman}",
                        description = "Omset ${M245Formatters.compactRp(s.omset)} dengan ${s.oa} OA dan EC ${M245Formatters.fmtDec1(s.efektifCall)}/HK (vs Avg 5W ${M245Formatters.compactRp(s.avg5wOmset)}).",
                        metricBadge = String.format(Locale.US, "%.1f%% vs 5W", dropPct),
                        recommendation = "Lakukan coaching rute kunjungan, cek daftar outlet belum beli milik ${s.salesman}, dan evaluasi EC harian.",
                        target = InsightTarget.SalesmanDetail(s.salesman),
                        impactScore = abs(s.avg5wOmset - s.omset) * 1.4
                    )
                )
            }

        // 2. Low Effective Call Alert
        val avgEc = list.map { it.efektifCall }.average()
        if (avgEc > 2.0) {
            list.filter { it.efektifCall < avgEc * 0.65 && it.invoices > 0 }
                .minByOrNull { it.efektifCall }
                ?.let { lowEc ->
                    out.add(
                        BusinessInsightItem(
                            key = "salesman_low_ec_${normalizeKey(lowEc.salesman)}",
                            category = InsightCategory.SALESMAN,
                            severity = InsightSeverity.PERHATIAN,
                            title = "Efektif Call Rendah: ${lowEc.salesman}",
                            description = "Rata-rata ${M245Formatters.fmtDec1(lowEc.efektifCall)} faktur/HK, jauh di bawah rata-rata tim (${M245Formatters.fmtDec1(avgEc)} faktur/HK).",
                            metricBadge = "EC ${M245Formatters.fmtDec1(lowEc.efektifCall)}/HK",
                            recommendation = "Periksa kepadatan rute dan bantu ${lowEc.salesman} melakukan joint-visit pada toko non-aktif.",
                            target = InsightTarget.SalesmanDetail(lowEc.salesman),
                            impactScore = 180_000_000.0
                        )
                    )
                }
        }

        // 3. Top Performing Salesman Opportunity
        list.filter { it.delta5wPct != null && it.delta5wPct >= 15.0 }
            .maxByOrNull { it.omset }
            ?.let { star ->
                out.add(
                    BusinessInsightItem(
                        key = "salesman_star_${normalizeKey(star.salesman)}",
                        category = InsightCategory.SALESMAN,
                        severity = InsightSeverity.PELUANG,
                        title = "Top Growth Salesman: ${star.salesman}",
                        description = "Kontribusi ${M245Formatters.pct(star.sharePct)} (${M245Formatters.compactRp(star.omset)}) dengan ${star.oa} OA aktif.",
                        metricBadge = String.format(Locale.US, "+%.1f%% vs 5W", star.delta5wPct ?: 0.0),
                        recommendation = "Jadikan pola penawaran ${star.salesman} sebagai contoh saat briefing pagi tim sales.",
                        target = InsightTarget.SalesmanDetail(star.salesman),
                        impactScore = star.omset * 0.3
                    )
                )
            }
    }

    private fun evaluateProducts(
        computed: DashboardComputedData,
        out: MutableList<BusinessInsightItem>
    ) {
        val products = computed.productTable
        if (products.isEmpty()) return

        // 1. Top Declining Core SKU vs Avg 5W
        products.filter { it.delta5wPct != null && it.delta5wPct <= -15.0 && it.avg5wOmset > 0.0 }
            .sortedByDescending { it.avg5wOmset - it.omset }
            .take(2)
            .forEach { p ->
                val drop = p.delta5wPct ?: 0.0
                out.add(
                    BusinessInsightItem(
                        key = "product_drop_${normalizeKey(p.pcode.ifBlank { p.product })}",
                        category = InsightCategory.PRODUK,
                        severity = if (drop <= -30.0) InsightSeverity.KRITIS else InsightSeverity.PERHATIAN,
                        title = "SKU Kontributor Menurun: ${p.product}",
                        description = "Subbrand ${p.subbrand}: omset ${M245Formatters.compactRp(p.omset)} (${M245Formatters.fmtKtn(p.qtyCarton)}), turun dari Avg 5W ${M245Formatters.compactRp(p.avg5wOmset)}.",
                        metricBadge = String.format(Locale.US, "%.1f%% vs 5W", drop),
                        recommendation = "Pastikan tidak ada kekosongan stok (OOS) dan bandingkan harga jual dengan kompetitor di modul Survey.",
                        target = InsightTarget.ProductDetail(p.product),
                        impactScore = abs(p.avg5wOmset - p.omset) * 1.3
                    )
                )
            }

        // 2. Revenue Concentration Risk
        val top2Share = products.take(2).sumOf { it.sharePct }
        if (products.size >= 5 && top2Share >= 55.0) {
            val lead = products.first()
            out.add(
                BusinessInsightItem(
                    key = "product_concentration_risk",
                    category = InsightCategory.PRODUK,
                    severity = InsightSeverity.PERHATIAN,
                    title = "Ketergantungan Tinggi pada 2 SKU Utama",
                    description = "2 SKU teratas (${products.take(2).joinToString(" & ") { it.product }}) menyumbang ${M245Formatters.pct(top2Share)} total omset.",
                    metricBadge = "Share ${M245Formatters.pct(top2Share)}",
                    recommendation = "Perluas distribusi SKU pendukung melalui aturan Must Have / Produk Fokus agar omset lebih seimbang.",
                    target = InsightTarget.ProductDetail(lead.product),
                    impactScore = lead.omset * 0.6
                )
            )
        }

        // 3. Fast-Growing Winning SKU Opportunity
        products.filter { it.delta5wPct != null && it.delta5wPct >= 18.0 && it.omset > 0.0 }
            .maxByOrNull { it.omset }
            ?.let { winner ->
                out.add(
                    BusinessInsightItem(
                        key = "product_winner_${normalizeKey(winner.pcode.ifBlank { winner.product })}",
                        category = InsightCategory.PRODUK,
                        severity = InsightSeverity.PELUANG,
                        title = "SKU Tumbuh Cepat: ${winner.product}",
                        description = "Mencapai ${M245Formatters.compactRp(winner.omset)} (${M245Formatters.fmtKtn(winner.qtyCarton)}) dengan pertumbuhan kuat dibanding Avg 5W.",
                        metricBadge = String.format(Locale.US, "+%.1f%% vs 5W", winner.delta5wPct ?: 0.0),
                        recommendation = "Amankan buffer stok gudang dan dorong penetrasi ke outlet yang belum pernah mengambil SKU ini.",
                        target = InsightTarget.ProductDetail(winner.product),
                        impactScore = winner.omset * 0.4
                    )
                )
            }
    }

    private fun evaluateCompetitors(
        surveys: List<CompetitorSurveyEntity>,
        out: MutableList<BusinessInsightItem>
    ) {
        if (surveys.isEmpty()) return

        // 1. High-Threat Competitor Findings
        val highThreat = surveys.filter { it.threatLevel.equals(SurveyThreatLevel.TINGGI.code, ignoreCase = true) }
        if (highThreat.isNotEmpty()) {
            val topBrand = highThreat.groupBy { it.competitorBrand.trim() }
                .maxByOrNull { it.value.size }
            val brandName = topBrand?.key ?: highThreat.first().competitorBrand
            val affectedOutlets = highThreat.map { it.outletName }.distinct().size
            out.add(
                BusinessInsightItem(
                    key = "comp_high_threat_${normalizeKey(brandName)}",
                    category = InsightCategory.KOMPETITOR,
                    severity = InsightSeverity.KRITIS,
                    title = "Ancaman Tinggi Kompetitor: $brandName",
                    description = "Ditemukan ${highThreat.size} laporan ancaman tinggi di $affectedOutlets outlet (terbaru di ${highThreat.first().outletName}).",
                    metricBadge = "${highThreat.size} Temuan Kritis",
                    recommendation = "Tinjau foto bukti & rincian promo $brandName di Survey Kompetitor, lalu siapkan program counter bersama prinsipal.",
                    target = InsightTarget.CompetitorSurveyTab,
                    impactScore = 4_000_000_000.0 + highThreat.size * 100_000_000.0
                )
            )
        }

        // 2. Competitor Priced Cheaper Than Own Product
        val cheaperList = surveys.filter { CompetitorSurveyAnalytics.isCompetitorCheaper(it) }
        if (cheaperList.isNotEmpty()) {
            val steepest = cheaperList.minByOrNull {
                CompetitorSurveyAnalytics.priceGapPct(it.competitorPrice, it.ownPrice) ?: 0.0
            } ?: cheaperList.first()
            val gapPct = CompetitorSurveyAnalytics.priceGapPct(steepest.competitorPrice, steepest.ownPrice) ?: 0.0
            out.add(
                BusinessInsightItem(
                    key = "comp_cheaper_${normalizeKey(steepest.competitorBrand)}_${normalizeKey(steepest.outletName)}",
                    category = InsightCategory.KOMPETITOR,
                    severity = if (gapPct <= -10.0) InsightSeverity.KRITIS else InsightSeverity.PERHATIAN,
                    title = "Harga ${steepest.competitorBrand} Lebih Murah di ${steepest.outletName}",
                    description = "${steepest.competitorProduct} dijual ${CompetitorSurveyShareFormatter.formatRupiah(steepest.competitorPrice)} vs harga kita ${CompetitorSurveyShareFormatter.formatRupiah(steepest.ownPrice)} (${cheaperList.size} temuan harga lebih rendah).",
                    metricBadge = String.format(Locale.US, "%.1f%% Lebih Murah", gapPct),
                    recommendation = "Evaluasi skema diskon / bonus barang untuk menjaga daya saing di outlet terdampak.",
                    target = if (steepest.outletKey.isNotBlank()) {
                        InsightTarget.OutletProfile(steepest.outletKey)
                    } else {
                        InsightTarget.CompetitorSurveyTab
                    },
                    impactScore = 2_200_000_000.0 + abs(gapPct) * 50_000_000.0
                )
            )
        }

        // 3. Active Competitor Promos Cluster
        val promoSurveys = surveys.filter { CompetitorSurveyAnalytics.hasActivePromo(it) }
        if (promoSurveys.isNotEmpty()) {
            val topPromoBrand = promoSurveys.groupBy { it.competitorBrand.trim() }
                .maxByOrNull { it.value.size }?.key ?: promoSurveys.first().competitorBrand
            out.add(
                BusinessInsightItem(
                    key = "comp_active_promos_${normalizeKey(topPromoBrand)}",
                    category = InsightCategory.KOMPETITOR,
                    severity = InsightSeverity.PERHATIAN,
                    title = "Aktivitas Promo Kompetitor Aktif ($topPromoBrand)",
                    description = "Tercatat ${promoSurveys.size} promo aktif kompetitor di lapangan (sewa display, bonus barang, atau diskon harga).",
                    metricBadge = "${promoSurveys.size} Promo Aktif",
                    recommendation = "Bandingkan efektivitas program promo kita yang sedang berjalan dan pastikan display rak kita tetap menonjol.",
                    target = InsightTarget.CompetitorSurveyTab,
                    impactScore = 900_000_000.0
                )
            )
        }
    }

    private fun normalizeKey(raw: String): String =
        raw.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "_").trim('_').take(40)
}
