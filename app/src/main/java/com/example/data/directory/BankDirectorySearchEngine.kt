package com.example.data.directory

object BankDirectorySearchEngine {

    private val spellingAliases = mapOf(
        "comilla" to "cumilla",
        "chittagong" to "chattogram",
        "ctg" to "chattogram",
        "bogra" to "bogura",
        "jessore" to "jashore",
        "barisal" to "barishal",
        "chapainawabgonj" to "chapainawabganj",
        "nawabganj" to "chapainawabganj",
        "jhalokati" to "jhalokathi",
        "laxmipur" to "lakshmipur",
        "moulovibazar" to "moulvibazar",
        "narayangonj" to "narayanganj",
        "narsingdhi" to "narsingdi",
        "sirajgonj" to "sirajganj",
        "kishoregonj" to "kishoreganj",
        "manikgonj" to "manikganj",
        "munshigonj" to "munshiganj",
        "gopalgonj" to "gopalganj",
        "sunamgonj" to "sunamganj",
        "hobigonj" to "habiganj",
        "netrakona" to "netrokona",
        "sub branch" to "uposhakha",
        "sub-branch" to "uposhakha",
        "subbranch" to "uposhakha",
        "upashakha" to "uposhakha",
        "উপশাখা" to "uposhakha",
        "সাব ব্রাঞ্চ" to "uposhakha"
    )

    fun normalizeQuery(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw.trim()) {
            when (ch) {
                in '০'..'৯' -> sb.append(('0'.code + (ch.code - '০'.code)).toChar())
                else -> sb.append(ch.lowercaseChar())
            }
        }
        var result = sb.toString().replace(Regex("\\s+"), " ")
        for ((legacy, canonical) in spellingAliases) {
            if (result.contains(legacy)) {
                result = result.replace(legacy, canonical)
            }
        }
        return result
    }

    fun matchesDistrict(
        branch: BankBranchInfo,
        districtCodeOrName: String?,
        districtsByCode: Map<String, BangladeshDistrictInfo>
    ): Boolean {
        if (districtCodeOrName.isNullOrBlank()) return true
        val normFilter = normalizeQuery(districtCodeOrName)
        if (branch.districtCode.equals(districtCodeOrName, ignoreCase = true)) return true
        if (normalizeQuery(branch.districtEn) == normFilter || normalizeQuery(branch.districtBn) == normFilter) {
            return true
        }
        val districtObj = districtsByCode[branch.districtCode] ?: return false
        return districtObj.aliases.any { normalizeQuery(it) == normFilter }
    }

    fun searchScopedBranches(
        branches: List<BankBranchInfo>,
        query: String,
        kindFilter: BranchKind?,
        districtFilter: String?,
        savedOnly: Boolean,
        districtsByCode: Map<String, BangladeshDistrictInfo>,
        limit: Int = 250
    ): List<BankBranchInfo> {
        val normQ = normalizeQuery(query)
        val tokens = normQ.split(' ').filter { it.isNotBlank() }

        val filtered = branches.asSequence()
            .filter { br -> !savedOnly || br.isCustom }
            .filter { br -> kindFilter == null || br.kind == kindFilter }
            .filter { br -> matchesDistrict(br, districtFilter, districtsByCode) }
            .mapNotNull { br ->
                val score = scoreBranch(br, null, normQ, tokens, districtsByCode)
                if (tokens.isEmpty() || score > 0) score to br else null
            }
            .sortedWith(
                compareByDescending<Pair<Int, BankBranchInfo>> { it.second.isCustom }
                    .thenByDescending { it.first }
                    .thenByDescending { it.second.routingNumber.isNotBlank() }
                    .thenBy { it.second.kind.ordinal }
                    .thenBy { it.second.nameEn }
            )
            .take(limit)
            .map { it.second }
            .toList()
        return filtered
    }

    fun searchGlobalBranches(
        banksWithMergedBranches: List<ScheduledBankInfo>,
        query: String,
        kindFilter: BranchKind?,
        districtFilter: String?,
        savedOnly: Boolean,
        districtsByCode: Map<String, BangladeshDistrictInfo>,
        limit: Int = 200
    ): List<GlobalBranchMatch> {
        val normQ = normalizeQuery(query)
        val tokens = normQ.split(' ').filter { it.isNotBlank() }

        return banksWithMergedBranches.asSequence()
            .flatMap { bank ->
                bank.branches.asSequence()
                    .filter { br -> !savedOnly || br.isCustom }
                    .filter { br -> kindFilter == null || br.kind == kindFilter }
                    .filter { br -> matchesDistrict(br, districtFilter, districtsByCode) }
                    .mapNotNull { br ->
                        val score = scoreBranch(br, bank, normQ, tokens, districtsByCode)
                        if (tokens.isEmpty() || score > 0) {
                            Triple(score, bank, br)
                        } else {
                            null
                        }
                    }
            }
            .sortedWith(
                compareByDescending<Triple<Int, ScheduledBankInfo, BankBranchInfo>> { it.third.isCustom }
                    .thenByDescending { it.first }
                    .thenByDescending { it.third.routingNumber.isNotBlank() }
                    .thenBy { it.third.kind.ordinal }
                    .thenBy { it.second.nameEn }
            )
            .take(limit)
            .map { GlobalBranchMatch(bank = it.second, branch = it.third) }
            .toList()
    }

    private fun scoreBranch(
        branch: BankBranchInfo,
        bank: ScheduledBankInfo?,
        normQ: String,
        tokens: List<String>,
        districtsByCode: Map<String, BangladeshDistrictInfo>
    ): Int {
        if (tokens.isEmpty()) {
            return (if (branch.isCustom) 50 else 0) + (if (branch.routingNumber.isNotBlank()) 20 else 5)
        }
        val bEn = normalizeQuery(branch.nameEn)
        val bBn = normalizeQuery(branch.nameBn)
        val dEn = normalizeQuery(branch.districtEn)
        val dBn = normalizeQuery(branch.districtBn)
        val routing = branch.routingNumber
        val districtAliases = districtsByCode[branch.districtCode]?.aliases?.joinToString(" ") {
            normalizeQuery(it)
        }.orEmpty()
        val kindToken = when (branch.kind) {
            BranchKind.SUB_BRANCH -> "uposhakha sub-branch উপশাখা"
            BranchKind.ISLAMIC_WINDOW -> "islamic window আল-আমীন ইসলামী"
            BranchKind.BRANCH -> "branch শাখা"
        }
        val bankText = if (bank != null) {
            "${normalizeQuery(bank.nameEn)} ${normalizeQuery(bank.nameBn)} ${bank.bankPrefix} ${
                bank.aliases.joinToString(" ") { normalizeQuery(it) }
            }"
        } else ""

        val haystack = "$bEn $bBn $dEn $dBn $routing $districtAliases $kindToken $bankText"
        if (!tokens.all { haystack.contains(it) }) return 0

        var score = 10
        if (routing.isNotBlank() && routing == normQ) score += 300
        if (routing.isNotBlank() && routing.contains(normQ)) score += 160
        if (bEn == normQ || bBn == normQ) score += 220
        if (bEn.startsWith(normQ) || bBn.startsWith(normQ)) score += 100
        if (bEn.contains(normQ) || bBn.contains(normQ)) score += 60
        if (dEn == normQ || dBn == normQ) score += 50
        if (branch.isCustom) score += 45
        if (bank != null && (normalizeQuery(bank.nameEn).contains(normQ) ||
                bank.aliases.any { normalizeQuery(it) == normQ })
        ) {
            score += 40
        }
        return score
    }
}
