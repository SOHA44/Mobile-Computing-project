package com.example.myapplication

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.BitmapFactory
import android.os.Bundle
import android.widget.Button
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.SimpleAdapter
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.graphics.toColorInt
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.widget.Toast
import com.bumptech.glide.Glide
import kotlinx.coroutines.tasks.await


class ItemActivity : AppCompatActivity() {

    companion object{

        suspend fun loadItem(itemId: String): Items? {
            val doc = FirebaseManager.items.document(itemId).get().await()
            return doc.toObject(Items::class.java)?.copy(id = doc.id)
        }

        fun getItemTypeLabel(type: String): String {
            return if (type == "lost") {
                "Lost Item"
            } else {
                "Found Item"
            }
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_item)
        // val db= AppDatabase.getInstance(this)
        val item_name = findViewById<TextView>(R.id.tv_itemname)
        val item_description = findViewById<TextView>(R.id.tv_description)
        val item_location = findViewById<TextView>(R.id.tv_location)
        val item_date = findViewById<TextView>(R.id.tv_date)
        val item_contact = findViewById<TextView>(R.id.tv_contact)
        val item_type = findViewById<TextView>(R.id.tv_itemtype)
        val item_image = findViewById<ImageView>(R.id.iv_itemimage)
        item_image.setImageResource(R.drawable.ic_item_placeholder)
        val back=findViewById<ImageButton>(R.id.back_btn)

        val claimButton = findViewById<Button>(R.id.btnClaim)


        back.setOnClickListener { finish() }

        val itemId = intent.getStringExtra("itemId")
        if (itemId.isNullOrEmpty()) {
            Toast.makeText(this, "Invalid item ID", Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        val userId = FirebaseManager.auth.currentUser?.uid ?: ""
        val userName = intent.getStringExtra("userName") ?: ""

        lifecycleScope.launch {
            try {
                val itemData = loadItem(itemId)
                if (itemData == null) {
                    Toast.makeText(this@ItemActivity, "Item not found", Toast.LENGTH_SHORT).show()
                    finish()
                    return@launch
                }

                item_name.text = itemData.name
                item_description.text = itemData.description
                item_location.text = "Location: ${itemData.location}"
                item_date.text = "Date: ${itemData.date}"
                item_contact.text = "Contact: ${itemData.contactInfo}"
                item_type.text = getItemTypeLabel(itemData.type)

                Glide.with(this@ItemActivity)
                    .load(itemData.photo.ifBlank { null })
                    .placeholder(R.drawable.ic_item_placeholder)
                    .fallback(R.drawable.ic_item_placeholder)
                    .error(R.drawable.ic_item_placeholder)
                    .into(item_image)

                claimButton.setOnClickListener {
                    val claimIntent = Intent(this@ItemActivity, ClaimActivity::class.java)
                    claimIntent.putExtra("ITEM_ID", itemId)
                    claimIntent.putExtra("USER_ID", userId)
                    claimIntent.putExtra("USER_NAME", userName)
                    startActivity(claimIntent)
                }
            } catch (e: Exception) {
                Toast.makeText(this@ItemActivity, "Error: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }


    }
}
