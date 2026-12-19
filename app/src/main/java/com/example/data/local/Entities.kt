package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "uploaded_files")
data class UploadedFileEntity(
    @PrimaryKey val fileName: String,
    val fileType: String, // "LBP" or "DMP"
    val sizeBytes: Long,
    val rowCount: Int,
    val errorCount: Int,
    val monthsCsv: String,
    val uploadedAt: Long
)

@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["fileName"]),
        Index(value = ["periode"]),
        Index(value = ["day"]),
        Index(value = ["salesman"]),
        Index(value = ["outletKey"]),
        Index(value = ["periode", "id"]),
        Index(value = ["periode", "salesman"]),
        Index(value = ["periode", "outletKey"]),
        Index(value = ["periode", "pcode"]),
        Index(value = ["fileName", "id"])
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fileName: String,
    val day: String,
    val periode: String,
    val week: String,
    val invoice: String,
    val tt: String, // "F" (Faktur) or "R" (Return)
    val salesman: String,
    val salesTeam: String,
    val rayon: String,
    val outletNo: String,
    val outlet: String,
    val outletKey: String,
    val tipe: String,
    val pcode: String,
    val product: String,
    val kemasan: String,
    val cartonFactor: Double,
    val subbrand: String,
    val divisi: String,
    val qty: Double,
    val netQty: Double,
    val qtyCarton: Double,
    val netCarton: Double,
    val amount: Double,
    val disc: Double,
    val disc1kh: Double,
    val pro: Double,
    val total: Double,
    val channel: String,
    val kabupaten: String,
    val kecamatan: String,
    val kelurahan: String
)

@Entity(
    tableName = "outlet_master",
    indices = [Index(value = ["fileName"]), Index(value = ["salesman"])]
)
data class OutletMasterEntity(
    @PrimaryKey val outletKey: String,
    val fileName: String,
    val outletNo: String,
    val outlet: String,
    val rayon: String,
    val kabupaten: String,
    val kecamatan: String,
    val kelurahan: String,
    val tipe: String,
    val grup: String,
    val channel: String,
    val salesman: String,
    val salesTeam: String,
    val kreditLimit: Double
)

@Entity(tableName = "app_settings")
data class AppSettingEntity(
    @PrimaryKey val settingKey: String,
    val settingValue: String
)

