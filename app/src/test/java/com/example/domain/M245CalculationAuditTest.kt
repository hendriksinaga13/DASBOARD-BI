package com.example.domain

import com.example.data.local.OutletMasterEntity
import com.example.data.local.ProductMasterEntity
import com.example.data.local.TransactionEntity
import com.example.data.parser.M245Parser
import com.example.data.parser.M245ValueParser
import com.example.domain.settings.DivisionTargetEntry
import com.example.domain.settings.DynamicKpiAccent
import com.example.domain.settings.DynamicKpiMetric
import com.example.domain.settings.DynamicKpiPreset
import com.example.domain.settings.DynamicKpiRule
import com.example.domain.settings.DynamicKpiRuleEngine
import com.example.domain.settings.FocusProductRule
import com.example.domain.settings.HkCalendarConfig
import com.example.domain.settings.LinkedSettingCategory
import com.example.domain.settings.LinkedSettingTargetEntry
import com.example.domain.settings.NplRule
import com.example.domain.settings.OutletQualifyMetric
import com.example.domain.settings.OutletQualifyRule
import com.example.domain.settings.QualifyOperator
import com.example.domain.settings.SharedCatalog
import com.example.domain.settings.SharedRuleEngine
import com.example.domain.settings.TargetRule
import com.example.domain.settings.TargetRuleEngine
import com.example.domain.settings.TargetType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Regression tests for the calculation issues found in the audit
 * (see audit_and_refactor_plan.md): number parsing, return signs, period keys,
 * LM resolution for `YYYY-MM` periods, 5W/13W window overlap and the PVM identity.
 */
class M245CalculationAuditTest {

    private fun tx(
        day: String,
        periode: String = day.take(7),
        week: String = M245ValueParser.isoWeekLabel(day),
        tt: String = "F",
        amount: Double = 100.0,
        total: Double = if (tt == "R") -amount else amount,
        carton: Double = 1.0,
        outletNo: String = "O1",
        outlet: String = "TOKO A",
        salesman: String = "BUDI",
        pcode: String = "P1",
        invoice: String = "INV-$day-$outletNo"
    ) = TransactionEntity(
        fileName = "t.csv",
        day = day,
        periode = periode,
        week = week,
        invoice = invoice,
        tt = tt,
        salesman = salesman,
        salesTeam = "T",
        rayon = "R1",
        outletNo = outletNo,
        outlet = outlet,
        outletKey = "$outletNo|$outlet",
        tipe = "GT",
        pcode = pcode,
        product = "PRODUK $pcode",
        kemasan = "CAR/12",
        cartonFactor = 12.0,
        subbrand = "SB",
        divisi = "DIV",
        qty = carton * 12,
        netQty = if (tt == "R") -carton * 12 else carton * 12,
        qtyCarton = carton,
        netCarton = if (tt == "R") -carton else carton,
        amount = amount,
        disc = 0.0,
        disc1kh = 0.0,
        pro = 0.0,
        total = total,
        channel = "GT",
        kabupaten = "K",
        kecamatan = "C",
        kelurahan = "L"
    )

    // ── Number / date parsing ────────────────────────────────────────────────

    @Test
    fun toNum_handlesIndonesianAndEdgeFormats() {
        assertEquals(0.5, M245ValueParser.toNum("0.500"), 1e-9)
        assertEquals(1500.0, M245ValueParser.toNum("1.500"), 1e-9)
        assertEquals(1_234_567.89, M245ValueParser.toNum("1.234.567,89"), 1e-6)
        assertEquals(1_234_567.89, M245ValueParser.toNum("1,234,567.89"), 1e-6)
        assertEquals(1.5e6, M245ValueParser.toNum("1.5E6"), 1e-6)
        assertEquals(-100.0, M245ValueParser.toNum("(-100)"), 1e-9)
        assertEquals(-100.0, M245ValueParser.toNum("(100)"), 1e-9)
        assertEquals(-100.0, M245ValueParser.toNum("100-"), 1e-9)
        assertEquals(12_000.0, M245ValueParser.toNum("Rp 12.000"), 1e-9)
        assertEquals(2.5, M245ValueParser.toNum("2,5"), 1e-9)
        assertTrue(M245ValueParser.toNum("-").isNaN())
        assertTrue(M245ValueParser.toNum("abc").isNaN())
    }

    @Test
    fun parseIsoDate_rejectsImpossibleDates() {
        assertEquals("2025-02-28", M245ValueParser.parseIsoDate("28/02/2025"))
        assertEquals("2024-02-29", M245ValueParser.parseIsoDate("29-02-24"))
        assertEquals("2025-11-03", M245ValueParser.parseIsoDate("2025-11-03"))
        assertNull(M245ValueParser.parseIsoDate("31/02/2025"))
        assertNull(M245ValueParser.parseIsoDate("2025-13-01"))
    }

