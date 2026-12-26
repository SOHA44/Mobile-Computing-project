package com.example.myapplication

import android.content.Intent
// import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import android.graphics.Bitmap
import android.util.Base64
import com.bumptech.glide.Glide
import com.google.firebase.auth.EmailAuthProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

class UpdateProfileActivity : AppCompatActivity() {

    // private lateinit var db: AppDatabase
    // private var userId = -1
    private var userId = ""

    private lateinit var profileImage: ImageView

    private val imageSetter = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->

        if (uri != null) {

            contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )

            lifecycleScope.launch {

                // db.userDao().updateImage(userId,uri.toString())
                // profileImage.setImageURI(uri)
                try {
                    // Storage is not available, so save a small Base64 image
                    val image = withContext(Dispatchers.IO) {
                        val bitmap = Glide.with(applicationContext)
                            .asBitmap()
                            .load(uri)
                            .centerInside()
                            .submit(500, 500)
                            .get()

                        val output = ByteArrayOutputStream()
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 60, output)

                        "data:image/jpeg;base64," +
                                Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
                    }

                    FirebaseManager.users.document(userId).update("image", image).await()
                    profileImage.setImageURI(uri)
                } catch (e: Exception) {
                    Toast.makeText(
                        this@UpdateProfileActivity, "Error: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }

        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_update_profile)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        val backBtn = findViewById<ImageButton>(R.id.btnBackProfile)
        val submitButton = findViewById<Button>(R.id.btnSubmit)
        val profileBtn = findViewById<ImageButton>(R.id.btnProfileImg)

        // db = AppDatabase.getInstance(this)

        // val sharedPreferences =
        //     getSharedPreferences("shared_per", MODE_PRIVATE)

        // userId = sharedPreferences.getInt("userId", -1)
        userId = FirebaseManager.auth.currentUser?.uid ?: ""

        if (userId.isEmpty()) {
            finish()
            return
        }

        profileImage = findViewById(R.id.profileImage)

        profileBtn.setOnClickListener {
            imageSetter.launch(arrayOf("image/*"))
        }

        lifecycleScope.launch {

            // val user = db.userDao().getUser(userId)
            try {
                val user = FirebaseManager.users.document(userId).get().await()
                    .toObject(User::class.java)

                if (!user?.image.isNullOrEmpty()) {

                    // val uri = Uri.parse(user!!.image)

                    //     profileImage.setImageURI(uri)
                    Glide.with(this@UpdateProfileActivity).load(user!!.image).into(profileImage)
                }
            } catch (e: Exception) {
                Toast.makeText(
                    this@UpdateProfileActivity, "Error: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }

        backBtn.setOnClickListener {
            val intent = Intent(this, ProfileActivity::class.java)
            startActivity(intent)
            finish()
        }

        submitButton.setOnClickListener {

            lifecycleScope.launch {

                // val user = db.userDao().getUser(userId)
                // val password = user?.password
                val authUser = FirebaseManager.auth.currentUser ?: return@launch

                val newName = findViewById<EditText>(R.id.etUpdateName).text.toString().trim()
                val oldPassword = findViewById<EditText>(R.id.etCurrentPassword).text.toString().trim()
                val newPhoneNumber = findViewById<EditText>(R.id.editTextPhone).text.toString().trim()
                val newPassword = findViewById<EditText>(R.id.etNewPassword).text.toString().trim()
                val confirmPassword = findViewById<EditText>(R.id.etConfirmPassword).text.toString().trim()

                // if (oldPassword.isNotEmpty() && oldPassword != password) {
                if (oldPassword.isNotEmpty() && !isPasswordCorrect(oldPassword)) {

                    Toast.makeText(
                        this@UpdateProfileActivity,
                        "CURRENT PASSWORD INCORRECT",
                        Toast.LENGTH_SHORT
                    ).show()
                    return@launch
                }

                else if (oldPassword.isNotEmpty()) {

                    if (newPassword.isEmpty()) {

                        Toast.makeText(
                            this@UpdateProfileActivity,
                            "Please, write new password",
                            Toast.LENGTH_SHORT
                        ).show()

                        return@launch
                    }

                    else {

                        if (newPassword == confirmPassword) {
                            // db.userDao().updatePassword(userId, newPassword)
                            try {
                                authUser.updatePassword(newPassword).await()
                            } catch (e: Exception) {
                                Toast.makeText(
                                    this@UpdateProfileActivity, "Error: ${e.message}", Toast.LENGTH_LONG).show()
                                return@launch
                            }
                        }

                        else {

                            Toast.makeText(
                                this@UpdateProfileActivity,
                                "CONFIRM PASSWORD NOT MATCH",
                                Toast.LENGTH_LONG
                            ).show()

                            return@launch
                        }
                    }
                }

                try {
                    if (newName.isNotEmpty()) {
                        // db.userDao().updateName(userId, newName)
                        FirebaseManager.users.document(userId).update("name", newName).await()
                    }

                    if (newPhoneNumber.isNotEmpty()) {
                        // db.userDao().updatePhoneNumber(userId, newPhoneNumber)
                        FirebaseManager.users.document(userId).update("phoneNumber", newPhoneNumber).await()
                    }
                } catch (e: Exception) {
                    Toast.makeText(
                        this@UpdateProfileActivity, "Error: ${e.message}", Toast.LENGTH_LONG).show()
                    return@launch
                }

                Toast.makeText(
                    this@UpdateProfileActivity,
                    "Profile updated successfully",
                    Toast.LENGTH_SHORT
                ).show()

                val intent = Intent(this@UpdateProfileActivity,ProfileActivity::class.java)

                startActivity(intent)
                finish()
            }
        }
    }

    // Firebase checks the current password by re-authenticating
    private suspend fun isPasswordCorrect(password: String): Boolean {
        val user = FirebaseManager.auth.currentUser ?: return false
        val email = user.email ?: return false

        return try {
            user.reauthenticate(EmailAuthProvider.getCredential(email, password)).await()
            true
        } catch (e: Exception) {
            false
        }
    }
}