package com.example.myapplication

import com.google.firebase.firestore.PropertyName

data class NotificationEntity(
    val id: String = "",
    val userId: String = "",
    val title: String = "",
    val message: String = "",
    val type: String = "",
    val itemId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    @get:PropertyName("isRead") @set:PropertyName("isRead")
    var isRead: Boolean = false
)