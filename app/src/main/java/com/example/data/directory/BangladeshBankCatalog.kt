package com.example.data.directory

enum class BankCategory {
    STATE_COMMERCIAL,
    SPECIALIZED,
    PRIVATE_CONVENTIONAL,
    PRIVATE_ISLAMIC,
    FOREIGN
}

data class BankBranchInfo(
    val nameEn: String,
    val nameBn: String,
    val districtEn: String,
    val districtBn: String,
    val routingNumber: String = "" // Verified 9-digit BEFTN routing number when known
) {
    fun localizedName(isBangla: Boolean): String = if (isBangla) nameBn else nameEn
    fun localizedDistrict(isBangla: Boolean): String = if (isBangla) districtBn else districtEn
}

data class ScheduledBankInfo(
    val id: String,
    val nameEn: String,
    val nameBn: String,
    val category: BankCategory,
    val bankPrefix: String = "", // Verified 3-digit Bangladesh Bank BEFTN bank code
    val aliases: List<String> = emptyList(),
    val branches: List<BankBranchInfo> = emptyList()
) {
    fun localizedName(isBangla: Boolean): String = if (isBangla) nameBn else nameEn
}

data class RoutingResolution(
    val bank: ScheduledBankInfo?,
    val branch: BankBranchInfo?,
    val exactRoutingNumber: String?,
    val bankPrefix: String?
)

/**
 * Offline directory of Bangladesh Bank Scheduled Banks across all official categories
 * (State-Owned Commercial, Specialized, Conventional Private, Islami Shariah-Based Private,
 * and Foreign Commercial Banks), paired with verified branch routing info & major branches.
 */
object BangladeshBankCatalog {

    private val commonMetroBranches = listOf(
        BankBranchInfo("Principal / Head Office", "প্রিন্সিপাল / প্রধান কার্যালয় শাখা", "Dhaka", "ঢাকা"),
        BankBranchInfo("Motijheel Corporate Branch", "মতিঝিল কর্পোরেট শাখা", "Dhaka", "ঢাকা"),
        BankBranchInfo("Gulshan Branch", "গুলশান শাখা", "Dhaka", "ঢাকা"),
        BankBranchInfo("Banani Branch", "বনানী শাখা", "Dhaka", "ঢাকা"),
        BankBranchInfo("Dhanmondi Branch", "ধানমন্ডি শাখা", "Dhaka", "ঢাকা"),
        BankBranchInfo("Uttara Branch", "উত্তরা শাখা", "Dhaka", "ঢাকা"),
        BankBranchInfo("Mirpur Branch", "মিরপুর শাখা", "Dhaka", "ঢাকা"),
        BankBranchInfo("Karwan Bazar Branch", "কারওয়ান বাজার শাখা", "Dhaka", "ঢাকা"),
        BankBranchInfo("Agrabad Branch", "আগ্রাবাদ শাখা", "Chattogram", "চট্টগ্রাম"),
        BankBranchInfo("Nasirabad / GEC Branch", "নাসিরাবাদ / জিইসি শাখা", "Chattogram", "চট্টগ্রাম"),
        BankBranchInfo("Sylhet Zindabazar Branch", "সিলেট জিন্দাবাজার শাখা", "Sylhet", "সিলেট"),
        BankBranchInfo("Cumilla Branch", "কুমিল্লা শাখা", "Cumilla", "কুমিল্লা"),
        BankBranchInfo("Rajshahi Branch", "রাজশাহী শাখা", "Rajshahi", "রাজশাহী"),
        BankBranchInfo("Khulna Branch", "খুলনা শাখা", "Khulna", "খুলনা"),
        BankBranchInfo("Bogura Branch", "বগুড়া শাখা", "Bogura", "বগুড়া"),
        BankBranchInfo("Barishal Branch", "বরিশাল শাখা", "Barishal", "বরিশাল"),
        BankBranchInfo("Rangpur Branch", "রংপুর শাখা", "Rangpur", "রংপুর"),
        BankBranchInfo("Mymensingh Branch", "ময়মনসিংহ শাখা", "Mymensingh", "ময়মনসিংহ"),
        BankBranchInfo("Narayanganj Branch", "নারায়ণগঞ্জ শাখা", "Narayanganj", "নারায়ণগঞ্জ"),
        BankBranchInfo("Gazipur Branch", "গাজীপুর শাখা", "Gazipur", "গাজীপুর")
    )

