package com.example

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.example.data.local.OutletFollowUpEntity
import com.example.data.local.TransactionEntity
import com.example.domain.AppThemeMode
import com.example.domain.M245Formatters
import com.example.domain.OutletFollowUpShareFormatter
import com.example.domain.OutletMissionEngine
import com.example.domain.OutletMissionMissingItem
import com.example.domain.OutletMissionPillarStatus
import com.example.domain.OutletMissionPosterRenderer
import com.example.domain.OutletMissionSummary
import com.example.domain.OutletMonitoringRow
import com.example.domain.SalesmanCommercialRuleSet
import com.example.domain.settings.FocusProductRule
import com.example.domain.settings.MustHaveRule
import com.example.domain.settings.MustHaveSlot
import com.example.domain.settings.MustHaveUnit
import com.example.domain.settings.NplRule
import com.example.domain.settings.ProgramBasisUnit
import com.example.domain.settings.ProgramRewardType
import com.example.domain.settings.PromoProgramRule
import com.example.domain.settings.PromoStrataTier
import com.example.ui.components.OutletMissionDetailCard
import com.example.ui.components.OutletMissionListHeaderBar
import com.example.ui.components.OutletSummaryCard
import com.example.ui.theme.M245Theme
import java.io.File
import java.io.FileOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OutletMissionExportRobolectricTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun formattersMatchCompactMissionCardSpec() {
        assertEquals("13jt", M245Formatters.compactFieldAmount(13_000_000.0, uppercaseSuffix = false))
        assertEquals("1.5JT", M245Formatters.compactFieldAmount(1_500_000.0, uppercaseSuffix = true))
        assertEquals("-500K", M245Formatters.compactFieldAmount(-500_000.0, uppercaseSuffix = true, showPlus = true))
        assertEquals("+2JT", M245Formatters.compactFieldAmount(2_000_000.0, uppercaseSuffix = true, showPlus = true))
        assertEquals("02/02/2026", M245Formatters.fmtDateSlash("2026-02-02"))
        assertEquals(
            "Order Terakhir: 15 hari lalu (02/02/2026)",
            M245Formatters.formatOrderRecency("2026-02-02", 15)
        )
    }

    @Test
    fun missionEngineUsesRuleNamesNotRawSkusAndSynthesizesCrossPillarInsight() {
        val outletRetail = makeMonitoringRow(
            key = "1001",
            outletNo = "1001",
            name = "Toko Indah",
            salesman = "Budi Santoso",
            tipe = "Retail",
            channel = "GT",
            tgtOms = 15_000_000.0,
            capaiOms = 12_000_000.0,
            avg5wOms = 2_000_000.0,
            avg13wOms = 3_000_000.0,
            avgLmOms = 2_500_000.0,
            lastOrderDate = "2026-02-02",
            daysSinceLastOrder = 15,
            invoiceCount = 4
        )
        val outletGrosir = makeMonitoringRow(
            key = "1002",
            outletNo = "1002",
            name = "Toko Berkah",
            salesman = "Budi Santoso",
            tipe = "Grosir",
            channel = "GT",
            tgtOms = 10_000_000.0,
            capaiOms = 11_500_000.0,
            avg5wOms = 1_800_000.0,
            avg13wOms = 2_100_000.0,
            avgLmOms = 2_000_000.0,
            lastOrderDate = "2026-02-13",
            daysSinceLastOrder = 4,
            invoiceCount = 3
        )

        val rules = SalesmanCommercialRuleSet(
            // 4 Focus rules (each with multiple SKUs inside -> must still count as 4 named rules, NOT expanded into raw SKUs!)
            focusRules = listOf(
                FocusProductRule(
                    id = "FKS-1",
                    name = "Fokus Cino",
                    startDate = "2026-02-01",
                    endDate = "2026-02-28",
                    subbrands = setOf("Cino"),
                    products = setOf("1001 - Cino Mocca 20g", "1002 - Cino Caramel 20g"),
                    isActive = true
                ),
                FocusProductRule(
                    id = "FKS-2",
                    name = "Fokus TCL",
                    startDate = "2026-02-01",
                    endDate = "2026-02-28",
                    subbrands = setOf("TCL"),
                    products = setOf("2001 - TCL Gula Aren", "2002 - TCL Original"),
                    isActive = true
                ),
                FocusProductRule(
                    id = "FKS-3",
                    name = "Fokus Migelas",
                    startDate = "2026-02-01",
                    endDate = "2026-02-28",
                    subbrands = setOf("Migelas"),
                    isActive = true
                ),
                FocusProductRule(
                    id = "FKS-4",
                    name = "Fokus Kopi",
                    startDate = "2026-02-01",
                    endDate = "2026-02-28",
                    subbrands = setOf("Kopi"),
                    isActive = true
                )
            ),
            // 3 NPL rules with minCartonPerOutlet = 2.0
            nplRules = listOf(
                NplRule(
                    id = "NPL-1",
                    name = "NPL Spageti",
                    startDate = "2026-02-01",
                    endDate = "2026-02-28",
                    subbrands = setOf("Spageti"),
                    products = setOf("3001 - Spageti Bolognese", "3002 - Spageti Carbonara"),
                    minCartonPerOutlet = 2.0,
                    isActive = true
                ),
                NplRule(
                    id = "NPL-2",
                    name = "NPL Champion",
                    startDate = "2026-02-01",
                    endDate = "2026-02-28",
                    subbrands = setOf("Champion"),
                    minCartonPerOutlet = 2.0,
                    isActive = true
                ),
                NplRule(
                    id = "NPL-3",
                    name = "NPL Wafer",
                    startDate = "2026-02-01",
                    endDate = "2026-02-28",
                    subbrands = setOf("Wafer"),
                    minCartonPerOutlet = 1.0,
                    isActive = true
                )
            ),
            // 3 Retail Promo Programs
            promoRules = listOf(
                PromoProgramRule(
                    id = "PRG-1",
                    name = "Program Cino Retail",
                    startDate = "2026-02-01",
                    endDate = "2026-02-28",
                    outletTypes = setOf("Retail"),
                    subbrands = setOf("Cino"),
                    basisUnit = ProgramBasisUnit.CARTON,
                    strata = listOf(PromoStrataTier(label = "S1", minValue = 3.0, rewardType = ProgramRewardType.DISCOUNT_PCT, rewardValue = 3.0)),
                    isActive = true
                ),
                PromoProgramRule(
                    id = "PRG-2",
                    name = "Program Migelas",
                    startDate = "2026-02-01",
                    endDate = "2026-02-28",
                    outletTypes = setOf("Retail"),
                    subbrands = setOf("Migelas"),
                    basisUnit = ProgramBasisUnit.CARTON,
                    strata = listOf(PromoStrataTier(label = "S1", minValue = 2.0, rewardType = ProgramRewardType.DISCOUNT_PCT, rewardValue = 2.5)),
                    isActive = true
                ),
                PromoProgramRule(
                    id = "PRG-3",
                    name = "Program Kopi",
                    startDate = "2026-02-01",
                    endDate = "2026-02-28",
                    outletTypes = setOf("Retail"),
                    subbrands = setOf("Kopi"),
                    basisUnit = ProgramBasisUnit.CARTON,
                    strata = listOf(PromoStrataTier(label = "S1", minValue = 2.0, rewardType = ProgramRewardType.DISCOUNT_PCT, rewardValue = 2.5)),
                    isActive = true
                )
            ),
            // Must Have SKU Retail (4 slots for clean assertion)
            mustHaveRules = listOf(
                MustHaveRule(
                    id = "MH-RETAIL",
                    name = "MHS Retail",
                    startDate = "2026-02-01",
                    endDate = "2026-02-28",
                    outletTypes = setOf("Retail"),
                    slots = listOf(
                        MustHaveSlot(label = "Migelas", subbrands = setOf("Migelas"), unit = MustHaveUnit.CARTON, minValue = 1.0),
                        MustHaveSlot(label = "Kopi", subbrands = setOf("Kopi"), unit = MustHaveUnit.CARTON, minValue = 1.0),
                        MustHaveSlot(label = "Champion", subbrands = setOf("Champion"), unit = MustHaveUnit.CARTON, minValue = 1.0),
                        MustHaveSlot(label = "Spageti", subbrands = setOf("Spageti"), unit = MustHaveUnit.CARTON, minValue = 1.0)
                    ),
                    isActive = true
                )
            )
        )

        val txs = listOf(
            // Toko Indah (Retail):
            // - Bought Migelas (3 ktn), Kopi (3 ktn), Champion (2 ktn), Wafer (2 ktn)
            // -> Fokus: 2/4 (missing Fokus Cino, Fokus TCL)
            // -> NPL: 2/3 (missing NPL Spageti)
            // -> Program: 2/3 (missing Program Cino Retail)
            // -> MHS: 3/4 (missing Spageti)
            makeTx("1001", "1001", "Toko Indah", "Retail", "Migelas", "Migelas Kari", 3.0, 3_000_000.0),
            makeTx("1001", "1001", "Toko Indah", "Retail", "Kopi", "Kopi Tubruk", 3.0, 3_500_000.0),
            makeTx("1001", "1001", "Toko Indah", "Retail", "Champion", "Champion Choco", 2.0, 3_000_000.0),
            makeTx("1001", "1001", "Toko Indah", "Retail", "Wafer", "Wafer Krim", 2.0, 2_500_000.0),
            // Toko Berkah (Grosir): bought all 4 Focus & 3 NPL rules -> all complete!
            makeTx("1002", "1002", "Toko Berkah", "Grosir", "Cino", "1001 - Cino Mocca 20g", 2.0, 2_000_000.0, pcode = "1001"),
            makeTx("1002", "1002", "Toko Berkah", "Grosir", "TCL", "2001 - TCL Gula Aren", 2.0, 2_000_000.0, pcode = "2001"),
            makeTx("1002", "1002", "Toko Berkah", "Grosir", "Migelas", "Migelas Kari", 2.0, 1_500_000.0),
            makeTx("1002", "1002", "Toko Berkah", "Grosir", "Kopi", "Kopi Tubruk", 2.0, 1_500_000.0),
            makeTx("1002", "1002", "Toko Berkah", "Grosir", "Spageti", "3001 - Spageti Bolognese", 3.0, 2_000_000.0, pcode = "3001"),
            makeTx("1002", "1002", "Toko Berkah", "Grosir", "Champion", "Champion Choco", 2.0, 1_500_000.0),
            makeTx("1002", "1002", "Toko Berkah", "Grosir", "Wafer", "Wafer Krim", 2.0, 1_000_000.0)
        )

        val evaluated = OutletMissionEngine.evaluateForOutlets(
            outlets = listOf(outletRetail, outletGrosir),
            allRows = txs,
            filteredRows = txs,
            commercialRules = rules
        )

        val mIndah = evaluated["1001"]!!
        // Verify exact rule-level counts & names (NOT raw SKU names!)
        assertEquals("2/4", mIndah.focus.scoreText)
        assertEquals("Fokus Cino, Fokus TCL", mIndah.focus.missingText)
        assertEquals("2/3", mIndah.npl.scoreText)
        assertEquals("NPL Spageti", mIndah.npl.missingText)
        assertEquals("2/3", mIndah.program.scoreText)
        assertEquals("Program Cino Retail", mIndah.program.missingText)
        assertEquals("3/4", mIndah.mustHave.scoreText)
        assertEquals("Spageti", mIndah.mustHave.missingText)

        // Verify cross-pillar combo Insight detects Cino + Spageti + TCL unlocking all pillars sekaligus
        assertTrue("Expected combo >= 3 pillars, got ${mIndah.comboPillarCount}", mIndah.comboPillarCount >= 3)
        assertTrue("Insight should recommend Cino: ${mIndah.actionInsight}", mIndah.actionInsight.contains("Cino", ignoreCase = true))
        assertTrue("Insight should recommend Spageti: ${mIndah.actionInsight}", mIndah.actionInsight.contains("Spageti", ignoreCase = true))
        assertTrue("Insight should mention sekaligus: ${mIndah.actionInsight}", mIndah.actionInsight.contains("sekaligus", ignoreCase = true))
        println("VERIFIED_INSIGHT_INDAH=${mIndah.actionInsight}")

        val mBerkah = evaluated["1002"]!!
        assertEquals("4/4", mBerkah.focus.scoreText)
        assertEquals("-", mBerkah.focus.missingText)
        assertEquals("3/3", mBerkah.npl.scoreText)
        assertFalse(mBerkah.program.isApplicable) // Retail-only promo excluded from Grosir
        assertFalse(mBerkah.mustHave.isApplicable)
        assertTrue("Completed surplus outlet insight: ${mBerkah.actionInsight}", mBerkah.actionInsight.contains("Semua misi", ignoreCase = true))

        // Verify WhatsApp list formatter matches numbered 1-4 + Insight format
        val waText = OutletFollowUpShareFormatter.formatListForWhatsApp(
            tabLabel = "Semua",
            rows = listOf(outletRetail.copy(mission = mIndah)),
            followUps = emptyMap(),
            periodSummary = "P02"
        )
        assertTrue(waText.contains("[OA] GAP: -3JT"))
        assertTrue(waText.contains("1. PRODUK FOKUS 2/4 : Fokus Cino, Fokus TCL"))
        assertTrue(waText.contains("2. NPL 2/3 : NPL Spageti"))
        assertTrue(waText.contains("3. PROGRAM BERJALAN 2/3 : Program Cino Retail"))
        assertTrue(waText.contains("4. MUST HAVE SKU 3/4 : Spageti"))
        assertTrue(waText.contains("Insight:"))
    }

    @Test
    fun posterRendererExports26OutletsIntoMultiPageHdPngsWithInsightWithoutTruncation() {
        val sample26 = buildSample26Outlets()
        val followUps = mapOf(
            "OUT-001" to OutletFollowUpEntity(
                outletKey = "OUT-001",
                outletNo = "1001",
                outletName = "Toko Indah",
                salesman = "Budi Santoso",
                status = "PRIORITAS",
                isPriority = true,
                note = "Owner siap PO paket Cino & Spageti besok pagi",
                nextVisitDate = "2026-02-18"
            ),
            "OUT-005" to OutletFollowUpEntity(
                outletKey = "OUT-005",
                outletNo = "1005",
                outletName = "Sumber Makmur",
                salesman = "Budi Santoso",
                status = "JANJI_ORDER",
                isPriority = true,
                note = "Follow-up stok TCL & program display",
                nextVisitDate = "2026-02-19"
            )
        )

        val outDir = File("build/test-outputs/outlet_mission/export_26").apply {
            deleteRecursively()
            mkdirs()
        }

        val result = OutletMissionPosterRenderer.renderPages(
            outputDir = outDir,
            title = "Kartu Misi Outlet · Budi Santoso",
            filterSummary = "Periode P02 · Salesman: Budi Santoso · Tab: Semua (26 Toko)",
            rows = sample26,
            followUps = followUps
        )

        assertEquals(26, result.outletCount)
        assertTrue(
            "Expected compact 2-3 Ultra-HD pages for 26 outlets in 2 columns, got ${result.pageCount}",
            result.pageCount in 2..3
        )
        assertEquals(result.pageCount, result.files.size)
        val estimated = OutletMissionPosterRenderer.estimatePageCount(sample26)
        assertTrue(
            "estimatePageCount ($estimated) diverged too far from actual (${result.pageCount})",
            kotlin.math.abs(estimated - result.pageCount) <= 1
        )

        result.files.forEachIndexed { idx, file ->
            assertTrue("Missing PNG page ${idx + 1}: ${file.absolutePath}", file.exists())
            assertTrue("Empty PNG page ${idx + 1}", file.length() > 30_000L)
            val bmp = BitmapFactory.decodeFile(file.absolutePath)
            assertNotNull("Failed to decode PNG page ${idx + 1}", bmp)
            assertEquals(OutletMissionPosterRenderer.CANVAS_WIDTH_TWO_COL, bmp.width)
            assertTrue("Unexpected page height ${bmp.height}", bmp.height in 500..2840)
            println("EXPORT_PNG_PAGE_${idx + 1}=${file.absolutePath} (${bmp.width}x${bmp.height}, ${file.length()} bytes)")
            bmp.recycle()
        }

        // Odd-count multi-outlet (5 outlets -> 3 paired rows: 2 + 2 + 1) uses 2160px 2-column layout
        val oddDir = File("build/test-outputs/outlet_mission/export_5_odd").apply {
            deleteRecursively()
            mkdirs()
        }
        val oddRes = OutletMissionPosterRenderer.renderPages(
            outputDir = oddDir,
            title = "Kartu Misi Outlet · 5 Toko",
            filterSummary = "Tab: Prioritas (5 Toko)",
            rows = sample26.take(5),
            followUps = followUps
        )
        assertEquals(1, oddRes.pageCount)
        val oddBmp = BitmapFactory.decodeFile(oddRes.files.first().absolutePath)
        assertNotNull(oddBmp)
        assertEquals(OutletMissionPosterRenderer.CANVAS_WIDTH_TWO_COL, oddBmp.width)
        oddBmp.recycle()

        // Single-outlet fallback uses 1240px single-column layout (no empty right column)
        val singleDir = File("build/test-outputs/outlet_mission/export_1_single").apply {
            deleteRecursively()
            mkdirs()
        }
        val singleRes = OutletMissionPosterRenderer.renderPages(
            outputDir = singleDir,
            title = "Kartu Misi Outlet · Toko Indah",
            filterSummary = "1 Toko",
            rows = sample26.take(1),
            followUps = followUps
        )
        assertEquals(1, singleRes.pageCount)
        val singleBmp = BitmapFactory.decodeFile(singleRes.files.first().absolutePath)
        assertNotNull(singleBmp)
        assertEquals(OutletMissionPosterRenderer.CANVAS_WIDTH_SINGLE_COL, singleBmp.width)
        singleBmp.recycle()
    }

    @Test
    fun composeOutletMissionScreenAndDetailCardRenderAndCaptureSnapshots() {
        val sample26 = buildSample26Outlets()

        composeTestRule.setContent {
            var priorityKeys by remember { mutableStateOf(setOf("OUT-001")) }
            M245Theme(themeMode = AppThemeMode.LIGHT) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item(key = "header") {
                        OutletMissionListHeaderBar(totalCount = sample26.size)
                    }
                    itemsIndexed(sample26, key = { _, item -> item.key }) { idx, row ->
                        val isPrio = row.key in priorityKeys
                        OutletSummaryCard(
                            row = row,
                            followUp = if (isPrio) {
                                OutletFollowUpEntity(
                                    outletKey = row.key,
                                    outletNo = row.outletNo,
                                    outletName = row.name,
                                    salesman = row.salesman,
                                    status = "PRIORITAS",
                                    isPriority = true
                                )
                            } else null,
                            indexNumber = idx + 1,
                            showSalesmanMeta = false,
                            onClick = {},
                            onTogglePriority = {
                                priorityKeys = if (isPrio) priorityKeys - row.key else priorityKeys + row.key
                            }
                        )
                    }
                }
            }
        }

        composeTestRule.waitForIdle()

        val outDir = File("build/test-outputs/outlet_mission/ui_snapshot").apply {
            mkdirs()
        }
        val snapshotFile = File(outDir, "app_outlet_mission_cards_v2.png")
        composeTestRule.runOnUiThread {
            val rootView = composeTestRule.activity.window.decorView
            val bitmap = Bitmap.createBitmap(rootView.width, rootView.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            rootView.draw(canvas)
            FileOutputStream(snapshotFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, fos)
            }
            println("UI_SNAPSHOT_PNG=${snapshotFile.absolutePath} (${bitmap.width}x${bitmap.height}, ${snapshotFile.length()} bytes)")
            bitmap.recycle()
        }

        composeTestRule.onNodeWithTag("outlet_mission_list_header").assertIsDisplayed()
        composeTestRule.onNodeWithText("RINCIAN PER OUTLET (26 TOKO)").assertIsDisplayed()
        composeTestRule.onNodeWithTag("outlet_card_OUT-001").assertIsDisplayed()
        composeTestRule.onNodeWithText("01. Toko Indah").assertIsDisplayed()
        composeTestRule.onNodeWithText("1. PRODUK FOKUS 2/4 : Fokus Cino, Fokus TCL", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("2. NPL 2/3 : NPL Spageti", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("3. PROGRAM BERJALAN 2/3 : Program Cino Retail", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("4. MUST HAVE SKU 7/8 : Spageti", substring = true).assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Insight:", substring = true).onFirst().assertIsDisplayed()

        composeTestRule.onNodeWithTag("outlet_priority_btn_OUT-002").performClick()
        composeTestRule.waitForIdle()

        assertTrue("UI snapshot file not written", snapshotFile.exists() && snapshotFile.length() > 10_000L)
    }

    @Test
    fun composeOutletMissionDetailCardDisplaysNumberedPillarsAndInsight() {
        val sample = buildSample26Outlets().first()
        composeTestRule.setContent {
            M245Theme(themeMode = AppThemeMode.LIGHT) {
                OutletMissionDetailCard(
                    mission = sample.mission,
                    tipe = sample.tipe,
                    monitoring = sample
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("outlet_mission_detail_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("Kartu Misi Outlet").assertIsDisplayed()
        composeTestRule.onNodeWithText("OA").assertIsDisplayed()
        composeTestRule.onNodeWithText("1. PRODUK FOKUS").assertIsDisplayed()
        composeTestRule.onNodeWithText("2. NPL").assertIsDisplayed()
        composeTestRule.onNodeWithText("3. PROGRAM BERJALAN").assertIsDisplayed()
        composeTestRule.onNodeWithText("4. MUST HAVE SKU").assertIsDisplayed()
        composeTestRule.onNodeWithText("Insight:", substring = true).assertIsDisplayed()
    }

    private fun buildSample26Outlets(): List<OutletMonitoringRow> {
        fun pillar(done: Int, total: Int, missing: List<Pair<String, String>>): OutletMissionPillarStatus {
            return OutletMissionPillarStatus(
                fulfilledCount = done,
                totalCount = total,
                missingLabels = missing.map { it.first },
                fulfilledLabels = if (done > 0) listOf("Item Tercapai ($done)") else emptyList(),
                missingItems = missing.map { (label, sub) ->
                    OutletMissionMissingItem(
                        label = label,
                        pitchLabel = sub,
                        subbrandsNorm = setOf(sub.lowercase())
                    )
                }
            )
        }

        fun makeMission(
            gap: Double,
            fokus: OutletMissionPillarStatus,
            npl: OutletMissionPillarStatus,
            prog: OutletMissionPillarStatus,
            mhs: OutletMissionPillarStatus
        ): OutletMissionSummary {
            val base = OutletMissionSummary(mustHave = mhs, focus = fokus, npl = npl, program = prog)
            val (insight, combo) = OutletMissionEngine.synthesizeInsight(base, gap)
            return base.copy(actionInsight = insight, comboPillarCount = combo)
        }

        data class Seed(
            val name: String,
            val tipe: String,
            val tgt: Double,
            val w5: Double,
            val w13: Double,
            val lm: Double,
            val mtd: Double,
            val lastIso: String,
            val daysAgo: Int,
            val isNotYet: Boolean,
            val fokus: OutletMissionPillarStatus,
            val npl: OutletMissionPillarStatus,
            val prog: OutletMissionPillarStatus,
            val mhs: OutletMissionPillarStatus
        )

        val seeds = listOf(
            Seed(
                "Toko Indah", "Retail", 15_000_000.0, 2_000_000.0, 3_000_000.0, 2_500_000.0, 12_000_000.0,
                "2026-02-02", 15, false,
                pillar(2, 4, listOf("Fokus Cino" to "Cino", "Fokus TCL" to "TCL")),
                pillar(2, 3, listOf("NPL Spageti" to "Spageti")),
                pillar(2, 3, listOf("Program Cino Retail" to "Cino")),
                pillar(7, 8, listOf("Spageti" to "Spageti"))
            ),
            Seed(
                "Toko Berkah", "Retail", 10_000_000.0, 1_500_000.0, 2_000_000.0, 1_800_000.0, 9_500_000.0,
                "2026-02-13", 4, false,
                pillar(4, 4, emptyList()),
                pillar(3, 3, emptyList()),
                pillar(3, 3, emptyList()),
                pillar(8, 8, emptyList())
            ),
            Seed(
                "Maju Jaya", "Grosir", 15_000_000.0, 2_500_000.0, 3_500_000.0, 3_100_000.0, 13_500_000.0,
                "2026-02-11", 6, false,
                pillar(3, 4, listOf("Fokus Cino" to "Cino")),
                pillar(2, 3, listOf("NPL Champion" to "Champion")),
                pillar(2, 3, listOf("Program Grosir Cino" to "Cino")),
                pillar(6, 8, listOf("Cino" to "Cino", "Champion" to "Champion"))
            ),
            Seed(
                "Sari Rejeki", "Retail", 8_000_000.0, 1_200_000.0, 1_800_000.0, 1_600_000.0, 7_200_000.0,
                "2026-02-09", 8, false,
                pillar(2, 4, listOf("Fokus TCL" to "TCL", "Fokus TSJ" to "TSJ")),
                pillar(2, 3, listOf("NPL Champion" to "Champion")),
                pillar(1, 3, listOf("Program Display Kopi" to "Kopi", "Program TCL" to "TCL")),
                pillar(7, 8, listOf("TCL" to "TCL"))
            ),
            Seed(
                "Sumber Makmur", "Semi Grosir", 12_000_000.0, 2_000_000.0, 3_000_000.0, 2_700_000.0, 11_000_000.0,
                "2026-02-12", 5, false,
                pillar(2, 4, listOf("Fokus Cino" to "Cino", "Fokus TCL" to "TCL")),
                pillar(2, 3, listOf("NPL Spageti" to "Spageti")),
                pillar(2, 3, listOf("Program Cino Semi" to "Cino")),
                pillar(6, 8, listOf("Cino" to "Cino", "TCL" to "TCL"))
            ),
            Seed(
                "Sejahtera", "Retail", 9_000_000.0, 1_500_000.0, 2_000_000.0, 1_900_000.0, 9_800_000.0,
                "2026-02-07", 10, false,
                pillar(4, 4, emptyList()),
                pillar(3, 3, emptyList()),
                pillar(3, 3, emptyList()),
                pillar(8, 8, emptyList())
            )
        )

        val extraNames = listOf(
            "Barokah Mart" to "Retail",
            "Karya Abadi" to "Grosir",
            "Bintang Timur" to "Semi Grosir",
            "Sinar Baru" to "Retail",
            "Mitra Usaha" to "Retail",
            "Rejeki Nomplok" to "Grosir",
            "Harapan Jaya" to "Retail",
            "Jaya Sentosa" to "Semi Grosir",
            "Amanah Sembako" to "Retail",
            "Mulya Tani" to "Retail",
            "Tunas Baru" to "Retail",
            "Cahaya Abadi" to "Grosir",
            "Mekar Sari" to "Retail",
            "Purnama Jaya" to "Semi Grosir",
            "Anugerah Makmur" to "Retail",
            "Lancar Jaya" to "Retail",
            "Sumber Rejeki" to "Grosir",
            "Sido Muncul" to "Retail",
            "Subur Jaya" to "Retail",
            "Kencana Mart" to "Semi Grosir"
        )

        val rows = ArrayList<OutletMonitoringRow>(26)
        seeds.forEachIndexed { idx, s ->
            val key = "OUT-${(idx + 1).toString().padStart(3, '0')}"
            val gap = s.mtd - s.tgt
            rows.add(
                makeMonitoringRow(
                    key = key,
                    outletNo = "${1001 + idx}",
                    name = s.name,
                    salesman = "Budi Santoso",
                    tipe = s.tipe,
                    channel = "GT",
                    tgtOms = s.tgt,
                    capaiOms = s.mtd,
                    avg5wOms = s.w5,
                    avg13wOms = s.w13,
                    avgLmOms = s.lm,
                    lastOrderDate = s.lastIso,
                    daysSinceLastOrder = s.daysAgo,
                    invoiceCount = if (s.isNotYet) 0 else 3,
                    isNotYet = s.isNotYet,
                    mission = makeMission(gap, s.fokus, s.npl, s.prog, s.mhs)
                )
            )
        }

        extraNames.forEachIndexed { i, (name, tipe) ->
            val idx = seeds.size + i
            val key = "OUT-${(idx + 1).toString().padStart(3, '0')}"
            val isBelum = i % 6 == 4
            val isSurplus = i % 5 == 0
            val tgt = (6 + (i % 9)) * 1_000_000.0
            val mtd = when {
                isBelum -> 0.0
                isSurplus -> tgt + 1_500_000.0
                else -> tgt - ((i % 4) + 1) * 500_000.0
            }
            val gap = mtd - tgt
            val fokus = if (isSurplus) {
                pillar(4, 4, emptyList())
            } else {
                pillar(2, 4, listOf("Fokus Cino" to "Cino", "Fokus TCL" to "TCL"))
            }
            val npl = if (i % 3 == 0) {
                pillar(2, 3, listOf("NPL Spageti" to "Spageti"))
            } else {
                pillar(3, 3, emptyList())
            }
            val prog = if (isSurplus) {
                pillar(3, 3, emptyList())
            } else {
                pillar(2, 3, listOf("Program Cino $tipe" to "Cino"))
            }
            val mhs = if (i == 3) {
                pillar(
                    3, 8,
                    listOf(
                        "Cino" to "Cino",
                        "TCL" to "TCL",
                        "Spageti" to "Spageti",
                        "Migelas" to "Migelas",
                        "Champion" to "Champion"
                    )
                )
            } else if (isSurplus) {
                pillar(8, 8, emptyList())
            } else {
                pillar(7, 8, listOf("Spageti" to "Spageti"))
            }

            rows.add(
                makeMonitoringRow(
                    key = key,
                    outletNo = "${1001 + idx}",
                    name = name,
                    salesman = "Budi Santoso",
                    tipe = tipe,
                    channel = "GT",
                    tgtOms = tgt,
                    capaiOms = mtd,
                    avg5wOms = tgt * 0.22,
                    avg13wOms = tgt * 0.28,
                    avgLmOms = tgt * 0.25,
                    lastOrderDate = if (isBelum) "2026-01-14" else "2026-02-${(16 - (i % 12)).toString().padStart(2, '0')}",
                    daysSinceLastOrder = if (isBelum) 34 else (i % 12) + 1,
                    invoiceCount = if (isBelum) 0 else 2,
                    isNotYet = isBelum,
                    mission = makeMission(gap, fokus, npl, prog, mhs)
                )
            )
        }
        return rows
    }

    private fun makeMonitoringRow(
        key: String,
        outletNo: String,
        name: String,
        salesman: String,
        tipe: String,
        channel: String,
        tgtOms: Double,
        capaiOms: Double,
        avg5wOms: Double,
        avg13wOms: Double,
        avgLmOms: Double,
        lastOrderDate: String,
        daysSinceLastOrder: Int?,
        invoiceCount: Int,
        isNotYet: Boolean = false,
        mission: OutletMissionSummary = OutletMissionSummary.EMPTY
    ): OutletMonitoringRow = OutletMonitoringRow(
        key = key,
        outletNo = outletNo,
        name = name,
        salesman = salesman,
        rayon = "Rayon Utara",
        tipe = tipe,
        avg5wOms = avg5wOms,
        avg13wOms = avg13wOms,
        avgLmOms = avgLmOms,
        tgtOms = tgtOms,
        capaiOms = capaiOms,
        gapOms = capaiOms - tgtOms,
        avg5wCtn = avg5wOms / 150_000.0,
        avg13wCtn = avg13wOms / 150_000.0,
        avgLmCtn = avgLmOms / 150_000.0,
        tgtCtn = tgtOms / 150_000.0,
        capaiCtn = capaiOms / 150_000.0,
        gapCtn = (capaiOms - tgtOms) / 150_000.0,
        isNotYet = isNotYet,
        kabupaten = "Bekasi",
        kecamatan = "Cikarang",
        channel = channel,
        lastOrderDate = lastOrderDate,
        invoiceCount = invoiceCount,
        skuCount = if (isNotYet) 0 else 5,
        daysSinceLastOrder = daysSinceLastOrder,
        mission = mission
    )

    private fun makeTx(
        outletKey: String,
        outletNo: String,
        outletName: String,
        tipe: String,
        subbrand: String,
        product: String,
        carton: Double,
        totalRp: Double,
        pcode: String = "PC-$subbrand"
    ): TransactionEntity = TransactionEntity(
        fileName = "test.xlsx",
        day = "2026-02-10",
        periode = "P02",
        week = "W06",
        invoice = "INV-$outletNo-$subbrand",
        tt = "F",
        salesman = "Budi Santoso",
        salesTeam = "GT Tim A",
        rayon = "Rayon Utara",
        outletNo = outletNo,
        outlet = outletName,
        outletKey = outletKey,
        tipe = tipe,
        pcode = pcode,
        product = product,
        kemasan = "12x10",
        cartonFactor = 12.0,
        subbrand = subbrand,
        divisi = "Divisi Minuman",
        qty = carton * 12.0,
        netQty = carton * 12.0,
        qtyCarton = carton,
        netCarton = carton,
        amount = totalRp,
        disc = 0.0,
        disc1kh = 0.0,
        pro = 0.0,
        total = totalRp,
        channel = "GT",
        kabupaten = "Bekasi",
        kecamatan = "Cikarang",
        kelurahan = "Cikarang Kota"
    )
}
