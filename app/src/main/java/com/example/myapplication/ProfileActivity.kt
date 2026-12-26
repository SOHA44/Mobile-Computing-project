package com.example.myapplication

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.ImageView
import android.widget.RelativeLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.w3c.dom.Text
import java.io.File

class ProfileActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_profile)

        // val db= AppDatabase.getInstance(this)
        val sharedPreferences = getSharedPreferences("shared_per", MODE_PRIVATE)
        val userId = sharedPreferences.getString("userId", "") ?: ""
        var name: String ="";
        var email: String ="";
        var phoneNumber: String = "";
        var faculty: String="";
        val itemBtn = findViewById<Button>(R.id.btn_view_all_items)
        val lostItemBtn = findViewById<Button>(R.id.btn_view_lost)
        val foundItemBtn = findViewById<Button>(R.id.btn_view_found)
        val addClaimBtn = findViewById<Button>(R.id.btnAddClaim)
        val recievedClaimsBtn = findViewById<Button>(R.id.btnRecievedClaims)
        val notificationsBtn = findViewById<RelativeLayout>(R.id.notificationsProfile)
        val updateProfileBtn = findViewById<RelativeLayout>(R.id.updateProfile)
        val signOutBtn = findViewById<RelativeLayout>(R.id.signOutProfile)
        val profImg = findViewById<ImageView>(R.id.UserImage)

        lifecycleScope.launch {
            try {
                val user = FirebaseManager.users.document(userId).get().await()
                    .toObject(User::class.java) ?: return@launch

                findViewById<TextView>(R.id.tvProfName).text = user.name
                findViewById<TextView>(R.id.tvProfEmail).text = user.email
                findViewById<TextView>(R.id.tvProfFaculty).text = user.faculty

                if (!user.image.isNullOrEmpty()) {
                    Glide.with(this@ProfileActivity).load(user.image).into(profImg)
                }
            } catch (e: Exception) {
                Toast.makeText(this@ProfileActivity, e.message, Toast.LENGTH_LONG).show()
            }
        }


        itemBtn.setOnClickListener {
            startActivity(Intent(this, HomeActivity::class.java))
        }

        lostItemBtn.setOnClickListener {
            val intent = Intent(this, HomeActivity::class.java)
            intent.putExtra("FILTER_TYPE", "MY_LOST")
            intent.putExtra("userId", userId)
            startActivity(intent)
        }

        foundItemBtn.setOnClickListener {
            val intent = Intent(this, HomeActivity::class.java)
            intent.putExtra("FILTER_TYPE", "MY_FOUND")
            intent.putExtra("userId", userId)
            startActivity(intent)
        }

        addClaimBtn.setOnClickListener {
            val intent = Intent(this, HomeActivity::class.java)
            intent.putExtra("FILTER_TYPE", "ALL_FOUND")
            intent.putExtra("userId", userId)
            startActivity(intent)
        }
        recievedClaimsBtn.setOnClickListener {
            val intent = Intent(this, ReceivedClaimsActivity::class.java)
            intent.putExtra("userId", userId)
            startActivity(intent)
        }
        notificationsBtn.setOnClickListener {
            val intent = Intent(this, NotificationActivity::class.java)
            intent.putExtra("userId", userId)
            startActivity(intent)
        }
        updateProfileBtn.setOnClickListener {
            val intent = Intent(this, UpdateProfileActivity::class.java)
            startActivity(intent)
            finish()
        }
        signOutBtn.setOnClickListener {
            FirebaseManager.auth.signOut()
            sharedPreferences.edit().clear().apply()

            val intent = Intent(this, SignActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
        }

    }
}

