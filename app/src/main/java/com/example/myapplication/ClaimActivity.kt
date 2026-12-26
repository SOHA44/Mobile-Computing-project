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
import kotlinx.coroutines.tasks.await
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
            userId: String,
            userName: String,
            message: String,
            claimType: String = "OWNERSHIP_CLAIM"
        ) {
            val isFoundReport = claimType == "FOUND_REPORT"
            val batch = FirebaseManager.db.batch()

            val claimDoc = FirebaseManager.claims.document()
            batch.set(
                claimDoc,
                Claim(
                    id = claimDoc.id,
                    itemId = item.id,
                    ownerUserId = item.ownerUserId,
                    claimantUserId = userId,
                    claimantName = userName,
                    message = message,
                    claimType = claimType
                )
            )

            fun notify(toUserId: String, title: String, text: String, type: String) {
                batch.set(
                    FirebaseManager.notifications.document(),
                    hashMapOf(
                        "userId" to toUserId,
                        "senderId" to userId,
                        "title" to title,
                        "message" to text,
                        "type" to type,
                        "itemId" to item.id,
                        "isRead" to false,
                        "createdAt" to System.currentTimeMillis()
                    )
                )
            }

            notify(
                userId,
                if (isFoundReport) "Found Report Submitted" else "Claim Submitted Successfully",
                "Your request for '${item.name}' has been submitted. Please wait for the owner's response.",
                if (isFoundReport) "FOUND_REPORT_SUBMITTED" else "CLAIM_SUBMITTED"
            )
            notify(
                item.ownerUserId,
                if (isFoundReport) "Someone Found Your Item" else "New Ownership Claim",
                if (isFoundReport) "$userName reported finding your item: ${item.name}."
                else "$userName submitted an ownership claim for your item: ${item.name}.",
                if (isFoundReport) "FOUND_REPORT_REQUEST" else "CLAIM_REQUEST"
            )

            batch.commit().await()
        }

    }


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_claim)

        val tvClaimItem = findViewById<TextView>(R.id.tvClaimItem)
        val tvClaimantName = findViewById<TextView>(R.id.tvClaimantName)
        val messageInput = findViewById<EditText>(R.id.etClaimMessage)
        val submitButton = findViewById<Button>(R.id.btnSubmitClaim)

        val itemId = intent.getStringExtra("ITEM_ID")
        val userId = intent.getStringExtra("USER_ID")
        val userName = intent.getStringExtra("USER_NAME")
        if (itemId.isNullOrEmpty() || userId == null || userName.isNullOrEmpty()) {
            Toast.makeText(this, "Missing information", Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        tvClaimantName.text = userName

        lifecycleScope.launch {
            val item = try {
                ItemActivity.loadItem(itemId)
            } catch (e: Exception) {
                null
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
                        // val db = AppDatabase.getInstance(this@ClaimActivity)

                        submitClaim(item, userId, userName, message.trim())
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
