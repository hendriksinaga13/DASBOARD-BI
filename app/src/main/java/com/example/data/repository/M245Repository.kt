package com.example.data.repository

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.local.AppSettingEntity
import com.example.data.local.CompetitorSurveyEntity
import com.example.data.local.DailyActivityCategoryEntity
import com.example.data.local.DailyActivityEntity
import com.example.data.local.DbTransferLogEntity
import com.example.data.local.FilterPresetEntity
import com.example.data.local.InsightActionEntity
import com.example.data.local.M245Dao
import com.example.data.local.M245Database
import com.example.data.local.M245RollupEngine
import com.example.data.local.OutletFollowUpEntity
import com.example.data.local.OutletMasterEntity
import com.example.data.local.ProductMasterEntity
import com.example.data.local.RayonAliasEntity
import com.example.data.local.RollupBuildStats
import com.example.data.local.SalesmanReportLogEntity
import com.example.data.local.SettingConfigEntity
import com.example.data.local.SkuRecencySummaryEntity
import com.example.data.local.StockCardEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.UploadedFileEntity
import com.example.data.parser.DemoDataGenerator
import com.example.data.parser.M245DatabaseTransferEngine
import com.example.data.parser.M245LargeDataEngine
import com.example.data.parser.M245Parser
import com.example.data.parser.M245ProductParser
import com.example.data.parser.ParseError
import com.example.data.parser.ParsedFilePayload
import com.example.domain.AppThemeMode
import com.example.domain.DatabaseArchiveResult
import com.example.domain.DatabaseIntegrityReport
import com.example.domain.DatabaseOptimizeResult
import com.example.domain.DatabaseStorageHealth
import com.example.domain.DbImportCategory
import com.example.domain.DbImportInspection
import com.example.domain.DbImportMode
import com.example.domain.DbSourceFormat
import com.example.domain.LAST_FILTER_SESSION_SETTING_KEY
import com.example.domain.M245AnalyticsEngine
import com.example.domain.M245Formatters
import com.example.domain.PeriodStorageItem
import com.example.domain.ShareDetectedKind
import com.example.domain.ShareImportTarget
import com.example.domain.ShareReceiverEngine
import com.example.domain.StagedShareItem
import com.example.domain.settings.DynamicKpiRuleEngine
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

data class ImportSummary(
    val fileName: String,
    val fileType: String,
    val rowCount: Int,
    val errors: List<ParseError>,
    val duplicateCount: Int = 0,
    val rowsPerSec: Int = 0
)

