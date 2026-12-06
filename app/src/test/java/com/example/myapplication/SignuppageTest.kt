package com.example.myapplication

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SignuppageTest {

    @Test
    fun emptyFieldsTest() {
        val result = Signuppage.validateInputs(
            name = "",
            email = "",
            password = "",
            confirmPassword = "",
            phone = "",
            faculty = "Choose Your Faculty"
        )
        assertEquals("Please fill all the fields", result)
    }

    @Test
    fun invalidEmailTest() {
        val result = Signuppage.validateInputs(
            name = "Soha",
            email = "soha.com",
            password = "123",
            confirmPassword = "123",
            phone = "01012345678",
            faculty = "Engineering"
        )
        assertEquals("Please enter a valid email", result)
    }

    @Test
    fun passwordMismatchTest() {
        val result = Signuppage.validateInputs(
            name = "Soha",
            email = "soha@gmail.com",
            password = "123",
            confirmPassword = "456",
            phone = "01012345678",
            faculty = "Engineering"
        )
        assertEquals("Passwords do not match", result)
    }

    @Test
    fun invalidPhoneTest() {
        val result = Signuppage.validateInputs(
            name = "Soha",
            email = "soha@gmail.com",
            password = "123",
            confirmPassword = "123",
            phone = "123",
            faculty = "Engineering"
        )
        assertEquals("Please enter a valid phone number", result)
    }

    @Test
    fun validSignupTest() {
        val result = Signuppage.validateInputs(
            name = "Soha",
            email = "soha@gmail.com",
            password = "123",
            confirmPassword = "123",
            phone = "01012345678",
            faculty = "Engineering"
        )
        assertNull(result)
    }
}
