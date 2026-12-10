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
        Index(value = ["outletKey"])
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