    private val nationwideDistrictBranches = commonMetroBranches + listOf(
        BankBranchInfo("Savar Branch", "সাভার শাখা", "Dhaka", "ঢাকা"),
        BankBranchInfo("Narsingdi Branch", "নরসিংদী শাখা", "Narsingdi", "নরসিংদী"),
        BankBranchInfo("Tangail Branch", "টাঙ্গাইল শাখা", "Tangail", "টাঙ্গাইল"),
        BankBranchInfo("Faridpur Branch", "ফরিদপুর শাখা", "Faridpur", "ফরিদপুর"),
        BankBranchInfo("Cox's Bazar Branch", "কক্সবাজার শাখা", "Cox's Bazar", "কক্সবাজার"),
        BankBranchInfo("Noakhali / Maijdee Branch", "নোয়াখালী / মাইজদী শাখা", "Noakhali", "নোয়াখালী"),
        BankBranchInfo("Feni Branch", "ফেনী শাখা", "Feni", "ফেনী"),
        BankBranchInfo("Brahmanbaria Branch", "ব্রাহ্মণবাড়িয়া শাখা", "Brahmanbaria", "ব্রাহ্মণবাড়িয়া"),
        BankBranchInfo("Chandpur Branch", "চাঁদপুর শাখা", "Chandpur", "চাঁদপুর"),
        BankBranchInfo("Jashore Branch", "যশোর শাখা", "Jashore", "যশোর"),
        BankBranchInfo("Kushtia Branch", "কুষ্টিয়া শাখা", "Kushtia", "কুষ্টিয়া"),
        BankBranchInfo("Pabna Branch", "পাবনা শাখা", "Pabna", "পাবনা"),
        BankBranchInfo("Sirajganj Branch", "সিরাজগঞ্জ শাখা", "Sirajganj", "সিরাজগঞ্জ"),
        BankBranchInfo("Dinajpur Branch", "দিনাজপুর শাখা", "Dinajpur", "দিনাজপুর"),
        BankBranchInfo("Moulvibazar Branch", "মৌলভীবাজার শাখা", "Moulvibazar", "মৌলভীবাজার"),
        BankBranchInfo("Habiganj Branch", "হবিগঞ্জ শাখা", "Habiganj", "হবিগঞ্জ"),
        BankBranchInfo("Jamalpur Branch", "জামালপুর শাখা", "Jamalpur", "জামালপুর")
    )

    private val foreignCorporateBranches = listOf(
        BankBranchInfo("Gulshan Corporate Branch", "গুলশান কর্পোরেট শাখা", "Dhaka", "ঢাকা"),
        BankBranchInfo("Motijheel Branch", "মতিঝিল শাখা", "Dhaka", "ঢাকা"),
        BankBranchInfo("Dhanmondi Branch", "ধানমন্ডি শাখা", "Dhaka", "ঢাকা"),
        BankBranchInfo("Uttara Branch", "উত্তরা শাখা", "Dhaka", "ঢাকা"),
        BankBranchInfo("Agrabad Branch", "আগ্রাবাদ শাখা", "Chattogram", "চট্টগ্রাম"),
        BankBranchInfo("Sylhet Branch", "সিলেট শাখা", "Sylhet", "সিলেট")
    )

    private fun mergeVerifiedBranches(
        verified: List<BankBranchInfo>,
        base: List<BankBranchInfo> = commonMetroBranches
    ): List<BankBranchInfo> {
        val verifiedNames = verified.map { it.nameEn.lowercase() }.toSet()
        return verified + base.filterNot { it.nameEn.lowercase() in verifiedNames }
    }