    @Test
    fun isoWeek_isRealIso8601() {
        assertEquals("W1", M245ValueParser.isoWeekLabel("2025-01-01"))
        assertEquals("W1", M245ValueParser.isoWeekLabel("2024-12-30"))
        assertEquals("W53", M245ValueParser.isoWeekLabel("2020-12-31"))
        assertEquals("W9", M245ValueParser.isoWeekLabel("2025-02-28"))
    }

    @Test
    fun cartonFactor_acceptsCarCtnKrt() {
        assertEquals(12.0, M245ValueParser.parseCartonFactor("BTL 600ML CAR/12"), 1e-9)
        assertEquals(24.0, M245ValueParser.parseCartonFactor("ctn / 24"), 1e-9)
        assertEquals(6.0, M245ValueParser.parseCartonFactor("KRT/6"), 1e-9)
        assertTrue(M245ValueParser.parseCartonFactor("PCS").isNaN())
    }

    // ── Parser sign contract ─────────────────────────────────────────────────

    @Test
    fun lbpParser_returnRowsAreNegativeNeto() {
        val csv = """
            Tanggal|No Faktur|TransType|Nama Outlet|No Outlet|Kode Produk|Nama Produk|Kemasan|Qty|AMOUNT|Disc|Total|Salesman
            03/11/2025|F1|F|TOKO A|O1|P1|PROD 1|CAR/12|24|120000|20000|100000|BUDI
            04/11/2025|R1|RETUR|TOKO A|O1|P1|PROD 1|CTN/12|12|60000|10000|50000|BUDI
        """.trimIndent()
        val payload = M245Parser.parseLbp("lbp.csv", csv)
        val f = payload.rows.first { it.tt == "F" }
        val r = payload.rows.first { it.tt == "R" }
        assertEquals(100_000.0, M245CanonicalMath.netOmset(f), 1e-6)
        assertEquals(-50_000.0, M245CanonicalMath.netOmset(r), 1e-6)
        assertEquals(2.0, M245CanonicalMath.netCarton(f), 1e-9)
        assertEquals(-1.0, M245CanonicalMath.netCarton(r), 1e-9)
        assertEquals("2025-11", f.periode)
        assertEquals(50_000.0, payload.rows.sumOf { M245CanonicalMath.netOmset(it) }, 1e-6)
    }

    // ── Period keys ──────────────────────────────────────────────────────────

    @Test
    fun periodKey_supportsAllLabelFormats() {
        assertEquals(202511, M245CanonicalMath.periodKey("2025-11"))
        assertEquals(202511, M245CanonicalMath.periodKey("202511"))
        assertEquals(202511, M245CanonicalMath.periodKey("11-2025"))
        assertEquals(202511, M245CanonicalMath.periodKey("P11", "2025-11-03"))
        assertEquals(202511, M245CanonicalMath.periodKey("11", "2025-11-03"))
        assertEquals(202511, M245CanonicalMath.periodKey("", "2025-11-03"))
    }

    @Test
    fun comparePeriods_isSymmetric() {
        val labels = listOf("P2", "P10", "2025-01", "2024-12", "W3", "W12", "abc")
        for (a in labels) for (b in labels) {
            val ab = M245AnalyticsEngine.comparePeriods(a, b)
            val ba = M245AnalyticsEngine.comparePeriods(b, a)
            assertEquals("compare($a,$b) vs compare($b,$a)", Integer.signum(ab), -Integer.signum(ba))
        }
        assertTrue(M245AnalyticsEngine.comparePeriods("P2", "P10") < 0)
        assertTrue(M245AnalyticsEngine.comparePeriods("2024-12", "2025-01") < 0)
    }

    // ── Aggregate benchmark (LM / 5W windows) ────────────────────────────────

    @Test
    fun benchmark_resolvesLastMonthForYyyyMmPeriods() {
        val rows = listOf(
            tx("2025-10-06", amount = 1000.0),
            tx("2025-10-13", amount = 1000.0),
            tx("2025-11-03", amount = 2000.0),
            tx("2025-11-10", amount = 2000.0)
        )
        val filter = FilterState(selections = mapOf(FilterDimension.PERIODE to setOf("2025-11")))
        val filtered = rows.filter { it.periode == "2025-11" }
        val summary = AggregateBenchmarkEngine.computeOverallBenchmark(rows, filtered, filter)
        assertEquals(11, summary.activePeriode)
        assertEquals(10, summary.prevPeriode)
        assertNotNull(summary.totalLmOmset)
        assertEquals(2000.0, summary.totalLmOmset!!, 1e-6)
    }

