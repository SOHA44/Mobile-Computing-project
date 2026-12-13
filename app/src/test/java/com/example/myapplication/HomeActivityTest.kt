
package com.example.myapplication

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Test
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.MockitoAnnotations
import org.mockito.kotlin.whenever
import org.mockito.kotlin.verify

class HomeActivityTest {
    private var userId: Int = 1;
    @Mock
    private lateinit var itemsDao: ItemsDao

    @InjectMocks
    private lateinit var loader: HomeItemsLoader



    @Before
    fun setUp() {
        MockitoAnnotations.openMocks(this)
    }

    @Test
    fun loadAllItems() = runTest {
        val expected = listOf(sampleItem())

        whenever(itemsDao.getAllItems()).thenReturn(expected)

        val result = loader.load(userId , "ALL")

        assertEquals(expected, result)
        verify(itemsDao).getAllItems()
    }

    @Test
    fun getAllFoundItems() = runTest {
        val expected = listOf(sampleItem("found"))

        whenever(itemsDao.getAllFoundItems()).thenReturn(expected)

        assertEquals(expected, loader.load(userId, "ALL_FOUND"))
        verify(itemsDao).getAllFoundItems()
    }

    @Test
    fun getAllLostItems() = runTest {
        val expected = listOf(sampleItem("lost"))

        whenever(itemsDao.getAllLostItems()).thenReturn(expected)

        assertEquals(expected, loader.load(userId, "ALL_LOST"))
        verify(itemsDao).getAllLostItems()
    }


    @Test
    fun getAllFoundItemsCheckfilter() = runTest {
        val expected = listOf(sampleItem("lost"))

        whenever(itemsDao.getAllLostItems()).thenReturn(expected)

        assertNotEquals(expected, loader.load(userId, "ALL_FOUND"))
        verify(itemsDao).getAllFoundItems()
    }

    @Test
    fun loadMyLostItems() = runTest {
        val expected = listOf(sampleItem("lost"))

        whenever(itemsDao.getMyLostItems(userId)).thenReturn(expected)

        assertEquals(expected, loader.load(userId, "MY_LOST"))
        verify(itemsDao).getMyLostItems(userId)
    }

    @Test
    fun loadMyFoundItems() = runTest {
        val expected = listOf(sampleItem(type = "found"))

        whenever(itemsDao.getMyFoundItems(userId)).thenReturn(expected)

        assertEquals(expected, loader.load(userId, "MY_FOUND"))
        verify(itemsDao).getMyFoundItems(userId)
    }

    @Test
    fun loadMyFoundItemsCheckfilter() = runTest {
        val expected = listOf(sampleItem( "found"))

        whenever(itemsDao.getMyFoundItems(userId)).thenReturn(expected)

        assertNotEquals(expected, loader.load(userId, "MY_LOST"))
        verify(itemsDao).getMyLostItems(userId)
    }

    @Test
    fun searchItemsSpaceCharacter() = runTest {
        val expected = listOf(sampleItem())

        whenever(itemsDao.searchItems("wallet")).thenReturn(expected)

        assertEquals(expected, loader.load(userId,"", "  wallet  "))

        verify(itemsDao).searchItems("wallet")
    }

    private fun sampleItem( type: String = "lost") = Items(
        id = 0,
        name = "Wallet",
        description = "Black wallet",
        photo = "",
        date = "12/12/2026",
        location = "Hall 1",
        contactInfo = "01000000000",
        ownerUserId = userId,
        type = type
    )
}
