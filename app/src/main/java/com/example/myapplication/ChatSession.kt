package com.example.myapplication


import org.json.JSONArray

object ChatSession {

    // var currentUserId: Int = -1
    var currentUserId: String = ""

    val messages = mutableListOf<ChatMessage>()

    var chatHistory = JSONArray()

    // fun initialize(userId: Int) {
    fun initialize(userId: String) {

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