    @Test
    fun benchmark_januaryFallsBackToDecemberOfPreviousYear() {
        val rows = listOf(tx("2025-01-06"))
        val anchor = AggregateBenchmarkEngine.resolveAnchor(rows, rows, FilterState())
        assertNotNull(anchor)
        assertEquals(202412L, anchor!!.lmPeriodeKey)
    }

    @Test
    fun benchmark_5wWindowNeverOverlapsActivePeriod() {
        val days = listOf("2025-10-06", "2025-10-13", "2025-10-20", "2025-10-27", "2025-11-03", "2025-11-10", "2025-11-17")
        val rows = days.map { tx(it) }
        val filtered = rows.filter { it.periode == "2025-11" }
        val filter = FilterState(selections = mapOf(FilterDimension.PERIODE to setOf("2025-11")))
        val anchor = AggregateBenchmarkEngine.resolveAnchor(rows, filtered, filter)!!
        val activeWeekKeys = filtered.map { 2025L * 100 + M245ValueParser.isoWeekLabel(it.day).drop(1).toLong() }.toSet()
        assertTrue(anchor.w5Keys.isNotEmpty())
        assertTrue("5W must not contain active weeks", anchor.w5Keys.none { it in activeWeekKeys })
        assertTrue(anchor.w13Keys.none { it in activeWeekKeys })
    }

    // ── KPI ──────────────────────────────────────────────────────────────────

    @Test
    fun kpi_omsetIsNetoAndReturnsReduceCartons() {
        val rows = listOf(
            tx("2025-11-03", amount = 1000.0, total = 900.0, carton = 2.0),
            tx("2025-11-04", tt = "R", amount = 300.0, total = -270.0, carton = 1.0)
        )
        val kpi = M245AnalyticsEngine.computeKpiSummary(rows)
        assertEquals(630.0, kpi.omset, 1e-6)
        assertEquals(1.0, kpi.qtyCarton, 1e-9)
        assertEquals(1000.0, kpi.grossF, 1e-6)
        assertEquals(300.0, kpi.grossR, 1e-6)
        assertEquals(1, kpi.oa)
    }

    @Test
    fun kpi_placeholderInvoicesAreNotCounted() {
        val rows = listOf(
            tx("2025-11-03", invoice = "-", outletNo = "O1"),
            tx("2025-11-03", invoice = "-", outletNo = "O2"),
            tx("2025-11-03", invoice = "INV1", outletNo = "O3")
        )
        assertEquals(1, M245AnalyticsEngine.computeKpiSummary(rows).invoices)
    }

    // ── PVM identity ─────────────────────────────────────────────────────────

    @Test
    fun pvm_effectsSumToTotalChangeAndMixIsNotAlwaysZero() {
        val rows = listOf(
            // October: cheap product dominates
            tx("2025-10-06", pcode = "A", amount = 100.0, carton = 10.0, outletNo = "O1"),
            tx("2025-10-07", pcode = "B", amount = 500.0, carton = 2.0, outletNo = "O1"),
            // November: shift towards expensive product + price increase on A
            tx("2025-11-03", pcode = "A", amount = 66.0, carton = 6.0, outletNo = "O1"),
            tx("2025-11-04", pcode = "B", amount = 1500.0, carton = 6.0, outletNo = "O1"),
            tx("2025-11-05", pcode = "C", amount = 50.0, carton = 0.0, outletNo = "O1")
        )
        val filter = FilterState(selections = mapOf(FilterDimension.PERIODE to setOf("2025-11")))
        val filtered = rows.filter { it.periode == "2025-11" }
        val pvm = M245AnalyticsEngine.computePvm(rows, filtered, filter, PvmDim.PRODUCT)
        assertNotNull(pvm)
        pvm!!
        assertEquals(pvm.totalChange, pvm.priceEffect + pvm.volumeEffect + pvm.mixEffect, 1e-6)
        assertTrue("mix effect should capture the product shift", abs(pvm.mixEffect) > 1.0)
        assertEquals(11, pvm.currentPeriode)
        assertEquals(10, pvm.prevPeriode)
    }

    // ── Outlet identity ──────────────────────────────────────────────────────

    @Test
    fun canonicalOutletKey_unifiesLbpAndDmp() {
        val lbp = tx("2025-11-03", outletNo = "o-001 ", outlet = "Toko A")
        assertEquals("O-001", M245CanonicalMath.canonicalOutletKey(lbp))
        assertEquals("O-001", M245CanonicalMath.canonicalOutletKey("O-001", "TOKO A (DMP)"))
        assertEquals("NM:TOKO  B".replace("  ", " "), M245CanonicalMath.canonicalOutletKey("", " toko   b "))
    }

