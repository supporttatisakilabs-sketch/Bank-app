package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

class BankConverters {
    @TypeConverter
    fun fromAccountType(value: AccountType): String = value.name

    @TypeConverter
    fun toAccountType(value: String): AccountType =
        AccountType.entries.firstOrNull { it.name == value } ?: AccountType.SAVINGS

    @TypeConverter
    fun fromAccountHolder(value: AccountHolder): String = value.name

    @TypeConverter
    fun toAccountHolder(value: String): AccountHolder =
        AccountHolder.entries.firstOrNull { it.name == value } ?: AccountHolder.SELF

    @TypeConverter
    fun fromTransactionType(value: TransactionType): String = value.name

    @TypeConverter
    fun toTransactionType(value: String): TransactionType =
        TransactionType.entries.firstOrNull { it.name == value } ?: TransactionType.DEPOSIT

    @TypeConverter
    fun fromSyncStatus(value: SyncStatus): String = value.name

    @TypeConverter
    fun toSyncStatus(value: String): SyncStatus =
        SyncStatus.entries.firstOrNull { it.name == value } ?: SyncStatus.PENDING_UPLOAD

    @TypeConverter
    fun fromAccountStatus(value: AccountStatus): String = value.name

    @TypeConverter
    fun toAccountStatus(value: String): AccountStatus =
        AccountStatus.entries.firstOrNull { it.name == value } ?: AccountStatus.ACTIVE

    @TypeConverter
    fun fromVaultCategory(value: VaultCategory): String = value.name

    @TypeConverter
    fun toVaultCategory(value: String): VaultCategory =
        VaultCategory.entries.firstOrNull { it.name == value } ?: VaultCategory.NOMINEE_DOC
}

@Database(
    entities = [
        AccountEntity::class,
        TransactionEntity::class,
        SyncConflictEntity::class,
        FamilyVaultItemEntity::class
    ],
    version = 4,
    exportSchema = false
)
@TypeConverters(BankConverters::class)
abstract class BankTrackerDatabase : RoomDatabase() {
    abstract fun dao(): BankTrackerDao

    companion object {
        @Volatile
        private var INSTANCE: BankTrackerDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE accounts ADD COLUMN pinned INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE accounts ADD COLUMN status TEXT NOT NULL DEFAULT 'ACTIVE'")
                db.execSQL("ALTER TABLE accounts ADD COLUMN closedAtMillis INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE accounts ADD COLUMN renewalCount INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `family_vault_items` (" +
                        "`id` TEXT NOT NULL, " +
                        "`accountId` TEXT NOT NULL DEFAULT '', " +
                        "`holder` TEXT NOT NULL DEFAULT 'SELF', " +
                        "`category` TEXT NOT NULL DEFAULT 'NOMINEE_DOC', " +
                        "`title` TEXT NOT NULL, " +
                        "`referenceCode` TEXT NOT NULL DEFAULT '', " +
                        "`note` TEXT NOT NULL DEFAULT '', " +
                        "`updatedAt` INTEGER NOT NULL DEFAULT 0, " +
                        "`is_deleted` INTEGER NOT NULL DEFAULT 0, " +
                        "PRIMARY KEY(`id`))"
                )
            }
        }

        fun getInstance(context: Context): BankTrackerDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BankTrackerDatabase::class.java,
                    "bank_tracker.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
