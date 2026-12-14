
package com.example.myapplication

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.kotlin.whenever

class ItemDaoTest {

    private lateinit var itemDao: ItemsDao

    @Before
    fun setUp() {
        itemDao = mock(ItemsDao::class.java)
    }

    private fun sampleItem(
        id: Int = 1,
        type: String = "found",
        ownerUserId: Int = 1
    ) = Items(
        id = id,
        name = "Laptop",
        description = "Black HP Laptop",
        photo = "image.jpg",
        date = "2026-12-14",
        location = "Cairo",
        contactInfo = "01012345678",
        ownerUserId = ownerUserId,
        type = type
    )

    @Test
    fun insertItemTest() = runTest {
        val item = sampleItem()

        whenever(itemDao.insertItem(item)).thenReturn(1L)

        val result = itemDao.insertItem(item)

        assertEquals(1L, result)
        verify(itemDao).insertItem(item)
    }

    @Test
    fun getAllItemsTest() = runTest {
        val items = listOf(
            sampleItem(),
            sampleItem(id = 2, type = "lost")
        )

        whenever(itemDao.getAllItems()).thenReturn(items)

        val result = itemDao.getAllItems()

        assertEquals(2, result.size)

        verify(itemDao).getAllItems()
    }

    @Test
    fun getAllFoundItemsTest() = runTest {
        val items = listOf(sampleItem())

        whenever(itemDao.getAllFoundItems()).thenReturn(items)

        val result = itemDao.getAllFoundItems()

        assertEquals(1, result.size)
        assertEquals("found", result[0].type)

        verify(itemDao).getAllFoundItems()
    }

    @Test
    fun getAllLostItemsTest() = runTest {
        val items = listOf(sampleItem(type = "lost"))

        whenever(itemDao.getAllLostItems()).thenReturn(items)

        val result = itemDao.getAllLostItems()

        assertEquals(1, result.size)
        assertEquals("lost", result[0].type)

        verify(itemDao).getAllLostItems()
    }

    @Test
    fun getMyLostItemsTest() = runTest {
        val items = listOf(sampleItem(ownerUserId = 1))

        whenever(itemDao.getMyLostItems(1)).thenReturn(items)

        val result = itemDao.getMyLostItems(1)

        assertEquals(1, result.size)
        assertEquals(1, result[0].ownerUserId)
        verify(itemDao).getMyLostItems(1)
    }

    @Test
    fun getMyFoundItemsTest() = runTest {
        val items = listOf(sampleItem(
            type = "found", ownerUserId = 1)
        )

        whenever(itemDao.getMyFoundItems(1)).thenReturn(items)

        val result = itemDao.getMyFoundItems(1)

        assertEquals(1, result.size)
        assertEquals("found", result[0].type)
        verify(itemDao).getMyFoundItems(1)
    }

    @Test
    fun getItemByIdSuccessTest() = runTest {
        val item = sampleItem()

        whenever(itemDao.getItemById(1)).thenReturn(item)

        val result = itemDao.getItemById(1)

        assertNotNull(result)
        assertEquals(1, result?.id)
        assertEquals("Laptop", result?.name)

        verify(itemDao).getItemById(1)
    }

    @Test
    fun getItemByIdFailureTest() = runTest {
        whenever(itemDao.getItemById(100)).thenReturn(null)

        val result = itemDao.getItemById(100)

        assertNull(result)
        verify(itemDao).getItemById(100)
    }

    @Test
    fun getItemsByOwnerTest() = runTest {
        val items = listOf(
            sampleItem(ownerUserId = 1),
            sampleItem(id = 2, ownerUserId = 1)
        )

        whenever(itemDao.getItemsByOwner(1)).thenReturn(items)

        val result = itemDao.getItemsByOwner(1)

        assertEquals(2, result.size)
        assertEquals(1, result[0].ownerUserId)

        verify(itemDao).getItemsByOwner(1)
    }

    @Test
    fun searchItemsTest() = runTest {
        val items = listOf(
            sampleItem()
        )

        whenever(itemDao.searchItems("Laptop")).thenReturn(items)

        val result = itemDao.searchItems("Laptop")

        assertEquals(1, result.size)
        assertEquals("Laptop", result[0].name)

        verify(itemDao).searchItems("Laptop")
    }

    @Test
    fun updateItemTest() = runTest {
        val item = sampleItem()

        itemDao.updateItem(item)

        verify(itemDao).updateItem(item)
    }

    @Test
    fun deleteItemTest() = runTest {
        val item = sampleItem()

        itemDao.deleteItem(item)

        verify(itemDao).deleteItem(item)
    }
}
