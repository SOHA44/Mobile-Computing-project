
package com.example.myapplication

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.mockito.Mock
import org.mockito.MockitoAnnotations
import org.mockito.kotlin.whenever
import org.mockito.kotlin.verify

class ItemActivityTest {

    private var itemId: Int = 1

    @Mock
    private lateinit var itemsDao: ItemsDao

    @Before
    fun setUp() {
        MockitoAnnotations.openMocks(this)
    }

    private fun sampleItem(type: String = "found") = Items(
        id = itemId,
        name = "Wallet",
        description = "Black wallet",
        photo = "",
        date = "14/12/2026",
        location = "Hall 1",
        contactInfo = "01234567890",
        ownerUserId = 1,
        type = type
    )

    @Test
    fun loadItemTest() = runTest {
        val expected = sampleItem()

        whenever(itemsDao.getItemById(itemId)).thenReturn(expected)

        val result = ItemActivity.loadItem(itemId, itemsDao)

        assertEquals(expected,result)

        verify(itemsDao).getItemById(itemId)
    }

    @Test
    fun itemNotFoundTest() = runTest {
        whenever(itemsDao.getItemById(itemId)).thenReturn(null)

        val result = ItemActivity.loadItem(itemId, itemsDao)

        assertNull(result)

        verify(itemsDao).getItemById(itemId)
    }

    @Test
    fun getLostItemTypeTest() {
        val result = ItemActivity.getItemTypeLabel("lost")
        assertEquals("Lost Item", result)
    }

    @Test
    fun getFoundItemTypeTest() {
        val result = ItemActivity.getItemTypeLabel("found")
        assertEquals("Found Item", result)
    }


}
