package com.example.myapplication

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SigninpageTest {

    @Test
    fun emptyFieldsTest() {
        val result = Signinpage.validateInputs("", "")
        assertEquals("Please fill all the fields", result)
    }

    @Test
    fun emptyPasswordTest() {
        val result = Signinpage.validateInputs("soha@gmail.com", "")
        assertEquals("Please fill all the fields", result)
    }

    @Test
    fun validSigninInputTest() {
        val result = Signinpage.validateInputs("soha@gmail.com", "123456")
        assertNull(result)
    }
}
