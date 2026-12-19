package com.example.data.parser

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import com.example.data.local.AppSettingEntity
import com.example.data.local.CompetitorSurveyEntity
import com.example.data.local.DailyActivityCategoryEntity
import com.example.data.local.DailyActivityEntity
import com.example.data.local.DbTransferLogEntity
import com.example.data.local.FilterPresetEntity
import com.example.data.local.InsightActionEntity
import com.example.data.local.OutletFollowUpEntity
import com.example.data.local.OutletMasterEntity
import com.example.data.local.ProductMasterEntity
import com.example.data.local.RayonAliasEntity
import com.example.data.local.SalesmanReportLogEntity
import com.example.data.local.SettingConfigEntity
import com.example.data.local.StockCardEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.UploadedFileEntity
import com.example.domain.DbImportCategory
import com.example.domain.DbImportInspection
import com.example.domain.DbSourceFormat
import com.example.domain.DbTransferPayload
import com.example.domain.M245AnalyticsEngine
import com.example.domain.M245Formatters
import java.io.File
import java.util.Locale
import kotlin.math.abs
import org.json.JSONArray
import org.json.JSONObject

/**
 * Mesin Inspeksi, Impor, dan Ekspor Database M245 lintas perangkat:
 * - SQLite biner (.db/.sqlite/.sqlite3) skema M245 Android/Desktop/Web LAN
 * - SQLite eksternal dengan deteksi tabel & alias kolom LBP/DMP otomatis
 * - Backup JSON M245 (rows/transactions, outletMaster, files, appSettings, settingConfigs)
 * - Ekspor 1 file SQLite mandiri (journal_mode = DELETE) tanpa file -wal/-shm
 */
object M245DatabaseTransferEngine {

