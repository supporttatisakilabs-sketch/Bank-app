package com.example.data.directory

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.Locale

@Serializable
private data class RawDirectoryPayload(
    val districts: List<RawDistrict> = emptyList(),
    val metroHubs: List<RawBranchTemplate> = emptyList(),
    val foreignHubs: List<RawBranchTemplate> = emptyList(),
    val uposhakhaHubs: List<RawBranchTemplate> = emptyList(),
    val islamicWindows: List<RawBranchTemplate> = emptyList(),
    val banks: List<RawBank> = emptyList()
)

@Serializable
private data class RawDistrict(
    val code: String,
    val en: String,
    val bn: String,
    val divEn: String,
    val divBn: String,
    val aliases: List<String> = emptyList()
)

@Serializable
private data class RawBranchTemplate(
    val en: String,
    val bn: String,
    val dc: String,
    val kind: String = "BRANCH",
    val routing: String = ""
)

@Serializable
private data class RawBank(
    val id: String,
    val en: String,
    val bn: String,
    val cat: String,
    val prefix: String = "",
    val aliases: List<String> = emptyList(),
    val tier: String = "ALL_64",
    val uposhakha: Boolean = true,
    val islamic: Boolean = false,
    val explicit: List<RawBranchTemplate> = emptyList()
)

object BangladeshBankCatalog {

    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var customBranchesCache: List<CustomBranchRecord> = emptyList()

    fun updateCustomBranches(records: List<CustomBranchRecord>) {
        customBranchesCache = records
    }

    fun currentCustomBranches(): List<CustomBranchRecord> = customBranchesCache

    private val parsedDirectory: ParsedCatalog by lazy { loadDirectoryFromResource() }

    val districts: List<BangladeshDistrictInfo>
        get() = parsedDirectory.districts

    val districtsByCode: Map<String, BangladeshDistrictInfo>
        get() = parsedDirectory.districtsByCode

    val scheduledBanks: List<ScheduledBankInfo>
        get() = parsedDirectory.banks

    val totalDirectoryBranchCount: Int
        get() = parsedDirectory.banks.sumOf { it.branches.size }

    fun searchBanks(query: String, categoryFilter: BankCategory? = null): List<ScheduledBankInfo> {
        val q = BankDirectorySearchEngine.normalizeQuery(query)
        return scheduledBanks.filter { bank ->
            val matchesCategory = categoryFilter == null || bank.category == categoryFilter
            val matchesQuery = q.isBlank() ||
                BankDirectorySearchEngine.normalizeQuery(bank.nameEn).contains(q) ||
                BankDirectorySearchEngine.normalizeQuery(bank.nameBn).contains(q) ||
                bank.bankPrefix.contains(q) ||
                bank.aliases.any { BankDirectorySearchEngine.normalizeQuery(it).contains(q) }
            matchesCategory && matchesQuery
        }
    }

    fun findBank(bankName: String): ScheduledBankInfo? {
        val target = bankName.trim().lowercase(Locale.ROOT)
        if (target.isBlank()) return null
        return scheduledBanks.firstOrNull { bank ->
            bank.nameEn.lowercase(Locale.ROOT) == target ||
                bank.nameBn.lowercase(Locale.ROOT) == target ||
                bank.aliases.any { it.lowercase(Locale.ROOT) == target }
        } ?: scheduledBanks.firstOrNull { bank ->
            bank.nameEn.lowercase(Locale.ROOT).contains(target) ||
                bank.nameBn.lowercase(Locale.ROOT).contains(target) ||
                target.contains(bank.nameEn.lowercase(Locale.ROOT)) ||
                bank.aliases.any {
                    target == it.lowercase(Locale.ROOT) ||
                        (it.length >= 4 && target.contains(it.lowercase(Locale.ROOT)))
                }
        }
    }

    fun branchesForBank(
        bankName: String,
        query: String = "",
        kindFilter: BranchKind? = null,
        districtFilter: String? = null,
        savedOnly: Boolean = false,
        customBranches: List<CustomBranchRecord> = customBranchesCache
    ): List<BankBranchInfo> {
        val bank = findBank(bankName)
        val merged = if (bank != null) {
            mergeBankBranches(bank, customBranches)
        } else {
            val normBank = bankName.trim().lowercase(Locale.ROOT)
            customBranches
                .filter { it.bankName.trim().lowercase(Locale.ROOT) == normBank }
                .map { it.toBankBranchInfo() }
        }
        return BankDirectorySearchEngine.searchScopedBranches(
            branches = merged,
            query = query,
            kindFilter = kindFilter,
            districtFilter = districtFilter,
            savedOnly = savedOnly,
            districtsByCode = districtsByCode
        )
    }

