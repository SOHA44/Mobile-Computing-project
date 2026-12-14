
package com.example.myapplication

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.mockito.Mock
import org.mockito.MockitoAnnotations
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.mockito.kotlin.times
import org.mockito.kotlin.argumentCaptor

class ClaimActivityTest {

    private var userId: Int = 2

    @Mock
    private lateinit var claimDao: claim_dao

    @Mock
    private lateinit var notificationDao: NotificationDao

    @Before
    fun setUp() {
        MockitoAnnotations.openMocks(this)
    }

    private fun sampleItem() = Items(
        id = 1,
        name = "Wallet",
        description = "Black Wallet",
        photo = "",
        date = "14/12/2026",
        location = "Hall 1",
        contactInfo = "0123456789",
        ownerUserId = 1,
        type = "found"
    )

    @Test
    fun emptyMessageTest() {
        val result = ClaimActivity.validateMessage("")

        assertEquals("Enter your message", result)
    }

    @Test
    fun validClaimTest() {
        val result = ClaimActivity.validateMessage("my wallet")

        assertNull(result)
    }

    @Test
    fun submitClaimTest() = runTest {
        val item = sampleItem()
        val message = "my wallet has my initials"

        ClaimActivity.submitClaim(item, userId, "Khalid", message, claimDao, notificationDao)

        val expectedClaim = Claim(
            itemId = 1,
            claimantUserId = userId,
            claimantName = "Khalid",
            message = message
        )

        verify(claimDao).insertClaim(expectedClaim)
    }

    @Test
    fun submitClaimNotificationTest() = runTest {
        val item = sampleItem()

        ClaimActivity.submitClaim(item, userId, "Khalid", "my wallet", claimDao, notificationDao)

        val captor = argumentCaptor<NotificationEntity>()

        verify(notificationDao, times(2)).insertNotification(captor.capture())

        val notifications = captor.allValues

        assertEquals(userId, notifications[0].userId)
        assertEquals("CLAIM_SUBMITTED", notifications[0].type)
        assertEquals("CLAIM_REQUEST", notifications[1].type)

    }


}
