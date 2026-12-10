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
        SettingConfigEntity::class
    ],
    version = 2,
    exportSchema = false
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

        fun getInstance(context: Context): M245Database {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    M245Database::class.java,
                    "m245_sales_intel.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
