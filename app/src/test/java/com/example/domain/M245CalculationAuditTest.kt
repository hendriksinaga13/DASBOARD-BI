package com.example.domain

import com.example.data.local.TransactionEntity
import com.example.data.parser.M245Parser
import com.example.data.parser.M245ValueParser
import org.junit.Assert.assertEquals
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
}