    val scheduledBanks: List<ScheduledBankInfo> = listOf(
        // 1. State-Owned Commercial Banks (SOCBs)
        ScheduledBankInfo(
            id = "sonali",
            nameEn = "Sonali Bank PLC",
            nameBn = "সোনালী ব্যাংক পিএলসি",
            category = BankCategory.STATE_COMMERCIAL,
            bankPrefix = "200",
            aliases = listOf("Sonali", "Sonali Bank", "সোনালী"),
            branches = mergeVerifiedBranches(
                verified = listOf(
                    BankBranchInfo("Local Office Branch", "লোকাল অফিস শাখা", "Dhaka", "ঢাকা", "200273882"),
                    BankBranchInfo("Gulshan Corporate Branch", "গুলশান কর্পোরেট শাখা", "Dhaka", "ঢাকা", "200261722"),
                    BankBranchInfo("Agrabad Corporate Branch", "আগ্রাবাদ কর্পোরেট শাখা", "Chattogram", "চট্টগ্রাম", "200150163")
                ),
                base = nationwideDistrictBranches
            )
        ),
        ScheduledBankInfo(
            id = "janata",
            nameEn = "Janata Bank PLC",
            nameBn = "জনতা ব্যাংক পিএলসি",
            category = BankCategory.STATE_COMMERCIAL,
            bankPrefix = "135",
            aliases = listOf("Janata", "Janata Bank", "জনতা"),
            branches = mergeVerifiedBranches(
                verified = listOf(
                    BankBranchInfo("Local Office Branch", "লোকাল অফিস শাখা", "Dhaka", "ঢাকা", "135273881")
                ),
                base = nationwideDistrictBranches
            )
        ),
        ScheduledBankInfo(
            id = "agrani",
            nameEn = "Agrani Bank PLC",
            nameBn = "অগ্রণী ব্যাংক পিএলসি",
            category = BankCategory.STATE_COMMERCIAL,
            bankPrefix = "010",
            aliases = listOf("Agrani", "Agrani Bank", "অগ্রণী"),
            branches = mergeVerifiedBranches(
                verified = listOf(
                    BankBranchInfo("Gulshan Corporate Branch", "গুলশান কর্পোরেট শাখা", "Dhaka", "ঢাকা", "010261721")
                ),
                base = nationwideDistrictBranches
            )
        ),
        ScheduledBankInfo(
            id = "rupali",
            nameEn = "Rupali Bank PLC",
            nameBn = "রূপালী ব্যাংক পিএলসি",
            category = BankCategory.STATE_COMMERCIAL,
            bankPrefix = "185",
            aliases = listOf("Rupali", "Rupali Bank", "রূপালী"),
            branches = mergeVerifiedBranches(
                verified = listOf(
                    BankBranchInfo("Local Office Branch", "লোকাল অফিস শাখা", "Dhaka", "ঢাকা", "185273886")
                ),
                base = nationwideDistrictBranches
            )
        ),
        ScheduledBankInfo(
            id = "bdbl",
            nameEn = "Bangladesh Development Bank PLC",
            nameBn = "বাংলাদেশ ডেভেলপমেন্ট ব্যাংক পিএলসি (বিডিবিএল)",
            category = BankCategory.STATE_COMMERCIAL,
            bankPrefix = "030",
            aliases = listOf("BDBL", "Bangladesh Development Bank", "বিডিবিএল"),
            branches = commonMetroBranches
        ),
        ScheduledBankInfo(
            id = "basic",
            nameEn = "BASIC Bank PLC",
            nameBn = "বেসিক ব্যাংক পিএলসি",
            category = BankCategory.STATE_COMMERCIAL,
            bankPrefix = "055",
            aliases = listOf("BASIC", "Basic Bank", "বেসিক"),
            branches = commonMetroBranches
        ),

        // 2. State-Owned Specialized Banks (SDBs)
        ScheduledBankInfo(
            id = "krishi",
            nameEn = "Bangladesh Krishi Bank",
            nameBn = "বাংলাদেশ কৃষি ব্যাংক",
            category = BankCategory.SPECIALIZED,
            bankPrefix = "035",
            aliases = listOf("BKB", "Krishi Bank", "কৃষি ব্যাংক"),
            branches = nationwideDistrictBranches
        ),
        ScheduledBankInfo(
            id = "rakub",
            nameEn = "Rajshahi Krishi Unnayan Bank",
            nameBn = "রাজশাহী কৃষি উন্নয়ন ব্যাংক (রাকাব)",
            category = BankCategory.SPECIALIZED,
            aliases = listOf("RAKUB", "রাকাব"),
            branches = listOf(
                BankBranchInfo("Head Office / Principal Branch", "প্রধান কার্যালয় শাখা", "Rajshahi", "রাজশাহী"),
                BankBranchInfo("Rajshahi Local Office", "রাজশাহী লোকাল অফিস", "Rajshahi", "রাজশাহী"),
                BankBranchInfo("Bogura Corporate Branch", "বগুড়া কর্পোরেট শাখা", "Bogura", "বগুড়া"),
                BankBranchInfo("Rangpur Corporate Branch", "রংপুর কর্পোরেট শাখা", "Rangpur", "রংপুর"),
                BankBranchInfo("Dinajpur Branch", "দিনাজপুর শাখা", "Dinajpur", "দিনাজপুর"),
                BankBranchInfo("Pabna Branch", "পাবনা শাখা", "Pabna", "পাবনা"),
                BankBranchInfo("Sirajganj Branch", "সিরাজগঞ্জ শাখা", "Sirajganj", "সিরাজগঞ্জ"),
                BankBranchInfo("Naogaon Branch", "নওগাঁ শাখা", "Naogaon", "নওগাঁ"),
                BankBranchInfo("Natore Branch", "নাটোর শাখা", "Natore", "নাটোর"),
                BankBranchInfo("Chapainawabganj Branch", "চাঁপাইনবাবগঞ্জ শাখা", "Chapainawabganj", "চাঁপাইনবাবগঞ্জ"),
                BankBranchInfo("Dhaka Branch", "ঢাকা শাখা", "Dhaka", "ঢাকা")
            )
        ),
        ScheduledBankInfo(
            id = "pkb",
            nameEn = "Probashi Kollyan Bank",
            nameBn = "প্রবাসী কল্যাণ ব্যাংক",
            category = BankCategory.SPECIALIZED,
            aliases = listOf("PKB", "Probashi Kallyan", "প্রবাসী কল্যাণ"),
            branches = nationwideDistrictBranches
        ),

        // 3. Conventional Private Commercial Banks (PCBs)
        ScheduledBankInfo(
            id = "brac",
            nameEn = "BRAC Bank PLC",
            nameBn = "ব্র্যাক ব্যাংক পিএলসি",
            category = BankCategory.PRIVATE_CONVENTIONAL,
            bankPrefix = "060",
            aliases = listOf("BRAC", "BRAC Bank", "ব্র্যাক"),
            branches = mergeVerifiedBranches(
                verified = listOf(
                    BankBranchInfo("Gulshan Branch", "গুলশান শাখা", "Dhaka", "ঢাকা", "060261726"),
                    BankBranchInfo("Agrabad Branch", "আগ্রাবাদ শাখা", "Chattogram", "চট্টগ্রাম", "060150132")
                ),
                base = nationwideDistrictBranches
            )
        ),
        ScheduledBankInfo(
            id = "dbbl",
            nameEn = "Dutch-Bangla Bank PLC",
            nameBn = "ডাচ-বাংলা ব্যাংক পিএলসি (ডিবিবিএল)",
            category = BankCategory.PRIVATE_CONVENTIONAL,
            bankPrefix = "090",
            aliases = listOf("DBBL", "Dutch Bangla", "Dutch-Bangla", "ডাচ বাংলা", "ডাচ-বাংলা"),
            branches = mergeVerifiedBranches(
                verified = listOf(
                    BankBranchInfo("Local Office Branch", "লোকাল অফিস শাখা", "Dhaka", "ঢাকা", "090273889")
                ),
                base = nationwideDistrictBranches
            )
        ),
        ScheduledBankInfo(
            id = "city",
            nameEn = "The City Bank PLC",
            nameBn = "দি সিটি ব্যাংক পিএলসি",
            category = BankCategory.PRIVATE_CONVENTIONAL,
            bankPrefix = "225",
            aliases = listOf("City Bank", "City", "সিটি ব্যাংক"),
            branches = mergeVerifiedBranches(
                verified = listOf(
                    BankBranchInfo("Gulshan Branch", "গুলশান শাখা", "Dhaka", "ঢাকা", "225261729")
                ),
                base = nationwideDistrictBranches
            )
        ),
        ScheduledBankInfo(
            id = "ebl",
            nameEn = "Eastern Bank PLC",
            nameBn = "ইস্টার্ন ব্যাংক পিএলসি (ইবিএল)",
            category = BankCategory.PRIVATE_CONVENTIONAL,
            bankPrefix = "095",
            aliases = listOf("EBL", "Eastern Bank", "ইস্টার্ন"),
            branches = mergeVerifiedBranches(
                verified = listOf(
                    BankBranchInfo("Gulshan Branch", "গুলশান শাখা", "Dhaka", "ঢাকা", "095261720"),
                    BankBranchInfo("Gulshan Avenue Branch", "গুলশান এভিনিউ শাখা", "Dhaka", "ঢাকা", "095261733")
                ),
                base = nationwideDistrictBranches
            )
        ),
        ScheduledBankInfo(
            id = "prime",
            nameEn = "Prime Bank PLC",
            nameBn = "প্রাইম ব্যাংক পিএলসি",
            category = BankCategory.PRIVATE_CONVENTIONAL,
            bankPrefix = "170",
            aliases = listOf("Prime", "Prime Bank", "প্রাইম"),
            branches = mergeVerifiedBranches(
                verified = listOf(
                    BankBranchInfo("Gulshan Branch", "গুলশান শাখা", "Dhaka", "ঢাকা", "170261724")
                ),
                base = nationwideDistrictBranches
            )
        ),
        ScheduledBankInfo(
            id = "pubali",
            nameEn = "Pubali Bank PLC",
            nameBn = "পূবালী ব্যাংক পিএলসি",
            category = BankCategory.PRIVATE_CONVENTIONAL,
            bankPrefix = "175",
            aliases = listOf("Pubali", "Pubali Bank", "পূবালী"),
            branches = mergeVerifiedBranches(
                verified = listOf(
                    BankBranchInfo("Gulshan Circle 1 Branch", "গুলশান সার্কেল ১ শাখা", "Dhaka", "ঢাকা", "175261758"),
                    BankBranchInfo("Gulshan Corporate Branch", "গুলশান কর্পোরেট শাখা", "Dhaka", "ঢাকা", "175261840")
                ),
                base = nationwideDistrictBranches
            )
        ),
        ScheduledBankInfo(
            id = "ab",
            nameEn = "AB Bank PLC",
            nameBn = "এবি ব্যাংক পিএলসি",
            category = BankCategory.PRIVATE_CONVENTIONAL,
            bankPrefix = "020",
            aliases = listOf("AB", "AB Bank", "ABBL", "এবি ব্যাংক"),
            branches = commonMetroBranches
        ),
        ScheduledBankInfo(
            id = "bank_asia",
            nameEn = "Bank Asia PLC",
            nameBn = "ব্যাংক এশিয়া পিএলসি",
            category = BankCategory.PRIVATE_CONVENTIONAL,
            bankPrefix = "070",
            aliases = listOf("Bank Asia", "ব্যাংক এশিয়া"),
            branches = nationwideDistrictBranches
        ),
        ScheduledBankInfo(
            id = "bcb",
            nameEn = "Bangladesh Commerce Bank Limited",
            nameBn = "বাংলাদেশ কমার্স ব্যাংক লিমিটেড",
            category = BankCategory.PRIVATE_CONVENTIONAL,
            bankPrefix = "065",
            aliases = listOf("BCB", "Commerce Bank", "কমার্স ব্যাংক"),
            branches = commonMetroBranches
        ),
        ScheduledBankInfo(
            id = "bengal",
            nameEn = "Bengal Commercial Bank PLC",
            nameBn = "বেঙ্গল কমার্শিয়াল ব্যাংক পিএলসি",
            category = BankCategory.PRIVATE_CONVENTIONAL,
            aliases = listOf("BGCB", "Bengal Bank", "বেঙ্গল"),
            branches = commonMetroBranches
        ),
        ScheduledBankInfo(
            id = "citizens",
            nameEn = "Citizens Bank PLC",
            nameBn = "সিটিজেনস ব্যাংক পিএলসি",
            category = BankCategory.PRIVATE_CONVENTIONAL,
            aliases = listOf("Citizens", "সিটিজেনস"),
            branches = commonMetroBranches
        ),
        ScheduledBankInfo(
            id = "community",
            nameEn = "Community Bank Bangladesh PLC",
            nameBn = "কমিউনিটি ব্যাংক বাংলাদেশ পিএলসি",
            category = BankCategory.PRIVATE_CONVENTIONAL,
            aliases = listOf("Community Bank", "CBBL", "কমিউনিটি"),
            branches = commonMetroBranches
        ),
        ScheduledBankInfo(
            id = "dhaka",
            nameEn = "Dhaka Bank PLC",
            nameBn = "ঢাকা ব্যাংক পিএলসি",
            category = BankCategory.PRIVATE_CONVENTIONAL,
            bankPrefix = "085",
            aliases = listOf("Dhaka Bank", "DBL", "ঢাকা ব্যাংক"),
            branches = nationwideDistrictBranches
        ),
        ScheduledBankInfo(
            id = "ific",
            nameEn = "IFIC Bank PLC",
            nameBn = "আইএফআইসি ব্যাংক পিএলসি",
            category = BankCategory.PRIVATE_CONVENTIONAL,
            bankPrefix = "120",
            aliases = listOf("IFIC", "আইএফআইসি"),
            branches = nationwideDistrictBranches
        ),
        ScheduledBankInfo(
            id = "jamuna",
            nameEn = "Jamuna Bank PLC",
            nameBn = "যমুনা ব্যাংক পিএলসি",
            category = BankCategory.PRIVATE_CONVENTIONAL,
            bankPrefix = "130",
            aliases = listOf("Jamuna", "JBL", "যমুনা"),
            branches = nationwideDistrictBranches
        ),
        ScheduledBankInfo(
            id = "meghna",
            nameEn = "Meghna Bank PLC",
            nameBn = "মেঘনা ব্যাংক পিএলসি",
            category = BankCategory.PRIVATE_CONVENTIONAL,
            aliases = listOf("Meghna", "MGBL", "মেঘনা"),
            branches = commonMetroBranches
        ),
        ScheduledBankInfo(
            id = "mercantile",
            nameEn = "Mercantile Bank PLC",
            nameBn = "মার্কেন্টাইল ব্যাংক পিএলসি",
            category = BankCategory.PRIVATE_CONVENTIONAL,
            bankPrefix = "140",
            aliases = listOf("Mercantile", "MBL", "মার্কেন্টাইল"),
            branches = nationwideDistrictBranches
        ),
        ScheduledBankInfo(
            id = "midland",
            nameEn = "Midland Bank Limited",
            nameBn = "মিডল্যান্ড ব্যাংক লিমিটেড",
            category = BankCategory.PRIVATE_CONVENTIONAL,
            aliases = listOf("Midland", "MDB", "মিডল্যান্ড"),
            branches = commonMetroBranches
        ),
        ScheduledBankInfo(
            id = "modhumoti",
            nameEn = "Modhumoti Bank Limited",
            nameBn = "মধুমতি ব্যাংক লিমিটেড",
            category = BankCategory.PRIVATE_CONVENTIONAL,
            aliases = listOf("Modhumoti", "মধুমতি"),
            branches = commonMetroBranches
        ),
        ScheduledBankInfo(
            id = "mtb",
            nameEn = "Mutual Trust Bank PLC",
            nameBn = "মিউচুয়াল ট্রাস্ট ব্যাংক পিএলসি (এমটিবি)",
            category = BankCategory.PRIVATE_CONVENTIONAL,
            bankPrefix = "145",
            aliases = listOf("MTB", "Mutual Trust", "এমটিবি", "মিউচুয়াল ট্রাস্ট"),
            branches = nationwideDistrictBranches
        ),
        ScheduledBankInfo(
            id = "nbl",
            nameEn = "National Bank Limited",
            nameBn = "ন্যাশনাল ব্যাংক লিমিটেড",
            category = BankCategory.PRIVATE_CONVENTIONAL,
            bankPrefix = "150",
            aliases = listOf("NBL", "National Bank", "ন্যাশনাল"),
            branches = nationwideDistrictBranches
        ),
        ScheduledBankInfo(
            id = "ncc",
            nameEn = "National Credit & Commerce Bank PLC",
            nameBn = "এনসিসি ব্যাংক পিএলসি",
            category = BankCategory.PRIVATE_CONVENTIONAL,
            bankPrefix = "150",
            aliases = listOf("NCC", "NCC Bank", "এনসিসি"),
            branches = nationwideDistrictBranches
        ),
        ScheduledBankInfo(
            id = "nrb",
            nameEn = "NRB Bank PLC",
            nameBn = "এনআরবি ব্যাংক পিএলসি",
            category = BankCategory.PRIVATE_CONVENTIONAL,
            bankPrefix = "155",
            aliases = listOf("NRB", "NRB Bank", "এনআরবি"),
            branches = commonMetroBranches
        ),
        ScheduledBankInfo(
            id = "nrbc",
            nameEn = "NRB Commercial Bank PLC",
            nameBn = "এনআরবিসি ব্যাংক পিএলসি",
            category = BankCategory.PRIVATE_CONVENTIONAL,
            bankPrefix = "260",
            aliases = listOf("NRBC", "NRB Commercial", "এনআরবিসি"),
            branches = nationwideDistrictBranches
        ),
        ScheduledBankInfo(
            id = "one",
            nameEn = "ONE Bank PLC",
            nameBn = "ওয়ান ব্যাংক পিএলসি",
            category = BankCategory.PRIVATE_CONVENTIONAL,
            bankPrefix = "165",
            aliases = listOf("ONE", "One Bank", "OBL", "ওয়ান ব্যাংক"),
            branches = nationwideDistrictBranches
        ),
        ScheduledBankInfo(
            id = "padma",
            nameEn = "Padma Bank PLC",
            nameBn = "পদ্মা ব্যাংক পিএলসি",
            category = BankCategory.PRIVATE_CONVENTIONAL,
            aliases = listOf("Padma", "Farmers Bank", "পদ্মা"),
            branches = commonMetroBranches
        ),
        ScheduledBankInfo(
            id = "premier",
            nameEn = "The Premier Bank PLC",
            nameBn = "দি প্রিমিয়ার ব্যাংক পিএলসি",
            category = BankCategory.PRIVATE_CONVENTIONAL,
            bankPrefix = "180",
            aliases = listOf("Premier", "Premier Bank", "প্রিমিয়ার"),
            branches = nationwideDistrictBranches
        ),
        ScheduledBankInfo(
            id = "sbac",
            nameEn = "South Bangla Agriculture and Commerce Bank PLC",
            nameBn = "এসবিএসি ব্যাংক পিএলসি",
            category = BankCategory.PRIVATE_CONVENTIONAL,
            bankPrefix = "270",
            aliases = listOf("SBAC", "South Bangla", "এসবিএসি"),
            branches = commonMetroBranches
        ),
        ScheduledBankInfo(
            id = "southeast",
            nameEn = "Southeast Bank PLC",
            nameBn = "সাউথইস্ট ব্যাংক পিএলসি",
            category = BankCategory.PRIVATE_CONVENTIONAL,
            bankPrefix = "205",
            aliases = listOf("Southeast", "SEBL", "সাউথইস্ট"),
            branches = nationwideDistrictBranches
        ),
        ScheduledBankInfo(
            id = "shimanto",
            nameEn = "Shimanto Bank Limited",
            nameBn = "সীমান্ত ব্যাংক লিমিটেড",
            category = BankCategory.PRIVATE_CONVENTIONAL,
            aliases = listOf("Shimanto", "সীমান্ত"),
            branches = commonMetroBranches
        ),
        ScheduledBankInfo(
            id = "trust",
            nameEn = "Trust Bank PLC",
            nameBn = "ট্রাস্ট ব্যাংক পিএলসি",
            category = BankCategory.PRIVATE_CONVENTIONAL,
            bankPrefix = "240",
            aliases = listOf("Trust", "TBL", "ট্রাস্ট"),
            branches = nationwideDistrictBranches
        ),
        ScheduledBankInfo(
            id = "ucb",
            nameEn = "United Commercial Bank PLC",
            nameBn = "ইউনাইটেড কমার্শিয়াল ব্যাংক পিএলসি (ইউসিবি)",
            category = BankCategory.PRIVATE_CONVENTIONAL,
            bankPrefix = "245",
            aliases = listOf("UCB", "UCBL", "United Commercial", "ইউসিবি"),
            branches = nationwideDistrictBranches
        ),
        ScheduledBankInfo(
            id = "uttara",
            nameEn = "Uttara Bank PLC",
            nameBn = "উত্তরা ব্যাংক পিএলসি",
            category = BankCategory.PRIVATE_CONVENTIONAL,
            bankPrefix = "250",
            aliases = listOf("Uttara", "Uttara Bank", "উত্তরা ব্যাংক"),
            branches = nationwideDistrictBranches
        ),

        // 4. Islami Shariah-Based Private Commercial Banks
        ScheduledBankInfo(
            id = "ibbl",
            nameEn = "Islami Bank Bangladesh PLC",
            nameBn = "ইসলামী ব্যাংক বাংলাদেশ পিএলসি",
            category = BankCategory.PRIVATE_ISLAMIC,
            bankPrefix = "125",
            aliases = listOf("IBBL", "Islami Bank", "ইসলামী ব্যাংক"),
            branches = mergeVerifiedBranches(
                verified = listOf(
                    BankBranchInfo("Local Office Branch", "লোকাল অফিস শাখা", "Dhaka", "ঢাকা", "125273888")
                ),
                base = nationwideDistrictBranches
            )
        ),
        ScheduledBankInfo(
            id = "al_arafah",
            nameEn = "Al-Arafah Islami Bank PLC",
            nameBn = "আল-আরাফাহ্ ইসলামী ব্যাংক পিএলসি",
            category = BankCategory.PRIVATE_ISLAMIC,
            bankPrefix = "015",
            aliases = listOf("AIBL", "Al-Arafah", "Al Arafah", "আল-আরাফাহ"),
            branches = nationwideDistrictBranches
        ),
        ScheduledBankInfo(
            id = "exim",
            nameEn = "Export Import Bank of Bangladesh PLC (EXIM)",
            nameBn = "এক্সিম ব্যাংক পিএলসি",
            category = BankCategory.PRIVATE_ISLAMIC,
            bankPrefix = "100",
            aliases = listOf("EXIM", "Exim Bank", "এক্সিম"),
            branches = nationwideDistrictBranches
        ),
        ScheduledBankInfo(
            id = "fsibl",
            nameEn = "First Security Islami Bank PLC",
            nameBn = "ফার্স্ট সিকিউরিটি ইসলামী ব্যাংক পিএলসি",
            category = BankCategory.PRIVATE_ISLAMIC,
            bankPrefix = "105",
            aliases = listOf("FSIBL", "First Security", "ফার্স্ট সিকিউরিটি"),
            branches = nationwideDistrictBranches
        ),
        ScheduledBankInfo(
            id = "global_islami",
            nameEn = "Global Islami Bank PLC",
            nameBn = "গ্লোবাল ইসলামী ব্যাংক পিএলসি",
            category = BankCategory.PRIVATE_ISLAMIC,
            bankPrefix = "300",
            aliases = listOf("GIB", "Global Islami", "NRB Global", "গ্লোবাল ইসলামী"),
            branches = commonMetroBranches
        ),
        ScheduledBankInfo(
            id = "icb_islamic",
            nameEn = "ICB Islamic Bank Limited",
            nameBn = "আইসিবি ইসলামিক ব্যাংক লিমিটেড",
            category = BankCategory.PRIVATE_ISLAMIC,
            aliases = listOf("ICB Islamic", "আইসিবি ইসলামিক"),
            branches = commonMetroBranches
        ),
        ScheduledBankInfo(
            id = "shahjalal",
            nameEn = "Shahjalal Islami Bank PLC",
            nameBn = "শাহ্‌জালাল ইসলামী ব্যাংক পিএলসি",
            category = BankCategory.PRIVATE_ISLAMIC,
            bankPrefix = "190",
            aliases = listOf("SJIBL", "Shahjalal", "শাহজালাল", "শাহ্‌জালাল"),
            branches = mergeVerifiedBranches(
                verified = listOf(
                    BankBranchInfo("Agrabad Branch", "আগ্রাবাদ শাখা", "Chattogram", "চট্টগ্রাম", "190150136")
                ),
                base = nationwideDistrictBranches
            )
        ),
        ScheduledBankInfo(
            id = "sibl",
            nameEn = "Social Islami Bank PLC",
            nameBn = "সোশ্যাল ইসলামী ব্যাংক পিএলসি (এসআইবিএল)",
            category = BankCategory.PRIVATE_ISLAMIC,
            bankPrefix = "195",
            aliases = listOf("SIBL", "Social Islami", "সোশ্যাল ইসলামী"),
            branches = nationwideDistrictBranches
        ),
        ScheduledBankInfo(
            id = "standard",
            nameEn = "Standard Bank PLC",
            nameBn = "স্ট্যান্ডার্ড ব্যাংক পিএলসি",
            category = BankCategory.PRIVATE_ISLAMIC,
            bankPrefix = "210",
            aliases = listOf("SBL", "Standard Bank", "স্ট্যান্ডার্ড ব্যাংক"),
            branches = commonMetroBranches
        ),
        ScheduledBankInfo(
            id = "union",
            nameEn = "Union Bank PLC",
            nameBn = "ইউনিয়ন ব্যাংক পিএলসি",
            category = BankCategory.PRIVATE_ISLAMIC,
            bankPrefix = "265",
            aliases = listOf("Union", "Union Bank", "ইউনিয়ন ব্যাংক"),
            branches = commonMetroBranches
        ),

        // 5. Foreign Commercial Banks (FCBs)
        ScheduledBankInfo(
            id = "scb",
            nameEn = "Standard Chartered Bank",
            nameBn = "স্ট্যান্ডার্ড চার্টার্ড ব্যাংক (এসসিবি)",
            category = BankCategory.FOREIGN,
            bankPrefix = "215",
            aliases = listOf("SCB", "Standard Chartered", "স্ট্যান্ডার্ড চার্টার্ড"),
            branches = foreignCorporateBranches
        ),
        ScheduledBankInfo(
            id = "hsbc",
            nameEn = "HSBC Bangladesh",
            nameBn = "এইচএসবিসি বাংলাদেশ",
            category = BankCategory.FOREIGN,
            bankPrefix = "115",
            aliases = listOf("HSBC", "Hongkong and Shanghai Banking", "এইচএসবিসি"),
            branches = mergeVerifiedBranches(
                verified = listOf(
                    BankBranchInfo("Agrabad Branch", "আগ্রাবাদ শাখা", "Chattogram", "চট্টগ্রাম", "115151965")
                ),
                base = foreignCorporateBranches
            )
        ),
        ScheduledBankInfo(
            id = "citi",
            nameEn = "Citibank N.A.",
            nameBn = "সিটিব্যাংক এন.এ.",
            category = BankCategory.FOREIGN,
            bankPrefix = "075",
            aliases = listOf("Citibank", "Citi", "সিটিব্যাংক এন.এ"),
            branches = listOf(
                BankBranchInfo("Motijheel Corporate Branch", "মতিঝিল কর্পোরেট শাখা", "Dhaka", "ঢাকা"),
                BankBranchInfo("Gulshan Branch", "গুলশান শাখা", "Dhaka", "ঢাকা")
            )
        ),
        ScheduledBankInfo(
            id = "commercial_ceylon",
            nameEn = "Commercial Bank of Ceylon PLC",
            nameBn = "কমার্শিয়াল ব্যাংক অব সিলন পিএলসি",
            category = BankCategory.FOREIGN,
            bankPrefix = "080",
            aliases = listOf("Ceylon", "Commercial Bank of Ceylon", "সিলন"),
            branches = foreignCorporateBranches
        ),
        ScheduledBankInfo(
            id = "sbi",
            nameEn = "State Bank of India",
            nameBn = "স্টেট ব্যাংক অব ইন্ডিয়া",
            category = BankCategory.FOREIGN,
            aliases = listOf("SBI", "State Bank of India", "স্টেট ব্যাংক"),
            branches = foreignCorporateBranches
        ),
        ScheduledBankInfo(
            id = "alfalah",
            nameEn = "Bank Alfalah Limited",
            nameBn = "ব্যাংক আলফালাহ লিমিটেড",
            category = BankCategory.FOREIGN,
            aliases = listOf("Alfalah", "Bank Alfalah", "আলফালাহ"),
            branches = foreignCorporateBranches
        ),
        ScheduledBankInfo(
            id = "habib",
            nameEn = "Habib Bank Limited",
            nameBn = "হাবিব ব্যাংক লিমিটেড",
            category = BankCategory.FOREIGN,
            aliases = listOf("HBL", "Habib Bank", "হাবিব"),
            branches = foreignCorporateBranches
        ),
        ScheduledBankInfo(
            id = "nbp",
            nameEn = "National Bank of Pakistan",
            nameBn = "ন্যাশনাল ব্যাংক অব পাকিস্তান",
            category = BankCategory.FOREIGN,
            aliases = listOf("NBP", "National Bank of Pakistan"),
            branches = listOf(
                BankBranchInfo("Motijheel Branch", "মতিঝিল শাখা", "Dhaka", "ঢাকা"),
                BankBranchInfo("Gulshan Branch", "গুলশান শাখা", "Dhaka", "ঢাকা"),
                BankBranchInfo("Agrabad Branch", "আগ্রাবাদ শাখা", "Chattogram", "চট্টগ্রাম")
            )
        ),
        ScheduledBankInfo(
            id = "woori",
            nameEn = "Woori Bank",
            nameBn = "উরি ব্যাংক",
            category = BankCategory.FOREIGN,
            aliases = listOf("Woori", "উরি"),
            branches = foreignCorporateBranches
        )
    )

