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

class UserDaoTest {

    private lateinit var userDao: user_dao

    @Before
    fun setUp() {
        userDao = mock(user_dao::class.java)
    }

    @Test
    fun signInSuccessTest() = runTest {
        val testUser = User(
            id = 1,
            name = "Soha",
            email = "soha@gmail.com",
            password = "123",
            phoneNumber = "01012345678",
            faculty = "Engineering"
        )

        whenever(userDao.signIn("soha@gmail.com", "123")).thenReturn(testUser)

        val result = userDao.signIn("soha@gmail.com", "123")

        assertNotNull(result)
        assertEquals(1, result?.id)
        assertEquals("Soha", result?.name)
        assertEquals("soha@gmail.com", result?.email)
        verify(userDao).signIn("soha@gmail.com", "123")
    }

    @Test
    fun signInFailureTest() = runTest {
        whenever(userDao.signIn("cis@gmail.com", "170")).thenReturn(null)

        val result = userDao.signIn("cis@gmail.com", "170")

        assertNull(result)
        verify(userDao).signIn("cis@gmail.com", "170")
    }

    @Test
    fun signUpTest() = runTest {
        val newUser = User(
            name = "Soha",
            email = "soha@gmail.com",
            password = "123",
            phoneNumber = "01012345678",
            faculty = "Engineering"
        )

        whenever(userDao.signUp(newUser)).thenReturn(1L)

        val generatedId = userDao.signUp(newUser)

        assertEquals(1L, generatedId)
        verify(userDao).signUp(newUser)
    }

    @Test
    fun validateExistingUserTest() = runTest {
        val existingUser = User(
            id = 2,
            name = "Ahmed",
            email = "ahmed@gmail.com",
            password = "456",
            phoneNumber = "01087654321",
            faculty = "Science"
        )

        whenever(userDao.validate("ahmed@gmail.com")).thenReturn(existingUser)

        val result = userDao.validate("ahmed@gmail.com")

        assertNotNull(result)
        assertEquals("Ahmed", result?.name)
        verify(userDao).validate("ahmed@gmail.com")
    }

    @Test
    fun validateNewUserTest() = runTest {
        whenever(userDao.validate("newuser@gmail.com")).thenReturn(null)

        val result = userDao.validate("newuser@gmail.com")

        assertNull(result)
        verify(userDao).validate("newuser@gmail.com")
    }

    @Test
    fun getUserByIdTest() = runTest {
        val testUser = User(
            id = 5,
            name = "Mona",
            email = "mona@gmail.com",
            password = "789",
            phoneNumber = "01011112222",
            faculty = "Arts"
        )

        whenever(userDao.getUser(5)).thenReturn(testUser)

        val result = userDao.getUser(5)

        assertNotNull(result)
        assertEquals(5, result?.id)
        assertEquals("Mona", result?.name)
        verify(userDao).getUser(5)
    }

    @Test
    fun deleteUserTest() = runTest {
        val userToDelete = User(
            id = 10,
            name = "Test",
            email = "test@gmail.com",
            password = "123",
            phoneNumber = "01000000000",
            faculty = "Medicine"
        )

        userDao.deleteUser(userToDelete)

        verify(userDao).deleteUser(userToDelete)
    }
}
