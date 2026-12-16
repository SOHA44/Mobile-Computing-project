package com.example.myapplication


import org.json.JSONArray

object ChatSession {

    var currentUserId: Int = -1

    val messages = mutableListOf<ChatMessage>()

    var chatHistory = JSONArray()

    fun initialize(userId: Int) {

        // If another user logs in, start a new conversation.
        if (currentUserId != userId) {

            clear()

            currentUserId = userId
        }
    }

    fun clear() {

        messages.clear()

        chatHistory = JSONArray()
    }
}
