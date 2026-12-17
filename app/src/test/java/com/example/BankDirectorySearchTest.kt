package com.example

import com.example.data.directory.BangladeshBankCatalog
import com.example.data.directory.BankCategory
import com.example.data.directory.BankDirectorySearchEngine
import com.example.data.directory.BranchKind
import com.example.data.directory.CustomBranchRecord
import com.example.util.BackupManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class BankDirectorySearchTest {

    @Test
    fun loadsAll64DistrictsAndScheduledBanksWithUposhakhas() {
        assertEquals(64, BangladeshBankCatalog.districts.size)
        assertTrue(BangladeshBankCatalog.scheduledBanks.size >= 58)
        assertTrue(BankCategory.entries.all { cat ->
            BangladeshBankCatalog.scheduledBanks.any { it.category == cat }
        })

        val sonaliBranches = BangladeshBankCatalog.branchesForBank("Sonali Bank PLC")
        assertTrue(sonaliBranches.any { it.kind == BranchKind.SUB_BRANCH })
        assertTrue(sonaliBranches.any { it.kind == BranchKind.ISLAMIC_WINDOW })
        assertTrue(sonaliBranches.any { it.districtCode == "fen" })
        assertTrue(sonaliBranches.any { it.districtCode == "pan" })
    }

    @Test
    fun globalSearchFindsBranchesUposhakhaDistrictAliasesAndBanglaDigits() {
        val banglaRoutingMatches = BangladeshBankCatalog.searchBranchesGlobally("২০০২৭৩৮৮২")
        assertTrue(banglaRoutingMatches.any {
            it.bank.id == "sonali" && it.branch.routingNumber == "200273882"
        })

        val legacySpellingMatches = BangladeshBankCatalog.searchBranchesGlobally(
            query = "Comilla",
            kindFilter = BranchKind.SUB_BRANCH
        )
        assertTrue(legacySpellingMatches.isNotEmpty())
        assertTrue(legacySpellingMatches.all { it.branch.kind == BranchKind.SUB_BRANCH })
        assertTrue(legacySpellingMatches.any { it.branch.districtEn == "Cumilla" })

        val chattogramMatches = BangladeshBankCatalog.searchBranchesGlobally(
            query = "Chittagong",
            districtFilter = "ctg"
        )
        assertTrue(chattogramMatches.isNotEmpty())
        assertTrue(chattogramMatches.all { it.branch.districtCode == "ctg" })

        val normalizedUposhakha = BankDirectorySearchEngine.normalizeQuery("মিরপুর ১০ উপশাখা")
        assertTrue(normalizedUposhakha.contains("10"))
        assertTrue(normalizedUposhakha.contains("uposhakha"))
    }

    @Test
    fun customBranchAndUposhakhaOverrideRoutingAndSupportBackupRoundTrip() {
        val customFeniUposhakha = CustomBranchRecord(
            id = "cust_1",
            bankId = "ific",
            bankName = "IFIC Bank PLC",
            nameEn = "Daganbhuiyan Uposhakha",
            nameBn = "দাগনভূঞা উপশাখা",
            districtEn = "Feni",
            districtBn = "ফেনী",
            kind = BranchKind.SUB_BRANCH,
            routingNumber = "120300199"
        )
        val orphanBankBranch = CustomBranchRecord(
            id = "cust_2",
            bankId = "",
            bankName = "Grameen Micro Savings Co-op",
            nameEn = "Bhanga Bazar Branch",
            nameBn = "ভাঙ্গা বাজার শাখা",
            districtEn = "Faridpur",
            districtBn = "ফরিদপুর",
            kind = BranchKind.BRANCH,
            routingNumber = ""
        )
        val customList = listOf(customFeniUposhakha, orphanBankBranch)

        val scopedSaved = BangladeshBankCatalog.branchesForBank(
            bankName = "IFIC Bank PLC",
            savedOnly = true,
            customBranches = customList
        )
        assertEquals(1, scopedSaved.size)
        assertEquals("Daganbhuiyan Uposhakha", scopedSaved.first().nameEn)
        assertEquals(BranchKind.SUB_BRANCH, scopedSaved.first().kind)

        val globalOrphan = BangladeshBankCatalog.searchBranchesGlobally(
            query = "Bhanga Bazar",
            savedOnly = true,
            customBranches = customList
        )
        assertTrue(globalOrphan.any {
            it.bank.nameEn == "Grameen Micro Savings Co-op" && it.branch.isCustom
        })

        val resolution = BangladeshBankCatalog.resolveRoutingInfo(
            bankName = "IFIC Bank PLC",
            branchName = "Daganbhuiyan Uposhakha",
            customBranches = customList
        )
        assertEquals("120300199", resolution.exactRoutingNumber)
        assertTrue(resolution.isCustomRouting)
        assertEquals(BranchKind.SUB_BRANCH, resolution.branchKind)
        assertEquals("120", resolution.bankPrefix)

        val unresolved = BangladeshBankCatalog.resolveRoutingInfo(
            bankName = "IFIC Bank PLC",
            branchName = "Mirpur 10 Uposhakha",
            customBranches = customList
        )
        assertNull(unresolved.exactRoutingNumber)
        assertFalse(unresolved.isCustomRouting)
        assertNotNull(unresolved.branch)

        val baos = ByteArrayOutputStream()
        BackupManager.writeJsonBackup(
            outputStream = baos,
            accounts = emptyList(),
            transactions = emptyList(),
            customBranches = customList
        )
        val decoded = BackupManager.readJsonBackup(ByteArrayInputStream(baos.toByteArray()))
        assertEquals(2, decoded.customBranches.size)
        assertEquals("120300199", decoded.customBranches.first().routingNumber)
    }
}
