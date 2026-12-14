package com.example.myapplication

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ClaimActivity : AppCompatActivity() {

    companion object{
        fun validateMessage(message: String): String? {
            if (message.isEmpty()) {
                return "Enter your message"
            }
            return null
        }

        suspend fun submitClaim(
            item: Items,
            userId: Int,
            userName: String,
            message: String,
            claimDao: claim_dao,
            notificationDao: NotificationDao
        ) {
            val claim = Claim(
                itemId = item.id,
                claimantUserId = userId,
                claimantName = userName,
                message = message
            )

            claimDao.insertClaim(claim)

            val claimantNotification = NotificationEntity(
                userId = userId,
                title = "Claim Submitted Successfully",
                message = "Your claim for '${item.name}' has been submitted. Please wait for the owner's response.",
                type = "CLAIM_SUBMITTED",
                itemId = item.id
            )

            notificationDao.insertNotification(claimantNotification)

            val ownerNotification = NotificationEntity(
                userId = item.ownerUserId,
                title = "New Claim Request",
                message = "$userName has requested your item: ${item.name}. Please review the request.",
                type = "CLAIM_REQUEST",
                itemId = item.id
            )
            notificationDao.insertNotification(ownerNotification)
        }

    }


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_claim)

        val tvClaimItem = findViewById<TextView>(R.id.tvClaimItem)
        val tvClaimantName = findViewById<TextView>(R.id.tvClaimantName)
        val messageInput = findViewById<EditText>(R.id.etClaimMessage)
        val submitButton = findViewById<Button>(R.id.btnSubmitClaim)

        val itemId = intent.getIntExtra("ITEM_ID", -1)
        val userId = intent.getIntExtra("USER_ID", -1)
        val userName = intent.getStringExtra("USER_NAME")
        if (itemId == -1 || userId == -1 || userName.isNullOrEmpty()) {
            Toast.makeText(this, "Missing information", Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        tvClaimantName.text = userName

        lifecycleScope.launch {
            val item = withContext(Dispatchers.IO) {
                AppDatabase.getInstance(this@ClaimActivity).itemDao().getItemById(itemId)
            }
            if (item == null) {
                Toast.makeText(this@ClaimActivity, "Item not found", Toast.LENGTH_SHORT).show()
                finish()
                return@launch
            }
            tvClaimItem.text = "${item.name} (ID: ${item.id})"

            submitButton.setOnClickListener {
                val message = messageInput.text.toString()
                val validationError = validateMessage(message)
                if (message.isEmpty()) {
                    messageInput.error = validationError
                    return@setOnClickListener
                }
                if (item.ownerUserId == userId) {
                    Toast.makeText(this@ClaimActivity, "You cannot claim your own item", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                // Prevent multiple submissions while saving
                submitButton.isEnabled = false
                lifecycleScope.launch {
                    try {
                        val db = AppDatabase.getInstance(this@ClaimActivity)

                        withContext(Dispatchers.IO) {
                            submitClaim(
                                item,
                                userId,
                                userName,
                                message.trim(),
                                db.claimDao(),
                                db.notificationDao()
                            )
                        }
                        Toast.makeText(
                            this@ClaimActivity, "Claim submitted successfully", Toast.LENGTH_SHORT).show()
                        finish()
                    } catch (e: Exception) {

                        submitButton.isEnabled = true

                        Toast.makeText(this@ClaimActivity, "Something went wrong: ${e.message}", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }
}
