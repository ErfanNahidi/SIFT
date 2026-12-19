package ir.sift.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [SiftRecord::class], version = 5, exportSchema = false)
abstract class SiftDatabase : RoomDatabase() {
    abstract fun siftDao(): SiftDao

    companion object {
        @Volatile
        private var instance: SiftDatabase? = null

        fun get(context: Context): SiftDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    SiftDatabase::class.java,
                    "sift.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_1_3, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .build()
                    .also { instance = it }
            }
        }

        private val MIGRATION_1_3 = object : Migration(1, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE sift_records ADD COLUMN isRead INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE sift_records ADD COLUMN cvss REAL")
                db.execSQL("ALTER TABLE sift_records ADD COLUMN affectedProducts TEXT NOT NULL DEFAULT ''")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sift_records_bookmarked ON sift_records(bookmarked)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sift_records_isRead ON sift_records(isRead)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sift_records_severity ON sift_records(severity)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sift_records_updatedAt ON sift_records(updatedAt)")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE sift_records ADD COLUMN cvss REAL")
                db.execSQL("ALTER TABLE sift_records ADD COLUMN affectedProducts TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE sift_records ADD COLUMN titleFa TEXT")
                db.execSQL("ALTER TABLE sift_records ADD COLUMN descriptionFa TEXT")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE sift_records ADD COLUMN affectedVersionsJson TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE sift_records ADD COLUMN patchInfoJson TEXT NOT NULL DEFAULT '{}'")
            }
        }

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE sift_records ADD COLUMN isRead INTEGER NOT NULL DEFAULT 0")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sift_records_bookmarked ON sift_records(bookmarked)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sift_records_isRead ON sift_records(isRead)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sift_records_severity ON sift_records(severity)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sift_records_updatedAt ON sift_records(updatedAt)")
            }
        }
    }
}
