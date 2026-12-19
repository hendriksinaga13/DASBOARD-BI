package com.example.domain

import com.example.data.local.CompetitorSurveyEntity
import com.example.data.local.DailyActivityEntity
import com.example.data.local.OutletFollowUpEntity
import com.example.data.local.OutletMasterEntity
import com.example.data.local.ProductMasterEntity
import com.example.data.local.StockCardEntity
import com.example.data.local.TransactionEntity
import com.example.data.parser.M245LargeDataEngine
import com.example.data.parser.M245Parser
import com.example.data.parser.M245ValueParser
import com.example.data.parser.ParseError
import java.io.ByteArrayInputStream
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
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
        assertEquals(150_000.0, M245ValueParser.toNum("150.000"), 1e-9)
        // ERP 3-decimal values (intPart > 3 digits) MUST parse as decimal, NOT 1000x inflated
        assertEquals(150_000.0, M245ValueParser.toNum("150000.000"), 1e-9)
        assertEquals(2_500_000.0, M245ValueParser.toNum("2500000.000"), 1e-9)
        assertEquals(1_250_000.0, M245ValueParser.toNum("1.250.000"), 1e-9)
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
    fun lbpParser_returnRowsAreNegativeNetoAndPurePeriodeWithoutCalendarFallback() {
        val csv = """
            Tanggal|No Faktur|TransType|Nama Outlet|No Outlet|Kode Produk|Nama Produk|Kemasan|Qty|AMOUNT|Disc|Total|Salesman|Periode|Week
            03/11/2025|F1|F|TOKO A|O1|P1|PROD 1|CAR/12|24|120000|20000|100000|BUDI|11|45
            04/11/2025|R1|RETUR|TOKO A|O1|P1|PROD 1|CTN/12|12|60000|10000|50000|BUDI|11.0|45.0
            05/11/2025|F2|F|TOKO B|O2|P1|PROD 1|CAR/12|12|50000|0|50000|BUDI|0|0
        """.trimIndent()
        val payload = M245Parser.parseLbp("lbp.csv", csv)
        val f = payload.rows.first { it.invoice == "F1" }
        val r = payload.rows.first { it.invoice == "R1" }
        val p0 = payload.rows.first { it.invoice == "F2" }
        assertEquals(100_000.0, M245CanonicalMath.netOmset(f), 1e-6)
        assertEquals(-50_000.0, M245CanonicalMath.netOmset(r), 1e-6)
        assertEquals(2.0, M245CanonicalMath.netCarton(f), 1e-9)
        assertEquals(-1.0, M245CanonicalMath.netCarton(r), 1e-9)
        assertEquals("P11", f.periode)
        assertEquals("W45", f.week)
        assertEquals("P11", r.periode)
        assertEquals("W45", r.week)
        // Periode 0 & Week 0 MUST be ignored (blank), never fallback to calendar date or ISO week!
        assertEquals("", p0.periode)
        assertEquals("", p0.week)
        assertEquals(listOf("P11"), payload.months)
    }

    // ── Pure 1–12 Period keys & Jan–Des display ──────────────────────────────

    @Test
    fun purePeriod1To12_normalizesAndDisplaysJanToDes_ignoresZero() {
        assertEquals("P01", M245Formatters.normalizeFiscalPeriod("1"))
        assertEquals("P01", M245Formatters.normalizeFiscalPeriod("1.0"))
        assertEquals("P10", M245Formatters.normalizeFiscalPeriod("P10"))
        assertEquals("P12", M245Formatters.normalizeFiscalPeriod("Periode 12"))
        assertEquals("P11", M245Formatters.normalizeFiscalPeriod("2025-11"))
        // Period 0, 0.0, blank, 13 are NOT valid periods
        assertEquals("", M245Formatters.normalizeFiscalPeriod("0"))
        assertEquals("", M245Formatters.normalizeFiscalPeriod("0.0"))
        assertEquals("", M245Formatters.normalizeFiscalPeriod(""))
        assertEquals("", M245Formatters.normalizeFiscalPeriod("13"))

        assertEquals("Jan", M245Formatters.formatMonthLabel("P01"))
        assertEquals("Okt", M245Formatters.formatMonthLabel("P10"))
        assertEquals("Des", M245Formatters.formatMonthLabel("P12"))
        assertEquals("Jan–Mar", M245Formatters.formatActivePeriodsSummary(listOf("P01", "P02", "P03")))
        assertEquals("Jan, Mar", M245Formatters.formatActivePeriodsSummary(listOf("P01", "P03")))

        // periodKey strictly 1..12, zero fallback to dayIso
        assertEquals(11, M245CanonicalMath.periodKey("2025-11"))
        assertEquals(11, M245CanonicalMath.periodKey("P11", "2025-11-03"))
        assertEquals(11, M245CanonicalMath.periodKey("11", "2025-11-03"))
        assertNull(M245CanonicalMath.periodKey("0", "2025-11-03"))
        assertNull(M245CanonicalMath.periodKey("", "2025-11-03"))
    }

    @Test
    fun twoFilesPeriods1To10And12_yieldsExactly11PeriodsNot23() {
        val rows = buildList {
            for (p in 1..10) {
                add(tx("2025-${p.toString().padStart(2, '0')}-10", periode = "P${p.toString().padStart(2, '0')}", week = "W${(p - 1) * 4 + 1}"))
            }
            // File 2 has period 12 plus noisy period 0 / blank rows
            add(tx("2025-12-10", periode = "P12", week = "W48"))
            add(tx("2025-11-10", periode = "0", week = "0"))
            add(tx("2025-11-15", periode = "", week = ""))
        }
        val months = rows
            .mapNotNull { M245Formatters.normalizeFiscalPeriod(it.periode).takeIf { p -> p.isNotEmpty() } }
            .distinct()
            .sortedWith(M245AnalyticsEngine::comparePeriods)
        assertEquals(11, months.size)
        assertEquals(
            listOf("P01", "P02", "P03", "P04", "P05", "P06", "P07", "P08", "P09", "P10", "P12"),
            months
        )
    }

    @Test
    fun comparePeriods_isSymmetric() {
        val labels = listOf("P01", "P02", "P10", "P12", "W3", "W12", "abc")
        for (a in labels) for (b in labels) {
            val ab = M245AnalyticsEngine.comparePeriods(a, b)
            val ba = M245AnalyticsEngine.comparePeriods(b, a)
            assertEquals("compare($a,$b) vs compare($b,$a)", Integer.signum(ab), -Integer.signum(ba))
        }
        assertTrue(M245AnalyticsEngine.comparePeriods("P02", "P10") < 0)
        assertTrue(M245AnalyticsEngine.comparePeriods("P01", "P12") < 0)
    }

    // ── Single Aggregate Benchmark Engine (Pure Week & Period, No ISO) ───────

    @Test
    fun benchmark_resolvesLastMonthAndActivePeriodsPurely() {
        val rows = listOf(
            tx("2025-10-06", periode = "P10", week = "W40", amount = 1000.0),
            tx("2025-10-13", periode = "P10", week = "W41", amount = 1000.0),
            tx("2025-11-03", periode = "P11", week = "W44", amount = 2000.0),
            tx("2025-11-10", periode = "P11", week = "W45", amount = 2000.0)
        )
        val filter = FilterState(activeMonths = setOf("P11"))
        val filtered = UnifiedFilterEngine.filterTransactions(rows, filter, allMonths = listOf("P10", "P11"))
        val summary = AggregateBenchmarkEngine.computeOverallBenchmark(rows, filtered, filter)
        assertEquals(11, summary.activePeriode)
        assertEquals(10, summary.prevPeriode)
        assertEquals("Nov", summary.activePeriodLabel)
        assertNotNull(summary.totalLmOmset)
        assertEquals(2000.0, summary.totalLmOmset!!, 1e-6)
        assertEquals(4000.0, summary.currentOmset, 1e-6)
    }

    @Test
    fun benchmark_januaryToMarchMultiSelect_mtdIsFullRangeAndNoPriorWeeks() {
        val rows = listOf(
            tx("2025-01-06", periode = "P01", week = "W1", amount = 100.0),
            tx("2025-02-06", periode = "P02", week = "W5", amount = 200.0),
            tx("2025-03-06", periode = "P03", week = "W9", amount = 300.0),
            tx("2025-04-06", periode = "P04", week = "W14", amount = 400.0)
        )
        val filter = FilterState(activeMonths = setOf("P01", "P02", "P03"))
        val filtered = UnifiedFilterEngine.filterTransactions(rows, filter, allMonths = listOf("P01", "P02", "P03", "P04"))
        val summary = AggregateBenchmarkEngine.computeOverallBenchmark(rows, filtered, filter)

        assertEquals("Jan–Mar", summary.activePeriodLabel)
        assertEquals(600.0, summary.currentOmset, 1e-6)
        assertEquals(1, summary.minAnchorWeek)
        assertNull(summary.prevPeriode)
        assertNull(summary.avg5wOmset)
        assertNull(summary.avg13wOmset)
    }

    @Test
    fun benchmark_multiSelectAprToJunWithSalesmanFilter_anchorsBeforeMinWeekAndParityWithDailyEngine() {
        val rows = buildList {
            // Weeks 1..13 (Jan-Mar) for BUDI (100/wk) and ANDI (900/wk)
            for (w in 1..13) {
                val p = when {
                    w <= 4 -> "P01"
                    w <= 8 -> "P02"
                    else -> "P03"
                }
                add(tx("2025-02-01", periode = p, week = "W$w", salesman = "BUDI", amount = 100.0, invoice = "FB-$w"))
                add(tx("2025-02-01", periode = p, week = "W$w", salesman = "ANDI", amount = 900.0, invoice = "FA-$w"))
            }
            // Active periods Apr-Jun (P04..P06, starting at minWeek = W14)
            add(tx("2025-04-07", periode = "P04", week = "W14", salesman = "BUDI", amount = 500.0, invoice = "FB-14"))
            add(tx("2025-05-05", periode = "P05", week = "W18", salesman = "BUDI", amount = 700.0, invoice = "FB-18"))
            add(tx("2025-06-02", periode = "P06", week = "W22", salesman = "BUDI", amount = 600.0, invoice = "FB-22"))
            add(tx("2025-04-07", periode = "P04", week = "W14", salesman = "ANDI", amount = 9000.0, invoice = "FA-14"))
        }
        val allMonths = listOf("P01", "P02", "P03", "P04", "P05", "P06")
        val filter = FilterState(
            activeMonths = setOf("P04", "P05", "P06"),
            selections = mapOf(FilterDimension.SALESMAN to setOf("BUDI"))
        )
        val filtered = UnifiedFilterEngine.filterTransactions(rows, filter, allMonths = allMonths)
        val anchor = AggregateBenchmarkEngine.resolveAnchor(rows, filtered, filter)!!

        // minWeek of P04..P06 is W14 -> 5W is W9..W13, 13W is W1..W13, LM is P03
        assertEquals(14L, anchor.mtdStartWeekKey)
        assertEquals(setOf(9L, 10L, 11L, 12L, 13L), anchor.w5Keys)
        assertEquals((1L..13L).toSet(), anchor.w13Keys)
        assertEquals(3L, anchor.lmPeriodeKey)

        val summary = AggregateBenchmarkEngine.computeOverallBenchmark(rows, filtered, filter)
        assertEquals(14, summary.minAnchorWeek)
        // Strictly BUDI only (never includes ANDI's 900/wk or 9000!)
        assertEquals(1800.0, summary.currentOmset, 1e-6) // 500 + 700 + 600
        assertEquals(100.0, summary.avg5wOmset!!, 1e-6)
        assertEquals(100.0, summary.avg13wOmset!!, 1e-6)
        assertEquals(500.0, summary.totalLmOmset!!, 1e-6) // P03 = W9..W13 = 5 * 100
        assertTrue(summary.scopeFilterSummary.contains("BUDI"))

        // Single-engine parity with SalesmanDailyTargetEngine.buildPayload
        val dailyPayload = SalesmanDailyTargetEngine.buildPayload(
            salesmanName = "BUDI",
            rayonFilter = "",
            allMasterOutlets = emptyList(),
            allTransactions = rows,
            uiState = DashboardUiState(filterState = filter),
            executiveSummary = com.example.domain.settings.ExecutiveDashboardSummary()
        )
        assertEquals(1, dailyPayload.outlets.size)
        val outletCard = dailyPayload.outlets.first()
        assertEquals(summary.currentOmset, outletCard.mtdRp, 1e-6)
        assertEquals(summary.avg5wOmset!!, outletCard.w5Rp, 1e-6)
        assertEquals(summary.avg13wOmset!!, outletCard.w13Rp, 1e-6)
    }

    @Test
    fun crossPeriodDateRange_bypassesActiveMonthsAndRespectsSalesmanFilter() {
        val rows = listOf(
            tx("2025-10-20", periode = "P10", week = "W43", salesman = "BUDI", amount = 100.0, invoice = "F1"),
            tx("2025-10-28", periode = "P10", week = "W44", salesman = "BUDI", amount = 250.0, invoice = "F2"),
            tx("2025-11-05", periode = "P11", week = "W45", salesman = "BUDI", amount = 350.0, invoice = "F3"),
            tx("2025-11-05", periode = "P11", week = "W45", salesman = "ANDI", amount = 900.0, invoice = "F4"),
            tx("2025-11-20", periode = "P11", week = "W47", salesman = "BUDI", amount = 500.0, invoice = "F5")
        )
        // activeMonths is ONLY P10, but cross-period Date Range spans Oct 25 .. Nov 10
        val filter = FilterState(
            fromDate = "2025-10-25",
            toDate = "2025-11-10",
            activeMonths = setOf("P10"),
            selections = mapOf(FilterDimension.SALESMAN to setOf("BUDI"))
        )
        val filtered = UnifiedFilterEngine.filterTransactions(rows, filter, allMonths = listOf("P10", "P11"))
        assertEquals(2, filtered.size)
        assertEquals(600.0, filtered.sumOf { M245CanonicalMath.netOmset(it) }, 1e-6)

        val summary = AggregateBenchmarkEngine.computeOverallBenchmark(rows, filtered, filter)
        assertTrue(summary.isDateRangeMode)
        assertEquals(600.0, summary.currentOmset, 1e-6)
        // minWeek in filtered range is W44 -> W43 (100.0) is in 5W window strictly before W44
        assertEquals(100.0, summary.avg5wOmset!!, 1e-6)
    }

    @Test
    fun benchmark_5wWindowNeverOverlapsActivePeriod() {
        val rows = listOf(
            tx("2025-10-06", periode = "P10", week = "W41"),
            tx("2025-10-13", periode = "P10", week = "W42"),
            tx("2025-10-20", periode = "P10", week = "W43"),
            tx("2025-10-27", periode = "P10", week = "W44"),
            tx("2025-11-03", periode = "P11", week = "W45"),
            tx("2025-11-10", periode = "P11", week = "W46"),
            tx("2025-11-17", periode = "P11", week = "W47")
        )
        val filter = FilterState(activeMonths = setOf("P11"))
        val filtered = UnifiedFilterEngine.filterTransactions(rows, filter, allMonths = listOf("P10", "P11"))
        val anchor = AggregateBenchmarkEngine.resolveAnchor(rows, filtered, filter)!!
        val activeWeekKeys = setOf(45L, 46L, 47L)
        assertEquals(setOf(41L, 42L, 43L, 44L), anchor.w5Keys)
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
            // October (P10): cheap product dominates
            tx("2025-10-06", periode = "P10", week = "W41", pcode = "A", amount = 100.0, carton = 10.0, outletNo = "O1"),
            tx("2025-10-07", periode = "P10", week = "W41", pcode = "B", amount = 500.0, carton = 2.0, outletNo = "O1"),
            // November (P11): shift towards expensive product + price increase on A
            tx("2025-11-03", periode = "P11", week = "W45", pcode = "A", amount = 66.0, carton = 6.0, outletNo = "O1"),
            tx("2025-11-04", periode = "P11", week = "W45", pcode = "B", amount = 1500.0, carton = 6.0, outletNo = "O1"),
            tx("2025-11-05", periode = "P11", week = "W45", pcode = "C", amount = 50.0, carton = 0.0, outletNo = "O1")
        )
        val filter = FilterState(activeMonths = setOf("P11"))
        val filtered = rows.filter { it.periode == "P11" }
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
        // P12 starts at minWeek = W48; provide only 3 of the 5 weeks (W47, W46, W45) plus an older W40 outside 5W window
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

        // Pure week numbers (no ISO year prefix): 5W target = 47..43; available = {47, 46, 45}; W40 NOT in 5W!
        assertEquals(setOf(47L, 46L, 45L), anchor.w5Keys)
        assertEquals(3, anchor.w5Keys.size)
        assertEquals(5, anchor.activePeriodExpectedWeeks)

        // Divisor is 3 (available weeks in data within 5W window): (300 + 600 + 900) / 3 = 600.0
        val overall = AggregateBenchmarkEngine.computeOverallBenchmark(rows, filtered, filter)
        assertEquals(600.0, overall.avg5wOmset!!, 1e-6)
        assertEquals(3, overall.availableW5Count)
        assertEquals("W45–W47", overall.w5RangeLabel)
    }

    @Test
    fun benchmark_p1StartsW1_hasNoPriorWeeksAndNoIsoCrossYearWrap() {
        val rows = listOf(
            tx("2025-01-05", periode = "P01", week = "W1", amount = 200.0),
            tx("2025-01-12", periode = "P01", week = "W2", amount = 200.0),
            tx("2025-01-19", periode = "P01", week = "W3", amount = 200.0),
            tx("2025-01-26", periode = "P01", week = "W4", amount = 200.0),
            tx("2025-12-24", periode = "P12", week = "W52", amount = 999.0)
        )
        val filter = FilterState(activeMonths = setOf("P01"))
        val filtered = rows.filter { it.periode == "P01" }
        val anchor = AggregateBenchmarkEngine.resolveAnchor(rows, filtered, filter)!!

        // Pure 1..53 week math: minWeek = W1 -> NO weeks < 1, must NOT wrap into W52!
        assertTrue(anchor.w5Keys.isEmpty())
        assertTrue(anchor.w13Keys.isEmpty())
        assertNull(anchor.lmPeriodeKey)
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

    // ── Morning Briefing & Priority Visit Route Engine ───────────────────────

    @Test
    fun morningBriefing_priorityScoreRanksZeroOrderGapAndMissionsHighest() {
        val urgentScore = MorningBriefingEngine.computePriorityScore(
            isOa = false,
            gapRp = 3_000_000.0,
            headlineTargetRp = 3_000_000.0,
            w5Rp = 1_500_000.0,
            w13Rp = 1_200_000.0,
            nplPending = 1,
            focusPending = 1,
            dynamicKpiPending = 1,
            programPending = 1,
            isSupervisorStarred = true,
            daysSinceLastOrder = 21
        )
        val mediumScore = MorningBriefingEngine.computePriorityScore(
            isOa = true,
            gapRp = 1_200_000.0,
            headlineTargetRp = 2_000_000.0,
            w5Rp = 1_000_000.0,
            w13Rp = 1_000_000.0,
            nplPending = 1,
            focusPending = 0,
            dynamicKpiPending = 0,
            programPending = 0,
            isSupervisorStarred = false,
            daysSinceLastOrder = 5
        )
        val alreadySafeScore = MorningBriefingEngine.computePriorityScore(
            isOa = true,
            gapRp = 0.0,
            headlineTargetRp = 2_000_000.0,
            w5Rp = 1_000_000.0,
            w13Rp = 1_000_000.0,
            nplPending = 0,
            focusPending = 0,
            dynamicKpiPending = 0,
            programPending = 0,
            isSupervisorStarred = false,
            daysSinceLastOrder = 2
        )

        assertEquals(100, urgentScore)
        assertTrue("Urgent outlet must outscore medium outlet", urgentScore > mediumScore)
        assertTrue("Medium outlet must outscore safe outlet", mediumScore > alreadySafeScore)
        assertEquals(0, alreadySafeScore)
    }

    @Test
    fun morningBriefing_buildSummaryOrdersRouteMatchesPosterAndRespectsRayonFilter() {
        val masterOutlets = listOf(
            masterOutlet("O1", "TOKO SUDAH AMAN", salesman = "BUDI").copy(rayon = "R1"),
            masterOutlet("O2", "TOKO PRIORITAS BELUM BELI", salesman = "BUDI").copy(rayon = "R1"),
            masterOutlet("O3", "TOKO RAYON DUA", salesman = "BUDI").copy(rayon = "R2"),
            masterOutlet("O4", "TOKO ANDI", salesman = "ANDI").copy(rayon = "R1")
        )
        val txs = listOf(
            // Historical W44 (P10) sales so O2 has strong historical benchmark & gap in P11
            tx("2025-10-27", periode = "P10", week = "W44", salesman = "BUDI", outletNo = "O2", outlet = "TOKO PRIORITAS BELUM BELI", amount = 3_000_000.0, carton = 10.0, invoice = "F-H1").copy(rayon = "R1"),
            tx("2025-10-27", periode = "P10", week = "W44", salesman = "BUDI", outletNo = "O1", outlet = "TOKO SUDAH AMAN", amount = 1_000_000.0, carton = 3.0, invoice = "F-H2").copy(rayon = "R1"),
            // Active P11 sales: O1 already bought 3 cartons (passes Dynamic KPI), O2 has ZERO ORDER in P11
            tx("2025-11-05", periode = "P11", week = "W45", salesman = "BUDI", outletNo = "O1", outlet = "TOKO SUDAH AMAN", amount = 1_500_000.0, carton = 3.0, invoice = "F-A1").copy(rayon = "R1"),
            tx("2025-11-05", periode = "P11", week = "W45", salesman = "BUDI", outletNo = "O3", outlet = "TOKO RAYON DUA", amount = 200_000.0, carton = 0.5, invoice = "F-A2").copy(rayon = "R2"),
            tx("2025-11-05", periode = "P11", week = "W45", salesman = "ANDI", outletNo = "O4", outlet = "TOKO ANDI", amount = 500_000.0, carton = 1.0, invoice = "F-A3").copy(rayon = "R1")
        )
        val kpiRule = DynamicKpiRule(
            id = "DKPI-BRIEF",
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
        val kpiEval = DynamicKpiRuleEngine.evaluateRule(kpiRule, txs, masterOutlets, SharedCatalog(), HkCalendarConfig())
        val execSummary = TargetRuleEngine.buildExecutiveSummary(
            evaluations = emptyList(),
            allTransactions = txs,
            masterOutlets = masterOutlets,
            catalog = SharedCatalog(),
            hkConfig = HkCalendarConfig(),
            dynamicKpiEvals = listOf(kpiEval)
        )
        val filter = FilterState(activeMonths = setOf("P11"))
        val uiState = DashboardUiState(
            filterState = filter,
            outletFollowUps = mapOf(
                "O2|TOKO PRIORITAS BELUM BELI" to OutletFollowUpEntity(
                    outletKey = "O2|TOKO PRIORITAS BELUM BELI",
                    isPriority = true
                )
            )
        )

        // 1. Default summary: ANDI marked sent -> BUDI (unsent) must appear first
        val summary = MorningBriefingEngine.buildSummary(
            allTransactions = txs,
            allMasterOutlets = masterOutlets,
            uiState = uiState,
            executiveSummary = execSummary,
            sentSalesmenToday = setOf("ANDI")
        )
        assertEquals(2, summary.totalSalesmen)
        assertEquals(1, summary.sentSalesmenCount)
        assertEquals("BUDI", summary.salesmen.first().salesmanName)
        assertFalse(summary.salesmen.first().isSentToday)
        assertEquals("ANDI", summary.salesmen.last().salesmanName)
        assertTrue(summary.salesmen.last().isSentToday)

        val budi = summary.salesmen.first()
        assertEquals(3, budi.priorityRoute.size)
        // O2 (Zero Order + Gap + Dynamic KPI pending + Starred) MUST be Rank #1
        assertEquals("TOKO PRIORITAS BELUM BELI", budi.priorityRoute.first().outletName)
        assertEquals(1, budi.priorityRoute.first().rank)
        assertTrue(budi.priorityRoute.first().isSupervisorStarred)
        assertTrue(budi.priorityRoute.first().dynamicKpiPendingBadges.contains("KTN2"))
        // O1 (Already OA, no gap, passed KPI) MUST rank lower than O2
        assertTrue(budi.priorityRoute.first().priorityScore > budi.priorityRoute.last().priorityScore)

        // Poster PNG payload outlet sequence MUST match Priority Visit Route order 1:1
        assertEquals(
            budi.priorityRoute.map { it.outletName },
            budi.dailyTargetPayload.outlets.map { it.outletName }
        )

        // 2. Per-salesman Rayon filter restricts BUDI's Priority Route strictly to R2
        val summaryR2 = MorningBriefingEngine.buildSummary(
            allTransactions = txs,
            allMasterOutlets = masterOutlets,
            uiState = uiState,
            executiveSummary = execSummary,
            selectedRayonBySalesman = mapOf("BUDI" to "R2")
        )
        val budiR2 = summaryR2.salesmen.first { it.salesmanName == "BUDI" }
        assertEquals("R2", budiR2.selectedRayon)
        assertEquals(1, budiR2.priorityRoute.size)
        assertEquals("TOKO RAYON DUA", budiR2.priorityRoute.first().outletName)

        // 3. WhatsApp text formatters include salesman, numbered route, KPI mission, and supervisor note
        val waText = MorningBriefingEngine.formatSalesmanWhatsAppText(
            card = budi,
            supervisorNote = "Fokus buka toko belum beli pagi ini"
        )
        assertTrue(waText.contains("BUDI"))
        assertTrue(waText.contains("1. *TOKO PRIORITAS BELUM BELI*"))
        assertTrue(waText.contains("KPI Dinamis"))
        assertTrue(waText.contains("Fokus buka toko belum beli pagi ini"))

        val recapText = MorningBriefingEngine.formatTeamBriefingRecapWhatsApp(
            summary = summary,
            supervisorNote = "Gaspol target minggu ini"
        )
        assertTrue(recapText.contains("REKAP BRIEFING PAGI TIM SALES"))
        assertTrue(recapText.contains("BUDI"))
        assertTrue(recapText.contains("Gaspol target minggu ini"))
    }

    // ── Evening Recap & Boss 1-Tap Report Engine ─────────────────────────────

    @Test
    fun eveningRecap_aggregatesSalesPillarsFieldLogsAndFormatsBossWhatsApp() {
        val today = MorningBriefingEngine.todayDateKey()
        val masterOutlets = listOf(
            masterOutlet("O1", "TOKO MAJU", salesman = "BUDI"),
            masterOutlet("O2", "TOKO JAYA", salesman = "ANDI")
        )
        val txs = listOf(
            tx("2025-11-05", periode = "P11", week = "W45", salesman = "BUDI", outletNo = "O1", outlet = "TOKO MAJU", amount = 6_000_000.0, carton = 12.0, invoice = "FB-1"),
            tx("2025-11-05", periode = "P11", week = "W45", salesman = "ANDI", outletNo = "O2", outlet = "TOKO JAYA", amount = 2_000_000.0, carton = 4.0, invoice = "FA-1")
        )
        val kpiRule = DynamicKpiRule(
            id = "DKPI-EVE",
            name = "Target Karton Harian",
            shortBadge = "KTN",
            startDate = "2025-11-01",
            endDate = "2025-11-30",
            primaryMetric = DynamicKpiMetric.CARTON,
            weightPct = 100.0
        )
        val kpiEval = DynamicKpiRuleEngine.evaluateRule(kpiRule, txs, masterOutlets, SharedCatalog(), HkCalendarConfig())
        val execSummary = TargetRuleEngine.buildExecutiveSummary(
            evaluations = emptyList(),
            allTransactions = txs,
            masterOutlets = masterOutlets,
            catalog = SharedCatalog(),
            hkConfig = HkCalendarConfig(),
            dynamicKpiEvals = listOf(kpiEval)
        ).copy(
            totalTargetOmset = 10_000_000.0,
            totalActualOmset = 8_000_000.0,
            overallOmsetPct = 80.0
        )

        val testStockItems = listOf(
            StockCardItem(pcode = "P1", productName = "ROMA KELAPA", currentStock = 0.0, suggestedOrder = 5.0, actualOrder = 0.0),
            StockCardItem(pcode = "P2", productName = "BENG BENG", currentStock = 3.0, suggestedOrder = 4.0, actualOrder = 1.0)
        )
        val uiState = DashboardUiState(
            filterState = FilterState(activeMonths = setOf("P11")),
            dailyActivities = listOf(
                DailyActivityEntity(
                    activityDate = today,
                    categoryCode = "TAGIH_TAGIHAN",
                    categoryLabel = "Tagih Tagihan",
                    title = "Tagih Toko Maju",
                    details = "Pelunasan faktur jatuh tempo",
                    resultText = "Lunas transfer",
                    resultStatus = "SELESAI",
                    outletName = "TOKO MAJU",
                    billingCollectedAmount = 1_500_000.0
                )
            ),
            stockCards = listOf(
                StockCardEntity(
                    visitDate = today,
                    outletName = "TOKO MAJU",
                    itemsJson = "MOCK_ITEMS"
                )
            ),
            competitorSurveys = listOf(
                CompetitorSurveyEntity(
                    surveyDate = today,
                    outletName = "TOKO JAYA",
                    competitorBrand = "BRAND X",
                    competitorProduct = "BISKUIT X",
                    promoType = "DISKON_HARGA",
                    promoDetail = "Potongan 5%",
                    threatLevel = "TINGGI"
                )
            )
        )

        val morning = MorningBriefingEngine.buildSummary(
            allTransactions = txs,
            allMasterOutlets = masterOutlets,
            uiState = uiState,
            executiveSummary = execSummary,
            sentSalesmenToday = setOf("BUDI")
        )
        val evening = EveningRecapEngine.buildSummary(
            uiState = uiState,
            executiveSummary = execSummary,
            morningBriefingSummary = morning,
            isSentToday = false,
            stockItemParser = { json -> if (json == "MOCK_ITEMS") testStockItems else emptyList() }
        )

        // 1. Sales & Ranking checks (BUDI 6jt ranks above ANDI 2jt)
        assertEquals(8_000_000.0, evening.mtdOmsetRp, 1e-6)
        assertEquals(10_000_000.0, evening.targetOmsetRp, 1e-6)
        assertEquals(2_000_000.0, evening.gapOmsetRp, 1e-6)
        assertEquals(80.0, evening.achievementPct, 1e-6)
        assertEquals(2, evening.salesmanRanking.size)
        assertEquals("BUDI", evening.salesmanRanking.first().salesmanName)
        assertEquals(1, evening.salesmanRanking.first().rank)
        assertTrue(evening.salesmanRanking.first().briefingSentToday)

        // 2. Commercial pillars & Field highlight checks
        assertEquals(1, evening.commercialPillars.size)
        assertEquals("KTN", evening.commercialPillars.first().badge)
        assertEquals(1, evening.fieldHighlight.totalActivitiesToday)
        assertEquals(1, evening.fieldHighlight.completedActivitiesToday)
        assertEquals(1_500_000.0, evening.fieldHighlight.billingCollectedTodayRp, 1e-6)
        assertEquals(1, evening.fieldHighlight.stockCardsToday)
        assertEquals(1, evening.fieldHighlight.totalOosSkuCount)
        assertEquals(1, evening.fieldHighlight.totalNeedsOrderSkuCount)
        assertEquals(1, evening.fieldHighlight.competitorSurveysToday)
        assertEquals(1, evening.fieldHighlight.highThreatCompetitorCount)
        assertEquals(1, evening.fieldHighlight.activePromoCompetitorCount)

        // 3. Boss WhatsApp text contains all sections when enabled, and omits disabled sections
        val fullWa = EveningRecapEngine.formatBossWhatsAppText(
            summary = evening,
            supervisorNote = "Besok fokus restock Roma Kelapa di Toko Maju"
        )
        assertTrue(fullWa.contains("LAPORAN EVALUASI SORE TIM SALES"))
        assertTrue(fullWa.contains("RANKING PERFORMA SALESMAN"))
        assertTrue(fullWa.contains("NPL, FOKUS, PROGRAM & KPI DINAMIS"))
        assertTrue(fullWa.contains("REKAP LAPANGAN HARI INI"))
        assertTrue(fullWa.contains("ROMA KELAPA @ TOKO MAJU"))
        assertTrue(fullWa.contains("BRAND X BISKUIT X"))
        assertTrue(fullWa.contains("Besok fokus restock Roma Kelapa di Toko Maju"))

        val compactWa = EveningRecapEngine.formatBossWhatsAppText(
            summary = evening,
            supervisorNote = "",
            options = EveningRecapOptions(
                includeSalesmanRanking = false,
                includeCommercialPillars = false,
                includeFieldSummary = false,
                includeSupervisorNote = false
            )
        )
        assertFalse(compactWa.contains("RANKING PERFORMA SALESMAN"))
        assertFalse(compactWa.contains("REKAP LAPANGAN HARI INI"))

        val caption = EveningRecapEngine.buildPosterCaption(evening, "Siap eksekusi besok")
        assertTrue(caption.contains("LAPORAN EVALUASI SORE"))
        assertTrue(caption.contains("1 SKU OOS"))
        assertTrue(caption.contains("Siap eksekusi besok"))
    }

    // ── Smart Outlet Drop & Dormant Detection Engine ─────────────────────────

    @Test
    fun outletDropRisk_detectsDrop30Dormant14dComputesRadarAndFormatsWhatsApp() {
        val criticalRow = OutletMonitoringRow(
            key = "O-DROP|TOKO SUMBER REJEKI",
            outletNo = "O-DROP",
            name = "TOKO SUMBER REJEKI",
            salesman = "BUDI",
            rayon = "R1",
            tipe = "GT",
            avg5wOms = 5_000_000.0,
            avg13wOms = 4_500_000.0,
            avgLmOms = 6_000_000.0,
            tgtOms = 6_000_000.0,
            capaiOms = 2_000_000.0, // Drop 66.7% vs 6jt baseline (>= 30%)
            gapOms = -4_000_000.0,
            avg5wCtn = 15.0,
            avg13wCtn = 14.0,
            avgLmCtn = 18.0,
            tgtCtn = 18.0,
            capaiCtn = 6.0,
            gapCtn = -12.0,
            isNotYet = false,
            lastOrderDate = "2025-10-15",
            daysSinceLastOrder = 21, // Dormant >= 14 days
            mission = OutletMissionSummary(
                focus = OutletMissionPillarStatus(fulfilledCount = 0, totalCount = 1, missingLabels = listOf("Roma Kelapa")),
                npl = OutletMissionPillarStatus(fulfilledCount = 0, totalCount = 1, missingLabels = listOf("NPL Malkist"))
            )
        )
        val healthyRow = OutletMonitoringRow(
            key = "O-SAFE|TOKO LANCAR JAYA",
            outletNo = "O-SAFE",
            name = "TOKO LANCAR JAYA",
            salesman = "BUDI",
            rayon = "R1",
            tipe = "GT",
            avg5wOms = 3_000_000.0,
            avg13wOms = 2_800_000.0,
            avgLmOms = 3_000_000.0,
            tgtOms = 3_000_000.0,
            capaiOms = 3_200_000.0,
            gapOms = 200_000.0,
            avg5wCtn = 10.0,
            avg13wCtn = 9.0,
            avgLmCtn = 10.0,
            tgtCtn = 10.0,
            capaiCtn = 11.0,
            gapCtn = 1.0,
            isNotYet = false,
            lastOrderDate = "2025-11-04",
            daysSinceLastOrder = 2
        )
        val priorityFollowUp = OutletFollowUpEntity(
            outletKey = criticalRow.key,
            isPriority = true,
            status = OutletFollowUpStatus.PRIORITAS.code,
            note = "Cek stok display dan tawarkan promo akhir pekan"
        )
        val doneFollowUp = priorityFollowUp.copy(status = OutletFollowUpStatus.SELESAI.code)

        // 1. Critical store triggers both Drop >=30% and Dormant >=14d with KRITIS severity
        val criticalRisk = OutletDropRiskEngine.assess(criticalRow, priorityFollowUp)
        val doneRisk = OutletDropRiskEngine.assess(criticalRow, doneFollowUp)
        val healthyRisk = OutletDropRiskEngine.assess(healthyRow, null)

        assertTrue(criticalRisk.isDrop30)
        assertTrue(criticalRisk.isDormant14d)
        assertTrue(criticalRisk.isUrgent)
        assertEquals(OutletRiskSeverity.KRITIS, criticalRisk.severity)
        assertTrue(criticalRisk.dropPct >= 66.0)
        assertTrue("Critical risk must outscore healthy store", criticalRisk.urgencyScore > healthyRisk.urgencyScore)
        assertTrue("Completed follow-up should lower urgency score", doneRisk.urgencyScore < criticalRisk.urgencyScore)
        assertFalse(healthyRisk.isDrop30)
        assertFalse(healthyRisk.isDormant14d)
        assertEquals(OutletRiskSeverity.AMAN, healthyRisk.severity)

        // 2. Radar counts aggregate drop30, dormant14d, priority, and urgent gap
        val radar = OutletDropRiskEngine.computeRadarCounts(
            rows = listOf(criticalRow, healthyRow),
            followUps = mapOf(criticalRow.key to priorityFollowUp)
        )
        assertEquals(1, radar.drop30Count)
        assertEquals(1, radar.dormant14dCount)
        assertEquals(1, radar.urgentTotalCount)
        assertEquals(1, radar.priorityCount)
        assertEquals(4_000_000.0, radar.totalDropRiskGapRp, 1e-6)

        // 3. 1-tap Salesman WhatsApp instruction includes salesman, store, drop reason, missions, and supervisor note
        val wa = OutletDropRiskEngine.formatSalesmanOutletFollowUpWhatsApp(
            row = criticalRow,
            followUp = priorityFollowUp,
            periodLabel = "P11"
        )
        assertTrue(wa.contains("INSTRUKSI TINDAK LANJUT OUTLET"))
        assertTrue(wa.contains("*BUDI*"))
        assertTrue(wa.contains("*TOKO SUMBER REJEKI*"))
        assertTrue(wa.contains("Kritis"))
        assertTrue(wa.contains("Produk Fokus"))
        assertTrue(wa.contains("NPL"))
        assertTrue(wa.contains("Cek stok display dan tawarkan promo akhir pekan"))
    }

    // ── Android Share Receiver Classifier & SQL Sandbox Validator ────────────

    @Test
    fun shareReceiver_classifiesAllSupportedFormatsAndValidatesSqlSafety() {
        val zipMagic = byteArrayOf(0x50, 0x4B, 0x03, 0x04)
        val oleXlsMagic = byteArrayOf(0xD0.toByte(), 0xCF.toByte(), 0x11, 0xE0.toByte())
        val sqliteMagic = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)
        val jpegMagic = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())

        // 1. Excel .xlsx classified accurately by header columns (LBP vs DMP vs Product Master)
        val xlsxLbp = ShareReceiverEngine.classifyFileSignature(
            displayName = "LBP_Nov.xlsx",
            mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            headBytes = zipMagic,
            tabularHeaders = listOf("Tanggal Faktur", "Faktur", "Nama Outlet", "QtyPcs", "Total")
        )
        assertEquals(ShareDetectedKind.LBP_SALES, xlsxLbp.detectedKind)
        assertEquals(ShareImportTarget.AUTO_LBP_DMP, xlsxLbp.defaultTarget)
        assertTrue(xlsxLbp.isSupported)

        val xlsxDmp = ShareReceiverEngine.classifyFileSignature(
            displayName = "Master_Outlet.xlsx",
            mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            headBytes = zipMagic,
            tabularHeaders = listOf("No Outlet", "Nama Outlet", "Alamat", "Rayon", "Kredit Limit")
        )
        assertEquals(ShareDetectedKind.DMP_OUTLET, xlsxDmp.detectedKind)
        assertEquals(ShareImportTarget.AUTO_LBP_DMP, xlsxDmp.defaultTarget)

        val xlsxProd = ShareReceiverEngine.classifyFileSignature(
            displayName = "Master_SKU.xlsx",
            mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            headBytes = zipMagic,
            tabularHeaders = listOf("Pcode", "Nama Produk", "Subbrand", "Kemasan", "Harga CBP")
        )
        assertEquals(ShareDetectedKind.PRODUCT_MASTER, xlsxProd.detectedKind)
        assertEquals(ShareImportTarget.PRODUCT_MASTER, xlsxProd.defaultTarget)

        // 2. Legacy .xls is explicitly flagged as unsupported with helpful message
        val legacyXls = ShareReceiverEngine.classifyFileSignature(
            displayName = "Laporan_Lama.xls",
            mimeType = "application/vnd.ms-excel",
            headBytes = oleXlsMagic
        )
        assertFalse(legacyXls.isSupported)
        assertEquals(ShareDetectedKind.UNSUPPORTED, legacyXls.detectedKind)

        // 3. CSV / TXT sniffing
        val txtLbp = ShareReceiverEngine.classifyFileSignature(
            displayName = "export_lbp.txt",
            mimeType = "text/plain",
            headBytes = "Tanggal|Faktur|Outlet|Qty|Total".toByteArray(),
            sampleText = "Tanggal|Faktur|Outlet|Qty|Total\n2025-11-01|F001|TOKO A|10|500000"
        )
        assertEquals(ShareDetectedKind.LBP_SALES, txtLbp.detectedKind)
        assertTrue(txtLbp.isSupported)

        // 4. SQLite binary backup
        val sqliteRes = ShareReceiverEngine.classifyFileSignature(
            displayName = "backup_m245.m245db",
            mimeType = "application/octet-stream",
            headBytes = sqliteMagic
        )
        assertEquals(ShareDetectedKind.DATABASE_SQLITE, sqliteRes.detectedKind)
        assertEquals(ShareImportTarget.DATABASE_BACKUP, sqliteRes.defaultTarget)

        // 5. JSON distinguishes M245 DB backup vs Studio KPI Dinamis template vs unrelated JSON
        val jsonDb = ShareReceiverEngine.classifyFileSignature(
            displayName = "snapshot.json",
            mimeType = "application/json",
            headBytes = "{".toByteArray(),
            sampleText = """{"transactions":[{"invoice":"F1"}],"outletMaster":[]}"""
        )
        assertEquals(ShareDetectedKind.DATABASE_JSON, jsonDb.detectedKind)
        assertEquals(ShareImportTarget.DATABASE_BACKUP, jsonDb.defaultTarget)

        val jsonKpi = ShareReceiverEngine.classifyFileSignature(
            displayName = "kpi_template.json",
            mimeType = "application/json",
            headBytes = "{".toByteArray(),
            sampleText = """{"schema":"m245_dynamic_kpi_template_v1","rules":[{"name":"Target Ktn","primaryMetric":"CARTON"}]}"""
        )
        assertEquals(ShareDetectedKind.DYNAMIC_KPI_TEMPLATE, jsonKpi.detectedKind)
        assertEquals(ShareImportTarget.DYNAMIC_KPI_TEMPLATE, jsonKpi.defaultTarget)

        // 6. SQL dump classification & safety validator
        val sqlDump = """
            -- Backup M245 SQL
            CREATE TABLE transactions (id INTEGER PRIMARY KEY, outlet TEXT);
            INSERT INTO transactions VALUES (1, 'TOKO A;B');
            ATTACH DATABASE '/data/evil.db' AS evil;
            PRAGMA writable_schema = ON;
        """.trimIndent()
        val sqlRes = ShareReceiverEngine.classifyFileSignature(
            displayName = "backup_dump.sql",
            mimeType = "application/sql",
            headBytes = sqlDump.toByteArray(),
            sampleText = sqlDump
        )
        assertEquals(ShareDetectedKind.DATABASE_SQL_DUMP, sqlRes.detectedKind)
        assertEquals(ShareImportTarget.DATABASE_BACKUP, sqlRes.defaultTarget)

        val statements = ShareReceiverEngine.splitSqlStatements(sqlDump)
        assertEquals(4, statements.size)
        assertTrue(statements[1].contains("'TOKO A;B'"))
        assertTrue(ShareReceiverEngine.isAllowedRestoreSqlStatement(statements[0]))
        assertTrue(ShareReceiverEngine.isAllowedRestoreSqlStatement(statements[1]))
        assertFalse(ShareReceiverEngine.isAllowedRestoreSqlStatement(statements[2]))
        assertFalse(ShareReceiverEngine.isAllowedRestoreSqlStatement(statements[3]))

        // 7. Image photo classification & XLSX pipe conversion
        val photoRes = ShareReceiverEngine.classifyFileSignature(
            displayName = "IMG_WA_001.jpg",
            mimeType = "image/jpeg",
            headBytes = jpegMagic
        )
        assertEquals(ShareDetectedKind.FIELD_PHOTO, photoRes.detectedKind)
        assertEquals(ShareImportTarget.FIELD_MEDIA, photoRes.defaultTarget)

        val pipeText = ShareReceiverEngine.rowsToPipeDelimitedText(
            listOf(
                listOf("Faktur", "Nama Outlet"),
                listOf("F-01", "TOKO A|B\nBARU")
            )
        )
        assertEquals("Faktur|Nama Outlet\nF-01|TOKO A/B BARU\n", pipeText)
    }

    // ── Multi-Select Outlet Summary Page Aggregation ─────────────────────────

    @Test
    fun selectedOutletsSummary_aggregatesMetricsMissionsAndRisksAccurately() {
        val oaDropRow = OutletMonitoringRow(
            key = "O-01|TOKO MAJU",
            outletNo = "O-01",
            name = "TOKO MAJU",
            salesman = "BUDI",
            rayon = "R1",
            tipe = "GT",
            avg5wOms = 4_000_000.0,
            avg13wOms = 3_500_000.0,
            avgLmOms = 5_000_000.0,
            tgtOms = 5_000_000.0,
            capaiOms = 2_000_000.0,
            gapOms = -3_000_000.0,
            avg5wCtn = 12.0,
            avg13wCtn = 10.0,
            avgLmCtn = 15.0,
            tgtCtn = 15.0,
            capaiCtn = 6.0,
            gapCtn = -9.0,
            isNotYet = false,
            lastOrderDate = "2025-10-12",
            daysSinceLastOrder = 20,
            mission = OutletMissionSummary(
                focus = OutletMissionPillarStatus(fulfilledCount = 0, totalCount = 1, missingLabels = listOf("Roma Kelapa"))
            )
        )
        val nonOaRow = OutletMonitoringRow(
            key = "O-02|TOKO HARAPAN",
            outletNo = "O-02",
            name = "TOKO HARAPAN",
            salesman = "ANDI",
            rayon = "R2",
            tipe = "MT",
            avg5wOms = 2_000_000.0,
            avg13wOms = 1_500_000.0,
            avgLmOms = 2_000_000.0,
            tgtOms = 2_000_000.0,
            capaiOms = 0.0,
            gapOms = -2_000_000.0,
            avg5wCtn = 6.0,
            avg13wCtn = 5.0,
            avgLmCtn = 6.0,
            tgtCtn = 6.0,
            capaiCtn = 0.0,
            gapCtn = -6.0,
            isNotYet = true,
            lastOrderDate = "",
            daysSinceLastOrder = 30
        )

        val summary = OutletDropRiskEngine.summarizeSelectedOutlets(
            rows = listOf(oaDropRow, nonOaRow),
            followUps = mapOf(
                oaDropRow.key to OutletFollowUpEntity(outletKey = oaDropRow.key, isPriority = true)
            )
        )

        assertEquals(2, summary.count)
        assertEquals(1, summary.oaCount)
        assertEquals(1, summary.nonOaCount)
        assertEquals(2_000_000.0, summary.totalCapaiOms, 1e-6)
        assertEquals(7_000_000.0, summary.totalTgtOms, 1e-6)
        assertEquals(-5_000_000.0, summary.totalGapOms, 1e-6)
        assertEquals(6_000_000.0, summary.totalAvg5wOms, 1e-6)
        assertEquals(5_000_000.0, summary.totalAvg13wOms, 1e-6)
        assertEquals(7_000_000.0, summary.totalAvgLmOms, 1e-6)
        assertEquals(2, summary.drop30Count)
        assertEquals(2, summary.dormant14dCount)
        assertEquals(1, summary.pendingMissionCount)
        assertEquals(listOf("BUDI", "ANDI"), summary.salesmen)
    }

    // ── Salesman Coaching & Multi-Select Comparison Engine ───────────────────

    @Test
    fun salesmanCoachingEngine_summarizesSelectedFormatsWaAndBuildsCsv() {
        val topSalesman = SalesmanPerformanceRow(
            salesman = "BUDI",
            salesTeam = "TIM A",
            omset = 90_000_000.0,
            sharePct = 60.0,
            qtyCarton = 240.0,
            oa = 45,
            efektifCall = 12.5,
            invoices = 60,
            lineCount = 240,
            grossOmset = 92_000_000.0,
            returnAmount = 2_000_000.0,
            returnPct = 2.17,
            returnStatus = ProductReturnStatus.NORMAL,
            dmpCount = 50,
            notYetCount = 5,
            hhtCoveragePct = 90.0,
            ipt = 4.0,
            vir = 1.33,
            targetOmset = 100_000_000.0,
            hasTarget = true,
            achPct = 90.0,
            gapOmset = -10_000_000.0,
            gapPerRemainingHk = 2_000_000.0,
            paceStatus = SalesmanPaceStatus.ON_TRACK
        )
        val criticalSalesman = SalesmanPerformanceRow(
            salesman = "ANDI",
            salesTeam = "TIM B",
            omset = 30_000_000.0,
            sharePct = 20.0,
            qtyCarton = 80.0,
            oa = 18,
            efektifCall = 7.0,
            invoices = 25,
            lineCount = 60,
            grossOmset = 33_000_000.0,
            returnAmount = 3_000_000.0,
            returnPct = 9.09,
            returnStatus = ProductReturnStatus.KRITIS,
            dmpCount = 40,
            notYetCount = 22,
            hhtCoveragePct = 45.0,
            ipt = 2.4,
            vir = 1.38,
            targetOmset = 60_000_000.0,
            hasTarget = true,
            achPct = 50.0,
            gapOmset = -30_000_000.0,
            gapPerRemainingHk = 6_000_000.0,
            paceStatus = SalesmanPaceStatus.KRITIS
        )
        val urgentOutlet = OutletMonitoringRow(
            key = "O-99|TOKO BERKAH",
            outletNo = "O-99",
            name = "TOKO BERKAH",
            salesman = "ANDI",
            rayon = "R2",
            tipe = "GT",
            avg5wOms = 3_000_000.0,
            avg13wOms = 2_500_000.0,
            avgLmOms = 3_000_000.0,
            tgtOms = 3_000_000.0,
            capaiOms = 0.0,
            gapOms = -3_000_000.0,
            avg5wCtn = 9.0,
            avg13wCtn = 8.0,
            avgLmCtn = 9.0,
            tgtCtn = 9.0,
            capaiCtn = 0.0,
            gapCtn = -9.0,
            isNotYet = true
        )

        val summary = SalesmanCoachingEngine.summarizeSelectedSalesmen(
            rows = listOf(criticalSalesman, topSalesman),
            isSinglePeriodScope = true
        )
        assertEquals(2, summary.count)
        assertEquals(120_000_000.0, summary.totalOmset, 1e-6)
        assertEquals(160_000_000.0, summary.totalTargetOmset, 1e-6)
        assertEquals(75.0, summary.overallAchPct, 1e-6)
        assertEquals(-40_000_000.0, summary.totalGapOmset, 1e-6)
        assertEquals(8_000_000.0, summary.totalGapPerHk, 1e-6)
        assertEquals(63, summary.totalOa)
        assertEquals(90, summary.totalDmp)
        assertEquals(27, summary.totalNotYet)
        assertEquals(1, summary.onTrackCount)
        assertEquals(1, summary.criticalCount)
        assertEquals("BUDI", summary.topPerformer?.salesman)
        assertEquals("ANDI", summary.needsAttention?.salesman)
        assertEquals(listOf("BUDI", "ANDI"), summary.rankedRows.map { it.salesman })

        val singleWa = SalesmanCoachingEngine.formatSingleSalesmanCoachingWhatsApp(
            row = criticalSalesman,
            isSinglePeriodScope = true,
            periodLabel = "P11",
            urgentOutlets = listOf(urgentOutlet)
        )
        assertTrue(singleWa.contains("COACHING & ARAHAN SALESMAN"))
        assertTrue(singleWa.contains("*ANDI*"))
        assertTrue(singleWa.contains("TOKO BERKAH"))
        assertTrue(singleWa.contains("22 toko"))

        val multiWa = SalesmanCoachingEngine.formatSelectedSalesmenRankingWhatsApp(
            rows = listOf(criticalSalesman, topSalesman),
            isSinglePeriodScope = true,
            periodLabel = "P11"
        )
        assertTrue(multiWa.contains("REKAP & COACHING 2 SALESMAN TERPILIH"))
        assertTrue(multiWa.contains("1. *BUDI*"))
        assertTrue(multiWa.contains("2. *ANDI*"))

        val (headers, csvRows) = SalesmanCoachingEngine.buildSelectedSalesmenCsv(listOf(topSalesman, criticalSalesman))
        assertEquals(22, headers.size)
        assertEquals(2, csvRows.size)
        assertEquals("BUDI", csvRows.first().first())
    }

    // ── Product Push & Multi-Select Summary Engine ───────────────────────────

    @Test
    fun productPushEngine_summarizesSelectedFormatsWaAndBuildsCsv() {
        val paretoSku = ProductContributionRow(
            pcode = "SKU-01",
            product = "ROMA KELAPA 300G",
            subbrand = "ROMA",
            divisi = "BISKUIT",
            kemasan = "12x300g",
            qtyCarton = 150.0,
            omset = 45_000_000.0,
            sharePct = 30.0,
            lineCount = 90,
            avg5wOmset = 50_000_000.0,
            avg13wOmset = 48_000_000.0,
            avgLmOmset = 52_000_000.0,
            delta5wPct = -10.0,
            grossOmset = 46_000_000.0,
            returnAmount = 1_000_000.0,
            returnPct = 2.17,
            returnStatus = ProductReturnStatus.NORMAL,
            oaCount = 40,
            dmpBaseCount = 100,
            activeOaBaseCount = 80,
            penetrationPct = 40.0,
            usesDmpBasis = true,
            dropSizeCarton = 3.75,
            paretoClass = ParetoClass.A,
            trendStatus = ProductTrendStatus.TURUN,
            programTags = setOf(ProductProgramTag.FOKUS)
        )
        val highRetSku = ProductContributionRow(
            pcode = "SKU-02",
            product = "KOPIKO 78C 240ML",
            subbrand = "KOPIKO",
            divisi = "BEVERAGE",
            kemasan = "24x240ml",
            qtyCarton = 60.0,
            omset = 15_000_000.0,
            sharePct = 10.0,
            lineCount = 35,
            avg5wOmset = 14_000_000.0,
            avg13wOmset = 13_000_000.0,
            avgLmOmset = 14_500_000.0,
            delta5wPct = 7.1,
            grossOmset = 16_500_000.0,
            returnAmount = 1_500_000.0,
            returnPct = 9.09,
            returnStatus = ProductReturnStatus.KRITIS,
            oaCount = 20,
            dmpBaseCount = 100,
            activeOaBaseCount = 80,
            penetrationPct = 20.0,
            usesDmpBasis = true,
            dropSizeCarton = 3.0,
            paretoClass = ParetoClass.B,
            trendStatus = ProductTrendStatus.NAIK
        )
        val unbought = SkuOutletUnboughtRow(
            outletKey = "O-55|TOKO MAJU",
            outletNo = "O-55",
            outletName = "TOKO MAJU",
            salesman = "BUDI",
            rayon = "R1",
            tipe = "GT",
            isActiveInPeriod = true
        )

        assertEquals("SKU-01|ROMA KELAPA 300G", ProductPushEngine.skuKeyOf(paretoSku))

        val summary = ProductPushEngine.summarizeSelectedSkus(listOf(highRetSku, paretoSku))
        assertEquals(2, summary.count)
        assertEquals(60_000_000.0, summary.totalOmset, 1e-6)
        assertEquals(210.0, summary.totalCarton, 1e-6)
        assertEquals(40.0, summary.totalSharePct, 1e-6)
        assertEquals(30.0, summary.avgPenetrationPct, 1e-6)
        assertEquals(1, summary.paretoACount)
        assertEquals(1, summary.fallingCount)
        assertEquals(1, summary.highReturnCount)
        assertEquals(1, summary.programCount)
        assertEquals(listOf("SKU-01", "SKU-02"), summary.rankedRows.map { it.pcode })

        val singleWa = ProductPushEngine.formatSingleSkuPushWhatsApp(
            row = paretoSku,
            periodLabel = "P11",
            unboughtOutlets = listOf(unbought)
        )
        assertTrue(singleWa.contains("DORONGAN JUALAN SKU"))
        assertTrue(singleWa.contains("*ROMA KELAPA 300G*"))
        assertTrue(singleWa.contains("TOKO MAJU"))

        val packageWa = ProductPushEngine.formatSelectedSkusPushWhatsApp(
            rows = listOf(highRetSku, paretoSku),
            periodLabel = "P11"
        )
        assertTrue(packageWa.contains("PAKET DORONGAN 2 SKU PRIORITAS"))
        assertTrue(packageWa.contains("1. *ROMA KELAPA 300G*"))
        assertTrue(packageWa.contains("2. *KOPIKO 78C 240ML*"))

        val (headers, csvRows) = ProductPushEngine.buildSelectedSkusCsv(listOf(paretoSku, highRetSku))
        assertEquals(20, headers.size)
        assertEquals(2, csvRows.size)
        assertEquals("SKU-01", csvRows.first().first())
    }

    // ── Home 5-Second Command Center Engine ──────────────────────────────────

    @Test
    fun homeCommandCenterEngine_buildsFiveSecondSnapshotAndFormatsWa() {
        val dropOutlet = OutletMonitoringRow(
            key = "O-10|TOKO JAYA",
            outletNo = "O-10",
            name = "TOKO JAYA",
            salesman = "BUDI",
            rayon = "R1",
            tipe = "GT",
            avg5wOms = 5_000_000.0,
            avg13wOms = 4_500_000.0,
            avgLmOms = 5_000_000.0,
            tgtOms = 5_000_000.0,
            capaiOms = 1_000_000.0,
            gapOms = -4_000_000.0,
            avg5wCtn = 15.0,
            avg13wCtn = 14.0,
            avgLmCtn = 15.0,
            tgtCtn = 15.0,
            capaiCtn = 3.0,
            gapCtn = -12.0,
            isNotYet = false
        )
        val notYetOutlet = dropOutlet.copy(
            key = "O-11|TOKO BARU",
            outletNo = "O-11",
            name = "TOKO BARU",
            capaiOms = 0.0,
            gapOms = -5_000_000.0,
            isNotYet = true
        )
        val computed = DashboardComputedData(
            kpi = KpiSummary(omset = 180_000_000.0, qtyCarton = 520.0, oa = 42),
            outletRowsSemua = listOf(dropOutlet, notYetOutlet),
            outletRowsBelum = listOf(notYetOutlet),
            salesmanPortfolioKpi = SalesmanPortfolioKpi(
                criticalPaceCount = 2,
                totalDmpCount = 60,
                totalOaCount = 42,
                teamCoverageDmpPct = 70.0,
                elapsedHk = 12
            ),
            productPortfolioKpi = ProductPortfolioKpi(
                fallingSkuCount = 5,
                highReturnSkuCount = 3,
                returnPct = 5.4
            )
        )
        val execSummary = com.example.domain.settings.ExecutiveDashboardSummary(
            totalActualOmset = 180_000_000.0,
            totalTargetOmset = 240_000_000.0
        )
        val insightSummary = InsightSummary(totalCount = 7, criticalCount = 2, warningCount = 3)

        val snap = HomeCommandCenterEngine.buildSnapshot(
            computed = computed,
            executiveSummary = execSummary,
            insightSummary = insightSummary,
            workingDaysHk = 25
        )
        assertTrue(snap.hasTarget)
        assertEquals(75.0, snap.achPct, 1e-6)
        assertEquals(-60_000_000.0, snap.gapOmset, 1e-6)
        assertEquals(2, snap.dropOutletCount)
        assertEquals(1, snap.notYetOutletCount)
        assertEquals(2, snap.criticalSalesmanCount)
        assertEquals(5, snap.fallingSkuCount)
        assertEquals(3, snap.highReturnSkuCount)
        assertEquals(5, snap.insightAlertCount)
        assertTrue(snap.isHeadlineUrgent)
        assertTrue(snap.headlineAlertText.contains("2 salesman kritis"))

        val wa = HomeCommandCenterEngine.formatHomeExecutiveWhatsApp(
            snapshot = snap,
            benchmark = AggregateBenchmarkSummary(
                avg5wOmset = 200_000_000.0,
                delta5wPct = -10.0,
                totalLmOmset = 190_000_000.0,
                deltaLmPct = -5.3
            ),
            periodLabel = "P11"
        )
        assertTrue(wa.contains("RINGKASAN EKSEKUTIF HARIAN"))
        assertTrue(wa.contains("RADAR MASALAH KRITIS HARI INI"))
        assertTrue(wa.contains("Salesman Kritis: *2*"))
        assertTrue(wa.contains("SKU Turun: *5*"))
    }

    @Test
    fun insightShareFormatter_summarizesSelectedFormatsWaAndBuildsCsv() {
        val oppItem = BusinessInsightItem(
            key = "ins_opp_1",
            category = InsightCategory.PRODUK,
            severity = InsightSeverity.PELUANG,
            title = "SKU Roma Kelapa tumbuh pesat",
            description = "Naik +42% dibanding rata-rata 5W",
            metricBadge = "+42%",
            recommendation = "Perluas distribusi ke outlet tier B",
            target = InsightTarget.ProductDetail("ROMA KELAPA"),
            impactScore = 50.0,
            status = InsightActionStatus.DONE,
            note = "Sudah masuk fokus minggu ini"
        )
        val critItem = BusinessInsightItem(
            key = "ins_crit_1",
            category = InsightCategory.OUTLET,
            severity = InsightSeverity.KRITIS,
            title = "Toko Maju drop tajam",
            description = "Omset turun -58% dari 5W",
            metricBadge = "-58%",
            recommendation = "Kunjungi segera dan cek stok display",
            target = InsightTarget.OutletProfile("O-10|TOKO MAJU"),
            impactScore = 95.0,
            status = InsightActionStatus.OPEN,
            note = ""
        )
        val warnItem = BusinessInsightItem(
            key = "ins_warn_1",
            category = InsightCategory.SALESMAN,
            severity = InsightSeverity.PERHATIAN,
            title = "Salesman Budi tertinggal pace HK",
            description = "Baru 45% pada HK ke-14",
            metricBadge = "45%",
            recommendation = "Briefing rute prioritas pagi ini",
            target = InsightTarget.SalesmanDetail("BUDI"),
            impactScore = 70.0,
            status = InsightActionStatus.IN_PROGRESS,
            note = "Sedang didampingi supervisor"
        )

        val summary = InsightShareFormatter.summarizeSelected(listOf(oppItem, warnItem, critItem))
        assertEquals(3, summary.count)
        assertEquals(2, summary.activeCount)
        assertEquals(1, summary.criticalCount)
        assertEquals(1, summary.warningCount)
        assertEquals(1, summary.opportunityCount)
        assertEquals(1, summary.inProgressCount)
        assertEquals(1, summary.doneCount)
        // Must order KRITIS -> PERHATIAN -> PELUANG
        assertEquals("ins_crit_1", summary.orderedItems[0].key)
        assertEquals("ins_warn_1", summary.orderedItems[1].key)
        assertEquals("ins_opp_1", summary.orderedItems[2].key)

        val wa = InsightShareFormatter.formatSelectedBriefingWhatsApp(listOf(oppItem, critItem), "P11")
        assertTrue(wa.contains("BRIEFING 2 INSIGHT PRIORITAS TERPILIH"))
        assertTrue(wa.contains("Periode: P11"))
        assertTrue(wa.contains("Toko Maju drop tajam"))
        assertTrue(wa.contains("SKU Roma Kelapa tumbuh pesat"))

        val (headers, rows) = InsightShareFormatter.buildSelectedCsv(listOf(critItem, warnItem))
        assertEquals(9, headers.size)
        assertEquals(2, rows.size)
        assertEquals("ins_crit_1", rows[0][0])
        assertEquals("Kritis", rows[0][2])
        assertEquals("Diproses", rows[1][3])
    }

    @Test
    fun largeDataEngine_dedupKeyAndStreamingCsvSkipsDuplicatesAndSupportsCancel() = runBlocking {
        val csv = """
            Tanggal|Periode|Faktur|TransType|Salesman|No Outlet|Nama Outlet|PCODE|Nama Produk|QTY|AMOUNT|Total
            2025-11-01|P11|INV-001|F|BUDI|O1|TOKO A|P1|KOPI|10|100000|100000
            2025-11-01|P11|INV-001|F|BUDI|O1|TOKO A|P1|KOPI|10|100000|100000
            2025-11-02|P11|INV-002|F|BUDI|O1|TOKO A|P2|TEH|5|50000|50000
            INVALID_DATE|P11|INV-003|F|BUDI|O1|TOKO A|P3|SUSU|1|10000|10000
        """.trimIndent()

        val saved = mutableListOf<TransactionEntity>()
        val dedupSet = HashSet<String>()
        val summary = M245Parser.streamParseCsvFile(
            fileName = "lbp_test.csv",
            openStream = { ByteArrayInputStream(csv.toByteArray(Charsets.UTF_8)) },
            batchSize = 10,
            existingDedupKeys = dedupSet,
            onPrepareFileType = {},
            onLbpBatch = { saved.addAll(it) },
            onDmpBatch = {}
        )

        assertEquals("LBP", summary.fileType)
        assertEquals(2, summary.rowCount)
        assertEquals(1, summary.duplicateCount)
        assertEquals(1, summary.totalErrorCount)
        assertEquals(2, saved.size)

        // Verify cancellation immediately aborts streaming with CancellationException
        var cancelledCaught = false
        try {
            M245Parser.streamParseCsvFile(
                fileName = "lbp_cancel.csv",
                openStream = { ByteArrayInputStream(csv.toByteArray(Charsets.UTF_8)) },
                batchSize = 1,
                isCancelled = { true },
                onPrepareFileType = {},
                onLbpBatch = {},
                onDmpBatch = {}
            )
        } catch (_: CancellationException) {
            cancelledCaught = true
        }
        assertTrue("Streaming CSV must abort cleanly when cancelled", cancelledCaught)
    }

    @Test
    fun largeDataEngine_zipBackupCompressAndExtractRoundTrip() {
        val tempDir = File(System.getProperty("java.io.tmpdir"), "m245_zip_test_${System.currentTimeMillis()}").apply { mkdirs() }
        try {
            val sourceDb = File(tempDir, "sample_backup.db")
            val payload = ("SQLite format 3\u0000" + "M245_TEST_DATA_".repeat(500)).toByteArray(Charsets.UTF_8)
            sourceDb.writeBytes(payload)

            val zipFile = File(tempDir, "sample_backup.m245.zip")
            M245LargeDataEngine.compressFileToZip(sourceDb, zipFile, "sample_backup.db")

            assertTrue(zipFile.exists())
            assertTrue("ZIP backup must be much smaller than repetitive raw payload", zipFile.length() < sourceDb.length() / 2)
            assertTrue(M245LargeDataEngine.isZipHeader(zipFile.readBytes().copyOf(4)))

            val (extracted, innerName) = M245LargeDataEngine.extractBackupFromZip(zipFile, tempDir)
            assertTrue(extracted.exists())
            assertEquals("sample_backup.db", innerName)
            assertEquals(payload.size, extracted.readBytes().size)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun largeDataEngine_parseErrorsCsvEscapingAndBom() {
        val errors = listOf(
            ParseError("lbp_jan.csv", 12, "Tanggal tidak valid", "foo,\"bar\",baz"),
            ParseError("lbp_jan.csv", 45, "Nilai amount/total tidak valid", "2025-11-01|ABC")
        )
        val (headers, rows) = M245LargeDataEngine.buildParseErrorsCsv(errors)
        assertEquals(4, headers.size)
        assertEquals(2, rows.size)
        assertEquals("lbp_jan.csv", rows[0][0])
        assertEquals("12", rows[0][1])
        assertEquals("Tanggal tidak valid", rows[0][2])
        assertEquals("foo,\"bar\",baz", rows[0][3])
        assertEquals("45", rows[1][1])
    }
}




