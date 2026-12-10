package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface M245Dao {

    @Query("SELECT * FROM uploaded_files ORDER BY uploadedAt DESC")
    fun observeFiles(): Flow<List<UploadedFileEntity>>

    @Query("SELECT * FROM transactions")
    fun observeAllTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM outlet_master")
    fun observeAllMasterOutlets(): Flow<List<OutletMasterEntity>>

    @Query("SELECT * FROM app_settings")
    fun observeSettings(): Flow<List<AppSettingEntity>>

    @Query("SELECT * FROM setting_configs ORDER BY updatedAt DESC")
    fun observeSettingConfigs(): Flow<List<SettingConfigEntity>>

    @Query("SELECT * FROM setting_configs WHERE moduleKey = :moduleKey ORDER BY periodKey DESC, updatedAt DESC")
    fun observeSettingConfigsByModule(moduleKey: String): Flow<List<SettingConfigEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettingConfig(config: SettingConfigEntity)

    @Query("DELETE FROM setting_configs WHERE configId = :configId")
    suspend fun deleteSettingConfig(configId: String)

    @Query("DELETE FROM setting_configs WHERE moduleKey = :moduleKey")
    suspend fun deleteSettingConfigsByModule(moduleKey: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFile(file: UploadedFileEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransactions(rows: List<TransactionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMasterOutlets(outlets: List<OutletMasterEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSetting(setting: AppSettingEntity)

    @Query("DELETE FROM transactions WHERE fileName = :fileName")
    suspend fun deleteTransactionsByFile(fileName: String)

    @Query("DELETE FROM outlet_master WHERE fileName = :fileName")
    suspend fun deleteOutletsByFile(fileName: String)

    @Query("DELETE FROM uploaded_files WHERE fileName = :fileName")
    suspend fun deleteFileRecord(fileName: String)

    @Transaction
    suspend fun replaceLbpFile(
        file: UploadedFileEntity,
        rows: List<TransactionEntity>
    ) {
        deleteTransactionsByFile(file.fileName)
        upsertFile(file)
        rows.chunked(750).forEach { chunk ->
            insertTransactions(chunk)
        }
    }

    @Transaction
    suspend fun replaceDmpFile(
        file: UploadedFileEntity,
        outlets: List<OutletMasterEntity>
    ) {
        deleteOutletsByFile(file.fileName)
        upsertFile(file)
        outlets.chunked(750).forEach { chunk ->
            upsertMasterOutlets(chunk)
        }
    }

    @Transaction
    suspend fun removeFileCompletely(fileName: String) {
        deleteTransactionsByFile(fileName)
        deleteOutletsByFile(fileName)
        deleteFileRecord(fileName)
    }

    @Query("DELETE FROM transactions")
    suspend fun clearTransactions()

    @Query("DELETE FROM outlet_master")
    suspend fun clearMasterOutlets()

    @Query("DELETE FROM uploaded_files")
    suspend fun clearFiles()

    @Transaction
    suspend fun clearAllData() {
        clearTransactions()
        clearMasterOutlets()
        clearFiles()
    }
}
