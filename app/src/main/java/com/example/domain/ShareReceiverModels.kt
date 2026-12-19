package com.example.domain

import android.net.Uri

/**
 * Payload mentah yang diekstrak dari Android Intent (ACTION_SEND / ACTION_SEND_MULTIPLE / ACTION_VIEW).
 */
data class IncomingShareIntentPayload(
    val batchId: Long = System.currentTimeMillis(),
    val action: String = "",
    val mimeType: String? = null,
    val uris: List<Uri> = emptyList(),
    val sharedText: String = "",
    val sharedSubject: String = ""
) {
    val hasContent: Boolean
        get() = uris.isNotEmpty() || sharedText.isNotBlank()
}

/**
 * Klasifikasi otomatis jenis file atau konten yang diterima melalui Share / Open-With.
 */
enum class ShareDetectedKind(
    val label: String,
    val shortBadge: String,
    val isDataImport: Boolean
) {
    LBP_SALES("Transaksi Penjualan (LBP)", "LBP", true),
    DMP_OUTLET("Master Outlet (DMP)", "DMP", true),
    PRODUCT_MASTER("Master Produk (SKU)", "PRODUK", true),
    DATABASE_SQLITE("Backup DB SQLite", "SQLITE", true),
    DATABASE_JSON("Backup DB JSON M245", "DB JSON", true),
    DATABASE_SQL_DUMP("Dump SQL Database", "SQL", true),
    DYNAMIC_KPI_TEMPLATE("Template Studio KPI", "KPI JSON", true),
    FIELD_PHOTO("Foto Lapangan", "FOTO", false),
    FIELD_TEXT("Teks / Catatan WA", "TEKS", false),
    UNSUPPORTED("Format Tidak Didukung", "TIDAK VALID", false)
}

/**
 * Target impor yang dipilih pengguna untuk setiap item file (bisa override deteksi otomatis).
 */
enum class ShareImportTarget(val label: String) {
    AUTO_LBP_DMP("Penjualan / Outlet (LBP/DMP)"),
    PRODUCT_MASTER("Master Produk (SKU)"),
    DATABASE_BACKUP("Backup Database M245"),
    DYNAMIC_KPI_TEMPLATE("Template Studio KPI"),
    FIELD_MEDIA("Foto / Catatan Lapangan"),
    UNSUPPORTED("Tidak Didukung")
}

/**
 * Satu item hasil staging + klasifikasi di dalam Share Receiver Preview Sheet.
 */
data class StagedShareItem(
    val id: String,
    val displayName: String,
    val stagedFilePath: String,
    val mimeType: String,
    val sizeBytes: Long,
    val detectedKind: ShareDetectedKind,
    val selectedTarget: ShareImportTarget,
    val previewSubtitle: String,
    val isSupported: Boolean = true,
    val errorReason: String? = null
) {
    val canSwitchTabularTarget: Boolean
        get() = isSupported && (
            detectedKind == ShareDetectedKind.LBP_SALES ||
                detectedKind == ShareDetectedKind.DMP_OUTLET ||
                detectedKind == ShareDetectedKind.PRODUCT_MASTER
            )

    val isDatabaseTarget: Boolean
        get() = selectedTarget == ShareImportTarget.DATABASE_BACKUP

    val isFieldPhoto: Boolean
        get() = detectedKind == ShareDetectedKind.FIELD_PHOTO
}

/**
 * Mode tampilan Share Receiver Sheet:
 * - DATA_FILES: satu atau banyak file Excel/CSV/TXT/DB/JSON/SQL
 * - FIELD_MEDIA: foto dan/atau teks dari WhatsApp/Galeri untuk diteruskan ke modul lapangan
 */
enum class ShareReceiverMode {
    DATA_FILES,
    FIELD_MEDIA
}

/**
 * State aktif Share Receiver Preview & Routing Sheet di DashboardUiState.
 */
data class PendingShareBatch(
    val batchId: Long,
    val isScanning: Boolean = false,
    val mode: ShareReceiverMode = ShareReceiverMode.DATA_FILES,
    val items: List<StagedShareItem> = emptyList(),
    val sharedText: String = "",
    val sharedSubject: String = "",
    val statusMessage: String = ""
) {
    val validDataItems: List<StagedShareItem>
        get() = items.filter { it.isSupported && it.selectedTarget != ShareImportTarget.FIELD_MEDIA && it.selectedTarget != ShareImportTarget.UNSUPPORTED }

    val photoItems: List<StagedShareItem>
        get() = items.filter { it.isSupported && it.isFieldPhoto }

    val hasAnySupportedItem: Boolean
        get() = items.any { it.isSupported } || sharedText.isNotBlank()
}

/**
 * Prefill data untuk membuka form Aktivitas Harian dari kiriman Share WhatsApp (foto + teks).
 */
data class DailyActivityPrefill(
    val title: String = "",
    val details: String = "",
    val photoPaths: List<String> = emptyList(),
    val categoryCode: String? = null
)

/**
 * Permintaan cepat membuka Catatan Follow-Up Outlet dengan catatan terisi dari kiriman Share.
 */
data class SharedOutletNoteDraft(
    val noteText: String
)
