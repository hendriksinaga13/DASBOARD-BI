package com.example.data.local

import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.domain.M245AnalyticsEngine
import com.example.domain.StockCardEngine
import java.util.Locale

data class RollupBuildStats(
    val monthlyRowCount: Int,
    val weeklyRowCount: Int,
    val skuRecencyCount: Int,
    val archivedPeriodCount: Int,
    val durationMs: Long
)

data class ArchiveExecutionStats(
    val archivedPeriods: List<String>,
    val prunedRowCount: Int,
    val rollupStats: RollupBuildStats
)

data class RetentionInspection(
    val hotPeriods: List<String>,
    val archivablePeriods: List<String>,
    val archivableRowCount: Int
)

/**
 * Native SQLite Rollup & 4-Month Archive Engine (Stage 2).
 *
 * Performs heavy GROUP BY aggregations inside SQLite's C engine rather than Kotlin heap,
 * keeping RAM bounded even on multi-hundred-MB LBP datasets.
 */
object M245RollupEngine {

    const val DEFAULT_KEEP_HOT_MONTHS = 4

    suspend fun inspectRetention(
        dao: M245Dao,
        keepHotMonths: Int = DEFAULT_KEEP_HOT_MONTHS
    ): RetentionInspection {
        val rawPeriods = dao.getDistinctTransactionPeriodsOnce()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sortedWith { a, b -> M245AnalyticsEngine.comparePeriods(a, b) }

        if (rawPeriods.size <= keepHotMonths) {
            return RetentionInspection(
                hotPeriods = rawPeriods,
                archivablePeriods = emptyList(),
                archivableRowCount = 0
            )
        }

        val archivable = rawPeriods.dropLast(keepHotMonths)
        val hot = rawPeriods.takeLast(keepHotMonths)
        val rowCount = runCatching { dao.getTransactionCountByPeriodsOnce(archivable) }.getOrDefault(0)
        return RetentionInspection(
            hotPeriods = hot,
            archivablePeriods = archivable,
            archivableRowCount = rowCount
        )
    }

    /**
     * Rebuilds all 3 pre-aggregated rollup tables directly in SQLite:
     * 1. summary_monthly_outlet (preserves isArchived = 1 historical months, refreshes active months)
     * 2. summary_weekly_outlet (13W/5W/MTD weekly outlet benchmarks)
     * 3. summary_sku_recency (fast Kartu Stok top-50 SKU catalog with numeric division order)
     */
    suspend fun rebuildAllRollups(
        database: M245Database,
        dao: M245Dao
    ): RollupBuildStats {
        val started = System.currentTimeMillis()
        val now = System.currentTimeMillis()
        val products = runCatching { dao.getAllProductMasterOnce() }.getOrDefault(emptyList())
        val masterByPcode = products.associateBy { it.pcode.trim().uppercase(Locale.ROOT) }
        val masterByName = products.associateBy { it.productName.trim().lowercase(Locale.ROOT) }

        val db = database.openHelper.writableDatabase
        db.beginTransaction()
        try {
            // 1. Monthly Outlet Rollup (preserve permanently archived months unless re-imported in transactions)
            db.execSQL(
                """
                DELETE FROM summary_monthly_outlet
                WHERE isArchived = 0
                   OR periode IN (SELECT DISTINCT periode FROM transactions WHERE periode != '')
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT OR REPLACE INTO summary_monthly_outlet (
                    periode, outletKey, outletNo, outlet, salesman, rayon, divisi,
                    netOmset, netCarton, grossAmount, returnAmount, invoiceCount, skuCount,
                    isArchived, updatedAt
                )
                SELECT
                    periode,
                    outletKey,
                    COALESCE(MAX(outletNo), ''),
                    COALESCE(MAX(outlet), ''),
                    salesman,
                    rayon,
                    divisi,
                    COALESCE(SUM(total), 0.0),
                    COALESCE(SUM(netCarton), 0.0),
                    COALESCE(SUM(CASE WHEN tt = 'F' THEN amount ELSE 0.0 END), 0.0),
                    COALESCE(SUM(CASE WHEN tt = 'R' THEN ABS(total) ELSE 0.0 END), 0.0),
                    COUNT(DISTINCT CASE WHEN invoice != '' THEN invoice END),
                    COUNT(DISTINCT CASE WHEN pcode != '' THEN pcode ELSE product END),
                    0,
                    ?
                FROM transactions
                WHERE periode != ''
                GROUP BY periode, outletKey, salesman, rayon, divisi
                """.trimIndent(),
                arrayOf<Any>(now)
            )

            // 2. Weekly 13W Outlet Rollup
            db.execSQL("DELETE FROM summary_weekly_outlet")
            db.execSQL(
                """
                INSERT OR REPLACE INTO summary_weekly_outlet (
                    periode, week, outletKey, salesman, rayon, latestDay,
                    netOmset, netCarton, invoiceCount, updatedAt
                )
                SELECT
                    periode,
                    CASE WHEN TRIM(week) != '' THEN TRIM(week) ELSE SUBSTR(TRIM(day), 1, 7) END AS wk,
                    outletKey,
                    salesman,
                    COALESCE(MAX(rayon), ''),
                    COALESCE(MAX(day), ''),
                    COALESCE(SUM(total), 0.0),
                    COALESCE(SUM(netCarton), 0.0),
                    COUNT(DISTINCT CASE WHEN invoice != '' THEN invoice END),
                    ?
                FROM transactions
                WHERE periode != ''
                GROUP BY periode, wk, outletKey, salesman
                """.trimIndent(),
                arrayOf<Any>(now)
            )

            // 3. SKU Recency Rollup (native SQLite GROUP BY + division number & unit enrichment)
            rebuildSkuRecencyInTransaction(
                db = db,
                masterByPcode = masterByPcode,
                masterByName = masterByName,
                now = now
            )

            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }

        database.invalidationTracker.refreshVersionsAsync()

        val monthlyCount = runCatching { dao.getMonthlyRollupCountOnce() }.getOrDefault(0)
        val weeklyCount = runCatching { dao.getWeeklyRollupCountOnce() }.getOrDefault(0)
        val skuCount = runCatching { dao.getSkuRecencyCountOnce() }.getOrDefault(0)
        val archivedPeriods = runCatching { dao.getArchivedPeriodCountOnce() }.getOrDefault(0)
        val durationMs = (System.currentTimeMillis() - started).coerceAtLeast(1L)

        return RollupBuildStats(
            monthlyRowCount = monthlyCount,
            weeklyRowCount = weeklyCount,
            skuRecencyCount = skuCount,
            archivedPeriodCount = archivedPeriods,
            durationMs = durationMs
        )
    }

