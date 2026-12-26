package com.example.myapplication

import android.graphics.BitmapFactory
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.GridView
import android.widget.ImageView
import android.widget.SimpleAdapter
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.graphics.toColorInt
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.widget.Toast
import com.bumptech.glide.Glide
import com.google.firebase.firestore.WriteBatch
import kotlinx.coroutines.tasks.await

class ReceivedClaimsActivity : AppCompatActivity() {

    companion object {
        suspend fun loadReceivedClaims(userId: String): List<Map<String, Any>> {
            val claims = FirebaseManager.claims
                .whereEqualTo("ownerUserId", userId)
                .get().await()
                .documents
                .mapNotNull { it.toObject(Claim::class.java)?.copy(id = it.id) }

            return claims.mapNotNull { claim ->
                val item = ItemActivity.loadItem(claim.itemId) ?: return@mapNotNull null
                mapOf(
                    "photo" to item.photo,
                    "itemName" to item.name,
                    "claimantName" to claim.claimantName,
                    "message" to claim.message,
                    "status" to claim.status,
                    "claimType" to claim.claimType,
                    "acceptData" to claim,
                    "rejectData" to claim
                )
            }
        }

        private fun WriteBatch.notify(claim: Claim, title: String, message: String, type: String) {
            set(
                FirebaseManager.notifications.document(),
                hashMapOf(
                    "userId" to claim.claimantUserId,
                    "senderId" to claim.ownerUserId,
                    "title" to title,
                    "message" to message,
                    "type" to type,
                    "itemId" to claim.itemId,
                    "isRead" to false,
                    "createdAt" to System.currentTimeMillis()
                )
            )
        }

        suspend fun acceptClaim(claim: Claim) {
            val batch = FirebaseManager.db.batch()
            batch.update(FirebaseManager.claims.document(claim.id), "status", "ACCEPTED")
            batch.update(FirebaseManager.items.document(claim.itemId), "resolved", true)

            if (claim.claimType == "OWNERSHIP_CLAIM") {
                val others = FirebaseManager.claims
                    .whereEqualTo("ownerUserId", claim.ownerUserId)
                    .whereEqualTo("itemId", claim.itemId)
                    .get().await()

                for (doc in others.documents) {
                    val other = doc.toObject(Claim::class.java) ?: continue
                    if (doc.id == claim.id || other.status != "PENDING" ||
                        other.claimType != claim.claimType) continue

                    batch.update(doc.reference, "status", "REJECTED")
                    batch.notify(other, "Claim Rejected",
                        "Another ownership claim for this item was accepted.", "CLAIM_REJECTED")
                }
            }

            val found = claim.claimType == "FOUND_REPORT"
            batch.notify(claim,
                if (found) "Found Report Accepted" else "Claim Accepted",
                "Good news! The owner accepted your request.",
                if (found) "FOUND_REPORT_ACCEPTED" else "CLAIM_ACCEPTED")

            batch.commit().await()
        }

        suspend fun rejectClaim(claim: Claim) {
            val batch = FirebaseManager.db.batch()
            batch.update(FirebaseManager.claims.document(claim.id), "status", "REJECTED")

            val found = claim.claimType == "FOUND_REPORT"
            batch.notify(claim,
                if (found) "Found Report Rejected" else "Claim Rejected",
                "Unfortunately, your request was rejected.",
                if (found) "FOUND_REPORT_REJECTED" else "CLAIM_REJECTED")

            batch.commit().await()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_received_claims)

        val grid = findViewById<GridView>(R.id.gridReceivedClaims)
        val emptyMessage = findViewById<TextView>(R.id.tvEmptyClaims)

        val sharedPreferences = getSharedPreferences("shared_per", MODE_PRIVATE)
        val userId = sharedPreferences.getString("userId", "") ?: ""


        if (userId.isEmpty()) {
            finish()
            return
        }

        lifecycleScope.launch {
            val list = try {
                loadReceivedClaims(userId)
            } catch (e: Exception) {
                Toast.makeText(this@ReceivedClaimsActivity, "Error: ${e.message}", Toast.LENGTH_LONG).show()
                emptyList()
            }

            if (list.isEmpty()) {
                emptyMessage.visibility = View.VISIBLE
                grid.visibility = View.GONE
            } else {
                emptyMessage.visibility = View.GONE
                grid.visibility = View.VISIBLE
            }
            val adapter = SimpleAdapter(
                this@ReceivedClaimsActivity,
                list,
                R.layout.item_claim,
                arrayOf("photo", "itemName", "claimType", "claimantName", "message", "status", "acceptData", "rejectData"),
                intArrayOf(R.id.claimItemImage, R.id.claimItemName, R.id.claimType, R.id.claimantName, R.id.claimMessage, R.id.claimStatus, R.id.btnAccept, R.id.btnReject)
            )

            adapter.viewBinder = SimpleAdapter.ViewBinder{ view, value, _ ->
                when {
                    view is ImageView -> {
                        Glide.with(this@ReceivedClaimsActivity)
                            .load((value as String).ifBlank { null })
                            .placeholder(R.drawable.ic_item_placeholder)
                            .fallback(R.drawable.ic_item_placeholder)
                            .into(view)
                        true
                    }
                    view.id == R.id.claimStatus -> {
                        val statusView = view as TextView
                        val status = value as String
                        statusView.text = status

                        when (status) {
                            "PENDING" -> {
                                statusView.setTextColor("#8A3B12".toColorInt())
                                statusView.backgroundTintList = android.content.res.ColorStateList.valueOf("#FDE6D3".toColorInt())
                            }

                            "ACCEPTED" -> {
                                statusView.setTextColor("#1E5A3C".toColorInt())
                                statusView.backgroundTintList = android.content.res.ColorStateList.valueOf("#D8EFE3".toColorInt())
                            }

                            "REJECTED" -> {
                                statusView.setTextColor("#991B1B".toColorInt())
                                statusView.backgroundTintList = android.content.res.ColorStateList.valueOf("#FEE2E2".toColorInt())
                            }
                        }
                        true
                    }
                    view.id == R.id.claimantName -> {
                        (view as TextView).text = "Submitted by: $value"
                        true
                    }

                    view.id == R.id.btnAccept -> {
                        val claim = value as Claim
                        val actions = view.parent as View

                        if(claim.status == "PENDING"){
                            actions.visibility = View.VISIBLE
                        }else{
                            actions.visibility = View.GONE
                        }

                        (view as Button).setOnClickListener {
                            lifecycleScope.launch {
                                try {
                                    acceptClaim(
                                        claim
                                    )
                                    Toast.makeText(this@ReceivedClaimsActivity, "Claim accepted successfully", Toast.LENGTH_SHORT).show()
                                    recreate()
                                } catch (e: Exception) {
                                    Toast.makeText(
                                        this@ReceivedClaimsActivity, "Error: ${e.message}", Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                        true
                    }

                    view.id == R.id.btnReject -> {
                        val claim = value as Claim

                        (view as Button).setOnClickListener {
                            lifecycleScope.launch {
                                try {
                                    rejectClaim(claim)

                                    Toast.makeText(
                                        this@ReceivedClaimsActivity, "Claim rejected", Toast.LENGTH_SHORT).show()

                                    recreate()
                                } catch (e: Exception) {
                                    Toast.makeText(this@ReceivedClaimsActivity, "Error: ${e.message}", Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                        true
                    }
                    view.id == R.id.claimType -> {
                        val typeView = view as TextView
                        val type = value as String

                        typeView.text = when (type) {
                            "OWNERSHIP_CLAIM" -> "Ownership Claim"
                            "FOUND_REPORT" -> "Found Item Report"
                            else -> "Unknown Request"
                        }

                        true
                    }

                    else -> false
                }
            }

            grid.adapter = adapter
        }
    }
}