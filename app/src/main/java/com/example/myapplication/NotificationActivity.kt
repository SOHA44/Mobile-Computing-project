package com.example.myapplication

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ImageButton
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat

class NotificationActivity : AppCompatActivity() {

    companion object{
        suspend fun loadNotifications(
            userId: Int,
            notificationDao: NotificationDao
        ): Pair<List<NotificationEntity>, Int> {

            val notifications = notificationDao.getNotificationsForUser(userId)

            val unread = notificationDao.getUnreadCount(userId)

            return Pair(notifications, unread)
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

        suspend fun markNotificationAsRead(
            notificationId: Int,
            userId: Int,
            notificationDao: NotificationDao
        ) {
            notificationDao.markAsRead(notificationId, userId)
        }

        suspend fun markAllNotificationsAsRead(
            userId: Int,
            notificationDao: NotificationDao
        ) {
            notificationDao.markAllAsRead(userId)
        }
    }

    private lateinit var adapter: NotificationAdapter
    private lateinit var recyclerView: RecyclerView
    private lateinit var emptyView: TextView
    private lateinit var unreadCount: TextView

    private lateinit var allButton: Button
    private lateinit var unreadButton: Button

    private var userId: Int = -1
    private var userName: String = ""
    private var showUnreadOnly = false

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

        userId = intent.getIntExtra("userId", -1)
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
                withContext(Dispatchers.IO) {
                    val dao = AppDatabase.getInstance(applicationContext).notificationDao()

                    markNotificationAsRead(
                        notification.id,
                        userId,
                        dao
                    )
                }

                // Refresh unread count and list
                loadNotifications()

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

                if (userId == -1) return@setOnClickListener

                lifecycleScope.launch {
                    withContext(Dispatchers.IO) {
                        val dao = AppDatabase.getInstance(applicationContext).notificationDao()
                        markAllNotificationsAsRead(userId, dao)
                    }

                    loadNotifications()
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

    private fun loadNotifications() {

        if (userId == -1) {
            recyclerView.visibility = View.GONE
            emptyView.visibility = View.VISIBLE
            emptyView.text = "Unable to identify the current user."
            unreadCount.text = "0"
            return
        }

        lifecycleScope.launch {

            val result = withContext(Dispatchers.IO) {
                val dao = AppDatabase.getInstance(applicationContext)
                    .notificationDao()

                loadNotifications(userId, dao)
            }

            val allNotifications = result.first
            val unread = result.second

            unreadCount.text = unread.toString()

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