    // ── 4-4-5 Fiscal Calendar & Exact 5W / 13W Anchor ────────────────────────

    @Test
    fun benchmark_445WeeksPerPeriodSchemeSumsTo52() {
        val weeks = (1..12).map { AggregateBenchmarkEngine.weeksInPeriod445(it) }
        assertEquals(listOf(4, 4, 5, 4, 4, 5, 4, 4, 5, 4, 4, 5), weeks)
        assertEquals(52, weeks.sum())
        assertEquals(1, AggregateBenchmarkEngine.startWeek445(1))
        assertEquals(48, AggregateBenchmarkEngine.startWeek445(12))
    }

    @Test
    fun benchmark_p12StartsW48_exact5wIs47To43_andDividesByAvailableWeeks() {
        // P12 starts at W48; provide only 3 of the 5 weeks (W47, W46, W45) plus an older W40 outside 5W window
        val rows = listOf(
            tx("2025-10-01", periode = "P10", week = "W40", amount = 9_999.0),
            tx("2025-11-05", periode = "P11", week = "W45", amount = 300.0),
            tx("2025-11-12", periode = "P11", week = "W46", amount = 600.0),
            tx("2025-11-19", periode = "P11", week = "W47", amount = 900.0),
            tx("2025-11-26", periode = "P12", week = "W48", amount = 1_000.0),
            tx("2025-12-03", periode = "P12", week = "W49", amount = 1_000.0)
        )
        val filter = FilterState(activeMonths = setOf("P12"))
        val filtered = rows.filter { it.periode == "P12" }
        val anchor = AggregateBenchmarkEngine.resolveAnchor(rows, filtered, filter)!!

        // 5W target calendar window is W47, W46, W45, W44, W43; available in data = {W47, W46, W45}
        // W40 MUST NOT be pulled into 5W!
        assertEquals(setOf(202547L, 202546L, 202545L), anchor.w5Keys)
        assertEquals(3, anchor.w5Keys.size)
        assertEquals(5, anchor.activePeriodExpectedWeeks)

        // Divisor is 3 (available weeks in data within 5W window): (300 + 600 + 900) / 3 = 600.0
        val overall = AggregateBenchmarkEngine.computeOverallBenchmark(rows, filtered, filter)
        assertEquals(600.0, overall.avg5wOmset!!, 1e-6)
        assertEquals(3, overall.availableW5Count)
    }

    @Test
    fun benchmark_p1StartsW1_wrapsCrossYearIntoPrevYearW52ToW48() {
        val rows = listOf(
            tx("2025-11-26", periode = "P12", week = "W48", amount = 100.0),
            tx("2025-12-03", periode = "P12", week = "W49", amount = 100.0),
            tx("2025-12-10", periode = "P12", week = "W50", amount = 100.0),
            tx("2025-12-17", periode = "P12", week = "W51", amount = 100.0),
            tx("2025-12-24", periode = "P12", week = "W52", amount = 100.0),
            tx("2026-01-05", periode = "P01", week = "W1", amount = 200.0),
            tx("2026-01-12", periode = "P01", week = "W2", amount = 200.0),
            tx("2026-01-19", periode = "P01", week = "W3", amount = 200.0),
            tx("2026-01-26", periode = "P01", week = "W4", amount = 200.0)
        )
        val filter = FilterState(activeMonths = setOf("P01"))
        val filtered = rows.filter { it.periode == "P01" }
        val anchor = AggregateBenchmarkEngine.resolveAnchor(rows, filtered, filter)!!

        assertEquals(
            setOf(202552L, 202551L, 202550L, 202549L, 202548L),
            anchor.w5Keys
        )
        assertEquals(4, anchor.activePeriodExpectedWeeks)
    }

    // ── Subrandname prioritization ───────────────────────────────────────────

    @Test
    fun subrandname_prioritizedOverSubbrandCodeInParserAndCatalog() {
        val csv = """
            Tanggal|No Faktur|TransType|Nama Outlet|No Outlet|Kode Produk|Nama Produk|Kemasan|SUBBRAND|SUBRANDNAME|Divisi|Qty|AMOUNT|Total|Salesman|Periode|Week
            03/11/2025|F1|F|TOKO A|O1|P100|ROMA KELAPA|CAR/12|0102|Biskuit Roma|DIV1|12|100000|100000|BUDI|11|45
        """.trimIndent()
        val payload = M245Parser.parseLbp("lbp.csv", csv)
        assertEquals(1, payload.rows.size)
        assertEquals("Biskuit Roma", payload.rows.first().subbrand)

        // Even if product_master still has legacy code "0102", SharedCatalog prefers readable subrandname
        val pm = listOf(
            ProductMasterEntity(
                pcode = "P100",
                productName = "ROMA KELAPA",
                divisi = "DIV1",
                subbrand = "0102",
                kemasan = "CAR/12"
            )
        )
        val catalog = SharedRuleEngine.buildCatalog(
            transactions = payload.rows,
            masterOutlets = emptyList(),
            savedConfigs = emptyList(),
            productMaster = pm
        )
        assertTrue(catalog.subbrands.contains("Biskuit Roma"))
        assertFalse(catalog.subbrands.contains("0102"))
    }

