
package com.example.myapplication

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class ChatAgent : AppCompatActivity() {

    // GEMINI CONFIGURATION

    private val API_KEY = ""
    private val MODEL = "gemini-3.5-flash-lite"

    private val GEMINI_URL =
        "https://generativelanguage.googleapis.com/v1beta/models/$MODEL:generateContent"

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .callTimeout(90, TimeUnit.SECONDS)
        .build()

    private val mainHandler = Handler(Looper.getMainLooper())
    private val maxRetries = 2

    // DATABASE AND UI

    private lateinit var db: AppDatabase
    private lateinit var messageInput: EditText
    private lateinit var sendButton: Button
    private lateinit var chatRecyclerView: RecyclerView
    private lateinit var adapter: ChatAdapter

    private val messages = ChatSession.messages

    private var chatHistory: JSONArray
        get() = ChatSession.chatHistory
        set(value) {
            ChatSession.chatHistory = value
        }

    private var currentUserId = -1
    private var originalSendButtonText = "Send"
    private var requestInProgress = false

    // CONVERSATION LANGUAGE

    private var lastUserMessage = ""
    private var lastUserLanguage = "English"

    // SYSTEM PROMPT

    private val SYSTEM_PROMPT = """
        You are FindBack, a friendly AI assistant inside
        a university Lost and Found application.

        Always reply in the same language as the latest
        user message. Arabic input means Arabic output.
        English input means English output.
        Preserve Arabic item names exactly.

        Be friendly, natural and conversational.
        Ask one question at a time.
        Never invent database records.
        Never claim success before the application
        confirms the operation.
        Never ask for passwords.
        Return only valid JSON without Markdown.

        Available actions:
        CHAT
        SEARCH_ITEMS
        UPDATE_PROFILE
        CONFIRM_PROFILE
        CANCEL_PROFILE
        ADD_ITEM
        ADD_ITEM_READY
        CONFIRM_ADD_ITEM
        CANCEL_ADD_ITEM

        Required JSON format:
        {
          "action": "CHAT",
          "reply": "",
          "keyword": "",
          "field": "",
          "value": "",
          "name": "",
          "type": "",
          "description": "",
          "location": "",
          "date": "",
          "contactInfo": ""
        }
    """.trimIndent()

    // ON CREATE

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

    // MESSAGE LISTENERS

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
        sendButton.text = if (loading) "..." else originalSendButtonText
    }

    // LANGUAGE DETECTION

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

    // MESSAGE DISPLAY

    private fun displayMessage(message: String, isUser: Boolean) {

        if (message.isBlank()) return

        adapter.addMessage(
            ChatMessage(message, isUser)
        )

        scrollToLastMessage()
    }

    private fun scrollToLastMessage() {
        if (adapter.itemCount > 0) {
            chatRecyclerView.scrollToPosition(adapter.itemCount - 1)
        }
    }

    private fun addMessage(message: String) {
        displayMessage(message, false)
    }

    // CHAT HISTORY

    private fun limitChatHistory() {
        while (chatHistory.length() > 15) {
            chatHistory.remove(0)
        }
    }

    // CURRENT APPLICATION STATE

    private fun getCurrentState(): String {

        return JSONObject().apply {
            put("userId", currentUserId)
            put("responseLanguage", lastUserLanguage)
        }.toString()
    }

    // GEMINI ACTION REQUEST

    private fun getResponse(
        prompt: String,
        callback: (String) -> Unit
    ) {

        if (API_KEY.isBlank()) {
            callback(
                createErrorJson(
                    "Gemini API key is missing. Configure API_KEY."
                )
            )
            return
        }

        val actualPrompt = """
            CURRENT APPLICATION STATE:
            ${getCurrentState()}

            REQUIRED RESPONSE LANGUAGE:
            $lastUserLanguage

            LATEST USER MESSAGE:
            $prompt

            Interpret the latest message using the context.
            Return the correct JSON action.
            Always respond in $lastUserLanguage.
        """.trimIndent()

        val contents = JSONArray()

        for (i in 0 until chatHistory.length()) {
            contents.put(chatHistory.getJSONObject(i))
        }

        val userMessage = JSONObject().apply {
            put("role", "user")
            put(
                "parts",
                JSONArray().put(
                    JSONObject().put("text", actualPrompt)
                )
            )
        }

        contents.put(userMessage)

        val requestBody = JSONObject().apply {

            put(
                "systemInstruction",
                JSONObject().apply {
                    put(
                        "parts",
                        JSONArray().put(
                            JSONObject().put("text", SYSTEM_PROMPT)
                        )
                    )
                }
            )

            put("contents", contents)

            put(
                "generationConfig",
                JSONObject().apply {
                    put("temperature", 0.2)
                    put("maxOutputTokens", 700)
                    put("responseMimeType", "application/json")
                }
            )
        }

        sendGeminiRequest(
            requestBody = requestBody,
            callback = { result ->

                try {
                    val json = JSONObject(result)

                    if (json.has("error")) {
                        callback(
                            createErrorJson(
                                describeGeminiFailure(json)
                            )
                        )
                    } else {

                        val answer = extractGeminiText(json)

                        if (answer == null) {
                            callback(
                                createErrorJson(
                                    describeGeminiFailure(json)
                                )
                            )
                        } else {

                            chatHistory.put(userMessage)

                            val assistantMessage = JSONObject().apply {
                                put("role", "model")
                                put(
                                    "parts",
                                    JSONArray().put(
                                        JSONObject().put("text", answer)
                                    )
                                )
                            }

                            chatHistory.put(assistantMessage)
                            limitChatHistory()

                            callback(answer)
                        }
                    }

                } catch (e: Exception) {
                    callback(
                        createErrorJson(
                            "Response parsing error: ${e.message}"
                        )
                    )
                }
            }
        )
    }

    // SHARED GEMINI NETWORK REQUEST WITH RETRIES

    private fun sendGeminiRequest(
        requestBody: JSONObject,
        callback: (String) -> Unit,
        attempt: Int = 0
    ) {

        if (isFinishing || isDestroyed) return

        val request = Request.Builder()
            .url(GEMINI_URL)
            .addHeader("x-goog-api-key", API_KEY)
            .post(
                requestBody.toString().toRequestBody(
                    "application/json".toMediaType()
                )
            )
            .build()

        client.newCall(request).enqueue(object : Callback {

            override fun onFailure(call: Call, e: IOException) {

                if (call.isCanceled()) return

                if (attempt < maxRetries) {

                    val delay = 1000L * (1L shl attempt)

                    mainHandler.postDelayed({

                        if (!isFinishing && !isDestroyed) {
                            sendGeminiRequest(
                                requestBody,
                                callback,
                                attempt + 1
                            )
                        }

                    }, delay)

                    return
                }

                runOnUiThread {
                    if (!isFinishing && !isDestroyed) {
                        callback(
                            createErrorJson(
                                "Connection error: ${e.message ?: "Please try again."}"
                            )
                        )
                    }
                }
            }

            override fun onResponse(call: Call, response: Response) {

                response.use {

                    val responseText = it.body?.string()

                    val shouldRetry =
                        it.code == 429 ||
                                it.code == 500 ||
                                it.code == 502 ||
                                it.code == 503 ||
                                it.code == 504

                    if (!it.isSuccessful && shouldRetry &&
                        attempt < maxRetries
                    ) {

                        val delay = 1000L * (1L shl attempt)

                        mainHandler.postDelayed({

                            if (!isFinishing && !isDestroyed) {
                                sendGeminiRequest(
                                    requestBody,
                                    callback,
                                    attempt + 1
                                )
                            }

                        }, delay)

                        return
                    }

                    val finalResponse =
                        if (responseText.isNullOrBlank()) {

                            createErrorJson(
                                "Empty HTTP response. Status: ${it.code}"
                            )

                        } else if (!it.isSuccessful) {

                            try {
                                val errorJson = JSONObject(responseText)

                                if (!errorJson.has("error")) {
                                    errorJson.put(
                                        "error",
                                        JSONObject().apply {
                                            put("message", responseText)
                                            put("status", "HTTP_${it.code}")
                                        }
                                    )
                                }

                                errorJson.toString()

                            } catch (_: Exception) {
                                createErrorJson(
                                    "Gemini HTTP error ${it.code}: $responseText"
                                )
                            }

                        } else {
                            responseText
                        }

                    runOnUiThread {
                        if (!isFinishing && !isDestroyed) {
                            callback(finalResponse)
                        }
                    }
                }
            }
        })
    }

    // GEMINI RESPONSE EXTRACTION

    private fun extractGeminiText(response: JSONObject): String? {

        val candidates = response.optJSONArray("candidates")
            ?: return null

        if (candidates.length() == 0) return null

        val candidate = candidates.optJSONObject(0)
            ?: return null

        val content = candidate.optJSONObject("content")
            ?: return null

        val parts = content.optJSONArray("parts")
            ?: return null

        val result = StringBuilder()

        for (i in 0 until parts.length()) {

            val part = parts.optJSONObject(i) ?: continue
            val text = part.optString("text", "")

            if (text.isNotBlank()) {
                if (result.isNotEmpty()) result.append("\n")
                result.append(text)
            }
        }

        return result.toString().trim()
            .takeIf { it.isNotBlank() }
    }

    private fun describeGeminiFailure(json: JSONObject): String {

        val error = json.optJSONObject("error")

        if (error != null) {

            val message = error.optString(
                "message",
                "Unknown Gemini API error."
            )

            val status = error.optString("status", "")

            return if (status.isNotBlank()) {
                "$status: $message"
            } else {
                message
            }
        }

        val feedback = json.optJSONObject("promptFeedback")

        val blockReason = feedback?.optString(
            "blockReason",
            ""
        ).orEmpty()

        if (blockReason.isNotBlank()) {
            return "Request blocked: $blockReason"
        }

        val candidates = json.optJSONArray("candidates")

        if (candidates != null && candidates.length() > 0) {

            val candidate = candidates.optJSONObject(0)

            val finishReason = candidate?.optString(
                "finishReason",
                ""
            ).orEmpty()

            if (finishReason.isNotBlank()) {
                return "Gemini finished without usable text. Reason: $finishReason"
            }
        }

        return "Gemini returned no usable text. Response: ${json.toString().take(1000)}"
    }

    private fun createErrorJson(message: String): String {
        return JSONObject().apply {
            put("action", "ERROR")
            put("reply", message)
        }.toString()
    }

    // PROCESS GEMINI RESPONSE

    private fun processGeminiResponse(result: String) {

        try {

            val json = JSONObject(result)

            val action = json.optString("action", "CHAT")
            val reply = json.optString("reply", "")

            when (action) {

                "ERROR" -> {
                    displayMessage(languageErrorMessage(), false)
                }

                else -> {
                    displayMessage(
                        reply.ifBlank {
                            languageErrorMessage()
                        },
                        false
                    )
                }
            }

        } catch (_: Exception) {
            displayMessage(languageErrorMessage(), false)
        }
    }
}
