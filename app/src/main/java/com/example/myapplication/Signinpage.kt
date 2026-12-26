package com.example.myapplication

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import androidx.core.content.edit

class Signinpage : AppCompatActivity() {

    companion object {
        fun validateInputs(email: String, password: String): String? {
            if (email.isEmpty() || password.isEmpty()) {
                return "Please fill all the fields"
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

            lifecycleScope.launch {
                try {
                    val result = FirebaseManager.auth
                        .signInWithEmailAndPassword(userEmail, userPassword)
                        .await()

                    val uid = result.user!!.uid
                    val doc = FirebaseManager.users.document(uid).get().await()
                    val user = doc.toObject(User::class.java)
                    val userName = user?.name ?: ""
                    val sharedPreference =getSharedPreferences("shared_per", MODE_PRIVATE)
                    val editor =sharedPreference.edit()
                    editor.putBoolean("isloggedin", true)

                    editor.putString("userId", uid)
                    editor.putString("userName", userName)
                    editor.apply()

                    Toast.makeText(this@Signinpage, "Sign in successful", Toast.LENGTH_SHORT).show()

                    val homeIntent = Intent(this@Signinpage, HomeActivity::class.java)
                    homeIntent.putExtra("uid", uid)
                    homeIntent.putExtra("userName", userName)
                    startActivity(homeIntent)
                    finish()

                } catch (e: Exception) {
                    Toast.makeText(this@Signinpage, "Invalid email or password", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}
