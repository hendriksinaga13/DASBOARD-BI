package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

data class PeriodRowStat(
    val periode: String,
    val rowCount: Int,
    val netOmset: Double
)

data class PeriodRollupStat(
    val periode: String,
    val rollupRowCount: Int,
    val netOmset: Double,
    val isArchived: Int
)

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

    @Query("DELETE FROM uploaded_files WHERE fileType = :fileType")
    suspend fun clearFilesByType(fileType: String)

    @Query("DELETE FROM app_settings")
    suspend fun clearAppSettings()

    @Query("DELETE FROM setting_configs")
    suspend fun clearSettingConfigs()

    @Query("SELECT * FROM uploaded_files ORDER BY uploadedAt DESC")
    suspend fun getAllFilesOnce(): List<UploadedFileEntity>

    @Query("SELECT * FROM transactions")
    suspend fun getAllTransactionsOnce(): List<TransactionEntity>

    @Query("SELECT COUNT(*) || ':' || COALESCE(MAX(id), 0) || ':' || COALESCE(CAST(SUM(amount) AS INTEGER), 0) || ':' || COALESCE(CAST(SUM(total) AS INTEGER), 0) FROM transactions")
    fun observeTransactionsSignature(): Flow<String>

    @Query("SELECT COUNT(*) || ':' || COALESCE(MAX(outletKey), '') || ':' || COALESCE(MAX(fileName), '') || ':' || COALESCE(SUM(LENGTH(outlet) + LENGTH(rayon) * 3 + LENGTH(channel) * 7 + LENGTH(salesman) * 11 + LENGTH(tipe) * 13), 0) FROM outlet_master")
    fun observeMasterOutletsSignature(): Flow<String>

    @Query("SELECT COUNT(*) FROM transactions")
    suspend fun getTransactionCountOnce(): Int

    @Query("SELECT COUNT(*) FROM outlet_master")
    suspend fun getMasterOutletCountOnce(): Int

    @Query("SELECT DISTINCT periode FROM transactions WHERE periode != ''")
    suspend fun getDistinctTransactionPeriodsOnce(): List<String>

    @Query("SELECT * FROM transactions WHERE periode = :periode ORDER BY id ASC")
    suspend fun getTransactionsByPeriodOnce(periode: String): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE periode != :excludePeriode ORDER BY id ASC LIMIT :limit OFFSET :offset")
    suspend fun getTransactionsExcludingPeriodPaged(
        excludePeriode: String,
        limit: Int,
        offset: Int
    ): List<TransactionEntity>

    @Query("SELECT * FROM transactions ORDER BY id ASC LIMIT :limit OFFSET :offset")
    suspend fun getTransactionsPaged(limit: Int, offset: Int): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE id > :lastId ORDER BY id ASC LIMIT :limit")
    suspend fun getTransactionsAfterId(lastId: Long, limit: Int): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE periode = :periode AND id > :lastId ORDER BY id ASC LIMIT :limit")
    suspend fun getTransactionsByPeriodAfterId(
        periode: String,
        lastId: Long,
        limit: Int
    ): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE periode IN (:periods) AND id > :lastId ORDER BY id ASC LIMIT :limit")
    suspend fun getTransactionsByPeriodsAfterId(
        periods: List<String>,
        lastId: Long,
        limit: Int
    ): List<TransactionEntity>

    @Query("SELECT * FROM outlet_master")
    suspend fun getAllMasterOutletsOnce(): List<OutletMasterEntity>

    @Query("SELECT * FROM outlet_master ORDER BY outletKey ASC LIMIT :limit OFFSET :offset")
    suspend fun getMasterOutletsPaged(limit: Int, offset: Int): List<OutletMasterEntity>

    @Query("SELECT * FROM outlet_master WHERE outletKey > :lastKey ORDER BY outletKey ASC LIMIT :limit")
    suspend fun getMasterOutletsAfterKey(lastKey: String, limit: Int): List<OutletMasterEntity>

    @Query("SELECT * FROM app_settings")
    suspend fun getAllSettingsOnce(): List<AppSettingEntity>

    @Query("SELECT settingValue FROM app_settings WHERE settingKey = :key LIMIT 1")
    suspend fun getSettingValueOnce(key: String): String?

    @Query("SELECT * FROM setting_configs ORDER BY updatedAt DESC")
    suspend fun getAllSettingConfigsOnce(): List<SettingConfigEntity>

    @Query("SELECT * FROM db_transfer_logs ORDER BY createdAt DESC LIMIT 20")
    fun observeDbTransferLogs(): Flow<List<DbTransferLogEntity>>

    @Query("SELECT * FROM db_transfer_logs ORDER BY createdAt DESC LIMIT 100")
    suspend fun getAllDbTransferLogsOnce(): List<DbTransferLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDbTransferLog(log: DbTransferLogEntity)

    @Query("SELECT * FROM outlet_followups ORDER BY updatedAt DESC")
    fun observeOutletFollowUps(): Flow<List<OutletFollowUpEntity>>

    @Query("SELECT * FROM outlet_followups ORDER BY updatedAt DESC")
    suspend fun getAllOutletFollowUpsOnce(): List<OutletFollowUpEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOutletFollowUp(followUp: OutletFollowUpEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOutletFollowUps(followUps: List<OutletFollowUpEntity>)

    @Query("DELETE FROM outlet_followups WHERE outletKey = :outletKey")
    suspend fun deleteOutletFollowUp(outletKey: String)

    @Query("DELETE FROM outlet_followups")
    suspend fun clearOutletFollowUps()

    @Query("SELECT * FROM competitor_surveys ORDER BY surveyDate DESC, updatedAt DESC")
    fun observeCompetitorSurveys(): Flow<List<CompetitorSurveyEntity>>

    @Query("SELECT * FROM competitor_surveys ORDER BY surveyDate DESC, updatedAt DESC")
    suspend fun getAllCompetitorSurveysOnce(): List<CompetitorSurveyEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCompetitorSurvey(survey: CompetitorSurveyEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCompetitorSurveys(surveys: List<CompetitorSurveyEntity>)

    @Query("DELETE FROM competitor_surveys WHERE id = :id")
    suspend fun deleteCompetitorSurvey(id: Long)

    @Query("DELETE FROM competitor_surveys")
    suspend fun clearCompetitorSurveys()

    @Query("SELECT * FROM insight_actions ORDER BY updatedAt DESC")
    fun observeInsightActions(): Flow<List<InsightActionEntity>>

    @Query("SELECT * FROM insight_actions ORDER BY updatedAt DESC")
    suspend fun getAllInsightActionsOnce(): List<InsightActionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInsightAction(action: InsightActionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInsightActions(actions: List<InsightActionEntity>)

    @Query("DELETE FROM insight_actions WHERE insightKey = :insightKey")
    suspend fun deleteInsightAction(insightKey: String)

    @Query("DELETE FROM insight_actions")
    suspend fun clearInsightActions()

    @Query("SELECT * FROM filter_presets WHERE isLastUsed = 0 ORDER BY updatedAt DESC")
    fun observeUserFilterPresets(): Flow<List<FilterPresetEntity>>

    @Query("SELECT * FROM filter_presets ORDER BY isLastUsed ASC, updatedAt DESC")
    suspend fun getAllFilterPresetsOnce(): List<FilterPresetEntity>

    @Query("SELECT * FROM filter_presets WHERE isLastUsed = 1 ORDER BY updatedAt DESC LIMIT 1")
    suspend fun getLastUsedFilterPresetOnce(): FilterPresetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFilterPreset(preset: FilterPresetEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFilterPresets(presets: List<FilterPresetEntity>)

    @Query("DELETE FROM filter_presets WHERE presetId = :presetId")
    suspend fun deleteFilterPreset(presetId: String)

    @Query("DELETE FROM filter_presets WHERE isLastUsed = 1")
    suspend fun clearLastUsedFilterPreset()

    @Query("DELETE FROM filter_presets")
    suspend fun clearFilterPresets()

    @Query("SELECT * FROM salesman_report_logs ORDER BY createdAt DESC LIMIT 50")
    fun observeSalesmanReportLogs(): Flow<List<SalesmanReportLogEntity>>

    @Query("SELECT * FROM salesman_report_logs ORDER BY createdAt DESC LIMIT 200")
    suspend fun getAllSalesmanReportLogsOnce(): List<SalesmanReportLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSalesmanReportLog(log: SalesmanReportLogEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSalesmanReportLogs(logs: List<SalesmanReportLogEntity>)

    @Query("DELETE FROM salesman_report_logs WHERE id = :id")
    suspend fun deleteSalesmanReportLog(id: Long)

    @Query("DELETE FROM salesman_report_logs")
    suspend fun clearSalesmanReportLogs()

    @Query("SELECT * FROM rayon_aliases ORDER BY canonicalRayon ASC, rawLabel ASC")
    fun observeRayonAliases(): Flow<List<RayonAliasEntity>>

    @Query("SELECT * FROM rayon_aliases ORDER BY canonicalRayon ASC, rawLabel ASC")
    suspend fun getAllRayonAliasesOnce(): List<RayonAliasEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRayonAlias(alias: RayonAliasEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRayonAliases(aliases: List<RayonAliasEntity>)

    @Query("DELETE FROM rayon_aliases WHERE rawKey = :rawKey")
    suspend fun deleteRayonAlias(rawKey: String)

    @Query("DELETE FROM rayon_aliases")
    suspend fun clearRayonAliases()

    @Query("SELECT * FROM daily_activities ORDER BY activityDate DESC, activityTime DESC, updatedAt DESC")
    fun observeDailyActivities(): Flow<List<DailyActivityEntity>>

    @Query("SELECT * FROM daily_activities ORDER BY activityDate DESC, activityTime DESC, updatedAt DESC")
    suspend fun getAllDailyActivitiesOnce(): List<DailyActivityEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyActivity(activity: DailyActivityEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDailyActivities(activities: List<DailyActivityEntity>)

    @Query("DELETE FROM daily_activities WHERE id = :id")
    suspend fun deleteDailyActivity(id: Long)

    @Query("DELETE FROM daily_activities")
    suspend fun clearDailyActivities()

    @Query("SELECT * FROM daily_activity_categories ORDER BY createdAt ASC, label ASC")
    fun observeDailyActivityCategories(): Flow<List<DailyActivityCategoryEntity>>

    @Query("SELECT * FROM daily_activity_categories ORDER BY createdAt ASC, label ASC")
    suspend fun getAllDailyActivityCategoriesOnce(): List<DailyActivityCategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyActivityCategory(category: DailyActivityCategoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyActivityCategories(categories: List<DailyActivityCategoryEntity>)

    @Query("DELETE FROM daily_activity_categories WHERE code = :code")
    suspend fun deleteDailyActivityCategory(code: String)

    @Query("DELETE FROM daily_activity_categories")
    suspend fun clearDailyActivityCategories()

    @Query("SELECT * FROM product_master ORDER BY productName ASC, pcode ASC")
    fun observeProductMaster(): Flow<List<ProductMasterEntity>>

    @Query("SELECT * FROM product_master ORDER BY productName ASC, pcode ASC")
    suspend fun getAllProductMasterOnce(): List<ProductMasterEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProductMaster(product: ProductMasterEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProductMasters(products: List<ProductMasterEntity>)

    @Query("DELETE FROM product_master WHERE pcode = :pcode")
    suspend fun deleteProductMaster(pcode: String)

    @Query("DELETE FROM product_master")
    suspend fun clearProductMaster()

    @Query("SELECT * FROM stock_cards ORDER BY visitDate DESC, visitTime DESC, updatedAt DESC")
    fun observeStockCards(): Flow<List<StockCardEntity>>

    @Query("SELECT * FROM stock_cards ORDER BY visitDate DESC, visitTime DESC, updatedAt DESC")
    suspend fun getAllStockCardsOnce(): List<StockCardEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStockCard(card: StockCardEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStockCards(cards: List<StockCardEntity>)

    @Query("DELETE FROM stock_cards WHERE id = :id")
    suspend fun deleteStockCard(id: Long)

    @Query("DELETE FROM stock_cards")
    suspend fun clearStockCards()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFiles(files: List<UploadedFileEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(settings: List<AppSettingEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettingConfigs(configs: List<SettingConfigEntity>)

    @Transaction
    suspend fun applyDatabaseImport(
        replaceMode: Boolean,
        includeTransactions: Boolean,
        includeOutlets: Boolean,
        includeSettings: Boolean,
        includeDailyActivities: Boolean = false,
        includeProductMaster: Boolean = false,
        includeStockCards: Boolean = false,
        files: List<UploadedFileEntity>,
        transactions: List<TransactionEntity>,
        outlets: List<OutletMasterEntity>,
        settings: List<AppSettingEntity>,
        configs: List<SettingConfigEntity>,
        log: DbTransferLogEntity,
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
        if (includeTransactions) {
            if (replaceMode) {
                clearTransactions()
                clearFilesByType("LBP")
            } else {
                val targetFileNames = transactions.map { it.fileName }.distinct()
                targetFileNames.forEach { fn -> deleteTransactionsByFile(fn) }
            }
            val lbpFiles = files.filter { !it.fileType.equals("DMP", ignoreCase = true) }
            if (lbpFiles.isNotEmpty()) upsertFiles(lbpFiles)
            transactions.chunked(750).forEach { chunk ->
                insertTransactions(chunk.map { it.copy(id = 0) })
            }
        }

        if (includeOutlets) {
            if (replaceMode) {
                clearMasterOutlets()
                clearFilesByType("DMP")
                if (outletFollowUps.isNotEmpty()) {
                    clearOutletFollowUps()
                }
                if (competitorSurveys.isNotEmpty()) {
                    clearCompetitorSurveys()
                }
            }
            val dmpFiles = files.filter { it.fileType.equals("DMP", ignoreCase = true) }
            if (dmpFiles.isNotEmpty()) upsertFiles(dmpFiles)
            outlets.chunked(750).forEach { chunk ->
                upsertMasterOutlets(chunk)
            }
            if (outletFollowUps.isNotEmpty()) {
                outletFollowUps.chunked(500).forEach { chunk ->
                    upsertOutletFollowUps(chunk)
                }
            }
            if (competitorSurveys.isNotEmpty()) {
                competitorSurveys.chunked(500).forEach { chunk ->
                    insertCompetitorSurveys(chunk.map { it.copy(id = 0) })
                }
            }
        }

        if (includeSettings) {
            if (replaceMode) {
                clearAppSettings()
                clearSettingConfigs()
                if (insightActions.isNotEmpty()) {
                    clearInsightActions()
                }
                if (filterPresets.isNotEmpty()) {
                    clearFilterPresets()
                }
                if (salesmanReportLogs.isNotEmpty()) {
                    clearSalesmanReportLogs()
                }
                if (rayonAliases.isNotEmpty()) {
                    clearRayonAliases()
                }
            }
            if (settings.isNotEmpty()) upsertSettings(settings)
            if (configs.isNotEmpty()) upsertSettingConfigs(configs)
            if (insightActions.isNotEmpty()) {
                insightActions.chunked(500).forEach { chunk ->
                    upsertInsightActions(chunk)
                }
            }
            if (filterPresets.isNotEmpty()) {
                filterPresets.chunked(500).forEach { chunk ->
                    upsertFilterPresets(chunk)
                }
            }
            if (salesmanReportLogs.isNotEmpty()) {
                salesmanReportLogs.chunked(500).forEach { chunk ->
                    insertSalesmanReportLogs(chunk.map { it.copy(id = 0) })
                }
            }
            if (rayonAliases.isNotEmpty()) {
                rayonAliases.chunked(500).forEach { chunk ->
                    upsertRayonAliases(chunk)
                }
            }
        }

        if (includeDailyActivities) {
            if (replaceMode) {
                if (dailyActivities.isNotEmpty()) clearDailyActivities()
                if (dailyActivityCategories.isNotEmpty()) clearDailyActivityCategories()
            }
            if (dailyActivityCategories.isNotEmpty()) {
                dailyActivityCategories.chunked(200).forEach { chunk ->
                    upsertDailyActivityCategories(chunk)
                }
            }
            if (dailyActivities.isNotEmpty()) {
                dailyActivities.chunked(500).forEach { chunk ->
                    insertDailyActivities(chunk.map { it.copy(id = 0) })
                }
            }
        }

        if (includeProductMaster) {
            if (replaceMode && productMaster.isNotEmpty()) {
                clearProductMaster()
            }
            if (productMaster.isNotEmpty()) {
                productMaster.chunked(500).forEach { chunk ->
                    upsertProductMasters(chunk)
                }
            }
        }

        if (includeStockCards) {
            if (replaceMode && stockCards.isNotEmpty()) {
                clearStockCards()
            }
            if (stockCards.isNotEmpty()) {
                stockCards.chunked(500).forEach { chunk ->
                    insertStockCards(chunk.map { it.copy(id = 0) })
                }
            }
        }

        insertDbTransferLog(log)
    }

    // ===================== STAGE 2 ROLLUP & ARCHIVE QUERIES =====================

    @Query("SELECT COUNT(*) FROM summary_monthly_outlet")
    suspend fun getMonthlyRollupCountOnce(): Int

    @Query("SELECT COUNT(*) FROM summary_weekly_outlet")
    suspend fun getWeeklyRollupCountOnce(): Int

    @Query("SELECT COUNT(*) FROM summary_sku_recency")
    suspend fun getSkuRecencyCountOnce(): Int

    @Query("SELECT COUNT(DISTINCT periode) FROM summary_monthly_outlet WHERE isArchived = 1")
    suspend fun getArchivedPeriodCountOnce(): Int

    @Query("SELECT DISTINCT periode FROM summary_monthly_outlet WHERE isArchived = 1 ORDER BY periode ASC")
    suspend fun getArchivedPeriodsOnce(): List<String>

    @Query("SELECT * FROM summary_sku_recency ORDER BY latestDay DESC, latestTxId DESC, totalCarton DESC LIMIT :limit")
    fun observeTopRecentSkus(limit: Int = 2000): Flow<List<SkuRecencySummaryEntity>>

    @Query("SELECT * FROM summary_sku_recency ORDER BY latestDay DESC, latestTxId DESC, totalCarton DESC LIMIT :limit")
    suspend fun getTopRecentSkusOnce(limit: Int = 2000): List<SkuRecencySummaryEntity>

    @Query("SELECT * FROM summary_weekly_outlet WHERE outletKey = :outletKey ORDER BY periode DESC, week DESC")
    suspend fun getWeeklySummariesForOutletOnce(outletKey: String): List<WeeklyOutletSummaryEntity>

    @Query("SELECT COUNT(*) FROM transactions WHERE periode IN (:periods)")
    suspend fun getTransactionCountByPeriodsOnce(periods: List<String>): Int

    @Query("DELETE FROM transactions WHERE periode IN (:periods)")
    suspend fun deleteTransactionsByPeriods(periods: List<String>)

    @Query("DELETE FROM summary_monthly_outlet WHERE periode IN (:periods)")
    suspend fun deleteMonthlyRollupsByPeriods(periods: List<String>)

    @Query("DELETE FROM summary_weekly_outlet WHERE periode IN (:periods)")
    suspend fun deleteWeeklyRollupsByPeriods(periods: List<String>)

    @Query("SELECT periode, COUNT(*) AS rowCount, COALESCE(SUM(total), 0.0) AS netOmset FROM transactions WHERE periode != '' GROUP BY periode")
    suspend fun getPeriodRowStatsOnce(): List<PeriodRowStat>

    @Query("SELECT periode, COUNT(*) AS rollupRowCount, COALESCE(SUM(netOmset), 0.0) AS netOmset, MAX(isArchived) AS isArchived FROM summary_monthly_outlet WHERE periode != '' GROUP BY periode")
    suspend fun getPeriodRollupStatsOnce(): List<PeriodRollupStat>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSkuRecencyRollups(rows: List<SkuRecencySummaryEntity>)

    @Query("DELETE FROM summary_monthly_outlet")
    suspend fun clearMonthlyRollups()

    @Query("DELETE FROM summary_weekly_outlet")
    suspend fun clearWeeklyRollups()

    @Query("DELETE FROM summary_sku_recency")
    suspend fun clearSkuRecencyRollups()

    @Transaction
    suspend fun clearAllData() {
        clearTransactions()
        clearMasterOutlets()
        clearOutletFollowUps()
        clearCompetitorSurveys()
        clearInsightActions()
        clearSalesmanReportLogs()
        clearDailyActivities()
        clearProductMaster()
        clearStockCards()
        clearLastUsedFilterPreset()
        clearFiles()
        clearMonthlyRollups()
        clearWeeklyRollups()
        clearSkuRecencyRollups()
    }
}

