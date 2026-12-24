
package com.example.myapplication

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.Mock
import org.mockito.MockitoAnnotations
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class ReceivedClaimsActivityTest {

    @Mock
    private lateinit var claimDao: claim_dao

    @Mock
    private lateinit var itemsDao: ItemsDao

    @Mock
    private lateinit var notificationDao: NotificationDao

    @Before
    fun setUp() {
        MockitoAnnotations.openMocks(this)
    }

    private fun createClaim(
        id: Int,
        itemId: Int,
        userId: Int,
        status: String = "PENDING"
    ): Claim {
        return Claim(
            id = id,
            itemId = itemId,
            claimantUserId = userId,
            claimantName = "User$userId",
            message = "This is my item",
            status = status
        )
    }

    private fun createItem(): Items {
        return Items(
            id = 1,
            name = "Lost Phone",
            description = "Black phone",
            photo = "photo.jpg",
            date = "14/12/2026",
            location = "Cairo",
            contactInfo = "01234567890",
            ownerUserId = 5,
            type = "lost"
        )
    }

    @Test
    fun loadReceivedClaimsTest() = runTest {
        val claim = createClaim(1, 1, 10)
        val item = createItem()

        whenever(claimDao.getClaimsForOwner(5)).thenReturn(listOf(claim))
        whenever(itemsDao.getItemById(1)).thenReturn(item)

        val result = ReceivedClaimsActivity.loadReceivedClaims(
            5,
            claimDao,
            itemsDao
        )

        assertEquals(1, result.size)
        assertEquals("Lost Phone", result[0]["itemName"])
        assertEquals("User10", result[0]["claimantName"])
        assertEquals("This is my item", result[0]["message"])
        assertEquals("PENDING", result[0]["status"])

        verify(claimDao).getClaimsForOwner(5)
        verify(itemsDao).getItemById(1)
    }

    @Test
    fun loadReceivedClaimsWhenEmptyTest() = runTest {

        whenever(claimDao.getClaimsForOwner(5)).thenReturn(emptyList())

        val result = ReceivedClaimsActivity.loadReceivedClaims(
            5,
            claimDao,
            itemsDao
        )

        assertTrue(result.isEmpty())

        verify(claimDao).getClaimsForOwner(5)
    }

    @Test
    fun loadReceivedClaimsWhenItemNotFoundTest() = runTest {

        val claim = createClaim(1, 1, 10)

        whenever(claimDao.getClaimsForOwner(5)).thenReturn(listOf(claim))
        whenever(itemsDao.getItemById(1)).thenReturn(null)

        val result = ReceivedClaimsActivity.loadReceivedClaims(
            5,
            claimDao,
            itemsDao
        )

        assertTrue(result.isEmpty())

        verify(itemsDao).getItemById(1)
    }

    @Test
    fun acceptClaimTest() = runTest {

        val selectedClaim = createClaim(1, 1, 10)
        val otherClaim = createClaim(2, 1, 20)

        whenever(claimDao.getClaimsForItem(1)).thenReturn(listOf(selectedClaim,otherClaim))

        ReceivedClaimsActivity.acceptClaim(
            selectedClaim,
            claimDao,
            notificationDao
        )

        verify(claimDao).getClaimsForItem(1)
        verify(claimDao).updateClaimStatus(1, "ACCEPTED")
//        verify(claimDao).rejectOther(1, 1)

        verify(notificationDao,times(2))
            .insertNotification(org.mockito.kotlin.any()
            )
    }

    @Test
    fun acceptClaimNotificationTest() = runTest {

        val selectedClaim = createClaim(1, 1, 10)
        val otherClaim = createClaim(2, 1, 20)

        whenever(claimDao.getClaimsForItem(1)).thenReturn(listOf(selectedClaim,otherClaim))

        ReceivedClaimsActivity.acceptClaim(
            selectedClaim,
            claimDao,
            notificationDao
        )

        val Captor = argumentCaptor<NotificationEntity>()

        verify(notificationDao,times(2))
            .insertNotification(Captor.capture())

        val notifications = Captor.allValues

        assertEquals(20, notifications[0].userId)
        assertEquals("CLAIM_REJECTED", notifications[0].type)

        assertEquals(10, notifications[1].userId)
        assertEquals("CLAIM_ACCEPTED", notifications[1].type)
    }

    @Test
    fun rejectClaimTest() = runTest {

        val claim = createClaim(1, 1, 10)

        ReceivedClaimsActivity.rejectClaim(
            claim,
            claimDao,
            notificationDao
        )

        verify(claimDao).updateClaimStatus(1, "REJECTED")

        val captor = argumentCaptor<NotificationEntity>()

        verify(notificationDao).insertNotification(captor.capture())

        val notification = captor.firstValue

        assertEquals(10, notification.userId)
        assertEquals("CLAIM_REJECTED", notification.type)
        assertEquals(1, notification.itemId)
    }
}