    private val SQLITE_MAGIC = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)
    private val nonAlphaNum = Regex("[^a-z0-9]")
    private val dmyRegex = Regex("^(\\d{1,2})[/\\-.](\\d{1,2})[/\\-.](\\d{2,4})")
    private val ymdRegex = Regex("^(\\d{4})[/\\-.](\\d{1,2})[/\\-.](\\d{1,2})")

    fun isSqliteHeader(headerBytes: ByteArray): Boolean {
        if (headerBytes.size < SQLITE_MAGIC.size) return false
        for (i in SQLITE_MAGIC.indices) {
            if (headerBytes[i] != SQLITE_MAGIC[i]) return false
        }
        return true
    }

    fun isJsonSnapshotPrefix(headerBytes: ByteArray): Boolean {
        val text = headerBytes.toString(Charsets.UTF_8).trimStart('\uFEFF', ' ', '\t', '\r', '\n')
        return text.startsWith("{")
    }

    fun inspectFile(tempFile: File, displayName: String, sizeBytes: Long): DbImportInspection {
        val head = ByteArray(1024)
        val readCount = tempFile.inputStream().use { it.read(head) }.coerceAtLeast(0)
        val slice = head.copyOf(readCount)
        val lowerName = displayName.lowercase(Locale.ROOT)
        val headText = slice.toString(Charsets.UTF_8)

        return when {
            M245LargeDataEngine.isZipHeader(slice) && !lowerName.endsWith(".xlsx") -> {
                val extractDir = tempFile.parentFile ?: tempFile.absoluteFile.parentFile
                val (extracted, _) = M245LargeDataEngine.extractBackupFromZip(tempFile, extractDir)
                runCatching { tempFile.delete() }
                inspectFile(extracted, displayName, sizeBytes)
            }
            isSqliteHeader(slice) -> inspectSqliteFile(tempFile, displayName, sizeBytes)
            lowerName.endsWith(".sql") || com.example.domain.ShareReceiverEngine.isSqlDumpContent(headText) -> {
                val sandboxDb = File(
                    tempFile.parentFile ?: tempFile.absoluteFile.parentFile,
                    "sql_sandbox_${System.currentTimeMillis()}.db"
                )
                materializeSqlDumpToSandboxSqlite(tempFile, sandboxDb)
                // Clean up original .sql temp file now that sandbox SQLite holds the materialized tables
                runCatching { tempFile.delete() }
                inspectSqliteFile(sandboxDb, displayName, sizeBytes)
            }
            isJsonSnapshotPrefix(slice) -> inspectJsonBackupFile(tempFile, displayName, sizeBytes)
            else -> throw IllegalArgumentException(
                "File '$displayName' bukan database SQLite (.db/.sqlite), Backup ZIP (.zip), Dump SQL (.sql), maupun Backup JSON M245 yang valid."
            )
        }
    }

    private fun materializeSqlDumpToSandboxSqlite(sqlFile: File, targetDbFile: File) {
        if (targetDbFile.exists()) targetDbFile.delete()
        val sqlText = sqlFile.readText(Charsets.UTF_8).removePrefix("\uFEFF")
        val statements = com.example.domain.ShareReceiverEngine.splitSqlStatements(sqlText)
        val allowed = statements.filter { com.example.domain.ShareReceiverEngine.isAllowedRestoreSqlStatement(it) }
        if (allowed.isEmpty()) {
            throw IllegalArgumentException("File SQL tidak berisi perintah CREATE TABLE atau INSERT INTO yang valid.")
        }
        val db = SQLiteDatabase.openOrCreateDatabase(targetDbFile, null)
        var executedCount = 0
        try {
            db.beginTransaction()
            try {
                for (stmt in allowed) {
                    runCatching {
                        db.execSQL(stmt)
                        executedCount++
                    }
                }
                if (executedCount == 0) {
                    throw IllegalArgumentException("Gagal mengeksekusi perintah SQL pada file dump.")
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        } catch (e: Exception) {
            runCatching { db.close() }
            runCatching { targetDbFile.delete() }
            throw e
        } finally {
            if (db.isOpen) runCatching { db.close() }
        }
    }

    fun readPayload(
        inspection: DbImportInspection,
        categories: Set<DbImportCategory>
    ): DbTransferPayload {
        val file = File(inspection.tempFilePath)
        require(file.exists()) { "File sementara impor sudah tidak tersedia. Silakan pilih ulang file DB." }
        return when (inspection.format) {
            DbSourceFormat.SQLITE_M245, DbSourceFormat.SQLITE_EXTERNAL ->
                readSqlitePayload(file, inspection, categories)
            DbSourceFormat.JSON_SNAPSHOT ->
                readJsonPayload(file, inspection.displayName, categories)
        }
    }

    fun exportStandaloneSqliteDb(
        outFile: File,
        files: List<UploadedFileEntity>,
        transactions: List<TransactionEntity>,
        outlets: List<OutletMasterEntity>,
        settings: List<AppSettingEntity>,
        configs: List<SettingConfigEntity>,
        logs: List<DbTransferLogEntity>,
        outletFollowUps: List<OutletFollowUpEntity> = emptyList(),
        competitorSurveys: List<CompetitorSurveyEntity> = emptyList(),
        insightActions: List<InsightActionEntity> = emptyList(),
        filterPresets: List<FilterPresetEntity> = emptyList(),
        salesmanReportLogs: List<SalesmanReportLogEntity> = emptyList(),
        rayonAliases: List<RayonAliasEntity> = emptyList(),
        dailyActivities: List<DailyActivityEntity> = emptyList(),
        dailyActivityCategories: List<DailyActivityCategoryEntity> = emptyList(),
        productMaster: List<ProductMasterEntity> = emptyList(),
        stockCards: List<StockCardEntity> = emptyList()
    ) {
        outFile.parentFile?.mkdirs()
        if (outFile.exists()) outFile.delete()
        File("${outFile.absolutePath}-wal").delete()
        File("${outFile.absolutePath}-shm").delete()
        File("${outFile.absolutePath}-journal").delete()

        val db = SQLiteDatabase.openOrCreateDatabase(outFile, null)
        try {
            db.rawQuery("PRAGMA journal_mode=DELETE", null).use { it.moveToFirst() }
            db.beginTransaction()
            try {
                createM245Schema(db)

                files.forEach { f ->
                    db.insertWithOnConflict(
                        "uploaded_files",
                        null,
                        ContentValues().apply {
                            put("fileName", f.fileName)
                            put("fileType", f.fileType)
                            put("sizeBytes", f.sizeBytes)
                            put("rowCount", f.rowCount)
                            put("errorCount", f.errorCount)
                            put("monthsCsv", f.monthsCsv)
                            put("uploadedAt", f.uploadedAt)
                        },
                        SQLiteDatabase.CONFLICT_REPLACE
                    )
                }

                if (transactions.isNotEmpty()) {
                    val txStmt = db.compileStatement(
                        """
                        INSERT INTO transactions (
                            fileName, day, periode, week, invoice, tt, salesman, salesTeam,
                            rayon, outletNo, outlet, outletKey, tipe, pcode, product, kemasan,
                            cartonFactor, subbrand, divisi, qty, netQty, qtyCarton, netCarton,
                            amount, disc, disc1kh, pro, total, channel, kabupaten, kecamatan, kelurahan
                        ) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
                        """.trimIndent()
                    )
                    try {
                        for (t in transactions) {
                            txStmt.clearBindings()
                            txStmt.bindString(1, t.fileName)
                            txStmt.bindString(2, t.day)
                            txStmt.bindString(3, t.periode)
                            txStmt.bindString(4, t.week)
                            txStmt.bindString(5, t.invoice)
                            txStmt.bindString(6, t.tt)
                            txStmt.bindString(7, t.salesman)
                            txStmt.bindString(8, t.salesTeam)
                            txStmt.bindString(9, t.rayon)
                            txStmt.bindString(10, t.outletNo)
                            txStmt.bindString(11, t.outlet)
                            txStmt.bindString(12, t.outletKey)
                            txStmt.bindString(13, t.tipe)
                            txStmt.bindString(14, t.pcode)
                            txStmt.bindString(15, t.product)
                            txStmt.bindString(16, t.kemasan)
                            txStmt.bindDouble(17, t.cartonFactor)
                            txStmt.bindString(18, t.subbrand)
                            txStmt.bindString(19, t.divisi)
                            txStmt.bindDouble(20, t.qty)
                            txStmt.bindDouble(21, t.netQty)
                            txStmt.bindDouble(22, t.qtyCarton)
                            txStmt.bindDouble(23, t.netCarton)
                            txStmt.bindDouble(24, t.amount)
                            txStmt.bindDouble(25, t.disc)
                            txStmt.bindDouble(26, t.disc1kh)
                            txStmt.bindDouble(27, t.pro)
                            txStmt.bindDouble(28, t.total)
                            txStmt.bindString(29, t.channel)
                            txStmt.bindString(30, t.kabupaten)
                            txStmt.bindString(31, t.kecamatan)
                            txStmt.bindString(32, t.kelurahan)
                            txStmt.executeInsert()
                        }
                    } finally {
                        txStmt.close()
                    }
                }

                outlets.forEach { o ->
                    db.insertWithOnConflict(
                        "outlet_master",
                        null,
                        ContentValues().apply {
                            put("outletKey", o.outletKey)
                            put("fileName", o.fileName)
                            put("outletNo", o.outletNo)
                            put("outlet", o.outlet)
                            put("rayon", o.rayon)
                            put("kabupaten", o.kabupaten)
                            put("kecamatan", o.kecamatan)
                            put("kelurahan", o.kelurahan)
                            put("tipe", o.tipe)
                            put("grup", o.grup)
                            put("channel", o.channel)
                            put("salesman", o.salesman)
                            put("salesTeam", o.salesTeam)
                            put("kreditLimit", o.kreditLimit)
                        },
                        SQLiteDatabase.CONFLICT_REPLACE
                    )
                }

                settings.forEach { s ->
                    db.insertWithOnConflict(
                        "app_settings",
                        null,
                        ContentValues().apply {
                            put("settingKey", s.settingKey)
                            put("settingValue", s.settingValue)
                        },
                        SQLiteDatabase.CONFLICT_REPLACE
                    )
                }

                configs.forEach { c ->
                    db.insertWithOnConflict(
                        "setting_configs",
                        null,
                        ContentValues().apply {
                            put("configId", c.configId)
                            put("moduleKey", c.moduleKey)
                            put("periodKey", c.periodKey)
                            put("title", c.title)
                            put("isActive", if (c.isActive) 1 else 0)
                            put("startDate", c.startDate)
                            put("endDate", c.endDate)
                            put("payloadJson", c.payloadJson)
                            put("updatedAt", c.updatedAt)
                        },
                        SQLiteDatabase.CONFLICT_REPLACE
                    )
                }

                logs.forEach { l ->
                    db.insert(
                        "db_transfer_logs",
                        null,
                        ContentValues().apply {
                            put("direction", l.direction)
                            put("fileName", l.fileName)
                            put("sourceFormat", l.sourceFormat)
                            put("transferMode", l.transferMode)
                            put("transactionCount", l.transactionCount)
                            put("outletCount", l.outletCount)
                            put("settingCount", l.settingCount)
                            put("configCount", l.configCount)
                            put("sizeBytes", l.sizeBytes)
                            put("createdAt", l.createdAt)
                        }
                    )
                }

                outletFollowUps.forEach { f ->
                    db.insertWithOnConflict(
                        "outlet_followups",
                        null,
                        ContentValues().apply {
                            put("outletKey", f.outletKey)
                            put("outletNo", f.outletNo)
                            put("outletName", f.outletName)
                            put("salesman", f.salesman)
                            put("status", f.status)
                            put("isPriority", if (f.isPriority) 1 else 0)
                            put("note", f.note)
                            put("nextVisitDate", f.nextVisitDate)
                            put("updatedAt", f.updatedAt)
                        },
                        SQLiteDatabase.CONFLICT_REPLACE
                    )
                }

                competitorSurveys.forEach { cs ->
                    db.insert(
                        "competitor_surveys",
                        null,
                        ContentValues().apply {
                            put("surveyDate", cs.surveyDate)
                            put("outletKey", cs.outletKey)
                            put("outletNo", cs.outletNo)
                            put("outletName", cs.outletName)
                            put("salesman", cs.salesman)
                            put("rayon", cs.rayon)
                            put("kabupaten", cs.kabupaten)
                            put("competitorBrand", cs.competitorBrand)
                            put("competitorProduct", cs.competitorProduct)
                            put("ownProductRef", cs.ownProductRef)
                            put("competitorPrice", cs.competitorPrice)
                            put("ownPrice", cs.ownPrice)
                            put("priceUnit", cs.priceUnit)
                            put("promoType", cs.promoType)
                            put("promoDetail", cs.promoDetail)
                            put("stockStatus", cs.stockStatus)
                            put("shelfVisibility", cs.shelfVisibility)
                            put("threatLevel", cs.threatLevel)
                            put("notes", cs.notes)
                            put("photoPath", cs.photoPath)
                            if (cs.gpsLat != null) put("gpsLat", cs.gpsLat) else putNull("gpsLat")
                            if (cs.gpsLng != null) put("gpsLng", cs.gpsLng) else putNull("gpsLng")
                            if (cs.gpsAccuracyMeters != null) put("gpsAccuracyMeters", cs.gpsAccuracyMeters) else putNull("gpsAccuracyMeters")
                            if (cs.gpsAltitudeMeters != null) put("gpsAltitudeMeters", cs.gpsAltitudeMeters) else putNull("gpsAltitudeMeters")
                            if (cs.compassDegrees != null) put("compassDegrees", cs.compassDegrees) else putNull("compassDegrees")
                            put("gpsAddress", cs.gpsAddress)
                            put("gpsCapturedAt", cs.gpsCapturedAt)
                            put("createdAt", cs.createdAt)
                            put("updatedAt", cs.updatedAt)
                        }
                    )
                }

                insightActions.forEach { ia ->
                    db.insertWithOnConflict(
                        "insight_actions",
                        null,
                        ContentValues().apply {
                            put("insightKey", ia.insightKey)
                            put("category", ia.category)
                            put("severity", ia.severity)
                            put("title", ia.title)
                            put("status", ia.status)
                            put("note", ia.note)
                            put("updatedAt", ia.updatedAt)
                        },
                        SQLiteDatabase.CONFLICT_REPLACE
                    )
                }

                filterPresets.forEach { fp ->
                    db.insertWithOnConflict(
                        "filter_presets",
                        null,
                        ContentValues().apply {
                            put("presetId", fp.presetId)
                            put("name", fp.name)
                            put("isLastUsed", if (fp.isLastUsed) 1 else 0)
                            put("payloadJson", fp.payloadJson)
                            put("activeCount", fp.activeCount)
                            put("createdAt", fp.createdAt)
                            put("updatedAt", fp.updatedAt)
                        },
                        SQLiteDatabase.CONFLICT_REPLACE
                    )
                }

                salesmanReportLogs.forEach { sr ->
                    db.insert(
                        "salesman_report_logs",
                        null,
                        ContentValues().apply {
                            put("scopeType", sr.scopeType)
                            put("salesmanName", sr.salesmanName)
                            put("reportFormat", sr.reportFormat)
                            put("title", sr.title)
                            put("periodSummary", sr.periodSummary)
                            put("sectionsCsv", sr.sectionsCsv)
                            put("supervisorNote", sr.supervisorNote)
                            put("omsetValue", sr.omsetValue)
                            put("cartonValue", sr.cartonValue)
                            put("oaCount", sr.oaCount)
                            put("notYetCount", sr.notYetCount)
                            put("createdAt", sr.createdAt)
                        }
                    )
                }

                rayonAliases.forEach { ra ->
                    db.insertWithOnConflict(
                        "rayon_aliases",
                        null,
                        ContentValues().apply {
                            put("rawKey", ra.rawKey)
                            put("rawLabel", ra.rawLabel)
                            put("canonicalRayon", ra.canonicalRayon)
                            put("note", ra.note)
                            put("updatedAt", ra.updatedAt)
                        },
                        SQLiteDatabase.CONFLICT_REPLACE
                    )
                }

                dailyActivityCategories.forEach { cat ->
                    db.insertWithOnConflict(
                        "daily_activity_categories",
                        null,
                        ContentValues().apply {
                            put("code", cat.code)
                            put("label", cat.label)
                            put("colorTone", cat.colorTone)
                            put("createdAt", cat.createdAt)
                        },
                        SQLiteDatabase.CONFLICT_REPLACE
                    )
                }

                dailyActivities.forEach { act ->
                    db.insert(
                        "daily_activities",
                        null,
                        ContentValues().apply {
                            put("activityDate", act.activityDate)
                            put("activityTime", act.activityTime)
                            put("categoryCode", act.categoryCode)
                            put("categoryLabel", act.categoryLabel)
                            put("title", act.title)
                            put("details", act.details)
                            put("resultText", act.resultText)
                            put("resultStatus", act.resultStatus)
                            put("salesman", act.salesman)
                            put("outletKey", act.outletKey)
                            put("outletName", act.outletName)
                            put("outletChannel", act.outletChannel)
                            put("rayon", act.rayon)
                            put("resultOutcome", act.resultOutcome)
                            put("orderItemsJson", act.orderItemsJson)
                            put("billingTargetAmount", act.billingTargetAmount)
                            put("billingCollectedAmount", act.billingCollectedAmount)
                            put("billingStatus", act.billingStatus)
                            if (act.gpsLat != null) put("gpsLat", act.gpsLat) else putNull("gpsLat")
                            if (act.gpsLng != null) put("gpsLng", act.gpsLng) else putNull("gpsLng")
                            if (act.gpsAccuracyMeters != null) put("gpsAccuracyMeters", act.gpsAccuracyMeters) else putNull("gpsAccuracyMeters")
                            if (act.gpsAltitudeMeters != null) put("gpsAltitudeMeters", act.gpsAltitudeMeters) else putNull("gpsAltitudeMeters")
                            if (act.compassDegrees != null) put("compassDegrees", act.compassDegrees) else putNull("compassDegrees")
                            put("gpsAddress", act.gpsAddress)
                            put("gpsCapturedAt", act.gpsCapturedAt)
                            put("photoPathsJson", act.photoPathsJson)
                            put("photoMetaJson", act.photoMetaJson)
                            put("createdAt", act.createdAt)
                            put("updatedAt", act.updatedAt)
                        }
                    )
                }

                productMaster.forEach { pm ->
                    db.insertWithOnConflict(
                        "product_master",
                        null,
                        ContentValues().apply {
                            put("pcode", pm.pcode)
                            put("productName", pm.productName)
                            put("divisi", pm.divisi)
                            put("subbrand", pm.subbrand)
                            put("kemasan", pm.kemasan)
                            put("unit", pm.unit)
                            put("isiPerCarton", pm.isiPerCarton)
                            put("priceCarton", pm.priceCarton)
                            put("sourceFile", pm.sourceFile)
                            put("updatedAt", pm.updatedAt)
                        },
                        SQLiteDatabase.CONFLICT_REPLACE
                    )
                }

                stockCards.forEach { sc ->
                    db.insert(
                        "stock_cards",
                        null,
                        ContentValues().apply {
                            put("visitDate", sc.visitDate)
                            put("visitTime", sc.visitTime)
                            put("outletKey", sc.outletKey)
                            put("outletNo", sc.outletNo)
                            put("outletName", sc.outletName)
                            put("outletType", sc.outletType)
                            put("salesman", sc.salesman)
                            put("rayon", sc.rayon)
                            put("kabupaten", sc.kabupaten)
                            put("itemsJson", sc.itemsJson)
                            if (sc.gpsLat != null) put("gpsLat", sc.gpsLat) else putNull("gpsLat")
                            if (sc.gpsLng != null) put("gpsLng", sc.gpsLng) else putNull("gpsLng")
                            if (sc.gpsAccuracyMeters != null) put("gpsAccuracyMeters", sc.gpsAccuracyMeters) else putNull("gpsAccuracyMeters")
                            if (sc.gpsAltitudeMeters != null) put("gpsAltitudeMeters", sc.gpsAltitudeMeters) else putNull("gpsAltitudeMeters")
                            if (sc.compassDegrees != null) put("compassDegrees", sc.compassDegrees) else putNull("compassDegrees")
                            put("gpsAddress", sc.gpsAddress)
                            put("gpsCapturedAt", sc.gpsCapturedAt)
                            put("photoPathsJson", sc.photoPathsJson)
                            put("photoMetaJson", sc.photoMetaJson)
                            put("notes", sc.notes)
                            put("createdAt", sc.createdAt)
                            put("updatedAt", sc.updatedAt)
                        }
                    )
                }

                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        } finally {
            db.close()
        }
    }

    private fun createM245Schema(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `uploaded_files` (
                `fileName` TEXT NOT NULL PRIMARY KEY,
                `fileType` TEXT NOT NULL,
                `sizeBytes` INTEGER NOT NULL,
                `rowCount` INTEGER NOT NULL,
                `errorCount` INTEGER NOT NULL,
                `monthsCsv` TEXT NOT NULL,
                `uploadedAt` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `transactions` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `fileName` TEXT NOT NULL,
                `day` TEXT NOT NULL,
                `periode` TEXT NOT NULL,
                `week` TEXT NOT NULL,
                `invoice` TEXT NOT NULL,
                `tt` TEXT NOT NULL,
                `salesman` TEXT NOT NULL,
                `salesTeam` TEXT NOT NULL,
                `rayon` TEXT NOT NULL,
                `outletNo` TEXT NOT NULL,
                `outlet` TEXT NOT NULL,
                `outletKey` TEXT NOT NULL,
                `tipe` TEXT NOT NULL,
                `pcode` TEXT NOT NULL,
                `product` TEXT NOT NULL,
                `kemasan` TEXT NOT NULL,
                `cartonFactor` REAL NOT NULL,
                `subbrand` TEXT NOT NULL,
                `divisi` TEXT NOT NULL,
                `qty` REAL NOT NULL,
                `netQty` REAL NOT NULL,
                `qtyCarton` REAL NOT NULL,
                `netCarton` REAL NOT NULL,
                `amount` REAL NOT NULL,
                `disc` REAL NOT NULL,
                `disc1kh` REAL NOT NULL,
                `pro` REAL NOT NULL,
                `total` REAL NOT NULL,
                `channel` TEXT NOT NULL,
                `kabupaten` TEXT NOT NULL,
                `kecamatan` TEXT NOT NULL,
                `kelurahan` TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `outlet_master` (
                `outletKey` TEXT NOT NULL PRIMARY KEY,
                `fileName` TEXT NOT NULL,
                `outletNo` TEXT NOT NULL,
                `outlet` TEXT NOT NULL,
                `rayon` TEXT NOT NULL,
                `kabupaten` TEXT NOT NULL,
                `kecamatan` TEXT NOT NULL,
                `kelurahan` TEXT NOT NULL,
                `tipe` TEXT NOT NULL,
                `grup` TEXT NOT NULL,
                `channel` TEXT NOT NULL,
                `salesman` TEXT NOT NULL,
                `salesTeam` TEXT NOT NULL,
                `kreditLimit` REAL NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `app_settings` (
                `settingKey` TEXT NOT NULL PRIMARY KEY,
                `settingValue` TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `setting_configs` (
                `configId` TEXT NOT NULL PRIMARY KEY,
                `moduleKey` TEXT NOT NULL,
                `periodKey` TEXT NOT NULL,
                `title` TEXT NOT NULL,
                `isActive` INTEGER NOT NULL,
                `startDate` TEXT NOT NULL,
                `endDate` TEXT NOT NULL,
                `payloadJson` TEXT NOT NULL,
                `updatedAt` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `db_transfer_logs` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `direction` TEXT NOT NULL,
                `fileName` TEXT NOT NULL,
                `sourceFormat` TEXT NOT NULL,
                `transferMode` TEXT NOT NULL,
                `transactionCount` INTEGER NOT NULL,
                `outletCount` INTEGER NOT NULL,
                `settingCount` INTEGER NOT NULL,
                `configCount` INTEGER NOT NULL,
                `sizeBytes` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `outlet_followups` (
                `outletKey` TEXT NOT NULL PRIMARY KEY,
                `outletNo` TEXT NOT NULL,
                `outletName` TEXT NOT NULL,
                `salesman` TEXT NOT NULL,
                `status` TEXT NOT NULL,
                `isPriority` INTEGER NOT NULL,
                `note` TEXT NOT NULL,
                `nextVisitDate` TEXT NOT NULL,
                `updatedAt` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `competitor_surveys` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `surveyDate` TEXT NOT NULL,
                `outletKey` TEXT NOT NULL,
                `outletNo` TEXT NOT NULL,
                `outletName` TEXT NOT NULL,
                `salesman` TEXT NOT NULL,
                `rayon` TEXT NOT NULL,
                `kabupaten` TEXT NOT NULL,
                `competitorBrand` TEXT NOT NULL,
                `competitorProduct` TEXT NOT NULL,
                `ownProductRef` TEXT NOT NULL,
                `competitorPrice` REAL NOT NULL,
                `ownPrice` REAL NOT NULL,
                `priceUnit` TEXT NOT NULL,
                `promoType` TEXT NOT NULL,
                `promoDetail` TEXT NOT NULL,
                `stockStatus` TEXT NOT NULL,
                `shelfVisibility` TEXT NOT NULL,
                `threatLevel` TEXT NOT NULL,
                `notes` TEXT NOT NULL,
                `photoPath` TEXT NOT NULL,
                `gpsLat` REAL,
                `gpsLng` REAL,
                `gpsAccuracyMeters` REAL,
                `gpsAltitudeMeters` REAL,
                `compassDegrees` REAL,
                `gpsAddress` TEXT NOT NULL DEFAULT '',
                `gpsCapturedAt` INTEGER NOT NULL DEFAULT 0,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `insight_actions` (
                `insightKey` TEXT NOT NULL PRIMARY KEY,
                `category` TEXT NOT NULL,
                `severity` TEXT NOT NULL,
                `title` TEXT NOT NULL,
                `status` TEXT NOT NULL,
                `note` TEXT NOT NULL,
                `updatedAt` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `filter_presets` (
                `presetId` TEXT NOT NULL PRIMARY KEY,
                `name` TEXT NOT NULL,
                `isLastUsed` INTEGER NOT NULL,
                `payloadJson` TEXT NOT NULL,
                `activeCount` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `salesman_report_logs` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `scopeType` TEXT NOT NULL,
                `salesmanName` TEXT NOT NULL,
                `reportFormat` TEXT NOT NULL,
                `title` TEXT NOT NULL,
                `periodSummary` TEXT NOT NULL,
                `sectionsCsv` TEXT NOT NULL,
                `supervisorNote` TEXT NOT NULL,
                `omsetValue` REAL NOT NULL,
                `cartonValue` REAL NOT NULL,
                `oaCount` INTEGER NOT NULL,
                `notYetCount` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `rayon_aliases` (
                `rawKey` TEXT NOT NULL PRIMARY KEY,
                `rawLabel` TEXT NOT NULL,
                `canonicalRayon` TEXT NOT NULL,
                `note` TEXT NOT NULL,
                `updatedAt` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `daily_activities` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `activityDate` TEXT NOT NULL,
                `activityTime` TEXT NOT NULL,
                `categoryCode` TEXT NOT NULL,
                `categoryLabel` TEXT NOT NULL,
                `title` TEXT NOT NULL,
                `details` TEXT NOT NULL,
                `resultText` TEXT NOT NULL,
                `resultStatus` TEXT NOT NULL,
                `salesman` TEXT NOT NULL,
                `outletKey` TEXT NOT NULL,
                `outletName` TEXT NOT NULL,
                `outletChannel` TEXT NOT NULL DEFAULT '',
                `rayon` TEXT NOT NULL,
                `resultOutcome` TEXT NOT NULL DEFAULT '',
                `orderItemsJson` TEXT NOT NULL DEFAULT '[]',
                `billingTargetAmount` REAL NOT NULL,
                `billingCollectedAmount` REAL NOT NULL,
                `billingStatus` TEXT NOT NULL,
                `gpsLat` REAL,
                `gpsLng` REAL,
                `gpsAccuracyMeters` REAL,
                `gpsAltitudeMeters` REAL,
                `compassDegrees` REAL,
                `gpsAddress` TEXT NOT NULL DEFAULT '',
                `gpsCapturedAt` INTEGER NOT NULL DEFAULT 0,
                `photoPathsJson` TEXT NOT NULL,
                `photoMetaJson` TEXT NOT NULL DEFAULT '[]',
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `daily_activity_categories` (
                `code` TEXT NOT NULL PRIMARY KEY,
                `label` TEXT NOT NULL,
                `colorTone` TEXT NOT NULL,
                `createdAt` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `product_master` (
                `pcode` TEXT NOT NULL PRIMARY KEY,
                `productName` TEXT NOT NULL,
                `divisi` TEXT NOT NULL,
                `subbrand` TEXT NOT NULL,
                `kemasan` TEXT NOT NULL,
                `unit` TEXT NOT NULL,
                `isiPerCarton` REAL NOT NULL,
                `priceCarton` REAL NOT NULL,
                `sourceFile` TEXT NOT NULL,
                `updatedAt` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `stock_cards` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `visitDate` TEXT NOT NULL,
                `visitTime` TEXT NOT NULL,
                `outletKey` TEXT NOT NULL,
                `outletNo` TEXT NOT NULL,
                `outletName` TEXT NOT NULL,
                `outletType` TEXT NOT NULL,
                `salesman` TEXT NOT NULL,
                `rayon` TEXT NOT NULL,
                `kabupaten` TEXT NOT NULL,
                `itemsJson` TEXT NOT NULL,
                `gpsLat` REAL,
                `gpsLng` REAL,
                `gpsAccuracyMeters` REAL,
                `gpsAltitudeMeters` REAL,
                `compassDegrees` REAL,
                `gpsAddress` TEXT NOT NULL,
                `gpsCapturedAt` INTEGER NOT NULL,
                `photoPathsJson` TEXT NOT NULL,
                `photoMetaJson` TEXT NOT NULL,
                `notes` TEXT NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    private fun inspectSqliteFile(
        tempFile: File,
        displayName: String,
        sizeBytes: Long
    ): DbImportInspection {
        val db = SQLiteDatabase.openDatabase(
            tempFile.absolutePath,
            null,
            SQLiteDatabase.OPEN_READONLY
        )
        try {
            val userTables = listUserTables(db)
            val tableLookup = userTables.associateBy { it.lowercase(Locale.ROOT) }

            val isNativeM245 = tableLookup.containsKey("transactions") ||
                tableLookup.containsKey("outlet_master") ||
                tableLookup.containsKey("product_master") ||
                tableLookup.containsKey("setting_configs") ||
                tableLookup.containsKey("app_settings") ||
                tableLookup.containsKey("daily_activities") ||
                tableLookup.containsKey("stock_cards")

            val warnings = mutableListOf<String>()
            val txTable: String?
            val outletTable: String?

            if (isNativeM245) {
                txTable = tableLookup["transactions"]
                outletTable = tableLookup["outlet_master"]
            } else {
                txTable = detectExternalTxTable(db, userTables)
                outletTable = detectExternalOutletTable(db, userTables, excludeTable = txTable)
                if (txTable != null || outletTable != null) {
                    warnings.add("Skema SQLite eksternal terdeteksi. Kolom dipetakan otomatis ke format M245.")
                }
            }

            val txCount = txTable?.let { queryRowCount(db, it) } ?: 0
            val outletCount = outletTable?.let { queryRowCount(db, it) } ?: 0
            val productMasterCount = tableLookup["product_master"]?.let { queryRowCount(db, it) } ?: 0
            val settingCount = tableLookup["app_settings"]?.let { queryRowCount(db, it) } ?: 0
            val configCount = tableLookup["setting_configs"]?.let { queryRowCount(db, it) } ?: 0
            val fileMetaCount = tableLookup["uploaded_files"]?.let { queryRowCount(db, it) } ?: 0
            val dailyActivityCount = tableLookup["daily_activities"]?.let { queryRowCount(db, it) } ?: 0
            val dailyCategoryCount = tableLookup["daily_activity_categories"]?.let { queryRowCount(db, it) } ?: 0
            val stockCardCount = tableLookup["stock_cards"]?.let { queryRowCount(db, it) } ?: 0

            val periods = if (txTable != null && txCount > 0) {
                extractDistinctPeriods(db, txTable)
            } else {
                emptyList()
            }

            if (txCount == 0 && outletCount == 0 && productMasterCount == 0 && settingCount == 0 && configCount == 0 &&
                dailyActivityCount == 0 && dailyCategoryCount == 0 && stockCardCount == 0
            ) {
                throw IllegalArgumentException(
                    "Database SQLite tidak memiliki tabel transaksi, outlet, master produk, pengaturan, daily activity, atau kartu stok yang dikenali (${userTables.size} tabel ditemukan)."
                )
            }

            return DbImportInspection(
                tempFilePath = tempFile.absolutePath,
                displayName = displayName,
                sizeBytes = sizeBytes,
                format = if (isNativeM245) DbSourceFormat.SQLITE_M245 else DbSourceFormat.SQLITE_EXTERNAL,
                detectedTables = userTables,
                transactionTableName = txTable,
                outletTableName = outletTable,
                transactionCount = txCount,
                outletCount = outletCount,
                productMasterCount = productMasterCount,
                settingCount = settingCount,
                configCount = configCount,
                fileMetaCount = fileMetaCount,
                dailyActivityCount = dailyActivityCount,
                dailyCategoryCount = dailyCategoryCount,
                stockCardCount = stockCardCount,
                detectedPeriods = periods,
                warnings = warnings
            )
        } finally {
            db.close()
        }
    }

    private fun readSqlitePayload(
        file: File,
        inspection: DbImportInspection,
        categories: Set<DbImportCategory>
    ): DbTransferPayload {
        val db = SQLiteDatabase.openDatabase(
            file.absolutePath,
            null,
            SQLiteDatabase.OPEN_READONLY
        )
        try {
            val tableLookup = listUserTables(db).associateBy { it.lowercase(Locale.ROOT) }
            val now = System.currentTimeMillis()
            val files = mutableListOf<UploadedFileEntity>()
            val transactions = mutableListOf<TransactionEntity>()
            val outlets = mutableListOf<OutletMasterEntity>()
            val settings = mutableListOf<AppSettingEntity>()
            val configs = mutableListOf<SettingConfigEntity>()
            val followUps = mutableListOf<OutletFollowUpEntity>()
            val competitorSurveys = mutableListOf<CompetitorSurveyEntity>()
            val insightActions = mutableListOf<InsightActionEntity>()
            val filterPresets = mutableListOf<FilterPresetEntity>()
            val salesmanReportLogs = mutableListOf<SalesmanReportLogEntity>()
            val rayonAliases = mutableListOf<RayonAliasEntity>()
            val dailyActivities = mutableListOf<DailyActivityEntity>()
            val dailyActivityCategories = mutableListOf<DailyActivityCategoryEntity>()
            val productMaster = mutableListOf<ProductMasterEntity>()
            val stockCards = mutableListOf<StockCardEntity>()

            if (DbImportCategory.TRANSACTIONS in categories && inspection.transactionTableName != null) {
                val readTx = readTransactionsFromTable(db, inspection.transactionTableName, inspection.displayName)
                transactions.addAll(readTx)
                val nativeFilesTable = tableLookup["uploaded_files"]
                if (nativeFilesTable != null) {
                    val nativeFiles = readUploadedFilesTable(db, nativeFilesTable)
                        .filter { !it.fileType.equals("DMP", ignoreCase = true) }
                    files.addAll(nativeFiles)
                }
                if (files.none { !it.fileType.equals("DMP", ignoreCase = true) } && readTx.isNotEmpty()) {
                    val months = readTx.asSequence()
                        .map { M245Formatters.normalizeFiscalPeriod(it.periode) }
                        .filter { it.isNotEmpty() }
                        .distinct()
                        .sorted()
                        .toList()
                    files.add(
                        UploadedFileEntity(
                            fileName = inspection.displayName,
                            fileType = "LBP",
                            sizeBytes = inspection.sizeBytes,
                            rowCount = readTx.size,
                            errorCount = 0,
                            monthsCsv = months.joinToString(","),
                            uploadedAt = now
                        )
                    )
                }
            }

            if (DbImportCategory.OUTLETS in categories) {
                if (inspection.outletTableName != null) {
                    val readOutlets = readOutletsFromTable(db, inspection.outletTableName, inspection.displayName)
                    outlets.addAll(readOutlets)
                    val nativeFilesTable = tableLookup["uploaded_files"]
                    if (nativeFilesTable != null) {
                        val nativeDmpFiles = readUploadedFilesTable(db, nativeFilesTable)
                            .filter { it.fileType.equals("DMP", ignoreCase = true) }
                        files.addAll(nativeDmpFiles)
                    }
                    if (files.none { it.fileType.equals("DMP", ignoreCase = true) } && readOutlets.isNotEmpty()) {
                        files.add(
                            UploadedFileEntity(
                                fileName = "${inspection.displayName} (DMP)",
                                fileType = "DMP",
                                sizeBytes = (inspection.sizeBytes / 4L).coerceAtLeast(1024L),
                                rowCount = readOutlets.size,
                                errorCount = 0,
                                monthsCsv = "",
                                uploadedAt = now
                            )
                        )
                    }
                }
                tableLookup["outlet_followups"]?.let { tbl ->
                    followUps.addAll(readOutletFollowUpsTable(db, tbl))
                }
                tableLookup["competitor_surveys"]?.let { tbl ->
                    competitorSurveys.addAll(readCompetitorSurveysTable(db, tbl))
                }
            }

            if (DbImportCategory.SETTINGS_AND_RULES in categories) {
                tableLookup["app_settings"]?.let { tbl ->
                    settings.addAll(readAppSettingsTable(db, tbl))
                }
                tableLookup["setting_configs"]?.let { tbl ->
                    configs.addAll(readSettingConfigsTable(db, tbl))
                }
                tableLookup["insight_actions"]?.let { tbl ->
                    insightActions.addAll(readInsightActionsTable(db, tbl))
                }
                tableLookup["filter_presets"]?.let { tbl ->
                    filterPresets.addAll(readFilterPresetsTable(db, tbl))
                }
                tableLookup["salesman_report_logs"]?.let { tbl ->
                    salesmanReportLogs.addAll(readSalesmanReportLogsTable(db, tbl))
                }
                tableLookup["rayon_aliases"]?.let { tbl ->
                    rayonAliases.addAll(readRayonAliasesTable(db, tbl))
                }
            }

            if (DbImportCategory.DAILY_ACTIVITY in categories) {
                tableLookup["daily_activity_categories"]?.let { tbl ->
                    dailyActivityCategories.addAll(readDailyActivityCategoriesTable(db, tbl))
                }
                tableLookup["daily_activities"]?.let { tbl ->
                    dailyActivities.addAll(readDailyActivitiesTable(db, tbl))
                }
            }

            if (DbImportCategory.PRODUCT_MASTER in categories) {
                tableLookup["product_master"]?.let { tbl ->
                    productMaster.addAll(readProductMasterTable(db, tbl))
                }
            }

            if (DbImportCategory.STOCK_CARD in categories) {
                tableLookup["stock_cards"]?.let { tbl ->
                    stockCards.addAll(readStockCardsTable(db, tbl))
                }
            }

            return DbTransferPayload(
                files = files.distinctBy { it.fileName },
                transactions = transactions,
                outlets = outlets,
                productMaster = productMaster,
                settings = settings,
                configs = configs,
                outletFollowUps = followUps,
                competitorSurveys = competitorSurveys,
                insightActions = insightActions,
                filterPresets = filterPresets,
                salesmanReportLogs = salesmanReportLogs,
                rayonAliases = rayonAliases,
                dailyActivities = dailyActivities,
                dailyActivityCategories = dailyActivityCategories,
                stockCards = stockCards
            )
        } finally {
            db.close()
        }
    }

    private fun inspectJsonBackupFile(
        tempFile: File,
        displayName: String,
        sizeBytes: Long
    ): DbImportInspection {
        val text = tempFile.readText(Charsets.UTF_8)
        val json = JSONObject(text)
        val rowsArr = json.optJSONArray("rows") ?: json.optJSONArray("transactions")
        val outletsArr = json.optJSONArray("outletMaster") ?: json.optJSONArray("outlets")
        val settingsArr = json.optJSONArray("appSettings") ?: json.optJSONArray("settings")
        val settingsObj = if (settingsArr == null) json.optJSONObject("appSettings") ?: json.optJSONObject("settings") else null
        val configsArr = json.optJSONArray("settingConfigs") ?: json.optJSONArray("configs")
        val filesArr = json.optJSONArray("files") ?: json.optJSONArray("uploadedFiles")
        val dailyActArr = json.optJSONArray("dailyActivities") ?: json.optJSONArray("daily_activities")
        val dailyCatArr = json.optJSONArray("dailyActivityCategories") ?: json.optJSONArray("daily_activity_categories")
        val prodMasterArr = json.optJSONArray("productMaster") ?: json.optJSONArray("product_master")
        val stockCardArr = json.optJSONArray("stockCards") ?: json.optJSONArray("stock_cards")

        val txCount = rowsArr?.length() ?: 0
        val outletCount = outletsArr?.length() ?: 0
        val productMasterCount = prodMasterArr?.length() ?: 0
        val settingCount = settingsArr?.length() ?: settingsObj?.length() ?: 0
        val configCount = configsArr?.length() ?: 0
        val fileMetaCount = filesArr?.length() ?: 0
        val dailyActivityCount = dailyActArr?.length() ?: 0
        val dailyCategoryCount = dailyCatArr?.length() ?: 0
        val stockCardCount = stockCardArr?.length() ?: 0

        if (txCount == 0 && outletCount == 0 && productMasterCount == 0 && settingCount == 0 && configCount == 0 &&
            dailyActivityCount == 0 && dailyCategoryCount == 0 && stockCardCount == 0
        ) {
            throw IllegalArgumentException(
                "File JSON '$displayName' tidak mengandung data M245 yang valid."
            )
        }

        val periods = LinkedHashSet<String>()
        if (rowsArr != null) {
            val sampleLimit = rowsArr.length().coerceAtMost(5000)
            for (i in 0 until sampleLimit) {
                val o = rowsArr.optJSONObject(i) ?: continue
                val rawP = o.optString("periode").ifBlank { o.optString("period") }
                val p = M245Formatters.normalizeFiscalPeriod(rawP)
                if (p.isNotEmpty()) periods.add(p)
            }
        }

        val tables = buildList {
            if (txCount > 0) add("transactions")
            if (outletCount > 0) add("outlet_master")
            if (productMasterCount > 0) add("product_master")
            if (settingCount > 0) add("app_settings")
            if (configCount > 0) add("setting_configs")
            if (dailyActivityCount > 0) add("daily_activities")
            if (dailyCategoryCount > 0) add("daily_activity_categories")
            if (stockCardCount > 0) add("stock_cards")
        }

        return DbImportInspection(
            tempFilePath = tempFile.absolutePath,
            displayName = displayName,
            sizeBytes = sizeBytes,
            format = DbSourceFormat.JSON_SNAPSHOT,
            detectedTables = tables,
            transactionCount = txCount,
            outletCount = outletCount,
            productMasterCount = productMasterCount,
            settingCount = settingCount,
            configCount = configCount,
            fileMetaCount = fileMetaCount,
            dailyActivityCount = dailyActivityCount,
            dailyCategoryCount = dailyCategoryCount,
            stockCardCount = stockCardCount,
            detectedPeriods = periods.sortedWith { a, b -> M245AnalyticsEngine.comparePeriods(a, b) }
        )
    }

    private fun readJsonPayload(
        file: File,
        displayName: String,
        categories: Set<DbImportCategory>
    ): DbTransferPayload {
        val text = file.readText(Charsets.UTF_8)
        val json = JSONObject(text)
        val now = System.currentTimeMillis()
        val files = mutableListOf<UploadedFileEntity>()
        val transactions = mutableListOf<TransactionEntity>()
        val outlets = mutableListOf<OutletMasterEntity>()
        val settings = mutableListOf<AppSettingEntity>()
        val configs = mutableListOf<SettingConfigEntity>()
        val followUps = mutableListOf<OutletFollowUpEntity>()
        val competitorSurveys = mutableListOf<CompetitorSurveyEntity>()
        val insightActions = mutableListOf<InsightActionEntity>()
        val filterPresets = mutableListOf<FilterPresetEntity>()
        val salesmanReportLogs = mutableListOf<SalesmanReportLogEntity>()
        val rayonAliases = mutableListOf<RayonAliasEntity>()
        val dailyActivities = mutableListOf<DailyActivityEntity>()
        val dailyActivityCategories = mutableListOf<DailyActivityCategoryEntity>()
        val productMaster = mutableListOf<ProductMasterEntity>()
        val stockCards = mutableListOf<StockCardEntity>()

        if (DbImportCategory.TRANSACTIONS in categories) {
            val rowsArr = json.optJSONArray("rows") ?: json.optJSONArray("transactions")
            if (rowsArr != null) {
                val months = LinkedHashSet<String>()
                for (i in 0 until rowsArr.length()) {
                    val o = rowsArr.optJSONObject(i) ?: continue
                    val day = normalizeDateIso(o.optString("day", o.optString("tanggal", "")))
                    if (day.isBlank()) continue
                    val rawPeriode = o.optString("periode", "").ifBlank { o.optString("period", "") }
                    val periode = M245Formatters.normalizeFiscalPeriod(rawPeriode)
                    if (periode.isNotEmpty()) months.add(periode)
                    val outletNo = o.optString("outletNo", o.optString("outlet_no", ""))
                    val outletName = o.optString("outlet", "(tanpa nama)")
                    val qty = o.optDouble("qty", 0.0).safeDouble()
                    val tt = o.optString("tt", "F").ifBlank { "F" }.uppercase(Locale.ROOT)
                    val kemasan = o.optString("kemasan", "")
                    val cf = o.optDouble("cartonFactor", 0.0).safeDouble().let {
                        if (it > 0.0) it else extractCartonFactor(kemasan)
                    }
                    val netQty = o.optDouble("netQty", Double.NaN).let {
                        if (it.isFinite()) it else if (tt == "R") -abs(qty) else abs(qty)
                    }
                    val qtyCarton = o.optDouble("qtyCarton", Double.NaN).let {
                        if (it.isFinite()) it else if (cf > 0.0) abs(qty) / cf else 0.0
                    }
                    val netCarton = o.optDouble("netCarton", Double.NaN).let {
                        if (it.isFinite()) it else if (tt == "R") -qtyCarton else qtyCarton
                    }
                    transactions.add(
                        TransactionEntity(
                            fileName = o.optString("fileName", "").ifBlank { displayName },
                            day = day,
                            periode = periode,
                            week = o.optString("week", ""),
                            invoice = o.optString("invoice", "-"),
                            tt = tt,
                            salesman = o.optString("salesman", "—"),
                            salesTeam = o.optString("salesTeam", "—"),
                            rayon = o.optString("rayon", "—"),
                            outletNo = outletNo,
                            outlet = outletName,
                            outletKey = o.optString("outletKey", "").ifBlank { "$outletNo|$outletName" },
                            tipe = o.optString("tipe", "—"),
                            pcode = o.optString("pcode", ""),
                            product = o.optString("product", "(tanpa nama)"),
                            kemasan = kemasan,
                            cartonFactor = cf,
                            subbrand = o.optString("subbrand", "—"),
                            divisi = o.optString("divisi", "—"),
                            qty = qty,
                            netQty = netQty,
                            qtyCarton = qtyCarton,
                            netCarton = netCarton,
                            amount = o.optDouble("amount", 0.0).safeDouble(),
                            disc = o.optDouble("disc", 0.0).safeDouble(),
                            disc1kh = o.optDouble("disc1kh", 0.0).safeDouble(),
                            pro = o.optDouble("pro", 0.0).safeDouble(),
                            total = o.optDouble("total", 0.0).safeDouble(),
                            channel = o.optString("channel", "—"),
                            kabupaten = o.optString("kabupaten", "—"),
                            kecamatan = o.optString("kecamatan", "—"),
                            kelurahan = o.optString("kelurahan", "—")
                        )
                    )
                }
                if (transactions.isNotEmpty()) {
                    files.add(
                        UploadedFileEntity(
                            fileName = displayName,
                            fileType = "LBP",
                            sizeBytes = file.length(),
                            rowCount = transactions.size,
                            errorCount = 0,
                            monthsCsv = months
                                .sortedWith { a, b -> M245AnalyticsEngine.comparePeriods(a, b) }
                                .joinToString(","),
                            uploadedAt = now
                        )
                    )
                }
            }
        }

        if (DbImportCategory.OUTLETS in categories) {
            val masterArr = json.optJSONArray("outletMaster") ?: json.optJSONArray("outlets")
            if (masterArr != null) {
                for (i in 0 until masterArr.length()) {
                    val entry = masterArr.optJSONArray(i)
                    val obj = entry?.optJSONObject(1) ?: masterArr.optJSONObject(i) ?: continue
                    val no = obj.optString("outletNo", obj.optString("outlet_no", ""))
                    val nm = obj.optString("outlet", "")
                    val key = obj.optString("outletKey", "").ifBlank { no.ifBlank { nm } }
                    if (key.isBlank()) continue
                    outlets.add(
                        OutletMasterEntity(
                            outletKey = key,
                            fileName = obj.optString("fileName", "").ifBlank { "$displayName (DMP)" },
                            outletNo = no,
                            outlet = nm.ifBlank { no },
                            rayon = obj.optString("rayon", "—"),
                            kabupaten = obj.optString("kabupaten", "—"),
                            kecamatan = obj.optString("kecamatan", "—"),
                            kelurahan = obj.optString("kelurahan", "—"),
                            tipe = obj.optString("tipe", "—"),
                            grup = obj.optString("grup", "—"),
                            channel = obj.optString("channel", "—"),
                            salesman = obj.optString("salesman", "—"),
                            salesTeam = obj.optString("salesTeam", "—"),
                            kreditLimit = obj.optDouble("kreditLimit", obj.optDouble("kreditlimit", 0.0)).safeDouble()
                        )
                    )
                }
                if (outlets.isNotEmpty()) {
                    files.add(
                        UploadedFileEntity(
                            fileName = "$displayName (DMP)",
                            fileType = "DMP",
                            sizeBytes = (file.length() / 4L).coerceAtLeast(1024L),
                            rowCount = outlets.size,
                            errorCount = 0,
                            monthsCsv = "",
                            uploadedAt = now
                        )
                    )
                }
            }
            val followArr = json.optJSONArray("outletFollowUps") ?: json.optJSONArray("outlet_followups")
            if (followArr != null) {
                for (i in 0 until followArr.length()) {
                    val o = followArr.optJSONObject(i) ?: continue
                    val key = o.optString("outletKey", o.optString("outlet_key", "")).trim()
                    if (key.isEmpty()) continue
                    followUps.add(
                        OutletFollowUpEntity(
                            outletKey = key,
                            outletNo = o.optString("outletNo", o.optString("outlet_no", "")),
                            outletName = o.optString("outletName", o.optString("outlet_name", "")),
                            salesman = o.optString("salesman", "—"),
                            status = o.optString("status", "NONE"),
                            isPriority = o.optBoolean("isPriority", o.optInt("is_priority", 0) != 0),
                            note = o.optString("note", ""),
                            nextVisitDate = o.optString("nextVisitDate", o.optString("next_visit_date", "")),
                            updatedAt = o.optLong("updatedAt", now)
                        )
                    )
                }
            }
            val surveyArr = json.optJSONArray("competitorSurveys") ?: json.optJSONArray("competitor_surveys")
            if (surveyArr != null) {
                for (i in 0 until surveyArr.length()) {
                    val o = surveyArr.optJSONObject(i) ?: continue
                    val outletName = o.optString("outletName", o.optString("outlet_name", "")).trim()
                    val brand = o.optString("competitorBrand", o.optString("competitor_brand", "")).trim()
                    val prod = o.optString("competitorProduct", o.optString("competitor_product", "")).trim()
                    if (outletName.isEmpty() || brand.isEmpty()) continue
                    competitorSurveys.add(
                        CompetitorSurveyEntity(
                            surveyDate = normalizeDateIso(o.optString("surveyDate", o.optString("survey_date", ""))).ifBlank {
                                java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).format(java.util.Date(now))
                            },
                            outletKey = o.optString("outletKey", o.optString("outlet_key", "")),
                            outletNo = o.optString("outletNo", o.optString("outlet_no", "")),
                            outletName = outletName,
                            salesman = o.optString("salesman", "—").ifBlank { "—" },
                            rayon = o.optString("rayon", "—").ifBlank { "—" },
                            kabupaten = o.optString("kabupaten", "—").ifBlank { "—" },
                            competitorBrand = brand,
                            competitorProduct = prod.ifBlank { brand },
                            ownProductRef = o.optString("ownProductRef", o.optString("own_product_ref", "")),
                            competitorPrice = o.optDouble("competitorPrice", o.optDouble("competitor_price", 0.0)).safeDouble(),
                            ownPrice = o.optDouble("ownPrice", o.optDouble("own_price", 0.0)).safeDouble(),
                            priceUnit = o.optString("priceUnit", o.optString("price_unit", "KARTON")).ifBlank { "KARTON" },
                            promoType = o.optString("promoType", o.optString("promo_type", "TIDAK_ADA")).ifBlank { "TIDAK_ADA" },
                            promoDetail = o.optString("promoDetail", o.optString("promo_detail", "")),
                            stockStatus = o.optString("stockStatus", o.optString("stock_status", "NORMAL")).ifBlank { "NORMAL" },
                            shelfVisibility = o.optString("shelfVisibility", o.optString("shelf_visibility", "SEIMBANG")).ifBlank { "SEIMBANG" },
                            threatLevel = o.optString("threatLevel", o.optString("threat_level", "SEDANG")).ifBlank { "SEDANG" },
                            notes = o.optString("notes", ""),
                            photoPath = o.optString("photoPath", o.optString("photo_path", "")),
                            gpsLat = if (o.has("gpsLat") && !o.isNull("gpsLat")) o.optDouble("gpsLat").takeIf { it.isFinite() } else null,
                            gpsLng = if (o.has("gpsLng") && !o.isNull("gpsLng")) o.optDouble("gpsLng").takeIf { it.isFinite() } else null,
                            gpsAccuracyMeters = if (o.has("gpsAccuracyMeters") && !o.isNull("gpsAccuracyMeters")) o.optDouble("gpsAccuracyMeters").takeIf { it.isFinite() }?.toFloat() else null,
                            gpsAltitudeMeters = if (o.has("gpsAltitudeMeters") && !o.isNull("gpsAltitudeMeters")) o.optDouble("gpsAltitudeMeters").takeIf { it.isFinite() } else null,
                            compassDegrees = if (o.has("compassDegrees") && !o.isNull("compassDegrees")) o.optDouble("compassDegrees").takeIf { it.isFinite() }?.toFloat() else null,
                            gpsAddress = o.optString("gpsAddress", o.optString("gps_address", "")),
                            gpsCapturedAt = o.optLong("gpsCapturedAt", o.optLong("gps_captured_at", 0L)),
                            createdAt = o.optLong("createdAt", now),
                            updatedAt = o.optLong("updatedAt", now)
                        )
                    )
                }
            }
        }

        if (DbImportCategory.SETTINGS_AND_RULES in categories) {
            val settingsArr = json.optJSONArray("appSettings") ?: json.optJSONArray("settings")
            if (settingsArr != null) {
                for (i in 0 until settingsArr.length()) {
                    val o = settingsArr.optJSONObject(i) ?: continue
                    val k = o.optString("settingKey", o.optString("key", "")).trim()
                    if (k.isNotEmpty()) {
                        settings.add(AppSettingEntity(k, o.optString("settingValue", o.optString("value", ""))))
                    }
                }
            } else {
                val settingsObj = json.optJSONObject("appSettings") ?: json.optJSONObject("settings")
                if (settingsObj != null) {
                    val keys = settingsObj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        settings.add(AppSettingEntity(k, settingsObj.optString(k, "")))
                    }
                }
            }

            val configsArr = json.optJSONArray("settingConfigs") ?: json.optJSONArray("configs")
            if (configsArr != null) {
                for (i in 0 until configsArr.length()) {
                    val o = configsArr.optJSONObject(i) ?: continue
                    val id = o.optString("configId", o.optString("config_id", "")).trim()
                    val mod = o.optString("moduleKey", o.optString("module_key", "")).trim()
                    if (id.isEmpty() || mod.isEmpty()) continue
                    configs.add(
                        SettingConfigEntity(
                            configId = id,
                            moduleKey = mod,
                            periodKey = o.optString("periodKey", o.optString("period_key", "")),
                            title = o.optString("title", ""),
                            isActive = o.optBoolean("isActive", o.optInt("is_active", 1) != 0),
                            startDate = o.optString("startDate", o.optString("start_date", "")),
                            endDate = o.optString("endDate", o.optString("end_date", "")),
                            payloadJson = o.optString("payloadJson", o.optString("payload_json", "{}")),
                            updatedAt = o.optLong("updatedAt", now)
                        )
                    )
                }
            }

            val insightArr = json.optJSONArray("insightActions") ?: json.optJSONArray("insight_actions")
            if (insightArr != null) {
                for (i in 0 until insightArr.length()) {
                    val o = insightArr.optJSONObject(i) ?: continue
                    val key = o.optString("insightKey", o.optString("insight_key", "")).trim()
                    if (key.isEmpty()) continue
                    insightActions.add(
                        InsightActionEntity(
                            insightKey = key,
                            category = o.optString("category", "PENJUALAN").ifBlank { "PENJUALAN" },
                            severity = o.optString("severity", "PERHATIAN").ifBlank { "PERHATIAN" },
                            title = o.optString("title", ""),
                            status = o.optString("status", "OPEN").ifBlank { "OPEN" },
                            note = o.optString("note", ""),
                            updatedAt = o.optLong("updatedAt", now)
                        )
                    )
                }
            }
            val presetArr = json.optJSONArray("filterPresets") ?: json.optJSONArray("filter_presets")
            if (presetArr != null) {
                for (i in 0 until presetArr.length()) {
                    val o = presetArr.optJSONObject(i) ?: continue
                    val id = o.optString("presetId", o.optString("preset_id", "")).trim()
                    val name = o.optString("name", "").trim()
                    if (id.isEmpty() || name.isEmpty()) continue
                    filterPresets.add(
                        FilterPresetEntity(
                            presetId = id,
                            name = name,
                            isLastUsed = o.optBoolean("isLastUsed", o.optInt("is_last_used", 0) != 0),
                            payloadJson = o.optString("payloadJson", o.optString("payload_json", "{}")),
                            activeCount = o.optInt("activeCount", o.optInt("active_count", 0)),
                            createdAt = o.optLong("createdAt", now),
                            updatedAt = o.optLong("updatedAt", now)
                        )
                    )
                }
            }
            val srArr = json.optJSONArray("salesmanReportLogs") ?: json.optJSONArray("salesman_report_logs")
            if (srArr != null) {
                for (i in 0 until srArr.length()) {
                    val o = srArr.optJSONObject(i) ?: continue
                    val sm = o.optString("salesmanName", o.optString("salesman_name", "")).trim()
                    if (sm.isEmpty()) continue
                    salesmanReportLogs.add(
                        SalesmanReportLogEntity(
                            scopeType = o.optString("scopeType", o.optString("scope_type", "SINGLE")).ifBlank { "SINGLE" },
                            salesmanName = sm,
                            reportFormat = o.optString("reportFormat", o.optString("report_format", "PDF")).ifBlank { "PDF" },
                            title = o.optString("title", ""),
                            periodSummary = o.optString("periodSummary", o.optString("period_summary", "")),
                            sectionsCsv = o.optString("sectionsCsv", o.optString("sections_csv", "")),
                            supervisorNote = o.optString("supervisorNote", o.optString("supervisor_note", "")),
                            omsetValue = o.optDouble("omsetValue", o.optDouble("omset_value", 0.0)).safeDouble(),
                            cartonValue = o.optDouble("cartonValue", o.optDouble("carton_value", 0.0)).safeDouble(),
                            oaCount = o.optInt("oaCount", o.optInt("oa_count", 0)),
                            notYetCount = o.optInt("notYetCount", o.optInt("not_yet_count", 0)),
                            createdAt = o.optLong("createdAt", now)
                        )
                    )
                }
            }
            val raArr = json.optJSONArray("rayonAliases") ?: json.optJSONArray("rayon_aliases")
            if (raArr != null) {
                for (i in 0 until raArr.length()) {
                    val o = raArr.optJSONObject(i) ?: continue
                    val rawKey = o.optString("rawKey", o.optString("raw_key", "")).trim().lowercase(Locale.ROOT)
                    val canonical = o.optString("canonicalRayon", o.optString("canonical_rayon", "")).trim()
                    if (rawKey.isEmpty() || canonical.isEmpty()) continue
                    rayonAliases.add(
                        RayonAliasEntity(
                            rawKey = rawKey,
                            rawLabel = o.optString("rawLabel", o.optString("raw_label", rawKey)).ifBlank { rawKey },
                            canonicalRayon = canonical,
                            note = o.optString("note", ""),
                            updatedAt = o.optLong("updatedAt", now)
                        )
                    )
                }
            }
        }

        if (DbImportCategory.DAILY_ACTIVITY in categories) {
            val catArr = json.optJSONArray("dailyActivityCategories") ?: json.optJSONArray("daily_activity_categories")
            if (catArr != null) {
                for (i in 0 until catArr.length()) {
                    val o = catArr.optJSONObject(i) ?: continue
                    val code = o.optString("code", "").trim()
                    val label = o.optString("label", "").trim()
                    if (code.isEmpty() || label.isEmpty()) continue
                    dailyActivityCategories.add(
                        DailyActivityCategoryEntity(
                            code = code,
                            label = label,
                            colorTone = o.optString("colorTone", o.optString("color_tone", "PRIMARY")).ifBlank { "PRIMARY" },
                            createdAt = o.optLong("createdAt", now)
                        )
                    )
                }
            }
            val actArr = json.optJSONArray("dailyActivities") ?: json.optJSONArray("daily_activities")
            if (actArr != null) {
                for (i in 0 until actArr.length()) {
                    val o = actArr.optJSONObject(i) ?: continue
                    val title = o.optString("title", "").trim()
                    if (title.isEmpty()) continue
                    dailyActivities.add(
                        DailyActivityEntity(
                            id = 0,
                            activityDate = o.optString("activityDate", o.optString("activity_date", "")),
                            activityTime = o.optString("activityTime", o.optString("activity_time", "")),
                            categoryCode = o.optString("categoryCode", o.optString("category_code", "DATA")),
                            categoryLabel = o.optString("categoryLabel", o.optString("category_label", "Data")),
                            title = title,
                            details = o.optString("details", ""),
                            resultText = o.optString("resultText", o.optString("result_text", "")),
                            resultStatus = o.optString("resultStatus", o.optString("result_status", "SELESAI")).ifBlank { "SELESAI" },
                            salesman = o.optString("salesman", ""),
                            outletKey = o.optString("outletKey", o.optString("outlet_key", "")),
                            outletName = o.optString("outletName", o.optString("outlet_name", "")),
                            outletChannel = o.optString("outletChannel", o.optString("outlet_channel", "")),
                            rayon = o.optString("rayon", ""),
                            resultOutcome = o.optString("resultOutcome", o.optString("result_outcome", "")),
                            orderItemsJson = o.optString("orderItemsJson", o.optString("order_items_json", "[]")).ifBlank { "[]" },
                            billingTargetAmount = o.optDouble("billingTargetAmount", o.optDouble("billing_target_amount", 0.0)).takeIf { it.isFinite() } ?: 0.0,
                            billingCollectedAmount = o.optDouble("billingCollectedAmount", o.optDouble("billing_collected_amount", 0.0)).takeIf { it.isFinite() } ?: 0.0,
                            billingStatus = o.optString("billingStatus", o.optString("billing_status", "")),
                            gpsLat = if (o.has("gpsLat") && !o.isNull("gpsLat")) o.optDouble("gpsLat").takeIf { it.isFinite() } else if (o.has("gps_lat") && !o.isNull("gps_lat")) o.optDouble("gps_lat").takeIf { it.isFinite() } else null,
                            gpsLng = if (o.has("gpsLng") && !o.isNull("gpsLng")) o.optDouble("gpsLng").takeIf { it.isFinite() } else if (o.has("gps_lng") && !o.isNull("gps_lng")) o.optDouble("gps_lng").takeIf { it.isFinite() } else null,
                            gpsAccuracyMeters = if (o.has("gpsAccuracyMeters") && !o.isNull("gpsAccuracyMeters")) o.optDouble("gpsAccuracyMeters").takeIf { it.isFinite() }?.toFloat() else null,
                            gpsAltitudeMeters = if (o.has("gpsAltitudeMeters") && !o.isNull("gpsAltitudeMeters")) o.optDouble("gpsAltitudeMeters").takeIf { it.isFinite() } else null,
                            compassDegrees = if (o.has("compassDegrees") && !o.isNull("compassDegrees")) o.optDouble("compassDegrees").takeIf { it.isFinite() }?.toFloat() else null,
                            gpsAddress = o.optString("gpsAddress", o.optString("gps_address", "")),
                            gpsCapturedAt = o.optLong("gpsCapturedAt", o.optLong("gps_captured_at", 0L)),
                            photoPathsJson = o.optString("photoPathsJson", o.optString("photo_paths_json", "[]")).ifBlank { "[]" },
                            photoMetaJson = o.optString("photoMetaJson", o.optString("photo_meta_json", "[]")).ifBlank { "[]" },
                            createdAt = o.optLong("createdAt", now),
                            updatedAt = o.optLong("updatedAt", now)
                        )
                    )
                }
            }
        }

        if (DbImportCategory.PRODUCT_MASTER in categories) {
            val pmArr = json.optJSONArray("productMaster") ?: json.optJSONArray("product_master")
            if (pmArr != null) {
                for (i in 0 until pmArr.length()) {
                    val o = pmArr.optJSONObject(i) ?: continue
                    val pcode = o.optString("pcode", o.optString("kode", "")).trim()
                    val name = o.optString("productName", o.optString("product_name", o.optString("name", ""))).trim()
                    if (pcode.isEmpty() && name.isEmpty()) continue
                    productMaster.add(
                        ProductMasterEntity(
                            pcode = pcode.ifBlank { name.uppercase(Locale.ROOT).take(32) },
                            productName = name.ifBlank { pcode },
                            divisi = o.optString("divisi", "—").ifBlank { "—" },
                            subbrand = o.optString("subbrand", "—").ifBlank { "—" },
                            kemasan = o.optString("kemasan", ""),
                            unit = o.optString("unit", "carton").ifBlank { "carton" },
                            isiPerCarton = o.optDouble("isiPerCarton", o.optDouble("isi_per_carton", 0.0)).safeDouble(),
                            priceCarton = o.optDouble("priceCarton", o.optDouble("price_carton", 0.0)).safeDouble(),
                            sourceFile = o.optString("sourceFile", o.optString("source_file", displayName)),
                            updatedAt = o.optLong("updatedAt", now)
                        )
                    )
                }
            }
        }

        if (DbImportCategory.STOCK_CARD in categories) {
            val scArr = json.optJSONArray("stockCards") ?: json.optJSONArray("stock_cards")
            if (scArr != null) {
                for (i in 0 until scArr.length()) {
                    val o = scArr.optJSONObject(i) ?: continue
                    val outletName = o.optString("outletName", o.optString("outlet_name", "")).trim()
                    if (outletName.isEmpty()) continue
                    stockCards.add(
                        StockCardEntity(
                            id = 0,
                            visitDate = o.optString("visitDate", o.optString("visit_date", "")),
                            visitTime = o.optString("visitTime", o.optString("visit_time", "")),
                            outletKey = o.optString("outletKey", o.optString("outlet_key", "")),
                            outletNo = o.optString("outletNo", o.optString("outlet_no", "")),
                            outletName = outletName,
                            outletType = o.optString("outletType", o.optString("outlet_type", "")),
                            salesman = o.optString("salesman", ""),
                            rayon = o.optString("rayon", ""),
                            kabupaten = o.optString("kabupaten", ""),
                            itemsJson = o.optString("itemsJson", o.optString("items_json", "[]")).ifBlank { "[]" },
                            gpsLat = if (o.has("gpsLat") && !o.isNull("gpsLat")) o.optDouble("gpsLat").takeIf { it.isFinite() } else null,
                            gpsLng = if (o.has("gpsLng") && !o.isNull("gpsLng")) o.optDouble("gpsLng").takeIf { it.isFinite() } else null,
                            gpsAccuracyMeters = if (o.has("gpsAccuracyMeters") && !o.isNull("gpsAccuracyMeters")) o.optDouble("gpsAccuracyMeters").takeIf { it.isFinite() }?.toFloat() else null,
                            gpsAltitudeMeters = if (o.has("gpsAltitudeMeters") && !o.isNull("gpsAltitudeMeters")) o.optDouble("gpsAltitudeMeters").takeIf { it.isFinite() } else null,
                            compassDegrees = if (o.has("compassDegrees") && !o.isNull("compassDegrees")) o.optDouble("compassDegrees").takeIf { it.isFinite() }?.toFloat() else null,
                            gpsAddress = o.optString("gpsAddress", o.optString("gps_address", "")),
                            gpsCapturedAt = o.optLong("gpsCapturedAt", o.optLong("gps_captured_at", 0L)),
                            photoPathsJson = o.optString("photoPathsJson", o.optString("photo_paths_json", "[]")).ifBlank { "[]" },
                            photoMetaJson = o.optString("photoMetaJson", o.optString("photo_meta_json", "[]")).ifBlank { "[]" },
                            notes = o.optString("notes", ""),
                            createdAt = o.optLong("createdAt", now),
                            updatedAt = o.optLong("updatedAt", now)
                        )
                    )
                }
            }
        }

        return DbTransferPayload(
            files = files,
            transactions = transactions,
            outlets = outlets,
            productMaster = productMaster,
            settings = settings,
            configs = configs,
            outletFollowUps = followUps,
            competitorSurveys = competitorSurveys,
            insightActions = insightActions,
            filterPresets = filterPresets,
            salesmanReportLogs = salesmanReportLogs,
            rayonAliases = rayonAliases,
            dailyActivities = dailyActivities,
            dailyActivityCategories = dailyActivityCategories,
            stockCards = stockCards
        )
    }

    private fun listUserTables(db: SQLiteDatabase): List<String> {
        val tables = mutableListOf<String>()
        db.rawQuery(
            "SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' AND name NOT LIKE 'android_%' AND name != 'room_master_table'",
            null
        ).use { c ->
            while (c.moveToNext()) {
                val name = c.getString(0)
                if (!name.isNullOrBlank()) tables.add(name)
            }
        }
        return tables
    }

    private fun listColumns(db: SQLiteDatabase, table: String): List<String> {
        val cols = mutableListOf<String>()
        db.rawQuery("PRAGMA table_info(`$table`)", null).use { c ->
            val nameIdx = c.getColumnIndex("name")
            while (c.moveToNext()) {
                if (nameIdx >= 0) cols.add(c.getString(nameIdx))
            }
        }
        return cols
    }

    private fun queryRowCount(db: SQLiteDatabase, table: String): Int {
        return db.rawQuery("SELECT COUNT(*) FROM `$table`", null).use { c ->
            if (c.moveToFirst()) c.getInt(0) else 0
        }
    }

    private fun detectExternalTxTable(db: SQLiteDatabase, tables: List<String>): String? {
        var bestTable: String? = null
        var bestScore = 0
        for (tbl in tables) {
            val cols = listColumns(db, tbl).map { norm(it) }.toSet()
            var score = 0
            if (cols.any { it in setOf("day", "tanggal", "tanggalfaktur", "tglfaktur", "date", "tgl") }) score += 3
            if (cols.any { it in setOf("invoice", "faktur", "nofaktur", "nomorfaktur") }) score += 3
            if (cols.any { it in setOf("product", "namaproduk", "produk", "pcode", "sku") }) score += 2
            if (cols.any { it in setOf("total", "netsales", "amount", "omset", "net") }) score += 2
            if (cols.any { it in setOf("qty", "qtypcs", "qtycarton", "netqty") }) score += 1
            if (score >= 6 && score > bestScore) {
                bestScore = score
                bestTable = tbl
            }
        }
        return bestTable
    }

    private fun detectExternalOutletTable(
        db: SQLiteDatabase,
        tables: List<String>,
        excludeTable: String?
    ): String? {
        var bestTable: String? = null
        var bestScore = 0
        for (tbl in tables) {
            if (tbl.equals(excludeTable, ignoreCase = true)) continue
            val cols = listColumns(db, tbl).map { norm(it) }.toSet()
            var score = 0
            if (cols.any { it in setOf("outletkey", "outletno", "nooutlet", "kodeoutlet", "kodepelanggan") }) score += 3
            if (cols.any { it in setOf("outlet", "namaoutlet", "namatoko", "customer", "pelanggan") }) score += 3
            if (cols.any { it in setOf("salesman", "sales", "rayon", "channel", "tipe", "namaclass") }) score += 2
            if (score >= 5 && score > bestScore) {
                bestScore = score
                bestTable = tbl
            }
        }
        return bestTable
    }

    private fun extractDistinctPeriods(db: SQLiteDatabase, table: String): List<String> {
        val cols = listColumns(db, table)
        val colMap = cols.associateBy { norm(it) }
        val periodeCol = colMap["periode"] ?: colMap["period"] ?: colMap["prd"] ?: colMap["per"]
        val periods = LinkedHashSet<String>()
        if (periodeCol != null) {
            db.rawQuery(
                "SELECT DISTINCT `$periodeCol` FROM `$table` WHERE `$periodeCol` IS NOT NULL AND `$periodeCol` != '' LIMIT 48",
                null
            ).use { c ->
                while (c.moveToNext()) {
                    val v = M245Formatters.normalizeFiscalPeriod(c.getString(0))
                    if (v.isNotEmpty()) periods.add(v)
                }
            }
        }
        return periods.sortedWith { a, b -> M245AnalyticsEngine.comparePeriods(a, b) }
    }

    private fun readUploadedFilesTable(db: SQLiteDatabase, table: String): List<UploadedFileEntity> {
        val result = mutableListOf<UploadedFileEntity>()
        db.rawQuery("SELECT * FROM `$table`", null).use { c ->
            val idx = buildColIndex(c)
            while (c.moveToNext()) {
                val fn = str(c, idx, "filename", "name")
                if (fn.isBlank()) continue
                result.add(
                    UploadedFileEntity(
                        fileName = fn,
                        fileType = str(c, idx, "filetype", "type").ifBlank { "LBP" },
                        sizeBytes = lng(c, idx, "sizebytes", "size"),
                        rowCount = lng(c, idx, "rowcount", "rows").toInt(),
                        errorCount = lng(c, idx, "errorcount", "errors").toInt(),
                        monthsCsv = str(c, idx, "monthscsv", "months")
                            .split(",")
                            .asSequence()
                            .map { M245Formatters.normalizeFiscalPeriod(it) }
                            .filter { it.isNotEmpty() }
                            .distinct()
                            .sortedWith { a, b -> M245AnalyticsEngine.comparePeriods(a, b) }
                            .joinToString(","),
                        uploadedAt = lng(c, idx, "uploadedat").takeIf { it > 0L } ?: System.currentTimeMillis()
                    )
                )
            }
        }
        return result
    }

    private fun readTransactionsFromTable(
        db: SQLiteDatabase,
        table: String,
        fallbackFileName: String
    ): List<TransactionEntity> {
        val rows = mutableListOf<TransactionEntity>()
        db.rawQuery("SELECT * FROM `$table`", null).use { c ->
            val idx = buildColIndex(c)
            while (c.moveToNext()) {
                val rawDay = str(c, idx, "day", "tanggalfaktur", "tanggal", "tglfaktur", "tgl", "date")
                val day = normalizeDateIso(rawDay)
                if (day.isBlank()) continue
                val periode = M245Formatters.normalizeFiscalPeriod(
                    str(c, idx, "periode", "period", "prd", "per")
                )
                val tt = str(c, idx, "tt", "transtype", "tipetransaksi").ifBlank { "F" }.uppercase(Locale.ROOT)
                val outletNo = str(c, idx, "outletno", "nooutlet", "kodeoutlet", "kodepelanggan")
                val outlet = str(c, idx, "outlet", "namaoutlet", "namatoko", "customer").ifBlank { "(tanpa nama)" }
                val outletKey = str(c, idx, "outletkey").ifBlank { "$outletNo|$outlet" }
                val kemasan = str(c, idx, "kemasan", "packaging")
                val qty = dbl(c, idx, "qty", "qtypcs", "quantity", "pcs")
                val cfRaw = dbl(c, idx, "cartonfactor")
                val cf = if (cfRaw > 0.0) cfRaw else extractCartonFactor(kemasan)
                val netQty = dblOrNull(c, idx, "netqty") ?: if (tt == "R") -abs(qty) else abs(qty)
                val qtyCarton = dblOrNull(c, idx, "qtycarton", "carton", "karton")
                    ?: if (cf > 0.0) abs(qty) / cf else 0.0
                val netCarton = dblOrNull(c, idx, "netcarton") ?: if (tt == "R") -qtyCarton else qtyCarton
                val amount = dbl(c, idx, "amount", "gross", "bruto")
                val total = dblOrNull(c, idx, "total", "netsales", "omset", "net") ?: amount

                rows.add(
                    TransactionEntity(
                        fileName = str(c, idx, "filename").ifBlank { fallbackFileName },
                        day = day,
                        periode = periode,
                        week = M245ValueParser.normalizeWeekColumn(str(c, idx, "week", "minggu")),
                        invoice = str(c, idx, "invoice", "faktur", "nofaktur", "nomorfaktur").ifBlank { "-" },
                        tt = tt,
                        salesman = str(c, idx, "salesman", "namasalesman", "sales").ifBlank { "—" },
                        salesTeam = str(c, idx, "salesteam", "team", "timsales").ifBlank { "—" },
                        rayon = str(c, idx, "rayon", "namarayon", "koderayon", "wilayah", "area", "areasales", "region", "distrik", "cluster", "zona", "subrayon").ifBlank { "—" },
                        outletNo = outletNo,
                        outlet = outlet,
                        outletKey = outletKey,
                        tipe = str(c, idx, "tipe", "tipeoutlet", "namaclass", "class").ifBlank { "—" },
                        pcode = str(c, idx, "pcode", "kodeproduk", "sku"),
                        product = str(c, idx, "product", "namaproduk", "produk").ifBlank { "(tanpa nama)" },
                        kemasan = kemasan,
                        cartonFactor = cf,
                        subbrand = str(
                            c, idx,
                            "subbrandname", "subrandname", "namasubbrand", "namasubrand",
                            "subbrand", "subrand"
                        ).ifBlank { "—" },
                        divisi = str(c, idx, "divisi", "division", "kategori").ifBlank { "—" },
                        qty = qty,
                        netQty = netQty,
                        qtyCarton = qtyCarton,
                        netCarton = netCarton,
                        amount = amount,
                        disc = dbl(c, idx, "disc", "diskon"),
                        disc1kh = dbl(c, idx, "disc1kh"),
                        pro = dbl(c, idx, "pro", "proamount", "promo"),
                        total = total,
                        channel = str(c, idx, "channel", "kanal").ifBlank { "—" },
                        kabupaten = str(c, idx, "kabupaten", "kab", "kota").ifBlank { "—" },
                        kecamatan = str(c, idx, "kecamatan", "kec").ifBlank { "—" },
                        kelurahan = str(c, idx, "kelurahan", "desa").ifBlank { "—" }
                    )
                )
            }
        }
        return rows
    }

    private fun readOutletsFromTable(
        db: SQLiteDatabase,
        table: String,
        fallbackFileName: String
    ): List<OutletMasterEntity> {
        val map = LinkedHashMap<String, OutletMasterEntity>()
        db.rawQuery("SELECT * FROM `$table`", null).use { c ->
            val idx = buildColIndex(c)
            while (c.moveToNext()) {
                val no = str(c, idx, "outletno", "nooutlet", "kodeoutlet", "kodepelanggan")
                val nm = str(c, idx, "outlet", "namaoutlet", "namatoko", "customer", "pelanggan")
                val key = str(c, idx, "outletkey").ifBlank { no.ifBlank { nm } }
                if (key.isBlank()) continue
                map[key] = OutletMasterEntity(
                    outletKey = key,
                    fileName = str(c, idx, "filename").ifBlank { "$fallbackFileName (DMP)" },
                    outletNo = no,
                    outlet = nm.ifBlank { no },
                    rayon = str(c, idx, "rayon", "namarayon", "koderayon", "wilayah", "area", "areasales", "region", "distrik", "cluster", "zona", "subrayon").ifBlank { "—" },
                    kabupaten = str(c, idx, "kabupaten", "kab", "kota").ifBlank { "—" },
                    kecamatan = str(c, idx, "kecamatan", "kec").ifBlank { "—" },
                    kelurahan = str(c, idx, "kelurahan", "desa").ifBlank { "—" },
                    tipe = str(c, idx, "tipe", "tipeoutlet", "namaclass", "kodeclass", "class").ifBlank { "—" },
                    grup = str(c, idx, "grup", "grupoutlet", "namakodegroupoutlet").ifBlank { "—" },
                    channel = str(c, idx, "channel", "kanal", "namachannel").ifBlank { "—" },
                    salesman = str(c, idx, "salesman", "sales", "namasales").ifBlank { "—" },
                    salesTeam = str(c, idx, "salesteam", "teamsales", "namateam").ifBlank { "—" },
                    kreditLimit = dbl(c, idx, "kreditlimit", "creditlimit", "limitkredit")
                )
            }
        }
        return map.values.toList()
    }

    private fun readAppSettingsTable(db: SQLiteDatabase, table: String): List<AppSettingEntity> {
        val list = mutableListOf<AppSettingEntity>()
        db.rawQuery("SELECT * FROM `$table`", null).use { c ->
            val idx = buildColIndex(c)
            while (c.moveToNext()) {
                val k = str(c, idx, "settingkey", "key")
                if (k.isBlank()) continue
                list.add(AppSettingEntity(k, str(c, idx, "settingvalue", "value")))
            }
        }
        return list
    }

    private fun readSettingConfigsTable(db: SQLiteDatabase, table: String): List<SettingConfigEntity> {
        val list = mutableListOf<SettingConfigEntity>()
        db.rawQuery("SELECT * FROM `$table`", null).use { c ->
            val idx = buildColIndex(c)
            while (c.moveToNext()) {
                val id = str(c, idx, "configid", "id")
                val mod = str(c, idx, "modulekey", "module")
                if (id.isBlank() || mod.isBlank()) continue
                list.add(
                    SettingConfigEntity(
                        configId = id,
                        moduleKey = mod,
                        periodKey = str(c, idx, "periodkey", "period"),
                        title = str(c, idx, "title", "name"),
                        isActive = lng(c, idx, "isactive", "active") != 0L,
                        startDate = str(c, idx, "startdate"),
                        endDate = str(c, idx, "enddate"),
                        payloadJson = str(c, idx, "payloadjson", "payload").ifBlank { "{}" },
                        updatedAt = lng(c, idx, "updatedat").takeIf { it > 0L } ?: System.currentTimeMillis()
                    )
                )
            }
        }
        return list
    }

    private fun readOutletFollowUpsTable(db: SQLiteDatabase, table: String): List<OutletFollowUpEntity> {
        val list = mutableListOf<OutletFollowUpEntity>()
        db.rawQuery("SELECT * FROM `$table`", null).use { c ->
            val idx = buildColIndex(c)
            while (c.moveToNext()) {
                val key = str(c, idx, "outletkey", "key")
                if (key.isBlank()) continue
                list.add(
                    OutletFollowUpEntity(
                        outletKey = key,
                        outletNo = str(c, idx, "outletno"),
                        outletName = str(c, idx, "outletname", "outlet"),
                        salesman = str(c, idx, "salesman").ifBlank { "—" },
                        status = str(c, idx, "status").ifBlank { "NONE" },
                        isPriority = lng(c, idx, "ispriority", "priority") != 0L,
                        note = str(c, idx, "note", "catatan"),
                        nextVisitDate = str(c, idx, "nextvisitdate"),
                        updatedAt = lng(c, idx, "updatedat").takeIf { it > 0L } ?: System.currentTimeMillis()
                    )
                )
            }
        }
        return list
    }

    private fun readCompetitorSurveysTable(db: SQLiteDatabase, table: String): List<CompetitorSurveyEntity> {
        val list = mutableListOf<CompetitorSurveyEntity>()
        val now = System.currentTimeMillis()
        val today = java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).format(java.util.Date(now))
        db.rawQuery("SELECT * FROM `$table`", null).use { c ->
            val idx = buildColIndex(c)
            while (c.moveToNext()) {
                val outletName = str(c, idx, "outletname", "outlet")
                val brand = str(c, idx, "competitorbrand", "brand")
                if (outletName.isBlank() || brand.isBlank()) continue
                val prod = str(c, idx, "competitorproduct", "product", "sku").ifBlank { brand }
                list.add(
                    CompetitorSurveyEntity(
                        surveyDate = normalizeDateIso(str(c, idx, "surveydate", "date", "tanggal")).ifBlank { today },
                        outletKey = str(c, idx, "outletkey"),
                        outletNo = str(c, idx, "outletno"),
                        outletName = outletName,
                        salesman = str(c, idx, "salesman").ifBlank { "—" },
                        rayon = str(c, idx, "rayon").ifBlank { "—" },
                        kabupaten = str(c, idx, "kabupaten").ifBlank { "—" },
                        competitorBrand = brand,
                        competitorProduct = prod,
                        ownProductRef = str(c, idx, "ownproductref", "ownproduct"),
                        competitorPrice = dbl(c, idx, "competitorprice", "price"),
                        ownPrice = dbl(c, idx, "ownprice"),
                        priceUnit = str(c, idx, "priceunit", "unit").ifBlank { "KARTON" },
                        promoType = str(c, idx, "promotype", "promo").ifBlank { "TIDAK_ADA" },
                        promoDetail = str(c, idx, "promodetail"),
                        stockStatus = str(c, idx, "stockstatus", "stock").ifBlank { "NORMAL" },
                        shelfVisibility = str(c, idx, "shelfvisibility", "visibility").ifBlank { "SEIMBANG" },
                        threatLevel = str(c, idx, "threatlevel", "threat").ifBlank { "SEDANG" },
                        notes = str(c, idx, "notes", "catatan"),
                        photoPath = str(c, idx, "photopath", "photo"),
                        gpsLat = dblOrNull(c, idx, "gpslat", "lat", "latitude"),
                        gpsLng = dblOrNull(c, idx, "gpslng", "lng", "longitude"),
                        gpsAccuracyMeters = dblOrNull(c, idx, "gpsaccuracymeters", "accuracy")?.toFloat(),
                        gpsAltitudeMeters = dblOrNull(c, idx, "gpsaltitudemeters", "altitude"),
                        compassDegrees = dblOrNull(c, idx, "compassdegrees", "compass")?.toFloat(),
                        gpsAddress = str(c, idx, "gpsaddress", "address", "alamat"),
                        gpsCapturedAt = lng(c, idx, "gpscapturedat"),
                        createdAt = lng(c, idx, "createdat").takeIf { it > 0L } ?: now,
                        updatedAt = lng(c, idx, "updatedat").takeIf { it > 0L } ?: now
                    )
                )
            }
        }
        return list
    }

    private fun readInsightActionsTable(db: SQLiteDatabase, table: String): List<InsightActionEntity> {
        val list = mutableListOf<InsightActionEntity>()
        val now = System.currentTimeMillis()
        db.rawQuery("SELECT * FROM `$table`", null).use { c ->
            val idx = buildColIndex(c)
            while (c.moveToNext()) {
                val key = str(c, idx, "insightkey", "key")
                if (key.isBlank()) continue
                list.add(
                    InsightActionEntity(
                        insightKey = key,
                        category = str(c, idx, "category").ifBlank { "PENJUALAN" },
                        severity = str(c, idx, "severity").ifBlank { "PERHATIAN" },
                        title = str(c, idx, "title"),
                        status = str(c, idx, "status").ifBlank { "OPEN" },
                        note = str(c, idx, "note", "catatan"),
                        updatedAt = lng(c, idx, "updatedat").takeIf { it > 0L } ?: now
                    )
                )
            }
        }
        return list
    }

    private fun readFilterPresetsTable(db: SQLiteDatabase, table: String): List<FilterPresetEntity> {
        val list = mutableListOf<FilterPresetEntity>()
        val now = System.currentTimeMillis()
        db.rawQuery("SELECT * FROM `$table`", null).use { c ->
            val idx = buildColIndex(c)
            while (c.moveToNext()) {
                val id = str(c, idx, "presetid", "id")
                val name = str(c, idx, "name", "title")
                if (id.isBlank() || name.isBlank()) continue
                list.add(
                    FilterPresetEntity(
                        presetId = id,
                        name = name,
                        isLastUsed = lng(c, idx, "islastused") != 0L,
                        payloadJson = str(c, idx, "payloadjson", "payload").ifBlank { "{}" },
                        activeCount = lng(c, idx, "activecount").toInt(),
                        createdAt = lng(c, idx, "createdat").takeIf { it > 0L } ?: now,
                        updatedAt = lng(c, idx, "updatedat").takeIf { it > 0L } ?: now
                    )
                )
            }
        }
        return list
    }

    private fun readSalesmanReportLogsTable(db: SQLiteDatabase, table: String): List<SalesmanReportLogEntity> {
        val list = mutableListOf<SalesmanReportLogEntity>()
        val now = System.currentTimeMillis()
        db.rawQuery("SELECT * FROM `$table`", null).use { c ->
            val idx = buildColIndex(c)
            while (c.moveToNext()) {
                val sm = str(c, idx, "salesmanname", "salesman")
                if (sm.isBlank()) continue
                list.add(
                    SalesmanReportLogEntity(
                        scopeType = str(c, idx, "scopetype", "scope").ifBlank { "SINGLE" },
                        salesmanName = sm,
                        reportFormat = str(c, idx, "reportformat", "format").ifBlank { "PDF" },
                        title = str(c, idx, "title"),
                        periodSummary = str(c, idx, "periodsummary"),
                        sectionsCsv = str(c, idx, "sectionscsv"),
                        supervisorNote = str(c, idx, "supervisornote", "note"),
                        omsetValue = dbl(c, idx, "omsetvalue", "omset"),
                        cartonValue = dbl(c, idx, "cartonvalue", "carton"),
                        oaCount = lng(c, idx, "oacount", "oa").toInt(),
                        notYetCount = lng(c, idx, "notyetcount").toInt(),
                        createdAt = lng(c, idx, "createdat").takeIf { it > 0L } ?: now
                    )
                )
            }
        }
        return list
    }

    private fun readRayonAliasesTable(db: SQLiteDatabase, table: String): List<RayonAliasEntity> {
        val list = mutableListOf<RayonAliasEntity>()
        val now = System.currentTimeMillis()
        db.rawQuery("SELECT * FROM `$table`", null).use { c ->
            val idx = buildColIndex(c)
            while (c.moveToNext()) {
                val rawKey = str(c, idx, "rawkey", "raw").lowercase(Locale.ROOT)
                val canonical = str(c, idx, "canonicalrayon", "canonical", "target")
                if (rawKey.isBlank() || canonical.isBlank()) continue
                list.add(
                    RayonAliasEntity(
                        rawKey = rawKey,
                        rawLabel = str(c, idx, "rawlabel", "raw").ifBlank { rawKey },
                        canonicalRayon = canonical,
                        note = str(c, idx, "note"),
                        updatedAt = lng(c, idx, "updatedat").takeIf { it > 0L } ?: now
                    )
                )
            }
        }
        return list
    }

    private fun readDailyActivityCategoriesTable(
        db: SQLiteDatabase,
        table: String
    ): List<DailyActivityCategoryEntity> {
        val list = mutableListOf<DailyActivityCategoryEntity>()
        val now = System.currentTimeMillis()
        db.rawQuery("SELECT * FROM `$table`", null).use { c ->
            val idx = buildColIndex(c)
            while (c.moveToNext()) {
                val code = str(c, idx, "code")
                val label = str(c, idx, "label", "name")
                if (code.isBlank() || label.isBlank()) continue
                list.add(
                    DailyActivityCategoryEntity(
                        code = code,
                        label = label,
                        colorTone = str(c, idx, "colortone", "tone").ifBlank { "PRIMARY" },
                        createdAt = lng(c, idx, "createdat").takeIf { it > 0L } ?: now
                    )
                )
            }
        }
        return list
    }

    private fun readDailyActivitiesTable(
        db: SQLiteDatabase,
        table: String
    ): List<DailyActivityEntity> {
        val list = mutableListOf<DailyActivityEntity>()
        val now = System.currentTimeMillis()
        db.rawQuery("SELECT * FROM `$table`", null).use { c ->
            val idx = buildColIndex(c)
            while (c.moveToNext()) {
                val title = str(c, idx, "title", "namaaktifitas", "namaaktivitas")
                if (title.isBlank()) continue
                list.add(
                    DailyActivityEntity(
                        id = 0,
                        activityDate = str(c, idx, "activitydate", "tanggal", "date"),
                        activityTime = str(c, idx, "activitytime", "jam", "time"),
                        categoryCode = str(c, idx, "categorycode", "category").ifBlank { "DATA" },
                        categoryLabel = str(c, idx, "categorylabel", "categoryname").ifBlank { "Data" },
                        title = title,
                        details = str(c, idx, "details", "rincian"),
                        resultText = str(c, idx, "resulttext", "hasil", "result"),
                        resultStatus = str(c, idx, "resultstatus", "status").ifBlank { "SELESAI" },
                        salesman = str(c, idx, "salesman"),
                        outletKey = str(c, idx, "outletkey"),
                        outletName = str(c, idx, "outletname", "outlet"),
                        outletChannel = str(c, idx, "outletchannel", "channel", "tipe"),
                        rayon = str(c, idx, "rayon"),
                        resultOutcome = str(c, idx, "resultoutcome", "outcome"),
                        orderItemsJson = str(c, idx, "orderitemsjson", "orderitems").ifBlank { "[]" },
                        billingTargetAmount = dbl(c, idx, "billingtargetamount", "targettagihan"),
                        billingCollectedAmount = dbl(c, idx, "billingcollectedamount", "tertagih"),
                        billingStatus = str(c, idx, "billingstatus"),
                        gpsLat = dblOrNull(c, idx, "gpslat", "lat", "latitude"),
                        gpsLng = dblOrNull(c, idx, "gpslng", "lng", "longitude"),
                        gpsAccuracyMeters = dblOrNull(c, idx, "gpsaccuracymeters", "accuracy")?.toFloat(),
                        gpsAltitudeMeters = dblOrNull(c, idx, "gpsaltitudemeters", "altitude"),
                        compassDegrees = dblOrNull(c, idx, "compassdegrees", "compass")?.toFloat(),
                        gpsAddress = str(c, idx, "gpsaddress", "address", "alamat"),
                        gpsCapturedAt = lng(c, idx, "gpscapturedat"),
                        photoPathsJson = str(c, idx, "photopathsjson", "photos").ifBlank { "[]" },
                        photoMetaJson = str(c, idx, "photometajson", "photometa").ifBlank { "[]" },
                        createdAt = lng(c, idx, "createdat").takeIf { it > 0L } ?: now,
                        updatedAt = lng(c, idx, "updatedat").takeIf { it > 0L } ?: now
                    )
                )
            }
        }
        return list
    }

    private fun readProductMasterTable(
        db: SQLiteDatabase,
        table: String
    ): List<ProductMasterEntity> {
        val list = mutableListOf<ProductMasterEntity>()
        val now = System.currentTimeMillis()
        db.rawQuery("SELECT * FROM `$table`", null).use { c ->
            val idx = buildColIndex(c)
            while (c.moveToNext()) {
                val pcode = str(c, idx, "pcode", "kodeproduk", "kode", "sku")
                val name = str(c, idx, "productname", "namaproduk", "produk", "product", "name")
                if (pcode.isBlank() && name.isBlank()) continue
                list.add(
                    ProductMasterEntity(
                        pcode = pcode.ifBlank { name.uppercase(Locale.ROOT).take(32) },
                        productName = name.ifBlank { pcode },
                        divisi = str(c, idx, "divisi", "division", "kategori").ifBlank { "—" },
                        subbrand = str(
                            c, idx,
                            "subbrandname", "subrandname", "namasubbrand", "namasubrand",
                            "subbrand", "subrand", "brand"
                        ).ifBlank { "—" },
                        kemasan = str(c, idx, "kemasan", "packaging", "pack"),
                        unit = str(c, idx, "unit", "satuan").ifBlank { "carton" },
                        isiPerCarton = dbl(c, idx, "isipercarton", "isi", "cartonfactor"),
                        priceCarton = dbl(c, idx, "pricecarton", "harga", "price"),
                        sourceFile = str(c, idx, "sourcefile", "filename"),
                        updatedAt = lng(c, idx, "updatedat").takeIf { it > 0L } ?: now
                    )
                )
            }
        }
        return list
    }

    private fun readStockCardsTable(
        db: SQLiteDatabase,
        table: String
    ): List<StockCardEntity> {
        val list = mutableListOf<StockCardEntity>()
        val now = System.currentTimeMillis()
        db.rawQuery("SELECT * FROM `$table`", null).use { c ->
            val idx = buildColIndex(c)
            while (c.moveToNext()) {
                val outletName = str(c, idx, "outletname", "outlet", "namatoko")
                if (outletName.isBlank()) continue
                list.add(
                    StockCardEntity(
                        id = 0,
                        visitDate = str(c, idx, "visitdate", "tanggal", "date"),
                        visitTime = str(c, idx, "visittime", "jam", "time"),
                        outletKey = str(c, idx, "outletkey"),
                        outletNo = str(c, idx, "outletno"),
                        outletName = outletName,
                        outletType = str(c, idx, "outlettype", "tipe", "channel"),
                        salesman = str(c, idx, "salesman"),
                        rayon = str(c, idx, "rayon"),
                        kabupaten = str(c, idx, "kabupaten"),
                        itemsJson = str(c, idx, "itemsjson", "items").ifBlank { "[]" },
                        gpsLat = dblOrNull(c, idx, "gpslat", "lat", "latitude"),
                        gpsLng = dblOrNull(c, idx, "gpslng", "lng", "longitude"),
                        gpsAccuracyMeters = dblOrNull(c, idx, "gpsaccuracymeters", "accuracy")?.toFloat(),
                        gpsAltitudeMeters = dblOrNull(c, idx, "gpsaltitudemeters", "altitude"),
                        compassDegrees = dblOrNull(c, idx, "compassdegrees", "compass")?.toFloat(),
                        gpsAddress = str(c, idx, "gpsaddress", "address"),
                        gpsCapturedAt = lng(c, idx, "gpscapturedat"),
                        photoPathsJson = str(c, idx, "photopathsjson", "photos").ifBlank { "[]" },
                        photoMetaJson = str(c, idx, "photometajson", "photometa").ifBlank { "[]" },
                        notes = str(c, idx, "notes", "catatan"),
                        createdAt = lng(c, idx, "createdat").takeIf { it > 0L } ?: now,
                        updatedAt = lng(c, idx, "updatedat").takeIf { it > 0L } ?: now
                    )
                )
            }
        }
        return list
    }

    private fun norm(s: String): String = s.lowercase(Locale.ROOT).replace(nonAlphaNum, "")

    private fun buildColIndex(c: Cursor): Map<String, Int> {
        val map = HashMap<String, Int>(c.columnCount)
        for (i in 0 until c.columnCount) {
            map[norm(c.getColumnName(i))] = i
        }
        return map
    }

    private fun str(c: Cursor, idx: Map<String, Int>, vararg aliases: String): String {
        for (a in aliases) {
            val col = idx[a] ?: continue
            if (!c.isNull(col)) return c.getString(col)?.trim().orEmpty()
        }
        return ""
    }

    private fun dblOrNull(c: Cursor, idx: Map<String, Int>, vararg aliases: String): Double? {
        for (a in aliases) {
            val col = idx[a] ?: continue
            if (c.isNull(col)) continue
            val v = when (c.getType(col)) {
                Cursor.FIELD_TYPE_FLOAT -> c.getDouble(col)
                Cursor.FIELD_TYPE_INTEGER -> c.getLong(col).toDouble()
                else -> parseNumericString(c.getString(col))
            }
            if (v.isFinite()) return v
        }
        return null
    }

    private fun dbl(c: Cursor, idx: Map<String, Int>, vararg aliases: String): Double =
        dblOrNull(c, idx, *aliases) ?: 0.0

    private fun lng(c: Cursor, idx: Map<String, Int>, vararg aliases: String): Long {
        for (a in aliases) {
            val col = idx[a] ?: continue
            if (c.isNull(col)) continue
            return when (c.getType(col)) {
                Cursor.FIELD_TYPE_INTEGER -> c.getLong(col)
                Cursor.FIELD_TYPE_FLOAT -> c.getDouble(col).toLong()
                else -> c.getString(col)?.trim()?.toLongOrNull() ?: 0L
            }
        }
        return 0L
    }

    private fun parseNumericString(raw: String?): Double =
        M245ValueParser.toNum(raw).takeIf { it.isFinite() } ?: 0.0

    private fun extractCartonFactor(kemasan: String): Double =
        M245ValueParser.parseCartonFactor(kemasan).takeIf { it.isFinite() } ?: 0.0

    private fun normalizeDateIso(raw: String): String {
        val s = raw.trim()
        if (s.isEmpty()) return ""
        ymdRegex.find(s)?.let { m ->
            val y = m.groupValues[1].padStart(4, '0')
            val mo = m.groupValues[2].padStart(2, '0')
            val d = m.groupValues[3].padStart(2, '0')
            return "$y-$mo-$d"
        }
        dmyRegex.find(s)?.let { m ->
            val d = m.groupValues[1].padStart(2, '0')
            val mo = m.groupValues[2].padStart(2, '0')
            val yRaw = m.groupValues[3]
            val y = if (yRaw.length == 2) "20$yRaw" else yRaw.padStart(4, '0')
            return "$y-$mo-$d"
        }
        return s.take(10)
    }

    private fun Double.safeDouble(): Double = if (this.isFinite()) this else 0.0
}
