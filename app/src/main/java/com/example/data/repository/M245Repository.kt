package com.example.data.repository

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.local.AppSettingEntity
import com.example.data.local.M245Dao
import com.example.data.local.OutletMasterEntity
import com.example.data.local.SettingConfigEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.UploadedFileEntity
import com.example.data.parser.DemoDataGenerator
import com.example.data.parser.M245Parser
import com.example.data.parser.ParseError
import com.example.data.parser.ParsedFilePayload
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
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

    suspend fun saveSettingConfig(config: SettingConfigEntity) = withContext(Dispatchers.IO) {
        dao.upsertSettingConfig(config.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteSettingConfig(configId: String) = withContext(Dispatchers.IO) {
        dao.deleteSettingConfig(configId)
    }

    suspend fun exportCsvAndShare(fileName: String, headers: List<String>, rows: List<List<String>>) =
        withContext(Dispatchers.IO) {
            val sb = StringBuilder()
            sb.append('\uFEFF')
            sb.append(headers.joinToString(",") { escapeCsv(it) }).append("\r\n")
            for (row in rows) {
                sb.append(row.joinToString(",") { escapeCsv(it) }).append("\r\n")
            }

            val exportDir = File(appContext.cacheDir, "exports").apply { mkdirs() }
            val outFile = File(exportDir, fileName)
            outFile.writeText(sb.toString(), Charsets.UTF_8)

            val uri = FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                outFile
            )

            withContext(Dispatchers.Main) {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/csv"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, fileName)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(
                    shareIntent,
                    appContext.getString(R.string.share_export_title)
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                appContext.startActivity(chooser)
            }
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
