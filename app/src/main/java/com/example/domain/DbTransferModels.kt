package com.example.domain

import com.example.data.local.AppSettingEntity
import com.example.data.local.CompetitorSurveyEntity
import com.example.data.local.DailyActivityCategoryEntity
import com.example.data.local.DailyActivityEntity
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

enum class DbSourceFormat(val code: String, val label: String) {
    SQLITE_M245("SQLITE_M245", "SQLite M245"),
    SQLITE_EXTERNAL("SQLITE_EXTERNAL", "SQLite Eksternal"),
    JSON_SNAPSHOT("JSON_SNAPSHOT", "Backup JSON M245");

    companion object {
        fun fromCode(code: String): DbSourceFormat =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: SQLITE_M245
    }
}

enum class DbImportMode(val code: String, val label: String, val subtitle: String) {
    MERGE(
        code = "MERGE",
        label = "Gabung (Merge)",
        subtitle = "Pertahankan data lama, tambah & perbarui data baru"
    ),
    REPLACE(
        code = "REPLACE",
        label = "Ganti Total",
        subtitle = "Hapus data lama pada bagian dicentang lalu isi ulang"
    )
}

enum class DbImportCategory(val label: String, val subtitle: String) {
    TRANSACTIONS(
        label = "Transaksi LBP",
        subtitle = "Data faktur, retur, omset, karton & riwayat file"
    ),
    OUTLETS(
        label = "Master Outlet DMP",
        subtitle = "Daftar pelanggan, rayon, channel, tipe & salesman"
    ),
    PRODUCT_MASTER(
        label = "Master Data Produk",
        subtitle = "Katalog SKU, kode produk, divisi, subbrand, kemasan & harga"
    ),
    SETTINGS_AND_RULES(
        label = "Pengaturan & Aturan Komersial",
        subtitle = "Kalender HK Dinamis + Target, Insentif, NPL, Must Have, Fokus & Program"
    ),
    DAILY_ACTIVITY(
        label = "Daily Activity Supervisor",
        subtitle = "Catatan aktivitas harian, hasil, tagihan & kategori kustom"
    ),
    STOCK_CARD(
        label = "Kartu Stok & Saran Order",
        subtitle = "Riwayat audit stok toko, foto confident, GPS, saran & realisasi order"
    )
}

data class DbImportInspection(
    val tempFilePath: String,
    val displayName: String,
    val sizeBytes: Long,
    val format: DbSourceFormat,
    val detectedTables: List<String>,
    val transactionTableName: String? = null,
    val outletTableName: String? = null,
    val transactionCount: Int = 0,
    val outletCount: Int = 0,
    val productMasterCount: Int = 0,
    val settingCount: Int = 0,
    val configCount: Int = 0,
    val fileMetaCount: Int = 0,
    val dailyActivityCount: Int = 0,
    val dailyCategoryCount: Int = 0,
    val stockCardCount: Int = 0,
    val detectedPeriods: List<String> = emptyList(),
    val warnings: List<String> = emptyList()
) {
    val hasTransactions: Boolean get() = transactionCount > 0
    val hasOutlets: Boolean get() = outletCount > 0
    val hasProductMaster: Boolean get() = productMasterCount > 0
    val hasSettingsOrRules: Boolean get() = settingCount > 0 || configCount > 0
    val hasDailyActivities: Boolean get() = dailyActivityCount > 0 || dailyCategoryCount > 0
    val hasStockCards: Boolean get() = stockCardCount > 0

    val availableCategories: Set<DbImportCategory>
        get() = buildSet {
            if (hasTransactions) add(DbImportCategory.TRANSACTIONS)
            if (hasOutlets) add(DbImportCategory.OUTLETS)
            if (hasProductMaster) add(DbImportCategory.PRODUCT_MASTER)
            if (hasSettingsOrRules) add(DbImportCategory.SETTINGS_AND_RULES)
            if (hasDailyActivities) add(DbImportCategory.DAILY_ACTIVITY)
            if (hasStockCards) add(DbImportCategory.STOCK_CARD)
        }
}

data class DbTransferPayload(
    val files: List<UploadedFileEntity> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val outlets: List<OutletMasterEntity> = emptyList(),
    val productMaster: List<ProductMasterEntity> = emptyList(),
    val settings: List<AppSettingEntity> = emptyList(),
    val configs: List<SettingConfigEntity> = emptyList(),
    val outletFollowUps: List<OutletFollowUpEntity> = emptyList(),
    val competitorSurveys: List<CompetitorSurveyEntity> = emptyList(),
    val insightActions: List<InsightActionEntity> = emptyList(),
    val filterPresets: List<FilterPresetEntity> = emptyList(),
    val salesmanReportLogs: List<SalesmanReportLogEntity> = emptyList(),
    val rayonAliases: List<RayonAliasEntity> = emptyList(),
    val dailyActivities: List<DailyActivityEntity> = emptyList(),
    val dailyActivityCategories: List<DailyActivityCategoryEntity> = emptyList(),
    val stockCards: List<StockCardEntity> = emptyList()
)