    // ── NPL & Focus Targets Single Source of Truth (Anti-Double) ─────────────

    @Test
    fun nplAndFocusTargets_singleSourceOfTruthPreventsDoubleCounting() {
        val focusRule = FocusProductRule(
            id = "FKS-1",
            name = "Fokus Roma",
            targetOmset = 5_000_000.0, // legacy value should NOT be summed with Target Setting
            targetCarton = 25.0,
            targetOa = 10
        )
        val nplRule = NplRule(
            id = "NPL-1",
            name = "NPL Varian Baru",
            targetOa = 10, // legacy value should NOT be summed with Target Setting
            targetRepeatOrder = 4,
            targetCarton = 12.0
        )

        val salesA = TargetRule(
            id = "TGT-A",
            type = TargetType.UNIFIED,
            name = "Target Budi",
            salesman = "BUDI",
            divisionTargets = listOf(DivisionTargetEntry("DIV1", 50_000_000.0)),
            linkedSettingTargets = listOf(
                LinkedSettingTargetEntry(
                    category = LinkedSettingCategory.PRODUK_FOKUS,
                    ruleId = "FKS-1",
                    ruleName = "Fokus Roma",
                    targetOmset = 10_000_000.0,
                    targetCarton = 50.0,
                    targetOa = 20.0,
                    targetEc = 2.5
                ),
                LinkedSettingTargetEntry(
                    category = LinkedSettingCategory.NPL,
                    ruleId = "NPL-1",
                    ruleName = "NPL Varian Baru",
                    targetOa = 15.0,
                    targetRepeatOrder = 6,
                    targetCarton = 30.0,
                    targetEc = 1.5
                )
            )
        )
        val salesB = TargetRule(
            id = "TGT-B",
            type = TargetType.UNIFIED,
            name = "Target Andi",
            salesman = "ANDI",
            divisionTargets = listOf(DivisionTargetEntry("DIV1", 40_000_000.0)),
            linkedSettingTargets = listOf(
                LinkedSettingTargetEntry(
                    category = LinkedSettingCategory.PRODUK_FOKUS,
                    ruleId = "FKS-1",
                    ruleName = "Fokus Roma",
                    targetOmset = 8_000_000.0,
                    targetCarton = 40.0,
                    targetOa = 15.0
                )
            )
        )

        // 1. Sub-targets NEVER add to Division Total Target Omset (anti-double)
        assertEquals(50_000_000.0, salesA.effectiveTotalOmset, 1e-6)
        assertEquals(40_000_000.0, salesB.effectiveTotalOmset, 1e-6)

        // 2. Focus aggregates per-salesman Target Setting values (10M + 8M = 18M), never adds legacy 5M
        val resolvedFocus = TargetRuleEngine.resolveEffectiveFocusTargets(focusRule, listOf(salesA, salesB))
        assertTrue(resolvedFocus.isFromTargetSetting)
        assertEquals(2, resolvedFocus.linkedSalesmenCount)
        assertEquals(18_000_000.0, resolvedFocus.targetOmset, 1e-6)
        assertEquals(90.0, resolvedFocus.targetCarton, 1e-6)
        assertEquals(35, resolvedFocus.targetOa)

        // 3. NPL resolves from Target Setting (15 OA, 6 RO, 30 Ktn), never adds legacy 10 OA
        val resolvedNpl = TargetRuleEngine.resolveEffectiveNplTargets(nplRule, listOf(salesA, salesB))
        assertTrue(resolvedNpl.isFromTargetSetting)
        assertEquals(15, resolvedNpl.targetOa)
        assertEquals(6, resolvedNpl.targetRepeatOrder)
        assertEquals(30.0, resolvedNpl.targetCarton, 1e-6)

        // 4. Legacy fallback applies ONLY when no Target Setting entries exist
        val fallbackFocus = TargetRuleEngine.resolveEffectiveFocusTargets(focusRule, emptyList())
        assertFalse(fallbackFocus.isFromTargetSetting)
        assertEquals(5_000_000.0, fallbackFocus.targetOmset, 1e-6)
    }

    // ── Studio KPI Dinamis (Config-Driven Engine) ────────────────────────────