    fun searchBranchesGlobally(
        query: String,
        kindFilter: BranchKind? = null,
        districtFilter: String? = null,
        savedOnly: Boolean = false,
        customBranches: List<CustomBranchRecord> = customBranchesCache
    ): List<GlobalBranchMatch> {
        val mergedBanks = scheduledBanks.map { bank ->
            bank.copy(branches = mergeBankBranches(bank, customBranches))
        }.toMutableList()

        // Also surface custom branches belonging to non-listed/custom bank names
        val knownBankIds = scheduledBanks.map { it.id }.toSet()
        val orphanCustomGroups = customBranches
            .filter { rec ->
                rec.bankId.isBlank() ||
                    (rec.bankId !in knownBankIds && findBank(rec.bankName) == null)
            }
            .groupBy { it.bankName.trim() }

        for ((customBankName, records) in orphanCustomGroups) {
            if (customBankName.isNotBlank()) {
                mergedBanks.add(
                    ScheduledBankInfo(
                        id = "custom_${customBankName.lowercase(Locale.ROOT).replace(" ", "_")}",
                        nameEn = customBankName,
                        nameBn = customBankName,
                        category = BankCategory.PRIVATE_CONVENTIONAL,
                        branches = records.map { it.toBankBranchInfo() }
                    )
                )
            }
        }

        return BankDirectorySearchEngine.searchGlobalBranches(
            banksWithMergedBranches = mergedBanks,
            query = query,
            kindFilter = kindFilter,
            districtFilter = districtFilter,
            savedOnly = savedOnly,
            districtsByCode = districtsByCode
        )
    }

    fun resolveRoutingInfo(
        bankName: String,
        branchName: String,
        customBranches: List<CustomBranchRecord> = customBranchesCache
    ): RoutingResolution {
        val bank = findBank(bankName)
        val bQuery = branchName.trim().lowercase(Locale.ROOT)
        val allCandidateBranches = when {
            bank != null -> mergeBankBranches(bank, customBranches)
            else -> customBranches
                .filter { it.bankName.trim().equals(bankName.trim(), ignoreCase = true) }
                .map { it.toBankBranchInfo() }
        }

        val matchedBranch = if (bQuery.isBlank()) {
            null
        } else {
            // Check custom branches first so user-saved routing numbers take priority
            val customOnly = allCandidateBranches.filter { it.isCustom }
            matchBranch(customOnly, bQuery) ?: matchBranch(allCandidateBranches, bQuery)
        }

        return RoutingResolution(
            bank = bank,
            branch = matchedBranch,
            exactRoutingNumber = matchedBranch?.routingNumber?.takeIf { it.length == 9 },
            bankPrefix = bank?.bankPrefix?.takeIf { it.isNotBlank() },
            isCustomRouting = matchedBranch?.isCustom == true && matchedBranch.routingNumber.length == 9,
            branchKind = matchedBranch?.kind
        )
    }

    private fun matchBranch(branches: List<BankBranchInfo>, bQuery: String): BankBranchInfo? {
        return branches.firstOrNull { br ->
            br.nameEn.lowercase(Locale.ROOT) == bQuery || br.nameBn.lowercase(Locale.ROOT) == bQuery
        } ?: branches.firstOrNull { br ->
            br.nameEn.lowercase(Locale.ROOT).contains(bQuery) ||
                br.nameBn.lowercase(Locale.ROOT).contains(bQuery) ||
                bQuery.contains(br.nameEn.lowercase(Locale.ROOT).removeSuffix(" branch"))
        }
    }

    private fun mergeBankBranches(
        bank: ScheduledBankInfo,
        customBranches: List<CustomBranchRecord>
    ): List<BankBranchInfo> {
        val bankCustom = customBranches.filter { rec ->
            (rec.bankId.isNotBlank() && rec.bankId == bank.id) ||
                rec.bankName.equals(bank.nameEn, ignoreCase = true) ||
                rec.bankName.equals(bank.nameBn, ignoreCase = true) ||
                bank.aliases.any { it.equals(rec.bankName.trim(), ignoreCase = true) }
        }.map { rec ->
            val districtMatch = districtsByCode.values.firstOrNull {
                it.nameEn.equals(rec.districtEn, ignoreCase = true) ||
                    it.nameBn == rec.districtBn
            }
            rec.toBankBranchInfo().copy(
                bankId = bank.id,
                districtCode = districtMatch?.code.orEmpty(),
                districtBn = rec.districtBn.ifBlank { districtMatch?.nameBn ?: rec.districtEn }
            )
        }
        if (bankCustom.isEmpty()) return bank.branches
        val customKeys = bankCustom.map { "${it.nameEn.lowercase(Locale.ROOT)}|${it.kind}" }.toSet()
        return bankCustom + bank.branches.filterNot {
            "${it.nameEn.lowercase(Locale.ROOT)}|${it.kind}" in customKeys
        }
    }