class M245Repository(
    private val appContext: Context,
    private val dao: M245Dao
) {
    val filesFlow: Flow<List<UploadedFileEntity>> = dao.observeFiles()
    val transactionsFlow: Flow<List<TransactionEntity>> = dao.observeAllTransactions()
    val masterOutletsFlow: Flow<List<OutletMasterEntity>> = dao.observeAllMasterOutlets()
    val settingsFlow: Flow<List<AppSettingEntity>> = dao.observeSettings()
    val settingConfigsFlow: Flow<List<SettingConfigEntity>> = dao.observeSettingConfigs()
    val dbTransferLogsFlow: Flow<List<DbTransferLogEntity>> = dao.observeDbTransferLogs()
    val outletFollowUpsFlow: Flow<List<OutletFollowUpEntity>> = dao.observeOutletFollowUps()
    val competitorSurveysFlow: Flow<List<CompetitorSurveyEntity>> = dao.observeCompetitorSurveys()
    val insightActionsFlow: Flow<List<InsightActionEntity>> = dao.observeInsightActions()
    val filterPresetsFlow: Flow<List<FilterPresetEntity>> = dao.observeUserFilterPresets()
    val salesmanReportLogsFlow: Flow<List<SalesmanReportLogEntity>> = dao.observeSalesmanReportLogs()
    val rayonAliasesFlow: Flow<List<RayonAliasEntity>> = dao.observeRayonAliases()
    val dailyActivitiesFlow: Flow<List<DailyActivityEntity>> = dao.observeDailyActivities()
    val dailyActivityCategoriesFlow: Flow<List<DailyActivityCategoryEntity>> = dao.observeDailyActivityCategories()
    val productMasterFlow: Flow<List<ProductMasterEntity>> = dao.observeProductMaster()
    val stockCardsFlow: Flow<List<StockCardEntity>> = dao.observeStockCards()
    val topRecentSkusFlow: Flow<List<SkuRecencySummaryEntity>> = dao.observeTopRecentSkus(2000)

    val sharedDatasetFlow: kotlinx.coroutines.flow.StateFlow<SharedDatasetSnapshot>
        get() {
            M245SharedDatasetCache.ensureStarted(dao, M245Database.getInstance(appContext))
            return M245SharedDatasetCache.snapshot
        }

    suspend fun ensureFiscalPeriodsNormalizedIfNeeded(): Boolean = withContext(Dispatchers.IO) {
        val db = M245Database.getInstance(appContext)
        M245RollupEngine.normalizeLegacyFiscalPeriodsIfNeeded(db, dao)
    }

    suspend fun importDocumentUri(
        uri: Uri,
        onProgress: (String) -> Unit = {},
        isCancelled: () -> Boolean = { false }
    ): ImportSummary = withContext(Dispatchers.IO) {
        val (displayName, sizeBytes) = queryFileMeta(uri)

        // Legacy JSON .db snapshot files use JSON parser path
        if (displayName.lowercase(Locale.ROOT).endsWith(".db")) {
            onProgress("Membaca snapshot $displayName…")
            val text = appContext.contentResolver.openInputStream(uri)?.use { stream ->
                BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).readText()
            } ?: throw IllegalArgumentException("Gagal membuka file $displayName")
            return@withContext persistParsedText(
                fileName = displayName,
                text = text,
                sizeBytes = if (sizeBytes > 0L) sizeBytes else text.toByteArray(Charsets.UTF_8).size.toLong()
            )
        }

        // True streaming Excel .xlsx ingestion (O(1) RAM: copies URI to temp file then XML-streams)
        if (displayName.lowercase(Locale.ROOT).endsWith(".xlsx")) {
            val tempDir = File(appContext.cacheDir, "xlsx_imports").apply { mkdirs() }
            val tempXlsx = File(tempDir, "import_${System.currentTimeMillis()}.xlsx")
            try {
                onProgress("Menyiapkan stream Excel $displayName…")
                appContext.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(tempXlsx).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            if (isCancelled()) throw CancellationException("Impor dibatalkan oleh pengguna.")
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                        }
                    }
                } ?: throw IllegalArgumentException("Gagal membuka file Excel $displayName")

                val effectiveSize = if (sizeBytes > 0L) sizeBytes else tempXlsx.length()
                return@withContext streamImportXlsxFile(
                    displayName = displayName,
                    sizeBytes = effectiveSize,
                    xlsxFile = tempXlsx,
                    onProgress = onProgress,
                    isCancelled = isCancelled
                )
            } finally {
                runCatching { tempXlsx.delete() }
            }
        }

        // High-throughput memory-bounded streaming import for CSV/TSV/TXT LBP & DMP (supports 100MB - 500MB+)
        return@withContext streamImportTabularText(
            displayName = displayName,
            sizeBytes = sizeBytes,
            openStream = { appContext.contentResolver.openInputStream(uri) },
            onProgress = onProgress,
            isCancelled = isCancelled
        )
    }

    suspend fun importStagedDocumentFile(
        stagedFile: File,
        displayName: String,
        onProgress: (String) -> Unit = {},
        isCancelled: () -> Boolean = { false }
    ): ImportSummary = withContext(Dispatchers.IO) {
        require(stagedFile.exists()) { "File sementara '$displayName' tidak ditemukan." }
        val sizeBytes = stagedFile.length()
        val lower = displayName.lowercase(Locale.ROOT)

        if (lower.endsWith(".xlsx") || isFileZipMagic(stagedFile)) {
            return@withContext streamImportXlsxFile(
                displayName = displayName,
                sizeBytes = sizeBytes,
                xlsxFile = stagedFile,
                onProgress = onProgress,
                isCancelled = isCancelled
            )
        }

        streamImportTabularText(
            displayName = displayName,
            sizeBytes = sizeBytes,
            openStream = { stagedFile.inputStream() },
            onProgress = onProgress,
            isCancelled = isCancelled
        )
    }

    private suspend fun streamImportXlsxFile(
        displayName: String,
        sizeBytes: Long,
        xlsxFile: File,
        onProgress: (String) -> Unit,
        isCancelled: () -> Boolean
    ): ImportSummary {
        if (isCancelled()) throw CancellationException("Impor dibatalkan oleh pengguna.")
        val startedMs = System.currentTimeMillis()
        val database = M245Database.getInstance(appContext)
        val writableDb = database.openHelper.writableDatabase
        onProgress("Menganalisis header & cek duplikat $displayName…")

        val existingDedupKeys = runCatching {
            M245LargeDataEngine.loadExistingDedupKeys(writableDb, excludeFileName = displayName)
        }.getOrElse { HashSet() }

        var didModifyDb = false
        return try {
            val streamResult = M245Parser.streamParseXlsxFile(
                fileName = displayName,
                xlsxFile = xlsxFile,
                batchSize = 2_500,
                existingDedupKeys = existingDedupKeys,
                isCancelled = isCancelled,
                onPrepareFileType = { fileType ->
                    if (isCancelled()) throw CancellationException("Impor dibatalkan oleh pengguna.")
                    didModifyDb = true
                    if (fileType == "DMP") {
                        dao.deleteOutletsByFile(displayName)
                    } else {
                        dao.deleteTransactionsByFile(displayName)
                    }
                },
                onLbpBatch = { batch ->
                    M245LargeDataEngine.insertTransactionsFast(writableDb, batch)
                },
                onDmpBatch = { batch ->
                    M245LargeDataEngine.upsertOutletsFast(writableDb, batch)
                },
                onProgressStats = { count, dupes ->
                    val elapsedSec = ((System.currentTimeMillis() - startedMs) / 1000.0).coerceAtLeast(0.1)
                    val rate = (count / elapsedSec).toInt()
                    val dupNote = if (dupes > 0) " · %,d duplikat dilewati".format(Locale("id", "ID"), dupes) else ""
                    onProgress(
                        "Stream XLSX $displayName · %,d baris (%,d/dtk)%s…".format(
                            Locale("id", "ID"),
                            count,
                            rate,
                            dupNote
                        )
                    )
                }
            )

            if (isCancelled()) throw CancellationException("Impor dibatalkan oleh pengguna.")

            val now = System.currentTimeMillis()
            val meta = UploadedFileEntity(
                fileName = displayName,
                fileType = streamResult.fileType,
                sizeBytes = sizeBytes,
                rowCount = streamResult.rowCount,
                errorCount = streamResult.totalErrorCount,
                monthsCsv = streamResult.months.joinToString(","),
                uploadedAt = now
            )
            dao.upsertFile(meta)
            database.invalidationTracker.refreshVersionsAsync()
            if (!streamResult.fileType.equals("DMP", ignoreCase = true)) {
                onProgress("Menyusun tabel rekap cepat SQLite (Rollup)…")
                runCatching { rebuildRollupTables() }
            }
            runLightweightDbOptimize()
            val elapsedSec = ((System.currentTimeMillis() - startedMs) / 1000.0).coerceAtLeast(0.1)
            val rowsPerSec = (streamResult.rowCount / elapsedSec).toInt().coerceAtLeast(0)
            ImportSummary(
                fileName = displayName,
                fileType = streamResult.fileType,
                rowCount = streamResult.rowCount,
                errors = streamResult.errors,
                duplicateCount = streamResult.duplicateCount,
                rowsPerSec = rowsPerSec
            )
        } catch (t: Throwable) {
            if (didModifyDb) {
                withContext(NonCancellable) {
                    runCatching { dao.removeFileCompletely(displayName) }
                    runCatching { database.invalidationTracker.refreshVersionsAsync() }
                }
            }
            throw t
        }
    }

    private suspend fun streamImportTabularText(
        displayName: String,
        sizeBytes: Long,
        openStream: () -> java.io.InputStream?,
        onProgress: (String) -> Unit,
        isCancelled: () -> Boolean = { false }
    ): ImportSummary {
        if (isCancelled()) throw CancellationException("Impor dibatalkan oleh pengguna.")
        val startedMs = System.currentTimeMillis()
        val database = M245Database.getInstance(appContext)
        val writableDb = database.openHelper.writableDatabase
        onProgress("Menganalisis header & cek duplikat $displayName…")

        val existingDedupKeys = runCatching {
            M245LargeDataEngine.loadExistingDedupKeys(writableDb, excludeFileName = displayName)
        }.getOrElse { HashSet() }

        var didModifyDb = false
        return try {
            val streamResult = M245Parser.streamParseCsvFile(
                fileName = displayName,
                openStream = openStream,
                batchSize = 2_500,
                existingDedupKeys = existingDedupKeys,
                isCancelled = isCancelled,
                onPrepareFileType = { fileType ->
                    if (isCancelled()) throw CancellationException("Impor dibatalkan oleh pengguna.")
                    didModifyDb = true
                    if (fileType == "DMP") {
                        dao.deleteOutletsByFile(displayName)
                    } else {
                        dao.deleteTransactionsByFile(displayName)
                    }
                },
                onLbpBatch = { batch ->
                    M245LargeDataEngine.insertTransactionsFast(writableDb, batch)
                },
                onDmpBatch = { batch ->
                    M245LargeDataEngine.upsertOutletsFast(writableDb, batch)
                },
                onProgressStats = { count, dupes ->
                    val elapsedSec = ((System.currentTimeMillis() - startedMs) / 1000.0).coerceAtLeast(0.1)
                    val rate = (count / elapsedSec).toInt()
                    val dupNote = if (dupes > 0) " · %,d duplikat dilewati".format(Locale("id", "ID"), dupes) else ""
                    onProgress(
                        "Streaming $displayName · %,d baris (%,d/dtk)%s…".format(
                            Locale("id", "ID"),
                            count,
                            rate,
                            dupNote
                        )
                    )
                }
            )

            if (isCancelled()) throw CancellationException("Impor dibatalkan oleh pengguna.")

            val now = System.currentTimeMillis()
            val meta = UploadedFileEntity(
                fileName = displayName,
                fileType = streamResult.fileType,
                sizeBytes = sizeBytes,
                rowCount = streamResult.rowCount,
                errorCount = streamResult.totalErrorCount,
                monthsCsv = streamResult.months.joinToString(","),
                uploadedAt = now
            )
            dao.upsertFile(meta)
            database.invalidationTracker.refreshVersionsAsync()
            if (!streamResult.fileType.equals("DMP", ignoreCase = true)) {
                onProgress("Menyusun tabel rekap cepat SQLite (Rollup)…")
                runCatching { rebuildRollupTables() }
            }
            runLightweightDbOptimize()
            val elapsedSec = ((System.currentTimeMillis() - startedMs) / 1000.0).coerceAtLeast(0.1)
            val rowsPerSec = (streamResult.rowCount / elapsedSec).toInt().coerceAtLeast(0)
            ImportSummary(
                fileName = displayName,
                fileType = streamResult.fileType,
                rowCount = streamResult.rowCount,
                errors = streamResult.errors,
                duplicateCount = streamResult.duplicateCount,
                rowsPerSec = rowsPerSec
            )
        } catch (t: Throwable) {
            if (didModifyDb) {
                withContext(NonCancellable) {
                    runCatching { dao.removeFileCompletely(displayName) }
                    runCatching { database.invalidationTracker.refreshVersionsAsync() }
                }
            }
            throw t
        }
    }

    private fun isFileZipMagic(file: File): Boolean {
        val head = ByteArray(4)
        val n = runCatching { file.inputStream().use { it.read(head) } }.getOrDefault(0)
        return n >= 4 && ShareReceiverEngine.isZipMagic(head)
    }

    suspend fun loadDemoDataset(): List<ImportSummary> = withContext(Dispatchers.IO) {
        val demo = DemoDataGenerator.generate()
        val dmpSummary = persistParsedText(
            fileName = demo.dmpFileName,
            text = demo.dmpContent,
            sizeBytes = demo.dmpContent.toByteArray(Charsets.UTF_8).size.toLong()
        )
        val lbpSummary = persistParsedText(
            fileName = demo.lbpFileName,
            text = demo.lbpContent,
            sizeBytes = demo.lbpContent.toByteArray(Charsets.UTF_8).size.toLong()
        )
        listOf(dmpSummary, lbpSummary)
    }

    private suspend fun persistParsedText(
        fileName: String,
        text: String,
        sizeBytes: Long
    ): ImportSummary {
        val payload = withContext(Dispatchers.Default) {
            M245Parser.parseAnyFile(fileName, text)
        }

        val now = System.currentTimeMillis()
        return when (payload) {
            is ParsedFilePayload.LbpPayload -> {
                val meta = UploadedFileEntity(
                    fileName = fileName,
                    fileType = "LBP",
                    sizeBytes = sizeBytes,
                    rowCount = payload.rows.size,
                    errorCount = payload.errors.size,
                    monthsCsv = payload.months.joinToString(","),
                    uploadedAt = now
                )
                dao.replaceLbpFile(meta, payload.rows)
                runCatching { rebuildRollupTables() }
                ImportSummary(fileName, "LBP", payload.rows.size, payload.errors)
            }

            is ParsedFilePayload.DmpPayload -> {
                val meta = UploadedFileEntity(
                    fileName = fileName,
                    fileType = "DMP",
                    sizeBytes = sizeBytes,
                    rowCount = payload.outlets.size,
                    errorCount = payload.errors.size,
                    monthsCsv = "",
                    uploadedAt = now
                )
                dao.replaceDmpFile(meta, payload.outlets)
                ImportSummary(fileName, "DMP", payload.outlets.size, payload.errors)
            }

            is ParsedFilePayload.DbSnapshotPayload -> {
                if (payload.outlets.isNotEmpty()) {
                    val dmpName = "$fileName (DMP)"
                    val dmpMeta = UploadedFileEntity(
                        fileName = dmpName,
                        fileType = "DMP",
                        sizeBytes = sizeBytes / 4,
                        rowCount = payload.outlets.size,
                        errorCount = 0,
                        monthsCsv = "",
                        uploadedAt = now
                    )
                    dao.replaceDmpFile(
                        dmpMeta,
                        payload.outlets.map { it.copy(fileName = dmpName) }
                    )
                }
                val lbpMeta = UploadedFileEntity(
                    fileName = fileName,
                    fileType = "LBP",
                    sizeBytes = sizeBytes,
                    rowCount = payload.rows.size,
                    errorCount = payload.errors.size,
                    monthsCsv = payload.months.joinToString(","),
                    uploadedAt = now + 1
                )
                dao.replaceLbpFile(lbpMeta, payload.rows)
                runCatching { rebuildRollupTables() }
                ImportSummary(fileName, "LBP+DMP", payload.rows.size + payload.outlets.size, payload.errors)
            }
        }
    }

    suspend fun removeFile(fileName: String) = withContext(Dispatchers.IO) {
        dao.removeFileCompletely(fileName)
        runCatching { rebuildRollupTables() }
        runLightweightDbOptimize()
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        dao.clearAllData()
        runCatching {
            val db = M245Database.getInstance(appContext).openHelper.writableDatabase
            db.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() }
            db.execSQL("VACUUM")
            db.query("PRAGMA optimize").use { it.moveToFirst() }
        }
    }

    suspend fun getHotMonthsRetentionOnce(): Int = withContext(Dispatchers.IO) {
        runCatching {
            dao.getSettingValueOnce(M245SharedDatasetCache.HOT_MONTHS_RETENTION_SETTING_KEY)
                ?.trim()
                ?.toIntOrNull()
        }.getOrNull()?.coerceIn(1, 24) ?: M245RollupEngine.DEFAULT_KEEP_HOT_MONTHS
    }

    suspend fun saveHotMonthsRetention(months: Int): Int = withContext(Dispatchers.IO) {
        val clamped = months.coerceIn(1, 24)
        dao.upsertSetting(
            AppSettingEntity(
                settingKey = M245SharedDatasetCache.HOT_MONTHS_RETENTION_SETTING_KEY,
                settingValue = clamped.toString()
            )
        )
        M245SharedDatasetCache.setHotMonthsLimit(clamped)
        clamped
    }

    suspend fun checkDatabaseIntegrity(): DatabaseIntegrityReport = withContext(Dispatchers.IO) {
        val started = System.currentTimeMillis()
        var isOk = true
        val messages = mutableListOf<String>()
        var pageCount = 0L
        var pageSize = 4096L
        var freelistCount = 0L

        runCatching {
            val db = M245Database.getInstance(appContext).openHelper.readableDatabase
            db.query("PRAGMA quick_check(10)").use { c ->
                while (c.moveToNext()) {
                    val line = c.getString(0).orEmpty().trim()
                    if (line.isNotEmpty()) {
                        messages.add(line)
                        if (!line.equals("ok", ignoreCase = true)) {
                            isOk = false
                        }
                    }
                }
            }
            pageCount = db.query("PRAGMA page_count").use { c ->
                if (c.moveToFirst()) c.getLong(0) else 0L
            }
            pageSize = db.query("PRAGMA page_size").use { c ->
                if (c.moveToFirst()) c.getLong(0) else 4096L
            }
            freelistCount = db.query("PRAGMA freelist_count").use { c ->
                if (c.moveToFirst()) c.getLong(0) else 0L
            }
        }.onFailure { err ->
            isOk = false
            messages.add(err.localizedMessage ?: "Gagal menjalankan PRAGMA quick_check")
        }

        val durationMs = (System.currentTimeMillis() - started).coerceAtLeast(1L)
        val summary = when {
            isOk -> "Integritas SQLite OK (${pageCount} halaman · ${durationMs} ms)"
            messages.isNotEmpty() -> "Peringatan integritas: ${messages.first()}"
            else -> "Gagal verifikasi integritas database"
        }

        DatabaseIntegrityReport(
            isOk = isOk,
            summary = summary,
            checkedAtMs = System.currentTimeMillis()
        )
    }

    suspend fun inspectDatabaseStorageHealth(): DatabaseStorageHealth = withContext(Dispatchers.IO) {
        val dbFile = appContext.getDatabasePath("m245_sales_intel.db")
        val walFile = File("${dbFile.path}-wal")
        val dbBytes = if (dbFile.exists()) dbFile.length() else 0L
        val walBytes = if (walFile.exists()) walFile.length() else 0L

        var freelistBytes = 0L
        var journalMode = "WAL"
        var integrityOk = true
        var integritySummary = "SQLite Sehat (OK)"
        runCatching {
            val db = M245Database.getInstance(appContext).openHelper.readableDatabase
            val pageSize = db.query("PRAGMA page_size").use { c ->
                if (c.moveToFirst()) c.getLong(0) else 4096L
            }
            val freelistCount = db.query("PRAGMA freelist_count").use { c ->
                if (c.moveToFirst()) c.getLong(0) else 0L
            }
            freelistBytes = (pageSize * freelistCount).coerceAtLeast(0L)
            journalMode = db.query("PRAGMA journal_mode").use { c ->
                if (c.moveToFirst()) c.getString(0).orEmpty().uppercase(Locale.ROOT) else "WAL"
            }.ifBlank { "WAL" }
            val qc = db.query("PRAGMA quick_check(1)").use { c ->
                if (c.moveToFirst()) c.getString(0).orEmpty().trim() else "ok"
            }
            integrityOk = qc.equals("ok", ignoreCase = true)
            integritySummary = if (integrityOk) "SQLite Sehat (OK)" else "Perlu Cek: $qc"
        }.onFailure { err ->
            integrityOk = false
            integritySummary = err.localizedMessage ?: "Gagal cek integritas"
        }

        val exportDir = File(appContext.cacheDir, "exports")
        val exportCacheBytes = if (exportDir.exists()) {
            exportDir.listFiles()?.sumOf { if (it.isFile) it.length() else 0L } ?: 0L
        } else {
            0L
        }

        val hotMonthsLimit = getHotMonthsRetentionOnce()
        val txCount = runCatching { dao.getTransactionCountOnce() }.getOrDefault(0)
        val outletCount = runCatching { dao.getMasterOutletCountOnce() }.getOrDefault(0)
        val monthlyRollupCount = runCatching { dao.getMonthlyRollupCountOnce() }.getOrDefault(0)
        val weeklyRollupCount = runCatching { dao.getWeeklyRollupCountOnce() }.getOrDefault(0)
        val skuRecencyCount = runCatching { dao.getSkuRecencyCountOnce() }.getOrDefault(0)
        val archivedPeriodCount = runCatching { dao.getArchivedPeriodCountOnce() }.getOrDefault(0)
        val retention = runCatching {
            M245RollupEngine.inspectRetention(dao, hotMonthsLimit)
        }.getOrNull()

        val cacheSnap = M245SharedDatasetCache.snapshot.value
        val periodRowStats = runCatching { dao.getPeriodRowStatsOnce() }.getOrDefault(emptyList())
        val periodRollupStats = runCatching { dao.getPeriodRollupStatsOnce() }.getOrDefault(emptyList())
        val rollupByPeriod = periodRollupStats.associateBy { M245Formatters.normalizeFiscalPeriod(it.periode) }
        val rowByPeriod = periodRowStats.associateBy { M245Formatters.normalizeFiscalPeriod(it.periode) }
        val allPeriodKeys = (rowByPeriod.keys + rollupByPeriod.keys)
            .filter { it.isNotEmpty() }
            .distinct()
            .sortedWith { a, b -> M245AnalyticsEngine.comparePeriods(b, a) } // newest first

        val periodItems = allPeriodKeys.map { p ->
            val rStat = rowByPeriod[p]
            val mStat = rollupByPeriod[p]
            val rows = rStat?.rowCount ?: 0
            PeriodStorageItem(
                periode = p,
                rawRowCount = rows,
                netOmset = rStat?.netOmset ?: mStat?.netOmset ?: 0.0,
                isHotInRam = p in cacheSnap.hotPeriods || (cacheSnap.hotPeriods.isEmpty() && p in retention?.hotPeriods.orEmpty()),
                isArchived = (mStat?.isArchived ?: 0) > 0,
                hasRollup = (mStat?.rollupRowCount ?: 0) > 0
            )
        }

        val rt = Runtime.getRuntime()
        val usedMb = ((rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L)).toInt().coerceAtLeast(1)
        val maxMb = (rt.maxMemory() / (1024L * 1024L)).toInt().coerceAtLeast(usedMb)

        val archivableLabel = retention?.archivablePeriods.orEmpty().let { list ->
            when {
                list.isEmpty() -> ""
                list.size <= 3 -> list.joinToString(", ")
                else -> "${list.first()} s/d ${list.last()} (${list.size} bln)"
            }
        }

        DatabaseStorageHealth(
            dbFileBytes = dbBytes,
            walFileBytes = walBytes,
            freelistBytes = freelistBytes,
            exportCacheBytes = exportCacheBytes,
            journalMode = journalMode,
            transactionCount = txCount,
            loadedRamTxCount = cacheSnap.loadedTxCount,
            outletCount = outletCount,
            heapUsedMb = usedMb,
            heapMaxMb = maxMb,
            monthlyRollupCount = monthlyRollupCount,
            weeklyRollupCount = weeklyRollupCount,
            skuRecencyCount = skuRecencyCount,
            archivedPeriodCount = archivedPeriodCount,
            hotMonthsLimit = hotMonthsLimit,
            hotPeriodCount = retention?.hotPeriods?.size ?: 0,
            coldPeriodCount = cacheSnap.coldPeriods.size,
            archivablePeriodCount = retention?.archivablePeriods?.size ?: 0,
            archivableRowCount = retention?.archivableRowCount ?: 0,
            archivablePeriodsLabel = archivableLabel,
            integrityOk = integrityOk,
            integritySummary = integritySummary,
            periodItems = periodItems
        )
    }

    suspend fun archiveSinglePeriod(periode: String): DatabaseArchiveResult = withContext(Dispatchers.IO) {
        val normPeriod = M245Formatters.normalizeFiscalPeriod(periode)
        require(normPeriod.isNotEmpty()) { "Periode tidak valid untuk diarsipkan." }

        val started = System.currentTimeMillis()
        val before = inspectDatabaseStorageHealth()
        val beforeTotal = before.totalDbBytes
        val database = M245Database.getInstance(appContext)
        val db = database.openHelper.writableDatabase
        val now = System.currentTimeMillis()

        db.beginTransaction()
        try {
            db.execSQL("DELETE FROM summary_monthly_outlet WHERE periode = ?", arrayOf<Any>(normPeriod))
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
                WHERE periode = ?
                GROUP BY periode, outletKey, salesman, rayon, divisi
                """.trimIndent(),
                arrayOf<Any>(now, normPeriod)
            )
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }

        runCatching { db.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() } }
        runCatching { db.query("PRAGMA optimize").use { it.moveToFirst() } }
        database.invalidationTracker.refreshVersionsAsync()

        val after = inspectDatabaseStorageHealth()
        DatabaseArchiveResult(
            archivedPeriods = listOf(normPeriod),
            prunedRowCount = 0,
            beforeBytes = beforeTotal,
            afterBytes = after.totalDbBytes,
            reclaimedBytes = (beforeTotal - after.totalDbBytes).coerceAtLeast(0L),
            durationMs = (System.currentTimeMillis() - started).coerceAtLeast(1L),
            health = after
        )
    }

    suspend fun deletePeriodData(periode: String): DatabaseOptimizeResult = withContext(Dispatchers.IO) {
        val normPeriod = M245Formatters.normalizeFiscalPeriod(periode)
        require(normPeriod.isNotEmpty()) { "Periode tidak valid untuk dihapus." }

        val started = System.currentTimeMillis()
        val before = inspectDatabaseStorageHealth()
        val beforeTotal = before.totalDbBytes
        val database = M245Database.getInstance(appContext)
        val db = database.openHelper.writableDatabase

        dao.deleteTransactionsByPeriods(listOf(normPeriod))
        dao.deleteMonthlyRollupsByPeriods(listOf(normPeriod))
        dao.deleteWeeklyRollupsByPeriods(listOf(normPeriod))

        // Refresh uploaded_files metadata so deleted periods are reflected cleanly
        val files = dao.getAllFilesOnce()
        for (f in files) {
            if (f.fileType.equals("DMP", ignoreCase = true)) continue
            val remainingMonths = f.monthsCsv
                .split(",")
                .map { M245Formatters.normalizeFiscalPeriod(it) }
                .filter { it.isNotEmpty() && it != normPeriod }
                .distinct()
            val remainingCount = db.query(
                "SELECT COUNT(*) FROM transactions WHERE fileName = ?",
                arrayOf<Any>(f.fileName)
            ).use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }
            if (remainingCount == 0 && remainingMonths.isEmpty()) {
                dao.deleteFileRecord(f.fileName)
            } else if (remainingCount != f.rowCount || remainingMonths.joinToString(",") != f.monthsCsv) {
                dao.upsertFile(
                    f.copy(
                        rowCount = remainingCount,
                        monthsCsv = remainingMonths.joinToString(",")
                    )
                )
            }
        }

        runCatching { rebuildRollupTables() }
        runCatching { db.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() } }
        runCatching { db.execSQL("VACUUM") }
        runCatching { db.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() } }
        runCatching { db.query("PRAGMA optimize").use { it.moveToFirst() } }
        database.invalidationTracker.refreshVersionsAsync()

        val after = inspectDatabaseStorageHealth()
        DatabaseOptimizeResult(
            beforeBytes = beforeTotal,
            afterBytes = after.totalDbBytes,
            reclaimedBytes = (beforeTotal - after.totalDbBytes).coerceAtLeast(0L),
            clearedExportFiles = 0,
            durationMs = (System.currentTimeMillis() - started).coerceAtLeast(1L),
            health = after
        )
    }

    suspend fun exportParseErrorsCsvAndShare(
        errors: List<ParseError>,
        sourceFileName: String = "impor"
    ) = withContext(Dispatchers.IO) {
        require(errors.isNotEmpty()) { "Tidak ada error validasi untuk diekspor." }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val safeBase = sourceFileName.substringBeforeLast('.')
            .replace(Regex("[^a-zA-Z0-9_-]"), "_")
            .take(24)
            .ifBlank { "impor" }
        val fileName = "m245_error_${safeBase}_$stamp.csv"
        val (headers, rows) = M245LargeDataEngine.buildParseErrorsCsv(errors)
        exportCsvAndShare(fileName = fileName, headers = headers, rows = rows)
    }

    suspend fun rebuildRollupTables(): RollupBuildStats = withContext(Dispatchers.IO) {
        val database = M245Database.getInstance(appContext)
        M245RollupEngine.rebuildAllRollups(database, dao)
    }

    suspend fun ensureRollupsBackfilledIfNeeded(): Boolean = withContext(Dispatchers.IO) {
        val txCount = runCatching { dao.getTransactionCountOnce() }.getOrDefault(0)
        if (txCount <= 0) return@withContext false
        val monthly = runCatching { dao.getMonthlyRollupCountOnce() }.getOrDefault(0)
        val weekly = runCatching { dao.getWeeklyRollupCountOnce() }.getOrDefault(0)
        val skus = runCatching { dao.getSkuRecencyCountOnce() }.getOrDefault(0)
        if (monthly == 0 || weekly == 0 || skus == 0) {
            rebuildRollupTables()
            true
        } else {
            false
        }
    }

    /**
     * Archives transactions older than the newest [keepHotMonths] (default 4) periods into
     * permanent monthly rollups (isArchived = 1), refreshes hot rollups, and runs WAL checkpoint +
     * VACUUM to compact the file. Raw transaction rows are preserved (non-destructive).
     */
    suspend fun archiveOldPeriods(
        keepHotMonths: Int = M245RollupEngine.DEFAULT_KEEP_HOT_MONTHS
    ): DatabaseArchiveResult = withContext(Dispatchers.IO) {
        val started = System.currentTimeMillis()
        val before = inspectDatabaseStorageHealth()
        val beforeTotal = before.totalDbBytes

        val database = M245Database.getInstance(appContext)
        val exec = M245RollupEngine.archiveOldPeriods(
            database = database,
            dao = dao,
            keepHotMonths = keepHotMonths
        )

        if (exec.archivedPeriods.isNotEmpty()) {
            val db = database.openHelper.writableDatabase
            runCatching { db.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() } }
            db.execSQL("VACUUM")
            runCatching { db.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() } }
            runCatching { db.query("PRAGMA optimize").use { it.moveToFirst() } }
        }

        val after = inspectDatabaseStorageHealth()
        val afterTotal = after.totalDbBytes
        val reclaimed = (beforeTotal - afterTotal).coerceAtLeast(0L)
        val durationMs = (System.currentTimeMillis() - started).coerceAtLeast(1L)

        DatabaseArchiveResult(
            archivedPeriods = exec.archivedPeriods,
            prunedRowCount = exec.prunedRowCount,
            beforeBytes = beforeTotal,
            afterBytes = afterTotal,
            reclaimedBytes = reclaimed,
            durationMs = durationMs,
            health = after
        )
    }

    /**
     * Reclaims disk space and refreshes SQLite query stats:
     * clears temporary share exports, truncates WAL, runs VACUUM, and executes PRAGMA optimize.
     */
    suspend fun optimizeDatabase(): DatabaseOptimizeResult = withContext(Dispatchers.IO) {
        val started = System.currentTimeMillis()
        val before = inspectDatabaseStorageHealth()
        val beforeTotal = before.totalDbBytes + before.exportCacheBytes

        var clearedFiles = 0
        val exportDir = File(appContext.cacheDir, "exports")
        if (exportDir.exists()) {
            exportDir.listFiles()?.forEach { f ->
                if (f.isFile && runCatching { f.delete() }.getOrDefault(false)) {
                    clearedFiles++
                }
            }
        }

        val db = M245Database.getInstance(appContext).openHelper.writableDatabase
        runCatching { db.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() } }
        db.execSQL("VACUUM")
        runCatching { db.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() } }
        runCatching { db.query("PRAGMA optimize").use { it.moveToFirst() } }

        val after = inspectDatabaseStorageHealth()
        val afterTotal = after.totalDbBytes + after.exportCacheBytes
        val reclaimed = (beforeTotal - afterTotal).coerceAtLeast(0L)
        val durationMs = (System.currentTimeMillis() - started).coerceAtLeast(1L)

        DatabaseOptimizeResult(
            beforeBytes = beforeTotal,
            afterBytes = afterTotal,
            reclaimedBytes = reclaimed,
            clearedExportFiles = clearedFiles,
            durationMs = durationMs,
            health = after
        )
    }

    private fun runLightweightDbOptimize() {
        runCatching {
            val db = M245Database.getInstance(appContext).openHelper.writableDatabase
            db.query("PRAGMA wal_checkpoint(PASSIVE)").use { it.moveToFirst() }
            db.query("PRAGMA optimize").use { it.moveToFirst() }
        }
    }

    suspend fun saveWorkingDaysHk(hk: Int) = withContext(Dispatchers.IO) {
        dao.upsertSetting(AppSettingEntity("hk", hk.coerceIn(6, 31).toString()))
    }

    suspend fun saveThemeMode(mode: AppThemeMode) = withContext(Dispatchers.IO) {
        dao.upsertSetting(AppSettingEntity("theme_mode", mode.code))
    }

    suspend fun saveSettingConfig(config: SettingConfigEntity) = withContext(Dispatchers.IO) {
        dao.upsertSettingConfig(config.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteSettingConfig(configId: String) = withContext(Dispatchers.IO) {
        dao.deleteSettingConfig(configId)
    }

    suspend fun saveOutletFollowUp(followUp: OutletFollowUpEntity) = withContext(Dispatchers.IO) {
        dao.upsertOutletFollowUp(followUp.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteOutletFollowUp(outletKey: String) = withContext(Dispatchers.IO) {
        dao.deleteOutletFollowUp(outletKey)
    }

    suspend fun saveCompetitorSurvey(survey: CompetitorSurveyEntity): Long = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val normalized = if (survey.id == 0L) {
            survey.copy(createdAt = now, updatedAt = now)
        } else {
            survey.copy(updatedAt = now)
        }
        dao.upsertCompetitorSurvey(normalized)
    }

    suspend fun deleteCompetitorSurvey(id: Long, photoPath: String = "") = withContext(Dispatchers.IO) {
        dao.deleteCompetitorSurvey(id)
        if (photoPath.isNotBlank()) {
            runCatching {
                val f = File(photoPath)
                if (f.exists() && f.parentFile?.name == "survey_photos") {
                    f.delete()
                }
            }
        }
    }

    suspend fun saveInsightAction(action: InsightActionEntity) = withContext(Dispatchers.IO) {
        dao.upsertInsightAction(action.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteInsightAction(insightKey: String) = withContext(Dispatchers.IO) {
        dao.deleteInsightAction(insightKey)
    }

    suspend fun getLastUsedFilterPresetOnce(): FilterPresetEntity? = withContext(Dispatchers.IO) {
        dao.getLastUsedFilterPresetOnce()
    }

    suspend fun getSavedFilterSessionJsonOnce(): String? = withContext(Dispatchers.IO) {
        dao.getSettingValueOnce(LAST_FILTER_SESSION_SETTING_KEY)
    }

    suspend fun saveFilterSessionJson(json: String) = withContext(Dispatchers.IO) {
        dao.upsertSetting(AppSettingEntity(LAST_FILTER_SESSION_SETTING_KEY, json))
    }

    suspend fun getMorningBriefingSentToday(dateKey: String): Set<String> = withContext(Dispatchers.IO) {
        val raw = dao.getSettingValueOnce("morning_briefing_sent_$dateKey").orEmpty()
        if (raw.isBlank()) emptySet()
        else raw.split("\n").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    }

    suspend fun saveMorningBriefingSentToday(dateKey: String, salesmen: Set<String>) = withContext(Dispatchers.IO) {
        val encoded = salesmen.map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString("\n")
        dao.upsertSetting(AppSettingEntity("morning_briefing_sent_$dateKey", encoded))
    }

    suspend fun getMorningBriefingNoteOnce(): String = withContext(Dispatchers.IO) {
        dao.getSettingValueOnce("morning_briefing_supervisor_note").orEmpty()
    }

    suspend fun saveMorningBriefingNote(note: String) = withContext(Dispatchers.IO) {
        dao.upsertSetting(AppSettingEntity("morning_briefing_supervisor_note", note.trim()))
    }

    suspend fun saveEveningRecapSentToday(dateKey: String, sent: Boolean) = withContext(Dispatchers.IO) {
        dao.upsertSetting(AppSettingEntity("evening_recap_sent_$dateKey", if (sent) "1" else "0"))
    }

    suspend fun saveEveningRecapNote(note: String) = withContext(Dispatchers.IO) {
        dao.upsertSetting(AppSettingEntity("evening_recap_supervisor_note", note.trim()))
    }

    suspend fun saveFilterPreset(preset: FilterPresetEntity) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        dao.upsertFilterPreset(
            preset.copy(
                createdAt = if (preset.createdAt > 0L) preset.createdAt else now,
                updatedAt = now
            )
        )
    }

    suspend fun deleteFilterPreset(presetId: String) = withContext(Dispatchers.IO) {
        dao.deleteFilterPreset(presetId)
    }

    suspend fun saveSalesmanReportLog(log: SalesmanReportLogEntity): Long = withContext(Dispatchers.IO) {
        dao.insertSalesmanReportLog(log.copy(createdAt = System.currentTimeMillis()))
    }

    suspend fun deleteSalesmanReportLog(id: Long) = withContext(Dispatchers.IO) {
        dao.deleteSalesmanReportLog(id)
    }

    suspend fun saveRayonAlias(alias: RayonAliasEntity) = withContext(Dispatchers.IO) {
        dao.upsertRayonAlias(alias.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteRayonAlias(rawKey: String) = withContext(Dispatchers.IO) {
        dao.deleteRayonAlias(rawKey)
    }

    suspend fun saveDailyActivity(activity: DailyActivityEntity): Long = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val normalized = if (activity.id == 0L) {
            activity.copy(createdAt = now, updatedAt = now)
        } else {
            activity.copy(updatedAt = now)
        }
        dao.upsertDailyActivity(normalized)
    }

    suspend fun deleteDailyActivity(id: Long, photoPaths: List<String> = emptyList()) = withContext(Dispatchers.IO) {
        dao.deleteDailyActivity(id)
        deleteDailyActivityPhotoFiles(photoPaths)
    }

    suspend fun saveDailyActivityCategory(category: DailyActivityCategoryEntity) = withContext(Dispatchers.IO) {
        dao.upsertDailyActivityCategory(category)
    }

    suspend fun deleteDailyActivityCategory(code: String) = withContext(Dispatchers.IO) {
        dao.deleteDailyActivityCategory(code)
    }

    suspend fun importProductMasterUri(uri: Uri): ImportSummary = withContext(Dispatchers.IO) {
        val (displayName, _) = queryFileMeta(uri)
        val parsed = appContext.contentResolver.openInputStream(uri)?.use { stream ->
            M245ProductParser.parseStream(displayName, stream)
        } ?: throw IllegalArgumentException("Gagal membuka file produk $displayName")

        parsed.products.chunked(500).forEach { chunk ->
            dao.upsertProductMasters(chunk)
        }
        runCatching { rebuildRollupTables() }
        ImportSummary(
            fileName = displayName,
            fileType = "PRODUK",
            rowCount = parsed.products.size,
            errors = parsed.errors
        )
    }

    suspend fun saveProductMaster(product: ProductMasterEntity) = withContext(Dispatchers.IO) {
        dao.upsertProductMaster(product.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteProductMaster(pcode: String) = withContext(Dispatchers.IO) {
        dao.deleteProductMaster(pcode)
    }

    suspend fun clearProductMaster() = withContext(Dispatchers.IO) {
        dao.clearProductMaster()
    }

    suspend fun saveStockCard(card: StockCardEntity): Long = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val normalized = if (card.id == 0L) {
            card.copy(createdAt = now, updatedAt = now)
        } else {
            card.copy(updatedAt = now)
        }
        dao.upsertStockCard(normalized)
    }

    suspend fun deleteStockCard(id: Long, photoPaths: List<String> = emptyList()) = withContext(Dispatchers.IO) {
        dao.deleteStockCard(id)
        deleteStockCardPhotoFiles(photoPaths)
    }

    fun getStockCardPhotosDir(): File = File(appContext.filesDir, "stock_card_photos").apply { mkdirs() }

    fun createStockCardCameraTarget(): Pair<File, Uri> {
        val file = File(getStockCardPhotosDir(), "stock_cam_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            file
        )
        return file to uri
    }

    suspend fun importCompressedStockCardPhoto(sourceUri: Uri): String = withContext(Dispatchers.IO) {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        appContext.contentResolver.openInputStream(sourceUri)?.use { input ->
            BitmapFactory.decodeStream(input, null, boundsOpts)
        } ?: throw IllegalArgumentException("Gagal membaca gambar dari galeri.")

        val sampleSize = computeInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, 1280)
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = appContext.contentResolver.openInputStream(sourceUri)?.use { input ->
            BitmapFactory.decodeStream(input, null, decodeOpts)
        } ?: throw IllegalArgumentException("Format gambar tidak didukung.")

        val scaled = scaleDownIfNeeded(decoded, 1280)
        val outFile = File(getStockCardPhotosDir(), "stock_${System.currentTimeMillis()}_${(100..999).random()}.jpg")
        FileOutputStream(outFile).use { fos ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 84, fos)
        }
        if (scaled !== decoded) decoded.recycle()
        scaled.recycle()
        outFile.absolutePath
    }

    suspend fun compressStockCardCameraPhoto(rawFile: File): String = withContext(Dispatchers.IO) {
        if (!rawFile.exists() || rawFile.length() == 0L) {
            throw IllegalArgumentException("Foto kamera tidak ditemukan.")
        }
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(rawFile.absolutePath, boundsOpts)
        val sampleSize = computeInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, 1280)
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = BitmapFactory.decodeFile(rawFile.absolutePath, decodeOpts)
            ?: return@withContext rawFile.absolutePath

        val scaled = scaleDownIfNeeded(decoded, 1280)
        val outFile = File(getStockCardPhotosDir(), "stock_${System.currentTimeMillis()}_${(100..999).random()}.jpg")
        FileOutputStream(outFile).use { fos ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 84, fos)
        }
        if (scaled !== decoded) decoded.recycle()
        scaled.recycle()
        if (rawFile.absolutePath != outFile.absolutePath) {
            runCatching { rawFile.delete() }
        }
        outFile.absolutePath
    }

    fun deleteStockCardPhotoFiles(paths: List<String>) {
        paths.forEach { path ->
            if (path.isNotBlank()) {
                runCatching {
                    val f = File(path)
                    if (f.exists() && f.parentFile?.name == "stock_card_photos") {
                        f.delete()
                    }
                }
            }
        }
    }

    fun getDailyActivityPhotosDir(): File = File(appContext.filesDir, "daily_activity_photos").apply { mkdirs() }

    fun createDailyActivityCameraTarget(): Pair<File, Uri> {
        val file = File(getDailyActivityPhotosDir(), "daily_cam_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            file
        )
        return file to uri
    }

    suspend fun importCompressedDailyActivityPhoto(sourceUri: Uri): String = withContext(Dispatchers.IO) {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        appContext.contentResolver.openInputStream(sourceUri)?.use { input ->
            BitmapFactory.decodeStream(input, null, boundsOpts)
        } ?: throw IllegalArgumentException("Gagal membaca gambar dari galeri.")

        val sampleSize = computeInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, 1280)
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = appContext.contentResolver.openInputStream(sourceUri)?.use { input ->
            BitmapFactory.decodeStream(input, null, decodeOpts)
        } ?: throw IllegalArgumentException("Format gambar tidak didukung.")

        val scaled = scaleDownIfNeeded(decoded, 1280)
        val outFile = File(getDailyActivityPhotosDir(), "daily_${System.currentTimeMillis()}_${(100..999).random()}.jpg")
        FileOutputStream(outFile).use { fos ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 82, fos)
        }
        if (scaled !== decoded) decoded.recycle()
        scaled.recycle()
        outFile.absolutePath
    }

    suspend fun compressDailyActivityCameraPhoto(rawFile: File): String = withContext(Dispatchers.IO) {
        if (!rawFile.exists() || rawFile.length() == 0L) {
            throw IllegalArgumentException("Foto kamera tidak ditemukan.")
        }
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(rawFile.absolutePath, boundsOpts)
        val sampleSize = computeInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, 1280)
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = BitmapFactory.decodeFile(rawFile.absolutePath, decodeOpts)
            ?: return@withContext rawFile.absolutePath

        val scaled = scaleDownIfNeeded(decoded, 1280)
        val outFile = File(getDailyActivityPhotosDir(), "daily_${System.currentTimeMillis()}_${(100..999).random()}.jpg")
        FileOutputStream(outFile).use { fos ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 82, fos)
        }
        if (scaled !== decoded) decoded.recycle()
        scaled.recycle()
        if (rawFile.absolutePath != outFile.absolutePath) {
            runCatching { rawFile.delete() }
        }
        outFile.absolutePath
    }

    fun deleteDailyActivityPhotoFiles(paths: List<String>) {
        paths.forEach { path ->
            if (path.isNotBlank()) {
                runCatching {
                    val f = File(path)
                    if (f.exists() && f.parentFile?.name == "daily_activity_photos") {
                        f.delete()
                    }
                }
            }
        }
    }

    fun getSurveyPhotosDir(): File = File(appContext.filesDir, "survey_photos").apply { mkdirs() }

    fun createCameraPhotoTarget(): Pair<File, Uri> {
        val file = File(getSurveyPhotosDir(), "cam_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            file
        )
        return file to uri
    }

    suspend fun importCompressedSurveyPhoto(sourceUri: Uri): String = withContext(Dispatchers.IO) {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        appContext.contentResolver.openInputStream(sourceUri)?.use { input ->
            BitmapFactory.decodeStream(input, null, boundsOpts)
        } ?: throw IllegalArgumentException("Gagal membaca gambar dari galeri.")

        val sampleSize = computeInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, 1280)
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = appContext.contentResolver.openInputStream(sourceUri)?.use { input ->
            BitmapFactory.decodeStream(input, null, decodeOpts)
        } ?: throw IllegalArgumentException("Format gambar tidak didukung.")

        val scaled = scaleDownIfNeeded(decoded, 1280)
        val outFile = File(getSurveyPhotosDir(), "survey_${System.currentTimeMillis()}.jpg")
        FileOutputStream(outFile).use { fos ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 82, fos)
        }
        if (scaled !== decoded) decoded.recycle()
        scaled.recycle()
        outFile.absolutePath
    }

    suspend fun compressCapturedCameraPhoto(rawFile: File): String = withContext(Dispatchers.IO) {
        if (!rawFile.exists() || rawFile.length() == 0L) {
            throw IllegalArgumentException("Foto kamera tidak ditemukan.")
        }
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(rawFile.absolutePath, boundsOpts)
        val sampleSize = computeInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, 1280)
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = BitmapFactory.decodeFile(rawFile.absolutePath, decodeOpts)
            ?: return@withContext rawFile.absolutePath

        val scaled = scaleDownIfNeeded(decoded, 1280)
        val outFile = File(getSurveyPhotosDir(), "survey_${System.currentTimeMillis()}.jpg")
        FileOutputStream(outFile).use { fos ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 82, fos)
        }
        if (scaled !== decoded) decoded.recycle()
        scaled.recycle()
        if (rawFile.absolutePath != outFile.absolutePath) {
            runCatching { rawFile.delete() }
        }
        outFile.absolutePath
    }

    private fun computeInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        if (width <= 0 || height <= 0) return 1
        var sample = 1
        while ((width / sample) > maxDim * 2 || (height / sample) > maxDim * 2) {
            sample *= 2
        }
        return sample
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val longest = maxOf(w, h)
        if (longest <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / longest.toFloat()
        val targetW = (w * ratio).toInt().coerceAtLeast(1)
        val targetH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    suspend fun isDatabaseFileUri(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        val (displayName, _) = queryFileMeta(uri)
        val lower = displayName.lowercase(Locale.ROOT)
        if (lower.endsWith(".db") || lower.endsWith(".sqlite") || lower.endsWith(".sqlite3") ||
            lower.endsWith(".m245db") || lower.endsWith(".sql") || lower.endsWith(".zip")
        ) {
            return@withContext true
        }
        val head = ByteArray(512)
        val read = appContext.contentResolver.openInputStream(uri)?.use { it.read(head) } ?: 0
        if (read <= 0) return@withContext false
        val slice = head.copyOf(read)
        M245DatabaseTransferEngine.isSqliteHeader(slice) ||
            (M245LargeDataEngine.isZipHeader(slice) && !lower.endsWith(".xlsx")) ||
            ShareReceiverEngine.isSqlDumpContent(slice.toString(Charsets.UTF_8)) ||
            (lower.endsWith(".json") && M245DatabaseTransferEngine.isJsonSnapshotPrefix(slice))
    }

    suspend fun inspectDatabaseUri(uri: Uri): DbImportInspection = withContext(Dispatchers.IO) {
        val (displayName, queriedSize) = queryFileMeta(uri)
        val tempDir = File(appContext.cacheDir, "db_imports").apply { mkdirs() }
        val ext = displayName.substringAfterLast('.', "db").lowercase(Locale.ROOT)
            .filter { it.isLetterOrDigit() }.ifBlank { "db" }
        val tempFile = File(tempDir, "inspect_${System.currentTimeMillis()}.$ext")
        try {
            appContext.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output ->
                    input.copyTo(output, bufferSize = 32 * 1024)
                }
            } ?: throw IllegalArgumentException("Gagal membuka file $displayName")

            val actualSize = if (queriedSize > 0L) queriedSize else tempFile.length()
            M245DatabaseTransferEngine.inspectFile(tempFile, displayName, actualSize)
        } catch (e: Exception) {
            tempFile.delete()
            throw e
        }
    }

    fun cleanupTempImportFile(tempFilePath: String) {
        runCatching {
            val f = File(tempFilePath)
            if (f.exists()) f.delete()
        }
    }

    suspend fun executeDatabaseImport(
        inspection: DbImportInspection,
        mode: DbImportMode,
        categories: Set<DbImportCategory>
    ): DbTransferLogEntity = withContext(Dispatchers.IO) {
        try {
            val payload = M245DatabaseTransferEngine.readPayload(inspection, categories)
            val includeTx = DbImportCategory.TRANSACTIONS in categories
            val includeOutlets = DbImportCategory.OUTLETS in categories
            val includeSettings = DbImportCategory.SETTINGS_AND_RULES in categories
            val includeDaily = DbImportCategory.DAILY_ACTIVITY in categories
            val includeProductMaster = DbImportCategory.PRODUCT_MASTER in categories
            val includeStockCards = DbImportCategory.STOCK_CARD in categories

            val log = DbTransferLogEntity(
                direction = "IMPORT",
                fileName = inspection.displayName,
                sourceFormat = inspection.format.code,
                transferMode = mode.code,
                transactionCount = if (includeTx) payload.transactions.size else 0,
                outletCount = if (includeOutlets) payload.outlets.size else 0,
                settingCount = if (includeSettings) payload.settings.size else 0,
                configCount = if (includeSettings) payload.configs.size else 0,
                sizeBytes = inspection.sizeBytes,
                createdAt = System.currentTimeMillis()
            )

            dao.applyDatabaseImport(
                replaceMode = mode == DbImportMode.REPLACE,
                includeTransactions = includeTx,
                includeOutlets = includeOutlets,
                includeSettings = includeSettings,
                includeDailyActivities = includeDaily,
                includeProductMaster = includeProductMaster,
                includeStockCards = includeStockCards,
                files = payload.files,
                transactions = payload.transactions,
                outlets = payload.outlets,
                settings = payload.settings,
                configs = payload.configs,
                log = log,
                outletFollowUps = payload.outletFollowUps,
                competitorSurveys = payload.competitorSurveys,
                insightActions = payload.insightActions,
                filterPresets = payload.filterPresets,
                salesmanReportLogs = payload.salesmanReportLogs,
                rayonAliases = payload.rayonAliases,
                dailyActivities = payload.dailyActivities,
                dailyActivityCategories = payload.dailyActivityCategories,
                productMaster = payload.productMaster,
                stockCards = payload.stockCards
            )
            if (includeTx || includeProductMaster) {
                runCatching { rebuildRollupTables() }
            }
            log
        } finally {
            cleanupTempImportFile(inspection.tempFilePath)
        }
    }

    suspend fun exportDatabaseBackupAndShare(): DbTransferLogEntity = withContext(Dispatchers.IO) {
        val files = dao.getAllFilesOnce()
        val transactions = dao.getAllTransactionsOnce()
        val outlets = dao.getAllMasterOutletsOnce()
        val settings = dao.getAllSettingsOnce()
        val configs = dao.getAllSettingConfigsOnce()
        val logs = dao.getAllDbTransferLogsOnce()
        val followUps = dao.getAllOutletFollowUpsOnce()
        val surveys = dao.getAllCompetitorSurveysOnce()
        val insightActions = dao.getAllInsightActionsOnce()
        val filterPresets = dao.getAllFilterPresetsOnce()
        val salesmanReportLogs = dao.getAllSalesmanReportLogsOnce()
        val rayonAliases = dao.getAllRayonAliasesOnce()
        val dailyActivities = dao.getAllDailyActivitiesOnce()
        val dailyActivityCategories = dao.getAllDailyActivityCategoriesOnce()
        val productMaster = dao.getAllProductMasterOnce()
        val stockCards = dao.getAllStockCardsOnce()

        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val rawDbName = "m245_backup_$stamp.db"
        val zipFileName = "m245_backup_$stamp.m245.zip"
        val exportsDir = getExportsDir()
        val rawDbFile = File(exportsDir, rawDbName)
        val zipFile = File(exportsDir, zipFileName)

        try {
            M245DatabaseTransferEngine.exportStandaloneSqliteDb(
                outFile = rawDbFile,
                files = files,
                transactions = transactions,
                outlets = outlets,
                settings = settings,
                configs = configs,
                logs = logs,
                outletFollowUps = followUps,
                competitorSurveys = surveys,
                insightActions = insightActions,
                filterPresets = filterPresets,
                salesmanReportLogs = salesmanReportLogs,
                rayonAliases = rayonAliases,
                dailyActivities = dailyActivities,
                dailyActivityCategories = dailyActivityCategories,
                productMaster = productMaster,
                stockCards = stockCards
            )

            M245LargeDataEngine.compressFileToZip(
                sourceFile = rawDbFile,
                zipFile = zipFile,
                entryName = rawDbName
            )
        } finally {
            runCatching { rawDbFile.delete() }
        }

        val log = DbTransferLogEntity(
            direction = "EXPORT",
            fileName = zipFileName,
            sourceFormat = DbSourceFormat.SQLITE_M245.code,
            transferMode = "BACKUP_ZIP",
            transactionCount = transactions.size,
            outletCount = outlets.size,
            settingCount = settings.size,
            configCount = configs.size,
            sizeBytes = zipFile.length(),
            createdAt = System.currentTimeMillis()
        )
        dao.insertDbTransferLog(log)

        shareExportedFile(
            file = zipFile,
            mimeType = "application/zip",
            subject = zipFileName,
            chooserTitle = appContext.getString(R.string.export_db_chooser_title)
        )
        log
    }

    suspend fun exportCsvAndShare(fileName: String, headers: List<String>, rows: List<List<String>>) =
        withContext(Dispatchers.IO) {
            val sb = StringBuilder()
            sb.append('\uFEFF')
            sb.append(headers.joinToString(",") { escapeCsv(it) }).append("\r\n")
            for (row in rows) {
                sb.append(row.joinToString(",") { escapeCsv(it) }).append("\r\n")
            }

            val exportDir = getExportsDir()
            val outFile = File(exportDir, fileName)
            outFile.writeText(sb.toString(), Charsets.UTF_8)
            shareExportedFile(
                file = outFile,
                mimeType = "text/csv",
                subject = fileName,
                chooserTitle = appContext.getString(R.string.share_export_title)
            )
        }

    fun getExportsDir(): File = File(appContext.cacheDir, "exports").apply { mkdirs() }

    suspend fun sharePlainText(subject: String, text: String) = withContext(Dispatchers.Main) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(
            shareIntent,
            appContext.getString(R.string.share_report_chooser_title)
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        appContext.startActivity(chooser)
    }

    suspend fun shareTextWithOptionalImage(
        subject: String,
        text: String,
        photoPath: String
    ) {
        val photoFile = if (photoPath.isNotBlank()) File(photoPath) else null
        if (photoFile != null && photoFile.exists()) {
            withContext(Dispatchers.Main) {
                val uri = FileProvider.getUriForFile(
                    appContext,
                    "${appContext.packageName}.fileprovider",
                    photoFile
                )
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "image/jpeg"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, subject)
                    putExtra(Intent.EXTRA_TEXT, text)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(
                    shareIntent,
                    appContext.getString(R.string.share_report_chooser_title)
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                appContext.startActivity(chooser)
            }
        } else {
            sharePlainText(subject, text)
        }
    }

    suspend fun shareTextWithMultipleImages(
        subject: String,
        text: String,
        photoPaths: List<String>,
        chooserTitle: String = appContext.getString(R.string.daily_activity_share_chooser_title)
    ) {
        val validFiles = photoPaths
            .asSequence()
            .filter { it.isNotBlank() }
            .distinct()
            .map { File(it) }
            .filter { it.exists() && it.length() > 0L }
            .take(10)
            .toList()

        when (validFiles.size) {
            0 -> sharePlainText(subject, text)
            1 -> withContext(Dispatchers.Main) {
                val uri = FileProvider.getUriForFile(
                    appContext,
                    "${appContext.packageName}.fileprovider",
                    validFiles.first()
                )
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "image/jpeg"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, subject)
                    putExtra(Intent.EXTRA_TEXT, text)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(shareIntent, chooserTitle).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                appContext.startActivity(chooser)
            }
            else -> withContext(Dispatchers.Main) {
                val uris = ArrayList<Uri>(validFiles.size)
                validFiles.forEach { file ->
                    uris.add(
                        FileProvider.getUriForFile(
                            appContext,
                            "${appContext.packageName}.fileprovider",
                            file
                        )
                    )
                }
                val shareIntent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    type = "image/jpeg"
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                    putExtra(Intent.EXTRA_SUBJECT, subject)
                    putExtra(Intent.EXTRA_TEXT, text)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(shareIntent, chooserTitle).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                appContext.startActivity(chooser)
            }
        }
    }

    /**
     * 1-tap Automatic Share: copies the exact formatted text to clipboard as backup,
     * attaches the rendered Foto Grid PNG + caption text via ACTION_SEND, and targets
     * WhatsApp directly when uniquely installed (or falls back to chooser seamlessly).
     */
    suspend fun shareAutoGridToWhatsApp(
        gridPngFile: File,
        captionText: String,
        subject: String,
        chooserTitle: String = appContext.getString(R.string.daily_activity_share_chooser_title)
    ) {
        withContext(Dispatchers.Main) {
            runCatching {
                val cm = appContext.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("Daily Activity", captionText))
            }

            if (!gridPngFile.exists() || gridPngFile.length() == 0L) {
                sharePlainText(subject, captionText)
                return@withContext
            }

            val uri = FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                gridPngFile
            )
            val baseIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, captionText)
                clipData = ClipData.newRawUri("Foto Grid GPS", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            val pm = appContext.packageManager
            val waInstalled = runCatching {
                val test = Intent(baseIntent).setPackage("com.whatsapp")
                test.resolveActivity(pm) != null
            }.getOrDefault(false)
            val w4bInstalled = runCatching {
                val test = Intent(baseIntent).setPackage("com.whatsapp.w4b")
                test.resolveActivity(pm) != null
            }.getOrDefault(false)

            when {
                waInstalled && !w4bInstalled -> {
                    baseIntent.setPackage("com.whatsapp")
                    runCatching { appContext.startActivity(baseIntent) }.onFailure {
                        baseIntent.setPackage(null)
                        val chooser = Intent.createChooser(baseIntent, chooserTitle).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        appContext.startActivity(chooser)
                    }
                }
                w4bInstalled && !waInstalled -> {
                    baseIntent.setPackage("com.whatsapp.w4b")
                    runCatching { appContext.startActivity(baseIntent) }.onFailure {
                        baseIntent.setPackage(null)
                        val chooser = Intent.createChooser(baseIntent, chooserTitle).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        appContext.startActivity(chooser)
                    }
                }
                else -> {
                    val chooser = Intent.createChooser(baseIntent, chooserTitle).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    appContext.startActivity(chooser)
                }
            }
        }
    }

    /**
     * Multi-page 1-tap Automatic Share for collapsed HD Stock Card PNG pages.
     * Uses ACTION_SEND for 1 page and ACTION_SEND_MULTIPLE + ClipData URI grants for 2+ pages,
     * copying the full caption to clipboard as backup and targeting WhatsApp when uniquely installed.
     */
    suspend fun shareAutoGridPagesToWhatsApp(
        pngFiles: List<File>,
        captionText: String,
        subject: String,
        chooserTitle: String = appContext.getString(R.string.daily_activity_share_chooser_title)
    ) {
        val validFiles = pngFiles.filter { it.exists() && it.length() > 0L }
        if (validFiles.isEmpty()) {
            withContext(Dispatchers.Main) {
                runCatching {
                    val cm = appContext.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText("Kartu Stok", captionText))
                }
                sharePlainText(subject, captionText)
            }
            return
        }
        if (validFiles.size == 1) {
            shareAutoGridToWhatsApp(
                gridPngFile = validFiles.first(),
                captionText = captionText,
                subject = subject,
                chooserTitle = chooserTitle
            )
            return
        }

        withContext(Dispatchers.Main) {
            runCatching {
                val cm = appContext.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("Kartu Stok", captionText))
            }

            val uris = ArrayList<Uri>(validFiles.size)
            validFiles.forEach { file ->
                uris.add(
                    FileProvider.getUriForFile(
                        appContext,
                        "${appContext.packageName}.fileprovider",
                        file
                    )
                )
            }

            val baseIntent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "image/png"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, captionText)
                val clip = ClipData.newUri(appContext.contentResolver, subject, uris.first())
                for (i in 1 until uris.size) {
                    clip.addItem(ClipData.Item(uris[i]))
                }
                clipData = clip
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            val pm = appContext.packageManager
            val waInstalled = runCatching {
                val test = Intent(baseIntent).setPackage("com.whatsapp")
                test.resolveActivity(pm) != null
            }.getOrDefault(false)
            val w4bInstalled = runCatching {
                val test = Intent(baseIntent).setPackage("com.whatsapp.w4b")
                test.resolveActivity(pm) != null
            }.getOrDefault(false)

            when {
                waInstalled && !w4bInstalled -> {
                    baseIntent.setPackage("com.whatsapp")
                    runCatching { appContext.startActivity(baseIntent) }.onFailure {
                        baseIntent.setPackage(null)
                        val chooser = Intent.createChooser(baseIntent, chooserTitle).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        appContext.startActivity(chooser)
                    }
                }
                w4bInstalled && !waInstalled -> {
                    baseIntent.setPackage("com.whatsapp.w4b")
                    runCatching { appContext.startActivity(baseIntent) }.onFailure {
                        baseIntent.setPackage(null)
                        val chooser = Intent.createChooser(baseIntent, chooserTitle).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        appContext.startActivity(chooser)
                    }
                }
                else -> {
                    val chooser = Intent.createChooser(baseIntent, chooserTitle).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    appContext.startActivity(chooser)
                }
            }
        }
    }

    suspend fun shareExportedFile(
        file: File,
        mimeType: String,
        subject: String,
        chooserTitle: String = appContext.getString(R.string.share_report_chooser_title)
    ) = withContext(Dispatchers.Main) {
        val uri = FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        appContext.startActivity(chooser)
    }

    suspend fun shareExportedFiles(
        files: List<File>,
        mimeType: String,
        subject: String,
        chooserTitle: String = appContext.getString(R.string.share_report_chooser_title)
    ) = withContext(Dispatchers.Main) {
        if (files.isEmpty()) return@withContext
        if (files.size == 1) {
            shareExportedFile(
                file = files.first(),
                mimeType = mimeType,
                subject = subject,
                chooserTitle = chooserTitle
            )
            return@withContext
        }
        val uris = ArrayList<Uri>(files.size)
        files.forEach { file ->
            uris.add(
                FileProvider.getUriForFile(
                    appContext,
                    "${appContext.packageName}.fileprovider",
                    file
                )
            )
        }
        val shareIntent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = mimeType
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            val clip = ClipData.newUri(appContext.contentResolver, subject, uris.first())
            for (i in 1 until uris.size) {
                clip.addItem(ClipData.Item(uris[i]))
            }
            clipData = clip
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        appContext.startActivity(chooser)
    }

    private fun escapeCsv(value: String): String {
        return if (value.any { it == '"' || it == ',' || it == '\n' || it == ';' }) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }

    private fun queryFileMeta(uri: Uri): Pair<String, Long> {
        var name = uri.lastPathSegment?.substringAfterLast('/') ?: "file_data.csv"
        var size = 0L
        appContext.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (cursor.moveToFirst()) {
                if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                    name = cursor.getString(nameIdx)
                }
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                    size = cursor.getLong(sizeIdx)
                }
            }
        }
        return name to size
    }

    // ── Android Share Receiver Staging & Import Pipeline ─────────────────────

    private fun getShareStagingDir(): File = File(appContext.cacheDir, "share_staging").apply { mkdirs() }

    suspend fun stageAndClassifySharedUris(
        uris: List<Uri>,
        fallbackMimeType: String?
    ): List<StagedShareItem> = withContext(Dispatchers.IO) {
        val stagingDir = getShareStagingDir()
        uris.mapIndexed { idx, uri ->
            val (rawName, queriedSize) = runCatching { queryFileMeta(uri) }
                .getOrDefault("lampiran_${idx + 1}" to 0L)
            val resolvedMime = runCatching { appContext.contentResolver.getType(uri) }
                .getOrNull()
                ?.takeIf { it.isNotBlank() && it != "*/*" }
                ?: fallbackMimeType.orEmpty()
            val safeName = ensureDisplayNameExtension(rawName, resolvedMime, idx)
            val ext = safeName.substringAfterLast('.', "bin").lowercase(Locale.ROOT)
                .filter { it.isLetterOrDigit() }.ifBlank { "bin" }
            val stagedFile = File(stagingDir, "share_${System.currentTimeMillis()}_${idx}_${UUID.randomUUID().toString().take(6)}.$ext")

            try {
                appContext.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(stagedFile).use { output ->
                        input.copyTo(output, bufferSize = 32 * 1024)
                    }
                } ?: throw IllegalArgumentException("Tidak dapat membaca konten file yang dibagikan.")

                val actualSize = if (stagedFile.length() > 0L) stagedFile.length() else queriedSize
                val headBuf = ByteArray(4096)
                val headRead = stagedFile.inputStream().use { it.read(headBuf) }.coerceAtLeast(0)
                val headBytes = headBuf.copyOf(headRead)

                val isXlsxCandidate = safeName.lowercase(Locale.ROOT).endsWith(".xlsx") ||
                    (ShareReceiverEngine.isZipMagic(headBytes) && (resolvedMime.contains("spreadsheet") || resolvedMime.contains("excel")))

                val xlsxHeaders = if (isXlsxCandidate) {
                    runCatching {
                        val rows = M245LargeDataEngine.peekXlsxRows(stagedFile, maxRows = 15)
                        val headerHint = Regex("faktur|tanggal|outlet|produk|pcode|sku|salesman|qty|pelanggan|subbrand|kemasan", RegexOption.IGNORE_CASE)
                        rows.firstOrNull { r -> r.any { headerHint.containsMatchIn(it) } }
                            ?: rows.firstOrNull { r -> r.any { it.isNotBlank() } }
                            ?: emptyList()
                    }.getOrDefault(emptyList())
                } else {
                    emptyList()
                }

                val sampleText = if (!ShareReceiverEngine.isSqliteMagic(headBytes) &&
                    !ShareReceiverEngine.isImageMagic(headBytes) &&
                    !ShareReceiverEngine.isZipMagic(headBytes) &&
                    !ShareReceiverEngine.isLegacyOleXlsMagic(headBytes)
                ) {
                    headBytes.toString(Charsets.UTF_8)
                } else {
                    ""
                }

                val classification = ShareReceiverEngine.classifyFileSignature(
                    displayName = safeName,
                    mimeType = resolvedMime,
                    headBytes = headBytes,
                    sampleText = sampleText,
                    tabularHeaders = xlsxHeaders
                )

                StagedShareItem(
                    id = stagedFile.name,
                    displayName = safeName,
                    stagedFilePath = stagedFile.absolutePath,
                    mimeType = resolvedMime,
                    sizeBytes = actualSize,
                    detectedKind = classification.detectedKind,
                    selectedTarget = classification.defaultTarget,
                    previewSubtitle = classification.previewSubtitle,
                    isSupported = classification.isSupported,
                    errorReason = classification.errorReason
                )
            } catch (e: Exception) {
                runCatching { stagedFile.delete() }
                StagedShareItem(
                    id = "err_${System.currentTimeMillis()}_$idx",
                    displayName = safeName,
                    stagedFilePath = "",
                    mimeType = resolvedMime,
                    sizeBytes = queriedSize,
                    detectedKind = ShareDetectedKind.UNSUPPORTED,
                    selectedTarget = ShareImportTarget.UNSUPPORTED,
                    previewSubtitle = "Gagal membaca file dari aplikasi pengirim",
                    isSupported = false,
                    errorReason = e.localizedMessage ?: "Izin akses file ditolak atau file rusak."
                )
            }
        }
    }

    suspend fun inspectStagedDatabaseFile(
        stagedFile: File,
        displayName: String
    ): DbImportInspection = withContext(Dispatchers.IO) {
        require(stagedFile.exists()) { "File database sementara tidak tersedia." }
        val tempDir = File(appContext.cacheDir, "db_imports").apply { mkdirs() }
        val ext = displayName.substringAfterLast('.', "db").lowercase(Locale.ROOT)
            .filter { it.isLetterOrDigit() }.ifBlank { "db" }
        val inspectCopy = File(tempDir, "share_inspect_${System.currentTimeMillis()}.$ext")
        stagedFile.copyTo(inspectCopy, overwrite = true)
        try {
            M245DatabaseTransferEngine.inspectFile(inspectCopy, displayName, inspectCopy.length())
        } catch (e: Exception) {
            runCatching { inspectCopy.delete() }
            throw e
        }
    }

    suspend fun importStagedProductMasterFile(
        stagedFile: File,
        displayName: String
    ): ImportSummary = withContext(Dispatchers.IO) {
        require(stagedFile.exists()) { "File produk sementara '$displayName' tidak ditemukan." }
        val parsed = stagedFile.inputStream().use { stream ->
            M245ProductParser.parseStream(displayName, stream)
        }
        parsed.products.chunked(500).forEach { chunk ->
            dao.upsertProductMasters(chunk)
        }
        runCatching { rebuildRollupTables() }
        ImportSummary(
            fileName = displayName,
            fileType = "PRODUK",
            rowCount = parsed.products.size,
            errors = parsed.errors
        )
    }

    suspend fun importStagedDynamicKpiTemplateFile(stagedFile: File): Int = withContext(Dispatchers.IO) {
        require(stagedFile.exists()) { "File template KPI sementara tidak ditemukan." }
        val raw = stagedFile.readText(Charsets.UTF_8)
        val imported = DynamicKpiRuleEngine.importRulesFromJson(raw)
        if (imported.isEmpty()) {
            throw IllegalArgumentException("File JSON tidak memuat aturan Studio KPI Dinamis yang valid.")
        }
        val now = System.currentTimeMillis()
        imported.forEachIndexed { idx, rule ->
            dao.upsertSettingConfig(DynamicKpiRuleEngine.toEntity(rule.copy(updatedAt = now + idx)))
        }
        imported.size
    }

    suspend fun copyStagedPhotoToDailyActivity(stagedFile: File): String = withContext(Dispatchers.IO) {
        require(stagedFile.exists() && stagedFile.length() > 0L) { "Foto sementara tidak ditemukan." }
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(stagedFile.absolutePath, boundsOpts)
        val sampleSize = computeInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, 1280)
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = BitmapFactory.decodeFile(stagedFile.absolutePath, decodeOpts)
            ?: throw IllegalArgumentException("Format foto tidak didukung.")
        val scaled = scaleDownIfNeeded(decoded, 1280)
        val outFile = File(getDailyActivityPhotosDir(), "daily_share_${System.currentTimeMillis()}_${(100..999).random()}.jpg")
        FileOutputStream(outFile).use { fos ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 82, fos)
        }
        if (scaled !== decoded) decoded.recycle()
        scaled.recycle()
        outFile.absolutePath
    }

    suspend fun copyStagedPhotoToSurvey(stagedFile: File): String = withContext(Dispatchers.IO) {
        require(stagedFile.exists() && stagedFile.length() > 0L) { "Foto sementara tidak ditemukan." }
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(stagedFile.absolutePath, boundsOpts)
        val sampleSize = computeInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, 1280)
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = BitmapFactory.decodeFile(stagedFile.absolutePath, decodeOpts)
            ?: throw IllegalArgumentException("Format foto tidak didukung.")
        val scaled = scaleDownIfNeeded(decoded, 1280)
        val outFile = File(getSurveyPhotosDir(), "survey_share_${System.currentTimeMillis()}.jpg")
        FileOutputStream(outFile).use { fos ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 82, fos)
        }
        if (scaled !== decoded) decoded.recycle()
        scaled.recycle()
        outFile.absolutePath
    }

    fun cleanupStagedShareFiles(paths: List<String>) {
        paths.forEach { path ->
            if (path.isNotBlank()) {
                runCatching {
                    val f = File(path)
                    if (f.exists() && f.parentFile?.name == "share_staging") {
                        f.delete()
                    }
                }
            }
        }
    }

    private fun ensureDisplayNameExtension(rawName: String, mimeType: String, index: Int): String {
        val clean = rawName.trim().ifBlank { "file_kiriman_${index + 1}" }
        if (clean.contains('.')) return clean
        val lowerMime = mimeType.lowercase(Locale.ROOT)
        val guessedExt = when {
            lowerMime.contains("spreadsheetml") -> "xlsx"
            lowerMime.contains("csv") -> "csv"
            lowerMime.contains("tab-separated") -> "tsv"
            lowerMime.contains("json") -> "json"
            lowerMime.contains("sql") && !lowerMime.contains("sqlite") -> "sql"
            lowerMime.contains("sqlite") -> "db"
            lowerMime.startsWith("image/png") -> "png"
            lowerMime.startsWith("image/webp") -> "webp"
            lowerMime.startsWith("image/") -> "jpg"
            lowerMime.startsWith("text/") -> "txt"
            else -> ""
        }
        return if (guessedExt.isNotBlank()) "$clean.$guessedExt" else clean
    }
}
