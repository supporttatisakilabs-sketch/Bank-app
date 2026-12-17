package com.example.data.directory

import kotlinx.serialization.Serializable

enum class BankCategory {
    STATE_COMMERCIAL,
    SPECIALIZED,
    PRIVATE_CONVENTIONAL,
    PRIVATE_ISLAMIC,
    FOREIGN
}

@Serializable
enum class BranchKind {
    BRANCH,
    SUB_BRANCH,
    ISLAMIC_WINDOW
}

data class BangladeshDistrictInfo(
    val code: String,
    val nameEn: String,
    val nameBn: String,
    val divisionEn: String,
    val divisionBn: String,
    val aliases: List<String> = emptyList()
) {
    fun localizedName(isBangla: Boolean): String = if (isBangla) nameBn else nameEn
}

data class BankBranchInfo(
    val nameEn: String,
    val nameBn: String,
    val districtEn: String,
    val districtBn: String,
    val routingNumber: String = "",
    val kind: BranchKind = BranchKind.BRANCH,
    val isCustom: Boolean = false,
    val districtCode: String = "",
    val bankId: String = "",
    val customRecordId: String? = null
) {
    fun localizedName(isBangla: Boolean): String = if (isBangla) nameBn else nameEn
    fun localizedDistrict(isBangla: Boolean): String = if (isBangla) districtBn else districtEn
}

data class ScheduledBankInfo(
    val id: String,
    val nameEn: String,
    val nameBn: String,
    val category: BankCategory,
    val bankPrefix: String = "",
    val aliases: List<String> = emptyList(),
    val branches: List<BankBranchInfo> = emptyList(),
    val supportsUposhakha: Boolean = true
) {
    fun localizedName(isBangla: Boolean): String = if (isBangla) nameBn else nameEn
}

@Serializable
data class CustomBranchRecord(
    val id: String,
    val bankId: String = "",
    val bankName: String,
    val nameEn: String,
    val nameBn: String = "",
    val districtEn: String,
    val districtBn: String = "",
    val kind: BranchKind = BranchKind.BRANCH,
    val routingNumber: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    fun toBankBranchInfo(): BankBranchInfo = BankBranchInfo(
        nameEn = nameEn.trim(),
        nameBn = nameBn.trim().ifBlank { nameEn.trim() },
        districtEn = districtEn.trim(),
        districtBn = districtBn.trim().ifBlank { districtEn.trim() },
        routingNumber = routingNumber.trim(),
        kind = kind,
        isCustom = true,
        bankId = bankId,
        customRecordId = id
    )
}

data class GlobalBranchMatch(
    val bank: ScheduledBankInfo,
    val branch: BankBranchInfo
)

data class RoutingResolution(
    val bank: ScheduledBankInfo?,
    val branch: BankBranchInfo?,
    val exactRoutingNumber: String?,
    val bankPrefix: String?,
    val isCustomRouting: Boolean = false,
    val branchKind: BranchKind? = null
)
