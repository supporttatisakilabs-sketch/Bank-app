package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
enum class VaultCategory {
    NOMINEE_DOC,
    TAX_TIN,
    SANCHAYPATRA_FOLIO,
    BANK_RM,
    EMERGENCY_NOTE
}

@Serializable
@Entity(tableName = "family_vault_items")
data class FamilyVaultItemEntity(
    @PrimaryKey val id: String,
    val accountId: String = "",
    val holder: AccountHolder = AccountHolder.SELF,
    val category: VaultCategory = VaultCategory.NOMINEE_DOC,
    val title: String,
    val referenceCode: String = "",
    val note: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted")
    val deleted: Boolean = false
)