    /**
     * Locks permanent monthly summaries (isArchived = 1) for periods older than the newest
     * [keepHotMonths] periods and refreshes hot rollups. Non-destructive: raw transaction
     * rows are preserved (see note inside). Caller may follow up with WAL checkpoint + VACUUM.
     */
    suspend fun archiveOldPeriods(
        database: M245Database,
        dao: M245Dao,
        keepHotMonths: Int = DEFAULT_KEEP_HOT_MONTHS
    ): ArchiveExecutionStats {
        val inspection = inspectRetention(dao, keepHotMonths)
        val oldPeriods = inspection.archivablePeriods
        if (oldPeriods.isEmpty()) {
            val stats = rebuildAllRollups(database, dao)
            return ArchiveExecutionStats(
                archivedPeriods = emptyList(),
                prunedRowCount = 0,
                rollupStats = stats
            )
        }

        val prunedCount = 0
        val now = System.currentTimeMillis()
        val db = database.openHelper.writableDatabase
        val placeholders = oldPeriods.joinToString(",") { "?" }

        db.beginTransaction()
        try {
            // 1. Replace & lock archived monthly rollups for the old periods (isArchived = 1)
            db.execSQL(
                "DELETE FROM summary_monthly_outlet WHERE periode IN ($placeholders)",
                oldPeriods.toTypedArray()
            )
            val insertArgs = ArrayList<Any>(oldPeriods.size + 1).apply {
                add(now)
                addAll(oldPeriods)
            }
            db.execSQL(
                """
                INSERT OR REPLACE INTO summary_monthly_outlet (
                    periode, outletKey, outletNo, outlet, salesman, rayon, divisi,
                    netOmset, netCarton, grossAmount, returnAmount, invoiceCount, skuCount,
                    isArchived, updatedAt
                )
                SELECT
                    periode,
                    outletKey,
                    COALESCE(MAX(outletNo), ''),
                    COALESCE(MAX(outlet), ''),
                    salesman,
                    rayon,
                    divisi,
                    COALESCE(SUM(total), 0.0),
                    COALESCE(SUM(netCarton), 0.0),
                    COALESCE(SUM(CASE WHEN tt = 'F' THEN amount ELSE 0.0 END), 0.0),
                    COALESCE(SUM(CASE WHEN tt = 'R' THEN ABS(total) ELSE 0.0 END), 0.0),
                    COUNT(DISTINCT CASE WHEN invoice != '' THEN invoice END),
                    COUNT(DISTINCT CASE WHEN pcode != '' THEN pcode ELSE product END),
                    1,
                    ?
                FROM transactions
                WHERE periode IN ($placeholders)
                GROUP BY periode, outletKey, salesman, rayon, divisi
                """.trimIndent(),
                insertArgs.toTypedArray()
            )

            // NOTE: Raw transaction rows are intentionally kept. Dashboards (LM/LY, 5W/13W,
            // Must-Have, Insight) read the transactions table directly and never the monthly
            // rollup, so deleting detail rows silently erased historical comparisons.

            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }

        // 3. Refresh hot rollups (leaves isArchived = 1 intact) & notify Room observers
        val stats = rebuildAllRollups(database, dao)
        return ArchiveExecutionStats(
            archivedPeriods = oldPeriods,
            prunedRowCount = prunedCount,
            rollupStats = stats
        )
    }

