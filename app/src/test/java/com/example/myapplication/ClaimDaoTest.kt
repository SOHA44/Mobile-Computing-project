
package com.example.myapplication

import com.google.common.math.Stats
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.kotlin.whenever

class ClaimDaoTest {

    private lateinit var claimDao: claim_dao

    @Before
    fun setUp() {
        claimDao = mock(claim_dao::class.java)
    }

    private fun sampleClaim(
        id: Int = 1,
        itemId: Int = 10,
        userId: Int = 2,
        status: String = "PENDING"
    ) = Claim(
        id = id,
        itemId = itemId,
        claimantUserId = userId,
        claimantName = "Khalid",
        message = "This item belongs to me",
        status = status
    )

    @Test
    fun insertClaimTest() = runTest {
        val claim = sampleClaim()

        claimDao.insertClaim(claim)

        verify(claimDao).insertClaim(claim)
    }

    @Test
    fun getAllClaimsTest() = runTest {
        val claims = listOf(
            sampleClaim(1),
            sampleClaim(2, itemId = 20)
        )

        whenever(claimDao.getAllClaims()).thenReturn(claims)

        val result = claimDao.getAllClaims()

        assertEquals(2, result.size)
        assertEquals(1, result[0].id)
        assertEquals(2, result[1].id)

        verify(claimDao).getAllClaims()
    }

    @Test
    fun getClaimsByStatusTest() = runTest {
        val claims = listOf(
            sampleClaim(status = "PENDING")
        )

        whenever(claimDao.getClaimsByStatus("PENDING")).thenReturn(claims)

        val result = claimDao.getClaimsByStatus("PENDING")

        assertEquals(1, result.size)
        assertEquals("PENDING", result[0].status)

        verify(claimDao).getClaimsByStatus("PENDING")
    }

    @Test
    fun getClaimsForItemTest() = runTest {
        val claims = listOf(
            sampleClaim(itemId = 10)
        )

        whenever(claimDao.getClaimsForItem(10)).thenReturn(claims)

        val result = claimDao.getClaimsForItem(10)

        assertEquals(1, result.size)
        assertEquals(10, result[0].itemId)

        verify(claimDao).getClaimsForItem(10)
    }

    @Test
    fun getClaimsByUserTest() = runTest {
        val claims = listOf(
            sampleClaim(userId = 2)
        )

        whenever(claimDao.getClaimsByUser(2)).thenReturn(claims)

        val result = claimDao.getClaimsByUser(2)

        assertEquals(1, result.size)
        assertEquals(2, result[0].claimantUserId)

        verify(claimDao).getClaimsByUser(2)
    }

    @Test
    fun getClaimByIdSuccessTest() = runTest {
        val claim = sampleClaim(id = 5)

        whenever(claimDao.getClaimById(5)).thenReturn(claim)

        val result = claimDao.getClaimById(5)

        assertNotNull(result)
        assertEquals(5, result?.id)

        verify(claimDao).getClaimById(5)
    }

    @Test
    fun getClaimByIdFailureTest() = runTest {
        whenever(claimDao.getClaimById(100)).thenReturn(null)

        val result = claimDao.getClaimById(100)

        assertNull(result)

        verify(claimDao).getClaimById(100)
    }

    @Test
    fun getClaimsForOwnerTest() = runTest {
        val claims = listOf(
            sampleClaim(itemId = 10),
            sampleClaim(id = 2,itemId = 20)
        )

        whenever(claimDao.getClaimsForOwner(1)).thenReturn(claims)

        val result = claimDao.getClaimsForOwner(1)

        assertEquals(2, result.size)

        verify(claimDao).getClaimsForOwner(1)
    }

//    @Test
//    fun rejectOtherTest() = runTest {
//        val itemid = 10
//        val acceptedClaimId = 1
//
//        claimDao.rejectOther(itemid, acceptedClaimId)
//
//        verify(claimDao).rejectOther(itemid, acceptedClaimId)
//    }

    @Test
    fun updateClaimTest() = runTest {
        val claim = sampleClaim(status = "ACCEPTED")

        claimDao.updateClaim(claim)

        verify(claimDao).updateClaim(claim)
    }

    @Test
    fun updateClaimStatusTest() = runTest {
        val claimId = 1
        val status = "ACCEPTED"

        claimDao.updateClaimStatus(claimId, status)

        verify(claimDao).updateClaimStatus(claimId, status)
    }

    @Test
    fun deleteClaimTest() = runTest {
        val claim = sampleClaim()

        claimDao.deleteClaim(claim)

        verify(claimDao).deleteClaim(claim)
    }
}
