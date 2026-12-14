
package com.example.myapplication

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.Mock
import org.mockito.MockitoAnnotations
import org.mockito.kotlin.whenever
import org.mockito.kotlin.verify

class NotificationActivityTest {
    private var userId: Int = 1;

    @Mock
    private lateinit var notificationDao: NotificationDao

    @Before
    fun setUp() {
        MockitoAnnotations.openMocks(this)
    }

    private fun sampleNotification(
        id: Int = 1,
        isRead: Boolean = false,
    ) = NotificationEntity(
        id = id,
        userId = userId,
        title = "New Claim Request",
        message = "Someone requested your item",
        type = "CLAIM_REQUEST",
        itemId = 1,
        isRead = isRead
    )

    @Test
    fun loadNotificationsTest() = runTest {
        val expected = listOf(sampleNotification())

        whenever(notificationDao.getNotificationsForUser(userId)).thenReturn(expected)

        whenever(notificationDao.getUnreadCount(userId)).thenReturn(1)

        val result = NotificationActivity.loadNotifications(userId, notificationDao)

        assertEquals(expected, result.first)
        assertEquals(1, result.second)

        verify(notificationDao).getNotificationsForUser(userId)
        verify(notificationDao).getUnreadCount(userId)
    }

    @Test
    fun filterAllNotificationsTest() {
        val notifications = listOf(
            sampleNotification(1, false),
            sampleNotification(2, true)
        )

        val result = NotificationActivity.filterNotifications(notifications, false)

        assertEquals(2, result.size)
        assertEquals(notifications, result)
    }

    @Test
    fun filterUnreadNotificationsTest(){
        val notifications = listOf(
            sampleNotification(1, false),
            sampleNotification(2, true),
            sampleNotification(3, false)
        )

        val result = NotificationActivity.filterNotifications(notifications, true)

        assertEquals(2, result.size)

        assertTrue(result.all { !it.isRead })
    }

    @Test
    fun getAllNotificationsEmptyMessageTest() {
        val result = NotificationActivity.getEmptyMessage(false)
        assertEquals("No notifications yet.\nWe'll keep you updated!", result)
    }

    @Test
    fun getUnreadNotificationsEmptyMessageTest() {
        val result = NotificationActivity.getEmptyMessage(true)
        assertEquals("You're all caught up!\nNo unread notifications.", result)
    }

    @Test
    fun markNotificationAsReadTest() = runTest {

        NotificationActivity.markNotificationAsRead(
            5,
            userId,
            notificationDao
        )

        verify(notificationDao).markAsRead(5, userId)
    }

    @Test
    fun markAllNotificationsAsReadTest() = runTest {

        NotificationActivity.markAllNotificationsAsRead(
            userId,
            notificationDao
        )

        verify(notificationDao).markAllAsRead(userId)
    }
}