    private fun masterOutlet(
        outletNo: String,
        outletName: String,
        salesman: String = "BUDI",
        channel: String = "GT",
        tipe: String = "GT"
    ) = OutletMasterEntity(
        outletKey = "$outletNo|$outletName",
        fileName = "dmp.csv",
        outletNo = outletNo,
        outlet = outletName,
        rayon = "R1",
        kabupaten = "K",
        kecamatan = "C",
        kelurahan = "L",
        tipe = tipe,
        grup = "G1",
        channel = channel,
        salesman = salesman,
        salesTeam = "T",
        kreditLimit = 0.0
    )

    @Test
    fun dynamicKpi_evaluatesRepeatOrderMin3AndOutletQualification() {
        val rule = DynamicKpiRuleEngine.createFromPreset(
            preset = DynamicKpiPreset.REPEAT_ORDER_BOOSTER,
            startDate = "2025-11-01",
            endDate = "2025-11-30"
        )
        val outlets = listOf(
            masterOutlet("O1", "TOKO A"),
            masterOutlet("O2", "TOKO B")
        )
        val txs = listOf(
            // O1 buys 3 distinct invoices -> qualifies for RO >= 3
            tx("2025-11-03", outletNo = "O1", outlet = "TOKO A", invoice = "F1"),
            tx("2025-11-10", outletNo = "O1", outlet = "TOKO A", invoice = "F2"),
            tx("2025-11-17", outletNo = "O1", outlet = "TOKO A", invoice = "F3"),
            // O2 buys only 2 distinct invoices -> does NOT qualify for RO >= 3
            tx("2025-11-04", outletNo = "O2", outlet = "TOKO B", invoice = "F4"),
            tx("2025-11-11", outletNo = "O2", outlet = "TOKO B", invoice = "F5")
        )
        val eval = DynamicKpiRuleEngine.evaluateRule(
            rule = rule,
            allTransactions = txs,
            masterOutlets = outlets,
            catalog = SharedCatalog(),
            hkConfig = HkCalendarConfig()
        )
        assertEquals(1.0, eval.actualValue, 1e-6)
        assertEquals(1, eval.actualRepeatOrder)
        assertEquals(1, eval.qualifiedOutletsCount)
        assertEquals(1, eval.unqualifiedOutletsCount)
        assertEquals(2, eval.baseOutletCount)
    }

    @Test
    fun dynamicKpi_minOmsetAndMultiSkuComboEvaluation() {
        val minOmsetRule = DynamicKpiRule(
            id = "DKPI-OMSET",
            name = "Min Omset 500rb",
            shortBadge = "BIGB",
            startDate = "2025-11-01",
            endDate = "2025-11-30",
            primaryMetric = DynamicKpiMetric.QUALIFIED_OUTLETS,
            outletQualifyRule = OutletQualifyRule(
                metric = OutletQualifyMetric.OMSET_RP,
                operator = QualifyOperator.GTE,
                threshold = 500_000.0
            )
        )
        val comboRule = DynamicKpiRule(
            id = "DKPI-COMBO",
            name = "Combo 2 SKU",
            shortBadge = "CMB",
            startDate = "2025-11-01",
            endDate = "2025-11-30",
            primaryMetric = DynamicKpiMetric.QUALIFIED_OUTLETS,
            outletQualifyRule = OutletQualifyRule(
                metric = OutletQualifyMetric.UNIQUE_SKU,
                operator = QualifyOperator.GTE,
                threshold = 2.0
            )
        )
        val outlets = listOf(masterOutlet("O1", "TOKO A"), masterOutlet("O2", "TOKO B"))
        val txs = listOf(
            // O1: Rp 600k across 2 SKUs -> passes BOTH
            tx("2025-11-05", outletNo = "O1", outlet = "TOKO A", pcode = "P1", amount = 350_000.0, invoice = "F1"),
            tx("2025-11-05", outletNo = "O1", outlet = "TOKO A", pcode = "P2", amount = 250_000.0, invoice = "F1"),
            // O2: Rp 200k with 1 SKU -> fails BOTH
            tx("2025-11-06", outletNo = "O2", outlet = "TOKO B", pcode = "P1", amount = 200_000.0, invoice = "F2")
        )
        val evalOmset = DynamicKpiRuleEngine.evaluateRule(minOmsetRule, txs, outlets, SharedCatalog(), HkCalendarConfig())
        val evalCombo = DynamicKpiRuleEngine.evaluateRule(comboRule, txs, outlets, SharedCatalog(), HkCalendarConfig())

        assertEquals(1.0, evalOmset.actualValue, 1e-6)
        assertEquals(1, evalOmset.qualifiedOutletsCount)
        assertEquals(1.0, evalCombo.actualValue, 1e-6)
        assertEquals(1, evalCombo.qualifiedOutletsCount)
    }