    fun searchBanks(query: String, categoryFilter: BankCategory? = null): List<ScheduledBankInfo> {
        val q = query.trim().lowercase()
        return scheduledBanks.filter { bank ->
            val matchesCategory = categoryFilter == null || bank.category == categoryFilter
            val matchesQuery = q.isBlank() ||
                bank.nameEn.lowercase().contains(q) ||
                bank.nameBn.lowercase().contains(q) ||
                bank.bankPrefix.contains(q) ||
                bank.aliases.any { it.lowercase().contains(q) }
            matchesCategory && matchesQuery
        }
    }

    fun findBank(bankName: String): ScheduledBankInfo? {
        val target = bankName.trim().lowercase()
        if (target.isBlank()) return null
        return scheduledBanks.firstOrNull { bank ->
            bank.nameEn.lowercase() == target ||
                bank.nameBn.lowercase() == target ||
                bank.aliases.any { it.lowercase() == target }
        } ?: scheduledBanks.firstOrNull { bank ->
            bank.nameEn.lowercase().contains(target) ||
                bank.nameBn.lowercase().contains(target) ||
                target.contains(bank.nameEn.lowercase()) ||
                bank.aliases.any { target == it.lowercase() || (it.length >= 4 && target.contains(it.lowercase())) }
        }
    }

