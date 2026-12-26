package com.example.myapplication

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.tasks.await
import com.google.firebase.firestore.ListenerRegistration

class NotificationActivity : AppCompatActivity() {

    companion object{
        suspend fun loadNotifications(userId: String): Pair<List<NotificationEntity>, Int> {
            val notifications = FirebaseManager.notifications
                .whereEqualTo("userId", userId)
                .get()
                .await()
                .documents
                .mapNotNull { it.toObject(NotificationEntity::class.java)?.copy(id = it.id) }
                .sortedByDescending { it.createdAt }

            return Pair(notifications, notifications.count { !it.isRead })
        }

        fun filterNotifications(
            notifications: List<NotificationEntity>,
            showUnreadOnly: Boolean
        ): List<NotificationEntity> {

            return if (showUnreadOnly) {
                notifications.filter { !it.isRead }
            } else {
                notifications
            }
        }

        fun getEmptyMessage(showUnreadOnly: Boolean): String {
            return if (showUnreadOnly) {
                "You're all caught up!\nNo unread notifications."
            } else {
                "No notifications yet.\nWe'll keep you updated!"
            }
        }

        suspend fun markNotificationAsRead(notificationId: String) {
            FirebaseManager.notifications.document(notificationId)
                .update("isRead", true)
                .await()
        }

        suspend fun markAllNotificationsAsRead(userId: String) {
            val unread = FirebaseManager.notifications
                .whereEqualTo("userId", userId)
                .whereEqualTo("isRead", false)
                .get()
                .await()

            val batch = FirebaseManager.db.batch()
            unread.documents.forEach { batch.update(it.reference, "isRead", true) }
            batch.commit().await()
        }
    }

    private lateinit var adapter: NotificationAdapter
    private lateinit var recyclerView: RecyclerView
    private lateinit var emptyView: TextView
    private lateinit var unreadCount: TextView

    private lateinit var allButton: Button
    private lateinit var unreadButton: Button

    private var userId: String = ""
    private var userName: String = ""
    private var showUnreadOnly = false
    private var notificationsListener: ListenerRegistration? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Handle system bars and screen insets
        WindowCompat.setDecorFitsSystemWindows(window, true)
        // Status bar
        window.statusBarColor = Color.parseColor("#F5F7FB")
        // Navigation bar
        window.navigationBarColor = Color.parseColor("#303030")
        // Dark icons on the light status bar
        val windowController = WindowInsetsControllerCompat(window, window.decorView)
        windowController.isAppearanceLightStatusBars = true
        // White navigation icons on the dark navigation bar
        windowController.isAppearanceLightNavigationBars = false

        setContentView(R.layout.activity_notification)

        userId = intent.getStringExtra("userId")?: ""
        userName = intent.getStringExtra("userName") ?: ""

        val backButton = findViewById<ImageButton>(R.id.back_btn)

        recyclerView = findViewById(R.id.notificationsRecyclerView)
        emptyView = findViewById(R.id.emptyNotifications)
        unreadCount = findViewById(R.id.unreadCount)

        allButton = findViewById(R.id.allNotifications)
        unreadButton = findViewById(R.id.unreadNotifications)

        adapter = NotificationAdapter { notification ->

            lifecycleScope.launch {

                // Mark notification as read
                try {
                    markNotificationAsRead(notification.id)
                } catch (e: Exception) {
                    showError(e)
                }


                // Refresh unread count and list
                // loadNotifications()   // the listener refreshes automatically

                // Navigate to the appropriate screen
                when (notification.type) {

                    "CLAIM_REQUEST" -> {
                        val claimsIntent = Intent(
                            this@NotificationActivity,
                            ReceivedClaimsActivity::class.java
                        )
                        claimsIntent.putExtra("userId", userId)
                        startActivity(claimsIntent)
                    }

                    "ITEM_ADDED",
                    "CLAIM_SUBMITTED",
                    "CLAIM_ACCEPTED",
                    "CLAIM_REJECTED" -> {

                        val itemId = notification.itemId

                        if (itemId != null) {
                            val itemIntent = Intent(
                                this@NotificationActivity,
                                ItemActivity::class.java
                            )

                            itemIntent.putExtra("itemId", itemId)
                            itemIntent.putExtra("userId", userId)
                            itemIntent.putExtra("userName", userName)

                            startActivity(itemIntent)
                        }
                    }
                }
            }
        }

        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter

        backButton.setOnClickListener {
            finish()
        }

        allButton.setOnClickListener {
            showUnreadOnly = false
            updateFilterButtons()
            loadNotifications()
        }

        unreadButton.setOnClickListener {
            showUnreadOnly = true
            updateFilterButtons()
            loadNotifications()
        }

        findViewById<TextView>(R.id.markAllRead)
            .setOnClickListener {

                if (userId.isEmpty()) return@setOnClickListener
                lifecycleScope.launch {
                    try {
                        markAllNotificationsAsRead(userId)
                    } catch (e: Exception) {
                        showError(e)
                    }
                }
            }

        updateFilterButtons()
    }

    override fun onResume() {
        super.onResume()

        if (::adapter.isInitialized) {
            loadNotifications()
        }
    }

    override fun onPause() {
        super.onPause()
        notificationsListener?.remove()
    }

    private fun showError(e: Exception) {
        Toast.makeText(this, "Error: ${e.message}", Toast.LENGTH_LONG).show()
    }

    private fun loadNotifications() {

        if (userId.isEmpty()) {
            recyclerView.visibility = View.GONE
            emptyView.visibility = View.VISIBLE
            emptyView.text = "Unable to identify the current user."
            unreadCount.text = "0"
            return
        }

        notificationsListener?.remove()
        notificationsListener = FirebaseManager.notifications
            .whereEqualTo("userId", userId)
            .addSnapshotListener { snapshot, error ->

                if (error != null || snapshot == null) {
                    recyclerView.visibility = View.GONE
                    emptyView.visibility = View.VISIBLE
                    emptyView.text = "Error: ${error?.message}"
                    return@addSnapshotListener
                }

                try {
                    val allNotifications = snapshot.documents
                        .mapNotNull { it.toObject(NotificationEntity::class.java)?.copy(id = it.id) }
                        .sortedByDescending { it.createdAt }

                    unreadCount.text = allNotifications.count { !it.isRead }.toString()

                    val displayedNotifications = filterNotifications(
                        allNotifications,
                        showUnreadOnly
                    )

                    adapter.submitList(displayedNotifications)

                    val isEmpty = displayedNotifications.isEmpty()

                    emptyView.visibility =
                        if (isEmpty) View.VISIBLE else View.GONE

                    recyclerView.visibility =
                        if (isEmpty) View.GONE else View.VISIBLE

                    if (isEmpty) {
                        emptyView.text = getEmptyMessage(showUnreadOnly)
                    }
                } catch (e: Exception) {
                    recyclerView.visibility = View.GONE
                    emptyView.visibility = View.VISIBLE
                    emptyView.text = "Error: ${e.message}"
                }
            }
    }

    private fun updateFilterButtons() {

        val blue = Color.parseColor("#1A73E8")
        val white = Color.WHITE
        val dark = Color.parseColor("#172033")

        allButton.backgroundTintList =
            ColorStateList.valueOf(
                if (showUnreadOnly) white else blue
            )

        allButton.setTextColor(
            if (showUnreadOnly) dark else white
        )

        unreadButton.backgroundTintList =
            ColorStateList.valueOf(
                if (showUnreadOnly) blue else white
            )

        unreadButton.setTextColor(
            if (showUnreadOnly) white else dark
        )
    }
}