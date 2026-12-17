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
}

@Database(
    entities = [AccountEntity::class, TransactionEntity::class, SyncConflictEntity::class],
    version = 2,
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

        fun getInstance(context: Context): BankTrackerDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BankTrackerDatabase::class.java,
                    "bank_tracker.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
