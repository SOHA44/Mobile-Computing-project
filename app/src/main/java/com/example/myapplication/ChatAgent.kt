
package com.example.myapplication

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import org.json.JSONObject

class ChatAgent : AppCompatActivity() {

    // --------------------------------------------------
    // DATABASE AND UI
    // --------------------------------------------------

    private lateinit var db: AppDatabase

    private lateinit var messageInput: EditText
    private lateinit var sendButton: Button
    private lateinit var chatRecyclerView: RecyclerView
    private lateinit var adapter: ChatAdapter

    private val messages = ChatSession.messages

    private var currentUserId = -1
    private var originalSendButtonText = "Send"
    private var requestInProgress = false

    // --------------------------------------------------
    // CONVERSATION LANGUAGE
    // --------------------------------------------------

    private var lastUserMessage = ""
    private var lastUserLanguage = "English"

    // --------------------------------------------------
    // ON CREATE
    // --------------------------------------------------

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_chat_agent)

        currentUserId = intent.getIntExtra("userId", -1)

        if (currentUserId == -1) {
            Toast.makeText(
                this,
                "Please login first",
                Toast.LENGTH_SHORT
            ).show()

            finish()
            return
        }

        ChatSession.initialize(currentUserId)

        db = AppDatabase.getInstance(this)

        messageInput = findViewById(R.id.messageInput)
        sendButton = findViewById(R.id.sendButton)
        chatRecyclerView = findViewById(R.id.chatRecyclerView)

        originalSendButtonText = sendButton.text.toString()

        adapter = ChatAdapter(messages)

        chatRecyclerView.layoutManager =
            LinearLayoutManager(this)

        chatRecyclerView.adapter = adapter

        setupListeners()

        scrollToLastMessage()
    }

    // --------------------------------------------------
    // MESSAGE LISTENERS
    // --------------------------------------------------

    private fun setupListeners() {

        sendButton.setOnClickListener {

            val message = messageInput.text
                .toString()
                .trim()

            if (message.isEmpty()) return@setOnClickListener

            if (requestInProgress) return@setOnClickListener

            messageInput.text.clear()

            lastUserMessage = message
            lastUserLanguage = detectLanguage(message)

            displayMessage(message, true)

            requestInProgress = true
            setLoadingState(true)

            getResponse(message) { result ->

                if (isFinishing || isDestroyed) {
                    return@getResponse
                }

                requestInProgress = false
                setLoadingState(false)

                processGeminiResponse(result)
            }
        }

        findViewById<Button>(R.id.searchItemsButton)
            .setOnClickListener {
                sendSuggestedMessage(
                    "I want to search for an item in the database."
                )
            }

        findViewById<Button>(R.id.claimHelpButton)
            .setOnClickListener {
                sendSuggestedMessage(
                    "I want help finding an item."
                )
            }

        findViewById<Button>(R.id.profileButton)
            .setOnClickListener {
                sendSuggestedMessage(
                    "I want to update my profile."
                )
            }
    }

    private fun sendSuggestedMessage(message: String) {

        if (requestInProgress) return

        messageInput.setText(message)
        sendButton.performClick()
    }

    private fun setLoadingState(loading: Boolean) {

        sendButton.isEnabled = !loading

        sendButton.text = if (loading) {
            "..."
        } else {
            originalSendButtonText
        }
    }

    // --------------------------------------------------
    // LANGUAGE DETECTION
    // --------------------------------------------------

    private fun detectLanguage(message: String): String {

        val arabicCount = message.count {
            it in '\u0600'..'\u06FF'
        }

        val englishCount = message.count {
            it in 'A'..'Z' || it in 'a'..'z'
        }

        return if (arabicCount > englishCount) {
            "Arabic"
        } else {
            "English"
        }
    }

    private fun languageErrorMessage(): String {

        return if (lastUserLanguage == "Arabic") {
            "عذرًا، حدثت مشكلة أثناء الاتصال بالمساعد. يرجى المحاولة مرة أخرى."
        } else {
            "Sorry, I couldn't connect to the assistant. Please try again."
        }
    }

    // --------------------------------------------------
    // MESSAGE DISPLAY
    // --------------------------------------------------

    private fun displayMessage(
        message: String,
        isUser: Boolean
    ) {

        if (message.isBlank()) return

        adapter.addMessage(
            ChatMessage(
                message,
                isUser
            )
        )

        scrollToLastMessage()
    }

    private fun scrollToLastMessage() {

        if (adapter.itemCount > 0) {
            chatRecyclerView.scrollToPosition(
                adapter.itemCount - 1
            )
        }
    }

    private fun addMessage(message: String) {
        displayMessage(message, false)
    }

    // --------------------------------------------------
    // TEMPORARY RESPONSE HANDLING
    // --------------------------------------------------

    private fun getResponse(
        prompt: String,
        callback: (String) -> Unit
    ) {

        callback(
            JSONObject().apply {
                put("action", "CHAT")
                put(
                    "reply",
                    if (lastUserLanguage == "Arabic") {
                        "تم استلام رسالتك. سيتم تفعيل المساعد الذكي في مرحلة لاحقة."
                    } else {
                        "Your message was received. The AI assistant will be added in a later step."
                    }
                )
            }.toString()
        )
    }

    private fun processGeminiResponse(result: String) {

        try {

            val json = JSONObject(result)

            val reply = json.optString("reply", "")

            displayMessage(
                reply.ifBlank {
                    languageErrorMessage()
                },
                false
            )

        } catch (_: Exception) {

            displayMessage(
                languageErrorMessage(),
                false
            )
        }
    }
}