    @Test
    fun dynamicKpi_targetSettingResolutionIsAntiDouble() {
        val rule = DynamicKpiRule(
            id = "DKPI-1",
            name = "Repeat Order 3x",
            shortBadge = "RO3X",
            startDate = "2025-11-01",
            endDate = "2025-11-30",
            primaryMetric = DynamicKpiMetric.REPEAT_ORDER,
            minInvoiceForRo = 3
        )
        val targetBudi = TargetRule(
            id = "TGT-BUDI",
            type = TargetType.UNIFIED,
            name = "Target Budi",
            salesman = "BUDI",
            divisionTargets = listOf(DivisionTargetEntry("DIV1", 100_000_000.0)),
            linkedSettingTargets = listOf(
                LinkedSettingTargetEntry(
                    category = LinkedSettingCategory.DYNAMIC_KPI,
                    ruleId = "DKPI-1",
                    ruleName = "Repeat Order 3x",
                    targetValue = 12.0
                )
            )
        )
        val targetAndi = TargetRule(
            id = "TGT-ANDI",
            type = TargetType.UNIFIED,
            name = "Target Andi",
            salesman = "ANDI",
            divisionTargets = listOf(DivisionTargetEntry("DIV1", 80_000_000.0)),
            linkedSettingTargets = listOf(
                LinkedSettingTargetEntry(
                    category = LinkedSettingCategory.DYNAMIC_KPI,
                    ruleId = "DKPI-1",
                    ruleName = "Repeat Order 3x",
                    targetValue = 8.0
                )
            )
        )

        // Anti-double: Division total target omset stays strictly unchanged
        assertEquals(100_000_000.0, targetBudi.effectiveTotalOmset, 1e-6)
        assertEquals(80_000_000.0, targetAndi.effectiveTotalOmset, 1e-6)

        // Aggregated across all salesmen = 12 + 8 = 20
        val resolvedAll = TargetRuleEngine.resolveEffectiveDynamicKpiTarget(rule, listOf(targetBudi, targetAndi))
        assertTrue(resolvedAll.isFromTargetSetting)
        assertEquals(20.0, resolvedAll.targetValue, 1e-6)
        assertEquals(2, resolvedAll.linkedSalesmenCount)

        // Scoped to single salesman = 12
        val resolvedBudi = TargetRuleEngine.resolveEffectiveDynamicKpiTarget(rule, listOf(targetBudi, targetAndi), overrideSalesman = "BUDI")
        assertEquals(12.0, resolvedBudi.targetValue, 1e-6)
        assertEquals(1, resolvedBudi.linkedSalesmenCount)
    }

    @Test
    fun dynamicKpi_outletMissionAndInsightSynthesis() {
        val rule = DynamicKpiRule(
            id = "DKPI-KTN",
            name = "Misi 2 Karton",
            shortBadge = "KTN2",
            startDate = "2025-11-01",
            endDate = "2025-11-30",
            primaryMetric = DynamicKpiMetric.CARTON,
            outletQualifyRule = OutletQualifyRule(
                metric = OutletQualifyMetric.CARTON,
                operator = QualifyOperator.GTE,
                threshold = 2.0
            ),
            showInOutletMission = true
        )
        val row1 = OutletMonitoringRow(
            key = "O1", outletNo = "O1", name = "TOKO A", salesman = "BUDI", rayon = "R1", tipe = "GT",
            avg5wOms = 0.0, avg13wOms = 0.0, avgLmOms = 0.0, tgtOms = 0.0, capaiOms = 250.0, gapOms = 0.0,
            avg5wCtn = 0.0, avg13wCtn = 0.0, avgLmCtn = 0.0, tgtCtn = 0.0, capaiCtn = 2.5, gapCtn = 0.0,
            isNotYet = false, channel = "GT"
        )
        val row2 = OutletMonitoringRow(
            key = "O2", outletNo = "O2", name = "TOKO B", salesman = "BUDI", rayon = "R1", tipe = "GT",
            avg5wOms = 0.0, avg13wOms = 0.0, avgLmOms = 0.0, tgtOms = 0.0, capaiOms = 50.0, gapOms = 0.0,
            avg5wCtn = 0.0, avg13wCtn = 0.0, avgLmCtn = 0.0, tgtCtn = 0.0, capaiCtn = 0.5, gapCtn = 0.0,
            isNotYet = false, channel = "GT"
        )
        val txs = listOf(
            // O1 buys 2.5 cartons -> DONE
            tx("2025-11-05", outletNo = "O1", outlet = "TOKO A", carton = 2.5, invoice = "F1"),
            // O2 buys 0.5 cartons -> GAP (needs 1.5 Ktn more)
            tx("2025-11-06", outletNo = "O2", outlet = "TOKO B", carton = 0.5, invoice = "F2")
        )
        val map = OutletMissionEngine.evaluateForOutlets(
            outlets = listOf(row1, row2),
            allRows = txs,
            filteredRows = txs,
            commercialRules = SalesmanCommercialRuleSet(dynamicKpiRules = listOf(rule))
        )

        val o1Summary = map["O1"]!!
        val o2Summary = map["O2"]!!

        assertEquals(1, o1Summary.customPillars.size)
        assertFalse(o1Summary.hasPendingMission)
        assertFalse(o1Summary.matchesCustomRuleGap("DKPI-KTN"))

        assertEquals(1, o2Summary.customPillars.size)
        assertTrue(o2Summary.hasPendingMission)
        assertTrue(o2Summary.matchesCustomRuleGap("DKPI-KTN"))
        assertTrue("Insight should mention dynamic rule", o2Summary.actionInsight.isNotBlank())
    }