    private data class ParsedCatalog(
        val districts: List<BangladeshDistrictInfo>,
        val districtsByCode: Map<String, BangladeshDistrictInfo>,
        val banks: List<ScheduledBankInfo>
    )

    private fun loadDirectoryFromResource(): ParsedCatalog {
        val stream = BangladeshBankCatalog::class.java.classLoader
            ?.getResourceAsStream("bd_bank_directory.json")
            ?: BangladeshBankCatalog::class.java.getResourceAsStream("/bd_bank_directory.json")
            ?: error("bd_bank_directory.json resource not found")
        val rawText = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        val payload = json.decodeFromString<RawDirectoryPayload>(rawText)

        val districtList = payload.districts.map { d ->
            BangladeshDistrictInfo(
                code = d.code,
                nameEn = d.en,
                nameBn = d.bn,
                divisionEn = d.divEn,
                divisionBn = d.divBn,
                aliases = d.aliases
            )
        }
        val dMap = districtList.associateBy { it.code }

        fun RawBranchTemplate.toInfo(bankId: String): BankBranchInfo {
            val d = dMap[dc]
            val parsedKind = BranchKind.entries.firstOrNull { it.name == kind } ?: BranchKind.BRANCH
            return BankBranchInfo(
                nameEn = en,
                nameBn = bn,
                districtEn = d?.nameEn ?: "Dhaka",
                districtBn = d?.nameBn ?: "ঢাকা",
                routingNumber = routing,
                kind = parsedKind,
                isCustom = false,
                districtCode = dc,
                bankId = bankId
            )
        }

        val all64DistrictBranchesByBank = { bankId: String ->
            districtList.map { d ->
                BankBranchInfo(
                    nameEn = "${d.nameEn} Branch",
                    nameBn = "${d.nameBn} শাখা",
                    districtEn = d.nameEn,
                    districtBn = d.nameBn,
                    routingNumber = "",
                    kind = BranchKind.BRANCH,
                    isCustom = false,
                    districtCode = d.code,
                    bankId = bankId
                )
            }
        }

        val banksList = payload.banks.map { b ->
            val category = BankCategory.entries.firstOrNull { it.name == b.cat }
                ?: BankCategory.PRIVATE_CONVENTIONAL
            val combined = buildList {
                b.explicit.forEach { add(it.toInfo(b.id)) }
                when (b.tier) {
                    "ALL_64" -> {
                        payload.metroHubs.forEach { add(it.toInfo(b.id)) }
                        addAll(all64DistrictBranchesByBank(b.id))
                        if (b.uposhakha) {
                            payload.uposhakhaHubs.forEach { add(it.toInfo(b.id)) }
                        }
                        if (b.islamic) {
                            payload.islamicWindows.forEach { add(it.toInfo(b.id)) }
                        }
                    }
                    "METRO_HUBS" -> {
                        payload.metroHubs.forEach { add(it.toInfo(b.id)) }
                        if (b.uposhakha) {
                            payload.uposhakhaHubs.take(18).forEach { add(it.toInfo(b.id)) }
                        }
                        if (b.islamic) {
                            payload.islamicWindows.forEach { add(it.toInfo(b.id)) }
                        }
                    }
                    "RAJSHAHI_RANGPUR" -> {
                        districtList.filter { it.divisionEn == "Rajshahi" || it.divisionEn == "Rangpur" }
                            .forEach { d ->
                                add(
                                    BankBranchInfo(
                                        nameEn = "${d.nameEn} Branch",
                                        nameBn = "${d.nameBn} শাখা",
                                        districtEn = d.nameEn,
                                        districtBn = d.nameBn,
                                        kind = BranchKind.BRANCH,
                                        districtCode = d.code,
                                        bankId = b.id
                                    )
                                )
                            }
                    }
                    "FOREIGN" -> {
                        payload.foreignHubs.forEach { add(it.toInfo(b.id)) }
                        if (b.islamic) {
                            payload.islamicWindows.take(2).forEach { add(it.toInfo(b.id)) }
                        }
                    }
                    "FOREIGN_MIN" -> Unit
                }
            }
            val seen = HashSet<String>(combined.size)
            val deduped = combined.filter { br ->
                seen.add("${br.nameEn.lowercase(Locale.ROOT)}|${br.kind}")
            }
            ScheduledBankInfo(
                id = b.id,
                nameEn = b.en,
                nameBn = b.bn,
                category = category,
                bankPrefix = b.prefix,
                aliases = b.aliases,
                branches = deduped,
                supportsUposhakha = b.uposhakha
            )
        }

        return ParsedCatalog(
            districts = districtList,
            districtsByCode = dMap,
            banks = banksList
        )
    }
}
