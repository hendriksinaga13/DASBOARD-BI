package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        UploadedFileEntity::class,
        TransactionEntity::class,
        OutletMasterEntity::class,
        AppSettingEntity::class,
        SettingConfigEntity::class,
        DbTransferLogEntity::class,
        OutletFollowUpEntity::class,
        CompetitorSurveyEntity::class,
        InsightActionEntity::class,
        FilterPresetEntity::class,
        SalesmanReportLogEntity::class,
        RayonAliasEntity::class,
        DailyActivityEntity::class,
        DailyActivityCategoryEntity::class,
        ProductMasterEntity::class,
        StockCardEntity::class,
        MonthlyOutletSummaryEntity::class,
        WeeklyOutletSummaryEntity::class,
        SkuRecencySummaryEntity::class
    ],
    version = 15,
    exportSchema = true
)
abstract class M245Database : RoomDatabase() {
    abstract fun dao(): M245Dao

    companion object {
        @Volatile
        private var INSTANCE: M245Database? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `setting_configs` (
                        `configId` TEXT NOT NULL,
                        `moduleKey` TEXT NOT NULL,
                        `periodKey` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `startDate` TEXT NOT NULL,
                        `endDate` TEXT NOT NULL,
                        `payloadJson` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`configId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_setting_configs_moduleKey` ON `setting_configs` (`moduleKey`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_setting_configs_moduleKey_periodKey` ON `setting_configs` (`moduleKey`, `periodKey`)"
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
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
                    "CREATE INDEX IF NOT EXISTS `index_db_transfer_logs_createdAt` ON `db_transfer_logs` (`createdAt`)"
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `outlet_followups` (
                        `outletKey` TEXT NOT NULL,
                        `outletNo` TEXT NOT NULL,
                        `outletName` TEXT NOT NULL,
                        `salesman` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `isPriority` INTEGER NOT NULL,
                        `note` TEXT NOT NULL,
                        `nextVisitDate` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`outletKey`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_outlet_followups_status` ON `outlet_followups` (`status`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_outlet_followups_isPriority` ON `outlet_followups` (`isPriority`)"
                )
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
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
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_competitor_surveys_surveyDate` ON `competitor_surveys` (`surveyDate`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_competitor_surveys_outletKey` ON `competitor_surveys` (`outletKey`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_competitor_surveys_competitorBrand` ON `competitor_surveys` (`competitorBrand`)"
                )
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `insight_actions` (
                        `insightKey` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `severity` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`insightKey`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_insight_actions_status` ON `insight_actions` (`status`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_insight_actions_category` ON `insight_actions` (`category`)"
                )
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `filter_presets` (
                        `presetId` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `isLastUsed` INTEGER NOT NULL,
                        `payloadJson` TEXT NOT NULL,
                        `activeCount` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`presetId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_filter_presets_isLastUsed` ON `filter_presets` (`isLastUsed`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_filter_presets_updatedAt` ON `filter_presets` (`updatedAt`)"
                )
            }
        }

        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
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
                    "CREATE INDEX IF NOT EXISTS `index_salesman_report_logs_salesmanName` ON `salesman_report_logs` (`salesmanName`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_salesman_report_logs_createdAt` ON `salesman_report_logs` (`createdAt`)"
                )
            }
        }

        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `rayon_aliases` (
                        `rawKey` TEXT NOT NULL,
                        `rawLabel` TEXT NOT NULL,
                        `canonicalRayon` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`rawKey`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_rayon_aliases_canonicalRayon` ON `rayon_aliases` (`canonicalRayon`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_rayon_aliases_updatedAt` ON `rayon_aliases` (`updatedAt`)"
                )
            }
        }

        private val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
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
                        `rayon` TEXT NOT NULL,
                        `billingTargetAmount` REAL NOT NULL,
                        `billingCollectedAmount` REAL NOT NULL,
                        `billingStatus` TEXT NOT NULL,
                        `photoPathsJson` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_daily_activities_activityDate` ON `daily_activities` (`activityDate`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_daily_activities_categoryCode` ON `daily_activities` (`categoryCode`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_daily_activities_updatedAt` ON `daily_activities` (`updatedAt`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `daily_activity_categories` (
                        `code` TEXT NOT NULL,
                        `label` TEXT NOT NULL,
                        `colorTone` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`code`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_daily_activity_categories_createdAt` ON `daily_activity_categories` (`createdAt`)"
                )
            }
        }

        private val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `daily_activities` ADD COLUMN `outletChannel` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `daily_activities` ADD COLUMN `resultOutcome` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `daily_activities` ADD COLUMN `orderItemsJson` TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE `daily_activities` ADD COLUMN `gpsLat` REAL")
                db.execSQL("ALTER TABLE `daily_activities` ADD COLUMN `gpsLng` REAL")
                db.execSQL("ALTER TABLE `daily_activities` ADD COLUMN `gpsAccuracyMeters` REAL")
                db.execSQL("ALTER TABLE `daily_activities` ADD COLUMN `gpsAddress` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `daily_activities` ADD COLUMN `gpsCapturedAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `daily_activities` ADD COLUMN `photoMetaJson` TEXT NOT NULL DEFAULT '[]'")
            }
        }

        private val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `product_master` (
                        `pcode` TEXT NOT NULL,
                        `productName` TEXT NOT NULL,
                        `divisi` TEXT NOT NULL,
                        `subbrand` TEXT NOT NULL,
                        `kemasan` TEXT NOT NULL,
                        `unit` TEXT NOT NULL,
                        `isiPerCarton` REAL NOT NULL,
                        `priceCarton` REAL NOT NULL,
                        `sourceFile` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`pcode`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_product_master_productName` ON `product_master` (`productName`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_product_master_divisi` ON `product_master` (`divisi`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_product_master_subbrand` ON `product_master` (`subbrand`)"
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
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_stock_cards_visitDate` ON `stock_cards` (`visitDate`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_stock_cards_outletKey` ON `stock_cards` (`outletKey`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_stock_cards_updatedAt` ON `stock_cards` (`updatedAt`)"
                )
            }
        }

        private val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `daily_activities` ADD COLUMN `gpsAltitudeMeters` REAL")
                db.execSQL("ALTER TABLE `daily_activities` ADD COLUMN `compassDegrees` REAL")
                db.execSQL("ALTER TABLE `stock_cards` ADD COLUMN `gpsAltitudeMeters` REAL")
                db.execSQL("ALTER TABLE `stock_cards` ADD COLUMN `compassDegrees` REAL")
                db.execSQL("ALTER TABLE `competitor_surveys` ADD COLUMN `gpsLat` REAL")
                db.execSQL("ALTER TABLE `competitor_surveys` ADD COLUMN `gpsLng` REAL")
                db.execSQL("ALTER TABLE `competitor_surveys` ADD COLUMN `gpsAccuracyMeters` REAL")
                db.execSQL("ALTER TABLE `competitor_surveys` ADD COLUMN `gpsAltitudeMeters` REAL")
                db.execSQL("ALTER TABLE `competitor_surveys` ADD COLUMN `compassDegrees` REAL")
                db.execSQL("ALTER TABLE `competitor_surveys` ADD COLUMN `gpsAddress` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `competitor_surveys` ADD COLUMN `gpsCapturedAt` INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `summary_monthly_outlet` (
                        `periode` TEXT NOT NULL,
                        `outletKey` TEXT NOT NULL,
                        `outletNo` TEXT NOT NULL,
                        `outlet` TEXT NOT NULL,
                        `salesman` TEXT NOT NULL,
                        `rayon` TEXT NOT NULL,
                        `divisi` TEXT NOT NULL,
                        `netOmset` REAL NOT NULL,
                        `netCarton` REAL NOT NULL,
                        `grossAmount` REAL NOT NULL,
                        `returnAmount` REAL NOT NULL,
                        `invoiceCount` INTEGER NOT NULL,
                        `skuCount` INTEGER NOT NULL,
                        `isArchived` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`periode`, `outletKey`, `salesman`, `rayon`, `divisi`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_summary_monthly_outlet_periode` ON `summary_monthly_outlet` (`periode`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_summary_monthly_outlet_isArchived` ON `summary_monthly_outlet` (`isArchived`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_summary_monthly_outlet_outletKey` ON `summary_monthly_outlet` (`outletKey`)"
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `summary_weekly_outlet` (
                        `periode` TEXT NOT NULL,
                        `week` TEXT NOT NULL,
                        `outletKey` TEXT NOT NULL,
                        `salesman` TEXT NOT NULL,
                        `rayon` TEXT NOT NULL,
                        `latestDay` TEXT NOT NULL,
                        `netOmset` REAL NOT NULL,
                        `netCarton` REAL NOT NULL,
                        `invoiceCount` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`periode`, `week`, `outletKey`, `salesman`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_summary_weekly_outlet_periode_week` ON `summary_weekly_outlet` (`periode`, `week`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_summary_weekly_outlet_outletKey` ON `summary_weekly_outlet` (`outletKey`)"
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `summary_sku_recency` (
                        `skuKey` TEXT NOT NULL,
                        `pcode` TEXT NOT NULL,
                        `productName` TEXT NOT NULL,
                        `divisi` TEXT NOT NULL,
                        `divisiOrder` INTEGER NOT NULL,
                        `unit` TEXT NOT NULL,
                        `latestDay` TEXT NOT NULL,
                        `latestTxId` INTEGER NOT NULL,
                        `totalCarton` REAL NOT NULL,
                        `outletCount` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`skuKey`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_summary_sku_recency_divisiOrder_latestDay` ON `summary_sku_recency` (`divisiOrder`, `latestDay`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_summary_sku_recency_latestDay` ON `summary_sku_recency` (`latestDay`)"
                )
            }
        }

        private val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_transactions_periode_id` ON `transactions` (`periode`, `id`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_transactions_periode_salesman` ON `transactions` (`periode`, `salesman`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_transactions_periode_outletKey` ON `transactions` (`periode`, `outletKey`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_transactions_periode_pcode` ON `transactions` (`periode`, `pcode`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_transactions_fileName_id` ON `transactions` (`fileName`, `id`)"
                )
            }
        }

        private val PERFORMANCE_CALLBACK = object : Callback() {
            override fun onOpen(db: SupportSQLiteDatabase) {
                super.onOpen(db)
                // Safe WAL-compatible tuning for large multi-hundred-MB LBP datasets
                runSafePragma(db, "PRAGMA synchronous = NORMAL")
                runSafePragma(db, "PRAGMA temp_store = MEMORY")
                runSafePragma(db, "PRAGMA cache_size = -16000")
                runSafePragma(db, "PRAGMA busy_timeout = 5000")
            }
        }

        private fun runSafePragma(db: SupportSQLiteDatabase, sql: String) {
            runCatching {
                db.query(sql).use { cursor ->
                    if (cursor.count > 0) cursor.moveToFirst()
                }
            }
        }

        fun getInstance(context: Context): M245Database {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    M245Database::class.java,
                    "m245_sales_intel.db"
                )
                    .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                    .addCallback(PERFORMANCE_CALLBACK)
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9,
                        MIGRATION_9_10,
                        MIGRATION_10_11,
                        MIGRATION_11_12,
                        MIGRATION_12_13,
                        MIGRATION_13_14,
                        MIGRATION_14_15
                    )
                    // Only wipe on downgrade. A missing upgrade migration must fail loudly instead of
                    // silently deleting every imported transaction, setting and photo reference.
                    .fallbackToDestructiveMigrationOnDowngrade(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
