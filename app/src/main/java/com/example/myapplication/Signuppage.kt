package com.example.myapplication

import android.content.Intent
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class Signuppage : AppCompatActivity() {

    companion object {
        fun validateInputs(
            name: String,
            email: String,
            password: String,
            confirmPassword: String,
            phone: String,
            faculty: String
        ): String? {
            if (name.isEmpty() || email.isEmpty() || password.isEmpty() || phone.isEmpty() || faculty == "Choose Your Faculty") {
                return "Please fill all the fields"
            }
            if (!email.contains("@")) {
                return "Please enter a valid email"
            }
            if (password != confirmPassword) {
                return "Passwords do not match"
            }
            if (phone.length != 11) {
                return "Please enter a valid phone number"
            }
            return null
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_signuppage)

        val spinnerFaculty = findViewById<Spinner>(R.id.spinnerFaculty)
        val name = findViewById<EditText>(R.id.name)
        val email = findViewById<EditText>(R.id.email)
        val password = findViewById<EditText>(R.id.password)
        val confirmPassword = findViewById<EditText>(R.id.confirmPassword)
        val phone = findViewById<EditText>(R.id.phone)
        val signup = findViewById<Button>(R.id.btnSignUp)

        val facultyarr = resources.getStringArray(R.array.faculties)
        val adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            facultyarr
        )

        adapter.setDropDownViewResource(
            android.R.layout.simple_spinner_dropdown_item
        )

        spinnerFaculty.adapter = adapter
        spinnerFaculty.setSelection(0)

        signup.setOnClickListener {
            val nameStr = name.text.toString()
            val emailStr = email.text.toString().trim()
            val passwordStr = password.text.toString()
            val confirmPasswordStr = confirmPassword.text.toString()
            val phoneStr = phone.text.toString()
            val facultyStr = spinnerFaculty.selectedItem.toString()

            val validationError = validateInputs(
                nameStr, emailStr, passwordStr, confirmPasswordStr, phoneStr, facultyStr
            )
            if (validationError != null) {
                Toast.makeText(this, validationError, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            lifecycleScope.launch(Dispatchers.IO) {
                val user = AppDatabase.getInstance(this@Signuppage)
                    .userDao()
                    .validate(emailStr)

                if (user != null) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(
                            this@Signuppage,
                            "User already exists",
                            Toast.LENGTH_SHORT
                        ).show()

                        val intent = Intent(this@Signuppage, Signinpage::class.java)
                        startActivity(intent)
                        finish()
                    }
                    return@launch
                }

                val newuser = User(
                    name = nameStr,
                    email = emailStr,
                    password = passwordStr,
                    phoneNumber = phoneStr,
                    faculty = facultyStr
                )

                AppDatabase.getInstance(this@Signuppage)
                    .userDao()
                    .signUp(newuser)

                withContext(Dispatchers.Main) {
                    Toast.makeText(this@Signuppage, "Sign up successful", Toast.LENGTH_SHORT).show()
                    val signinIntent = Intent(this@Signuppage, Signinpage::class.java)
                    startActivity(signinIntent)
                    finish()
                }
            }
        }
    }
}
