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
import com.example.data.local.OutletFollowUpEntity
import com.example.data.local.OutletMasterEntity
import com.example.data.local.ProductMasterEntity
import com.example.data.local.RayonAliasEntity
import com.example.data.local.SalesmanReportLogEntity
import com.example.data.local.SettingConfigEntity
import com.example.data.local.StockCardEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.UploadedFileEntity
import com.example.data.parser.DemoDataGenerator
import com.example.data.parser.M245DatabaseTransferEngine
import com.example.data.parser.M245Parser
import com.example.data.parser.M245ProductParser
import com.example.data.parser.ParseError
import com.example.data.parser.ParsedFilePayload
import com.example.domain.AppThemeMode
import com.example.domain.DbImportCategory
import com.example.domain.DbImportInspection
import com.example.domain.DbImportMode
import com.example.domain.DbSourceFormat
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

data class ImportSummary(
    val fileName: String,
    val fileType: String,
    val rowCount: Int,
    val errors: List<ParseError>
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

    val sharedDatasetFlow: kotlinx.coroutines.flow.StateFlow<SharedDatasetSnapshot>
        get() {
            M245SharedDatasetCache.ensureStarted(dao)
            return M245SharedDatasetCache.snapshot
        }

    suspend fun importDocumentUri(uri: Uri): ImportSummary = withContext(Dispatchers.IO) {
        val (displayName, sizeBytes) = queryFileMeta(uri)
        val text = appContext.contentResolver.openInputStream(uri)?.use { stream ->
            BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).readText()
        } ?: throw IllegalArgumentException("Gagal membuka file $displayName")

        persistParsedText(
            fileName = displayName,
            text = text,
            sizeBytes = if (sizeBytes > 0L) sizeBytes else text.toByteArray(Charsets.UTF_8).size.toLong()
        )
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
                ImportSummary(fileName, "LBP+DMP", payload.rows.size + payload.outlets.size, payload.errors)
            }
        }
    }

    suspend fun removeFile(fileName: String) = withContext(Dispatchers.IO) {
        dao.removeFileCompletely(fileName)
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        dao.clearAllData()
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
        if (lower.endsWith(".db") || lower.endsWith(".sqlite") || lower.endsWith(".sqlite3")) {
            return@withContext true
        }
        val head = ByteArray(64)
        val read = appContext.contentResolver.openInputStream(uri)?.use { it.read(head) } ?: 0
        if (read <= 0) return@withContext false
        val slice = head.copyOf(read)
        M245DatabaseTransferEngine.isSqliteHeader(slice) ||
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
        val fileName = "m245_backup_$stamp.db"
        val outFile = File(getExportsDir(), fileName)

        M245DatabaseTransferEngine.exportStandaloneSqliteDb(
            outFile = outFile,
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

        val log = DbTransferLogEntity(
            direction = "EXPORT",
            fileName = fileName,
            sourceFormat = DbSourceFormat.SQLITE_M245.code,
            transferMode = "BACKUP",
            transactionCount = transactions.size,
            outletCount = outlets.size,
            settingCount = settings.size,
            configCount = configs.size,
            sizeBytes = outFile.length(),
            createdAt = System.currentTimeMillis()
        )
        dao.insertDbTransferLog(log)

        shareExportedFile(
            file = outFile,
            mimeType = "application/x-sqlite3",
            subject = fileName,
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
}
