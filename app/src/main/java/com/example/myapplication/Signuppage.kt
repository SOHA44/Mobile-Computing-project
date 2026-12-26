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
import com.google.firebase.auth.FirebaseAuthUserCollisionException

import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await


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
            if (password.length < 6) {
                return "Password must be at least 6 characters"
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

            lifecycleScope.launch {
                try {
                    val result = FirebaseManager.auth
                        .createUserWithEmailAndPassword(emailStr, passwordStr)
                        .await()
                    val uid = result.user!!.uid

                    val newuser = User(
                        id = uid,
                        name = nameStr,
                        email = emailStr,
                        phoneNumber = phoneStr,
                        faculty = facultyStr
                    )

                    FirebaseManager.users.document(uid).set(newuser).await()

                    FirebaseManager.auth.signOut()

                    Toast.makeText(this@Signuppage, "Sign up successful", Toast.LENGTH_SHORT).show()
                    startActivity(Intent(this@Signuppage, Signinpage::class.java))
                    finish()

                } catch (e: FirebaseAuthUserCollisionException) {
                    Toast.makeText(this@Signuppage, "User already exists", Toast.LENGTH_SHORT).show()
                    startActivity(Intent(this@Signuppage, Signinpage::class.java))
                    finish()

                } catch (e: Exception) {
                    Toast.makeText(this@Signuppage, e.message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }
}
