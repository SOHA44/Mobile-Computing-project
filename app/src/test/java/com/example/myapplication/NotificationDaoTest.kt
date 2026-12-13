
package com.example.myapplication

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.Mock
import org.mockito.MockitoAnnotations
import org.mockito.kotlin.whenever
import org.mockito.kotlin.verify

class NotificationDaoTest {

    private var userId: Int = 1

    @Mock
    private lateinit var notificationDao: NotificationDao

    @Before
    fun setUp() {
        MockitoAnnotations.openMocks(this)
    }

    @Test
    fun insertNotificationTest() = runTest {
        val notification = NotificationEntity(
            userId = userId,
            title = "Item Added Successfully",
            message = "Your lost item Wallet has been added successfully.",
            type = "ITEM_ADDED",
            itemId = 15
        )

        notificationDao.insertNotification(notification)

        verify(notificationDao).insertNotification(notification)
    }

    @Test
    fun getNotificationsForUserTest() = runTest {
        val notifications = listOf(
            NotificationEntity(
                id = 1,
                userId = userId,
                title = "Item Added",
                message = "Your item was added.",
                type = "ITEM_ADDED",
                itemId = 15
            ),
            NotificationEntity(
                id = 2,
                userId = userId,
                title = "Claim Submitted",
                message = "Your claim was submitted.",
                type = "CLAIM_SUBMITTED",
                itemId = 20
            )
        )

        whenever(notificationDao.getNotificationsForUser(userId)).thenReturn(notifications)

        val result = notificationDao.getNotificationsForUser(userId)

        assertEquals(2, result.size)
        assertEquals("Item Added", result[0].title)
        assertEquals("Claim Submitted", result[1].title)

        verify(notificationDao).getNotificationsForUser(userId)
    }

    @Test
    fun getUnreadCountTest() = runTest {
        whenever(notificationDao.getUnreadCount(userId)).thenReturn(3)

        val result = notificationDao.getUnreadCount(userId)

        assertEquals(3, result)

        verify(notificationDao).getUnreadCount(userId)
    }

    @Test
    fun markAsReadTest() = runTest {
        val notificationId = 5

        notificationDao.markAsRead(notificationId, userId)

        verify(notificationDao).markAsRead(notificationId, userId)
    }

    @Test
    fun markAllAsReadTest() = runTest {
        notificationDao.markAllAsRead(userId)

        verify(notificationDao).markAllAsRead(userId)
    }
}