    private fun rebuildSkuRecencyInTransaction(
        db: SupportSQLiteDatabase,
        masterByPcode: Map<String, ProductMasterEntity>,
        masterByName: Map<String, ProductMasterEntity>,
        now: Long
    ) {
        val hasFaktur = db.query("SELECT 1 FROM transactions WHERE tt = 'F' LIMIT 1").use { c ->
            c.moveToFirst()
        }
        val ttClause = if (hasFaktur) "AND tt = 'F'" else ""

        val skuRows = ArrayList<SkuRecencySummaryEntity>()
        db.query(
            """
            SELECT
                CASE WHEN TRIM(pcode) != '' THEN UPPER(TRIM(pcode)) ELSE LOWER(TRIM(product)) END AS skuKey,
                COALESCE(MAX(TRIM(pcode)), '') AS pcode,
                COALESCE(MAX(TRIM(product)), '') AS productName,
                COALESCE(MAX(CASE WHEN TRIM(divisi) != '' AND TRIM(divisi) != '—' THEN TRIM(divisi) ELSE '' END), '') AS divisi,
                COALESCE(MAX(CASE WHEN TRIM(day) != '' THEN TRIM(day) ELSE TRIM(periode) END), '') AS latestDay,
                COALESCE(MAX(id), 0) AS latestTxId,
                COALESCE(SUM(
                    CASE
                        WHEN ABS(netCarton) > 0 THEN ABS(netCarton)
                        WHEN ABS(qtyCarton) > 0 THEN ABS(qtyCarton)
                        ELSE ABS(netQty)
                    END
                ), 0.0) AS totalCarton,
                COUNT(DISTINCT outletKey) AS outletCount
            FROM transactions
            WHERE TRIM(product) != '' AND TRIM(product) != '—' $ttClause
            GROUP BY skuKey
            """.trimIndent()
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val skuKey = cursor.getString(0).orEmpty().trim()
                if (skuKey.isEmpty()) continue
                val pcode = cursor.getString(1).orEmpty().trim()
                val rawName = cursor.getString(2).orEmpty().trim()
                val rawDiv = cursor.getString(3).orEmpty().trim()
                val latestDay = cursor.getString(4).orEmpty().trim()
                val latestTxId = cursor.getLong(5)
                val totalCarton = cursor.getDouble(6).takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
                val outletCount = cursor.getInt(7).coerceAtLeast(0)

                val master = masterByPcode[pcode.uppercase(Locale.ROOT)]
                    ?: masterByName[rawName.lowercase(Locale.ROOT)]
                val resolvedName = master?.productName?.trim()?.ifBlank { rawName } ?: rawName
                if (resolvedName.isEmpty() || resolvedName == "—") continue

                val resolvedDiv = StockCardEngine.cleanDivision(rawDiv)
                    .ifEmpty { StockCardEngine.cleanDivision(master?.divisi) }
                val divisiOrder = StockCardEngine.extractDivisionNumber(resolvedDiv)
                val unit = master?.unit?.trim()?.ifBlank { "carton" } ?: "carton"

                skuRows.add(
                    SkuRecencySummaryEntity(
                        skuKey = skuKey,
                        pcode = pcode,
                        productName = resolvedName,
                        divisi = resolvedDiv,
                        divisiOrder = divisiOrder,
                        unit = unit,
                        latestDay = latestDay,
                        latestTxId = latestTxId,
                        totalCarton = totalCarton,
                        outletCount = outletCount,
                        updatedAt = now
                    )
                )
            }
        }

        db.execSQL("DELETE FROM summary_sku_recency")
        if (skuRows.isNotEmpty()) {
            val stmt = db.compileStatement(
                """
                INSERT OR REPLACE INTO summary_sku_recency (
                    skuKey, pcode, productName, divisi, divisiOrder, unit,
                    latestDay, latestTxId, totalCarton, outletCount, updatedAt
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """.trimIndent()
            )
            try {
                for (row in skuRows) {
                    stmt.clearBindings()
                    stmt.bindString(1, row.skuKey)
                    stmt.bindString(2, row.pcode)
                    stmt.bindString(3, row.productName)
                    stmt.bindString(4, row.divisi)
                    stmt.bindLong(5, row.divisiOrder.toLong())
                    stmt.bindString(6, row.unit)
                    stmt.bindString(7, row.latestDay)
                    stmt.bindLong(8, row.latestTxId)
                    stmt.bindDouble(9, row.totalCarton)
                    stmt.bindLong(10, row.outletCount.toLong())
                    stmt.bindLong(11, row.updatedAt)
                    stmt.executeInsert()
                }
            } finally {
                stmt.close()
            }
        }
    }
}
