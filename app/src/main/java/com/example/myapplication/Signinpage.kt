package com.example.myapplication

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class Signinpage : AppCompatActivity() {

    companion object {
        fun validateInputs(email: String, password: String): String? {
            if (email.isEmpty() || password.isEmpty()) {
                return "Please fill all the fields"
            }
            return null
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_signinpage)

        val signinbtn = findViewById<Button>(R.id.btnSignIn)
        val email = findViewById<EditText>(R.id.email)
        val password = findViewById<EditText>(R.id.password)

        signinbtn.setOnClickListener {
            val userEmail = email.text.toString().trim()
            val userPassword = password.text.toString()

            val validationError = validateInputs(userEmail, userPassword)
            if (validationError != null) {
                Toast.makeText(this, validationError, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            lifecycleScope.launch(Dispatchers.IO) {
                val user = AppDatabase.getInstance(this@Signinpage)
                    .userDao()
                    .signIn(userEmail, userPassword)

                withContext(Dispatchers.Main) {
                    if (user != null) {
                        Toast.makeText(
                            this@Signinpage,
                            "Sign in successful",
                            Toast.LENGTH_SHORT
                        ).show()
                        val homeIntent = Intent(
                            this@Signinpage,
                            HomeActivity::class.java
                        )
                        homeIntent.putExtra("userId", user.id)
                        homeIntent.putExtra("userName", user.name)
                        val sharedPreferences =
                            getSharedPreferences("shared_per", MODE_PRIVATE)
                        val editor = sharedPreferences.edit()
                        editor.putBoolean("isloggedin", true)
                        editor.putInt("userId", user.id)
                        editor.putString("userName", user.name)
                        editor.apply()

                        startActivity(homeIntent)
                        finish()
                    } else {
                        Toast.makeText(
                            this@Signinpage,
                            "Invalid email or password",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        }
    }
}
