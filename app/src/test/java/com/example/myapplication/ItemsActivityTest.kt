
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

class ItemsActivityTest {

    private var userId: Int = 1

    @Mock
    private lateinit var itemsDao: ItemsDao

    @Before
    fun setUp() {
        MockitoAnnotations.openMocks(this)
    }


    @Test
    fun addItemTest() = runTest {
        val newItem = Items(
            id = 0,
            name = "Pen",
            description = "Pen Pen",
            photo = "",
            date = "12/12/2026",
            location = "Hall 1",
            contactInfo = "01000000000",
            ownerUserId = userId,
            type = "lost"
        )

        whenever(itemsDao.insertItem(newItem)).thenReturn(0)

        val generatedId = itemsDao.insertItem(newItem)

        assertEquals(0, generatedId)
        verify(itemsDao).insertItem(newItem)
    }

    @Test
    fun emptyFieldsTest() {
        val result = ItemsActivity.validateInputs("", "", "", "", "", -1)
        assertEquals("Please fill all the fields", result)
    }

    @Test
    fun emptyNameTest() {
        val result = ItemsActivity.validateInputs("", "Pen Pen", "hall 1", "12/12/2026", "01000000000", 1)
        assertEquals("Please fill all the fields", result)
    }

    @Test
    fun emptyDescriptionTest() {
        val result = ItemsActivity.validateInputs("Pen", "", "hall 1", "12/12/2026", "01000000000", 1)
        assertEquals("Please fill all the fields", result)
    }

    @Test
    fun emptyLocationTest() {
        val result = ItemsActivity.validateInputs("Pen", "Pen Pen", "", "12/12/2026", "01000000000", 1)
        assertEquals("Please fill all the fields", result)
    }

    @Test
    fun emptyDateTest() {
        val result = ItemsActivity.validateInputs("Pen", "Pen Pen", "hall 1", "", "01000000000", 1)
        assertEquals("Please fill all the fields", result)
    }

    @Test
    fun emptyContactTest() {
        val result = ItemsActivity.validateInputs("Pen", "Pen Pen", "hall 1", "12/12/2026", "", 1)
        assertEquals("Please fill all the fields", result)
    }

    @Test
    fun noItemTypeSelectedTest() {
        val result = ItemsActivity.validateInputs("Pen", "Pen Pen", "hall 1", "12/12/2026", "01000000000", -1)
        assertEquals("Please fill all the fields", result)
    }

    @Test
    fun validAddItemInputTest() {
        val result = ItemsActivity.validateInputs("Pen", "Pen Pen", "hall 1", "12/12/2026", "01000000000", 1)
        assertNull(result)
    }
    @Test
    fun getItemByIdTest() = runTest {
        val testItem = Items(
            id = 1,
            name = "wallet",
            description = "Black wallet",
            photo = "",
            date = "12/12/2026",
            location = "Hall 1",
            contactInfo = "01000000000",
            ownerUserId = userId,
            type = "lost"
        )

        whenever(itemsDao.getItemById(1)).thenReturn(testItem)

        val result = itemsDao.getItemById(1)

        assertEquals(1, result?.id)
        assertEquals("wallet", result?.name)
        assertEquals("Black wallet", result?.description)

        verify(itemsDao).getItemById(1)
    }
}
