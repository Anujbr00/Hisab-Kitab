package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        PersonEntity::class,
        LocalAccountEntity::class,
        DebtEntity::class,
        ExpenseEntity::class,
        SubscriptionEntity::class,
        LoanEntity::class,
        GroupEntity::class,
        GroupItemEntity::class
    ],
    version = 7,
    exportSchema = false
)
abstract class HisabDatabase : RoomDatabase() {
    abstract fun dao(): HisabDao

    companion object {
        private val instances = mutableMapOf<String, HisabDatabase>()

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE people ADD COLUMN avatarPreset TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE people ADD COLUMN avatarPhotoPath TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE people ADD COLUMN profileAvatarKey TEXT NOT NULL DEFAULT ''")
                db.execSQL("UPDATE people SET profileAvatarKey = 'shiba' WHERE id = 'p_sanjay' AND verified = 1")
                db.execSQL("UPDATE people SET profileAvatarKey = 'owl' WHERE id = 'p_rohan' AND verified = 1")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val map = mapOf(
                    "fox" to "alex",
                    "cat" to "maya",
                    "panda" to "arjun",
                    "bear" to "kabir",
                    "owl" to "zoya",
                    "bunny" to "priya",
                    "frog" to "dev",
                    "shiba" to "nina"
                )
                map.forEach { (oldId, newId) ->
                    db.execSQL("UPDATE people SET avatarPreset = '$newId' WHERE avatarPreset = '$oldId'")
                    db.execSQL("UPDATE people SET profileAvatarKey = '$newId' WHERE profileAvatarKey = '$oldId'")
                }
                db.execSQL("UPDATE people SET profileAvatarKey = 'arjun' WHERE id = 'p_sanjay' AND verified = 1")
                db.execSQL("UPDATE people SET profileAvatarKey = 'kabir' WHERE id = 'p_rohan' AND verified = 1")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val map = mapOf(
                    "alex" to "male_01",
                    "maya" to "female_01",
                    "arjun" to "male_03",
                    "kabir" to "male_11",
                    "zoya" to "female_04",
                    "priya" to "female_02",
                    "dev" to "male_12",
                    "nina" to "female_11"
                )
                map.forEach { (oldId, newId) ->
                    db.execSQL("UPDATE people SET avatarPreset = '$newId' WHERE avatarPreset = '$oldId'")
                    db.execSQL("UPDATE people SET profileAvatarKey = '$newId' WHERE profileAvatarKey = '$oldId'")
                }
                db.execSQL("UPDATE people SET profileAvatarKey = 'male_03' WHERE id = 'p_sanjay' AND verified = 1")
                db.execSQL("UPDATE people SET profileAvatarKey = 'male_11' WHERE id = 'p_rohan' AND verified = 1")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `local_accounts` (
                        `email` TEXT NOT NULL,
                        `displayName` TEXT NOT NULL,
                        `passwordHash` TEXT NOT NULL,
                        `passwordSalt` TEXT NOT NULL,
                        `hashAlgorithm` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`email`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE people ADD COLUMN publicId TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE debts ADD COLUMN sharedPaymentId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE debts ADD COLUMN allocationJson TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE debts ADD COLUMN paymentAmount REAL NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE subscriptions ADD COLUMN anchorDay INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE debts ADD COLUMN paymentCurrency TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE split_groups ADD COLUMN contactLinks TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE split_groups ADD COLUMN simplify INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE split_groups ADD COLUMN inactiveMembersCsv TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE group_items ADD COLUMN shareMinorCsv TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE debts ADD COLUMN currencyCode TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE expenses ADD COLUMN currencyCode TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE expenses ADD COLUMN principalPaid REAL NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE subscriptions ADD COLUMN currencyCode TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE loans ADD COLUMN currencyCode TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE loans ADD COLUMN lenderSchedule TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE loans ADD COLUMN installmentPaid REAL NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE group_items ADD COLUMN currencyCode TEXT NOT NULL DEFAULT ''")
            }
        }

        @Synchronized
        fun getInstance(context: Context, account: String = ""): HisabDatabase {
            require(account.matches(Regex("[a-zA-Z0-9_-]*")))
            val name = if (account.isEmpty()) "hisabkitab.db" else "hisabkitab-account-$account.db"
            return instances.getOrPut(name) {
                Room.databaseBuilder(context.applicationContext, HisabDatabase::class.java, name)
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
                    .build()
            }
        }
    }
}