    @Test
    fun dynamicKpi_presetsOperatorsAndWeightedExecutiveScore() {
        // 1. All 6 presets produce clean badges and valid date ranges
        DynamicKpiPreset.entries.forEach { preset ->
            val r = DynamicKpiRuleEngine.createFromPreset(preset, "2025-11-01", "2025-11-30")
            assertTrue(r.cleanBadge.isNotBlank())
            assertTrue(r.cleanBadge.length <= 6)
            assertEquals("2025-11-01", r.startDate)
            assertEquals("2025-11-30", r.endDate)
        }

        // 2. QualifyOperator GTE / GT / EQ semantics
        assertTrue(QualifyOperator.GTE.evaluate(2.0, 2.0))
        assertFalse(QualifyOperator.GT.evaluate(2.0, 2.0))
        assertTrue(QualifyOperator.GT.evaluate(2.1, 2.0))
        assertTrue(QualifyOperator.EQ.evaluate(3.0, 3.0))
        assertFalse(QualifyOperator.EQ.evaluate(2.0, 3.0))

        // 3. Weighted Executive score across two dynamic KPIs (weight 60% at 100% + weight 40% at 50% = 80%)
        val r1 = DynamicKpiRule(
            id = "DKPI-W1",
            name = "KPI Berat 60",
            startDate = "2025-11-01",
            endDate = "2025-11-30",
            primaryMetric = DynamicKpiMetric.CARTON,
            weightPct = 60.0
        )
        val r2 = DynamicKpiRule(
            id = "DKPI-W2",
            name = "KPI Berat 40",
            startDate = "2025-11-01",
            endDate = "2025-11-30",
            primaryMetric = DynamicKpiMetric.OA,
            weightPct = 40.0
        )
        val tRule = TargetRule(
            id = "TGT-W",
            type = TargetType.UNIFIED,
            name = "Target Tim",
            salesman = "",
            linkedSettingTargets = listOf(
                LinkedSettingTargetEntry(category = LinkedSettingCategory.DYNAMIC_KPI, ruleId = "DKPI-W1", ruleName = r1.name, targetValue = 10.0),
                LinkedSettingTargetEntry(category = LinkedSettingCategory.DYNAMIC_KPI, ruleId = "DKPI-W2", ruleName = r2.name, targetValue = 2.0)
            )
        )
        val outlets = listOf(masterOutlet("O1", "TOKO A"), masterOutlet("O2", "TOKO B"))
        val txs = listOf(
            // 10 cartons from 1 outlet -> r1 = 10/10 (100%), r2 = 1/2 (50%)
            tx("2025-11-05", outletNo = "O1", outlet = "TOKO A", carton = 10.0, invoice = "F1")
        )
        val ev1 = DynamicKpiRuleEngine.evaluateRule(r1, txs, outlets, SharedCatalog(), HkCalendarConfig(), listOf(tRule))
        val ev2 = DynamicKpiRuleEngine.evaluateRule(r2, txs, outlets, SharedCatalog(), HkCalendarConfig(), listOf(tRule))
        assertEquals(100.0, ev1.overallPct, 1e-6)
        assertEquals(50.0, ev2.overallPct, 1e-6)

        val summary = TargetRuleEngine.buildExecutiveSummary(
            evaluations = emptyList(),
            allTransactions = txs,
            masterOutlets = outlets,
            catalog = SharedCatalog(),
            hkConfig = HkCalendarConfig(),
            dynamicKpiEvals = listOf(ev1, ev2)
        )
        assertEquals(100.0, summary.totalDynamicKpiWeightPct, 1e-6)
        assertEquals(80.0, summary.weightedDynamicKpiScorePct, 1e-6)
    }
}