@Entity(
    tableName = "setting_configs",
    indices = [
        Index(value = ["moduleKey"]),
        Index(value = ["moduleKey", "periodKey"])
    ]
)
data class SettingConfigEntity(
    @PrimaryKey val configId: String,
    val moduleKey: String,
    val periodKey: String,
    val title: String,
    val isActive: Boolean = true,
    val startDate: String = "",
    val endDate: String = "",
    val payloadJson: String = "{}",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "db_transfer_logs",
    indices = [Index(value = ["createdAt"])]
)
data class DbTransferLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val direction: String,      // "IMPORT" or "EXPORT"
    val fileName: String,
    val sourceFormat: String,   // "SQLITE_M245", "SQLITE_EXTERNAL", "JSON_SNAPSHOT"
    val transferMode: String,   // "MERGE", "REPLACE", "BACKUP"
    val transactionCount: Int,
    val outletCount: Int,
    val settingCount: Int,
    val configCount: Int,
    val sizeBytes: Long,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "outlet_followups",
    indices = [
        Index(value = ["status"]),
        Index(value = ["isPriority"])
    ]
)
data class OutletFollowUpEntity(
    @PrimaryKey val outletKey: String,
    val outletNo: String = "",
    val outletName: String = "",
    val salesman: String = "—",
    val status: String = "NONE",      // "NONE", "PRIORITAS", "DIKUNJUNGI", "JANJI_ORDER", "SELESAI"
    val isPriority: Boolean = false,
    val note: String = "",
    val nextVisitDate: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "competitor_surveys",
    indices = [
        Index(value = ["surveyDate"]),
        Index(value = ["outletKey"]),
        Index(value = ["competitorBrand"])
    ]
)
data class CompetitorSurveyEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val surveyDate: String,               // YYYY-MM-DD
    val outletKey: String = "",
    val outletNo: String = "",
    val outletName: String,
    val salesman: String = "—",
    val rayon: String = "—",
    val kabupaten: String = "—",
    val competitorBrand: String,
    val competitorProduct: String,
    val ownProductRef: String = "",
    val competitorPrice: Double = 0.0,
    val ownPrice: Double = 0.0,
    val priceUnit: String = "KARTON",     // "PCS", "RENCENG", "PACK", "KARTON"
    val promoType: String = "TIDAK_ADA",  // "TIDAK_ADA", "DISKON_HARGA", "BONUS_BARANG", "DISPLAY_SEWA", "PROGRAM_POIN", "LAINNYA"
    val promoDetail: String = "",
    val stockStatus: String = "NORMAL",   // "MELIMPAH", "NORMAL", "MENIPIS", "KOSONG"
    val shelfVisibility: String = "SEIMBANG", // "DOMINAN", "SEIMBANG", "MINIM"
    val threatLevel: String = "SEDANG",   // "TINGGI", "SEDANG", "RENDAH"
    val notes: String = "",
    val photoPath: String = "",
    val gpsLat: Double? = null,
    val gpsLng: Double? = null,
    val gpsAccuracyMeters: Float? = null,
    val gpsAltitudeMeters: Double? = null,
    val compassDegrees: Float? = null,
    val gpsAddress: String = "",
    val gpsCapturedAt: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "insight_actions",
    indices = [
        Index(value = ["status"]),
        Index(value = ["category"])
    ]
)
data class InsightActionEntity(
    @PrimaryKey val insightKey: String,
    val category: String = "PENJUALAN",
    val severity: String = "PERHATIAN",
    val title: String = "",
    val status: String = "OPEN",
    val note: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "filter_presets",
    indices = [
        Index(value = ["isLastUsed"]),
        Index(value = ["updatedAt"])
    ]
)
data class FilterPresetEntity(
    @PrimaryKey val presetId: String,
    val name: String,
    val isLastUsed: Boolean = false,
    val payloadJson: String = "{}",
    val activeCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "salesman_report_logs",
    indices = [
        Index(value = ["salesmanName"]),
        Index(value = ["createdAt"])
    ]
)
data class SalesmanReportLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val scopeType: String = "SINGLE",       // "SINGLE" or "TEAM"
    val salesmanName: String = "",
    val reportFormat: String = "PDF",       // "PDF", "IMAGE_PNG", "WHATSAPP_TEXT", "CSV"
    val title: String = "",
    val periodSummary: String = "",
    val sectionsCsv: String = "",
    val supervisorNote: String = "",
    val omsetValue: Double = 0.0,
    val cartonValue: Double = 0.0,
    val oaCount: Int = 0,
    val notYetCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "rayon_aliases",
    indices = [
        Index(value = ["canonicalRayon"]),
        Index(value = ["updatedAt"])
    ]
)
data class RayonAliasEntity(
    @PrimaryKey val rawKey: String,          // Normalized lowercase trimmed key of raw rayon
    val rawLabel: String = "",               // Original raw rayon display label
    val canonicalRayon: String = "",         // Standardized target rayon name
    val note: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "daily_activities",
    indices = [
        Index(value = ["activityDate"]),
        Index(value = ["categoryCode"]),
        Index(value = ["updatedAt"])
    ]
)
data class DailyActivityEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val activityDate: String, // yyyy-MM-dd
    val activityTime: String = "", // HH:mm
    val categoryCode: String, // DATA, TRAINING_CALL, SUPERVISOR_CALL, TAGIH_TAGIHAN, or CUSTOM_*
    val categoryLabel: String,
    val title: String, // Nama aktifitas
    val details: String, // Rincian aktifitas
    val resultText: String, // Hasil
    val resultStatus: String = "SELESAI", // SELESAI, TINDAK_LANJUT, TERTUNDA
    val salesman: String = "",
    val outletKey: String = "",
    val outletName: String = "",
    val outletChannel: String = "", // Grosir, Retail, Semi Grosir, dll
    val rayon: String = "",
    val resultOutcome: String = "", // Order, No Order, Tagih Lunas, Janji Bayar, Follow-Up, dll
    val orderItemsJson: String = "[]", // JSON array of { productName, qty, unit }
    val billingTargetAmount: Double = 0.0,
    val billingCollectedAmount: Double = 0.0,
    val billingStatus: String = "", // LUNAS, SEBAGIAN, JANJI_BAYAR, GAGAL
    val gpsLat: Double? = null,
    val gpsLng: Double? = null,
    val gpsAccuracyMeters: Float? = null,
    val gpsAltitudeMeters: Double? = null,
    val compassDegrees: Float? = null,
    val gpsAddress: String = "",
    val gpsCapturedAt: Long = 0L,
    val photoPathsJson: String = "[]", // JSON array of local JPEG paths
    val photoMetaJson: String = "[]", // JSON array of per-photo GPS & timestamp metadata
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "daily_activity_categories",
    indices = [
        Index(value = ["createdAt"])
    ]
)
data class DailyActivityCategoryEntity(
    @PrimaryKey val code: String,
    val label: String,
    val colorTone: String = "PRIMARY", // INFO, PURPLE, PRIMARY, WARNING, POSITIVE
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "product_master",
    indices = [
        Index(value = ["productName"]),
        Index(value = ["divisi"]),
        Index(value = ["subbrand"])
    ]
)
data class ProductMasterEntity(
    @PrimaryKey val pcode: String,
    val productName: String,
    val divisi: String = "—",
    val subbrand: String = "—",
    val kemasan: String = "",
    val unit: String = "carton",
    val isiPerCarton: Double = 0.0,
    val priceCarton: Double = 0.0,
    val sourceFile: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "stock_cards",
    indices = [
        Index(value = ["visitDate"]),
        Index(value = ["outletKey"]),
        Index(value = ["updatedAt"])
    ]
)
data class StockCardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val visitDate: String, // yyyy-MM-dd
    val visitTime: String = "", // HH:mm
    val outletKey: String = "",
    val outletNo: String = "",
    val outletName: String,
    val outletType: String = "",
    val salesman: String = "",
    val rayon: String = "",
    val kabupaten: String = "",
    val itemsJson: String = "[]",
    val gpsLat: Double? = null,
    val gpsLng: Double? = null,
    val gpsAccuracyMeters: Float? = null,
    val gpsAltitudeMeters: Double? = null,
    val compassDegrees: Float? = null,
    val gpsAddress: String = "",
    val gpsCapturedAt: Long = 0L,
    val photoPathsJson: String = "[]",
    val photoMetaJson: String = "[]",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "summary_monthly_outlet",
    primaryKeys = ["periode", "outletKey", "salesman", "rayon", "divisi"],
    indices = [
        Index(value = ["periode"]),
        Index(value = ["isArchived"]),
        Index(value = ["outletKey"])
    ]
)
data class MonthlyOutletSummaryEntity(
    val periode: String,
    val outletKey: String,
    val outletNo: String = "",
    val outlet: String = "",
    val salesman: String,
    val rayon: String,
    val divisi: String,
    val netOmset: Double = 0.0,
    val netCarton: Double = 0.0,
    val grossAmount: Double = 0.0,
    val returnAmount: Double = 0.0,
    val invoiceCount: Int = 0,
    val skuCount: Int = 0,
    val isArchived: Int = 0, // 0 = active hot rollup, 1 = permanently archived (> 4 months)
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "summary_weekly_outlet",
    primaryKeys = ["periode", "week", "outletKey", "salesman"],
    indices = [
        Index(value = ["periode", "week"]),
        Index(value = ["outletKey"])
    ]
)
data class WeeklyOutletSummaryEntity(
    val periode: String,
    val week: String,
    val outletKey: String,
    val salesman: String,
    val rayon: String = "",
    val latestDay: String = "",
    val netOmset: Double = 0.0,
    val netCarton: Double = 0.0,
    val invoiceCount: Int = 0,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "summary_sku_recency",
    indices = [
        Index(value = ["divisiOrder", "latestDay"]),
        Index(value = ["latestDay"])
    ]
)
data class SkuRecencySummaryEntity(
    @PrimaryKey val skuKey: String,
    val pcode: String = "",
    val productName: String,
    val divisi: String = "",
    val divisiOrder: Int = Int.MAX_VALUE,
    val unit: String = "carton",
    val latestDay: String = "",
    val latestTxId: Long = 0L,
    val totalCarton: Double = 0.0,
    val outletCount: Int = 0,
    val updatedAt: Long = System.currentTimeMillis()
)