    fun branchesForBank(bankName: String, query: String = ""): List<BankBranchInfo> {
        val bank = findBank(bankName) ?: return emptyList()
        val q = query.trim().lowercase()
        if (q.isBlank()) return bank.branches
        return bank.branches.filter { br ->
            br.nameEn.lowercase().contains(q) ||
                br.nameBn.lowercase().contains(q) ||
                br.districtEn.lowercase().contains(q) ||
                br.districtBn.lowercase().contains(q) ||
                br.routingNumber.contains(q)
        }
    }

    fun resolveRoutingInfo(bankName: String, branchName: String): RoutingResolution {
        val bank = findBank(bankName)
        if (bank == null) {
            return RoutingResolution(bank = null, branch = null, exactRoutingNumber = null, bankPrefix = null)
        }
        val bQuery = branchName.trim().lowercase()
        val matchedBranch = if (bQuery.isBlank()) {
            null
        } else {
            bank.branches.firstOrNull { br ->
                br.nameEn.lowercase() == bQuery || br.nameBn.lowercase() == bQuery
            } ?: bank.branches.firstOrNull { br ->
                br.nameEn.lowercase().contains(bQuery) ||
                    br.nameBn.lowercase().contains(bQuery) ||
                    bQuery.contains(br.nameEn.lowercase().removeSuffix(" branch"))
            }
        }
        return RoutingResolution(
            bank = bank,
            branch = matchedBranch,
            exactRoutingNumber = matchedBranch?.routingNumber?.takeIf { it.length == 9 },
            bankPrefix = bank.bankPrefix.takeIf { it.isNotBlank() }
        )
    }
}
