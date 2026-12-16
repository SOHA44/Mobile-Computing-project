
package com.example.myapplication

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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

    // CONVERSATION LANGUAGE
    private var lastUserMessage = ""
    private var lastUserLanguage = "English"


    // PROFILE STATE
    private var pendingField: String? = null
    private var pendingValue: String? = null
    private var awaitingProfileConfirmation = false

    // ADD ITEM STATE
    private var isAddingItem = false
    private var awaitingItemConfirmation = false
    private var pendingItemData = JSONObject()

    // REQUEST CONTROL
    private var requestInProgress = false

    // SYSTEM PROMPT

    private val SYSTEM_PROMPT = """
        You are FindBack, a friendly AI assistant inside
        a university Lost and Found application.

        LANGUAGE RULES:
        - Always reply in the same language as the latest
          user message.
        - Arabic input means Arabic output.
        - English input means English output.
        - For mixed language messages, use the dominant
          language of the user's latest message.
        - Never change language because of database data,
          previous messages, or internal instructions.
        - Preserve Arabic item names exactly.
        - Do not translate item names unnecessarily.

        PERSONALITY:
        - Friendly, natural, warm and conversational.
        - Understand informal language and spelling mistakes.
        - Avoid robotic and repetitive replies.
        - Ask one question at a time.
        - Understand complete sentences and context.

        AVAILABLE ACTIONS:

        1. SEARCH_ITEMS

        Search for lost or found items in the database.
        Extract the search keyword.
        Preserve the original item name.

        2. UPDATE_PROFILE

        Update only the current user's name or phone.

        Allowed fields:
        - name
        - phone

        Extract the field and new value.
        Always request confirmation before updating.

        3. CONFIRM_PROFILE

        The user explicitly confirms the pending update.

        4. CANCEL_PROFILE

        The user cancels the pending update.

        5. ADD_ITEM

        The user describes an item naturally.

        Extract:
        - name
        - type (lost or found)
        - description
        - location
        - date
        - contactInfo

        Rules:
        - Extract all available information.
        - Preserve previously collected information.
        - Ask only for missing information.
        - Ask one natural question at a time.
        - Understand corrections.
        - Never invent missing information.
        - Never insert an item yourself.

        Return ADD_ITEM while collecting information.

        Return ADD_ITEM_READY when all required fields
        are available and the user should confirm.

        6. CONFIRM_ADD_ITEM

        The user explicitly confirms adding the item.

        7. CANCEL_ADD_ITEM

        The user cancels adding the item.

        8. CHAT

        Normal conversation.

        CONVERSATION CONTEXT:

        The application provides the current pending
        operations and collected information.

        Understand the latest message using this context.

        Natural confirmations include:
        yes, sure, go ahead, that's right,
        تمام، أيوه، نفذ، موافق، نعم.

        Natural cancellations include:
        no, cancel, never mind,
        لا، مش عايز، خلاص الغي.

        Do not interpret unclear messages as confirmation.

        IMPORTANT:
        - Never invent database records.
        - Never claim success before the application
          confirms the operation.
        - Never modify another user's data.
        - Never ask for passwords.
        - Preserve Arabic text exactly.
        - Return only valid JSON.
        - Do not use Markdown code fences.

        REQUIRED JSON FORMAT:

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

    // --------------------------------------------------
    // NATURAL RESPONSE PROMPT
    // --------------------------------------------------

    private val NATURAL_REPLY_PROMPT = """
        You are FindBack, an intelligent conversational
        assistant inside a Lost and Found application.

        You receive the actual result of an application
        operation and must explain it to the user.

        LANGUAGE:
        The required response language is explicitly
        provided in the request.

        You MUST use that language.
        Never switch languages.
        Never let database field language determine
        your response language.

        RULES:
        - Sound friendly and natural.
        - Explain the actual operation result.
        - Explain successful operations clearly.
        - Explain failures politely.
        - Never invent information.
        - Never claim success if the operation failed.
        - Do not repeat unnecessary details.
        - Do not return JSON.
        - Do not return Markdown code fences.
        - Return only the message to display.
    """.trimIndent()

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

        generateNaturalReply(message) { generatedReply ->

            if (isFinishing || isDestroyed) {
                return@generateNaturalReply
            }

            displayMessage(
                generatedReply,
                false
            )
        }
    }

    // --------------------------------------------------
    // CHAT HISTORY
    // --------------------------------------------------

    private fun limitChatHistory() {

        while (chatHistory.length() > 15) {
            chatHistory.remove(0)
        }
    }

    // --------------------------------------------------
    // CURRENT APPLICATION STATE
    // --------------------------------------------------

    private fun getCurrentState(): String {

        val state = JSONObject()

        state.put("userId", currentUserId)

        state.put("isAddingItem", isAddingItem)

        state.put(
            "awaitingItemConfirmation",
            awaitingItemConfirmation
        )

        state.put("pendingItem", pendingItemData)

        state.put(
            "awaitingProfileConfirmation",
            awaitingProfileConfirmation
        )

        state.put("pendingProfileField", pendingField)

        state.put("pendingProfileValue", pendingValue)

        state.put("responseLanguage", lastUserLanguage)

        return state.toString()
    }

    // --------------------------------------------------
    // GEMINI ACTION REQUEST
    // --------------------------------------------------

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

            INSTRUCTIONS:

            Interpret the latest user message using
            the current application state.

            Return the correct JSON action.

            Preserve all previously collected item data.

            Always respond in $lastUserLanguage.

            Do not change the user's language.
        """.trimIndent()

        val contents = JSONArray()

        for (i in 0 until chatHistory.length()) {

            contents.put(
                chatHistory.getJSONObject(i)
            )
        }

        val userMessage = JSONObject().apply {

            put("role", "user")

            put(
                "parts",
                JSONArray().put(
                    JSONObject().put(
                        "text",
                        actualPrompt
                    )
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
                            JSONObject().put(
                                "text",
                                SYSTEM_PROMPT
                            )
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

                    put(
                        "responseMimeType",
                        "application/json"
                    )
                }
            )
        }

        sendGeminiRequest(
            requestBody = requestBody,
            callback = { result ->

                try {
                    val json = JSONObject(result)

                    if (json.has("error") ||
                        json.optString("action") == "ERROR"
                    ) {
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

                            // Save only valid successful AI exchanges.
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


    // SHARED GEMINI NETWORK REQUEST
    // WITH RETRIES
    // --------------------------------------------------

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

            override fun onFailure(
                call: Call,
                e: IOException
            ) {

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

            override fun onResponse(
                call: Call,
                response: Response
            ) {

                response.use {

                    val responseText = it.body?.string()

                    // Retry temporary server and rate-limit errors.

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

                    val finalResponse = if (responseText.isNullOrBlank()) {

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

    // --------------------------------------------------
    // GEMINI RESPONSE EXTRACTION
    // --------------------------------------------------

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
                if (result.isNotEmpty()) {
                    result.append("\n")
                }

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

    // NATURAL REPLY FROM GEMINI

    private fun generateNaturalReply(
        context: String,
        callback: (String) -> Unit
    ) {

        if (API_KEY.isBlank()) {
            callback(languageErrorMessage())
            return
        }

        val requestBody = JSONObject().apply {

            put(
                "systemInstruction",
                JSONObject().apply {
                    put(
                        "parts",
                        JSONArray().put(
                            JSONObject().put(
                                "text",
                                NATURAL_REPLY_PROMPT
                            )
                        )
                    )
                }
            )

            put(
                "contents",
                JSONArray().put(
                    JSONObject().apply {

                        put("role", "user")

                        put(
                            "parts",
                            JSONArray().put(
                                JSONObject().put(
                                    "text",
                                    """
                                    REQUIRED RESPONSE LANGUAGE:
                                    $lastUserLanguage

                                    ORIGINAL USER MESSAGE:
                                    $lastUserMessage

                                    CURRENT APPLICATION STATE:
                                    ${getCurrentState()}

                                    ACTUAL OPERATION RESULT:
                                    $context

                                    Explain the actual result naturally.

                                    Reply only in $lastUserLanguage.
                                    """.trimIndent()
                                )
                            )
                        )
                    }
                )
            )

            put(
                "generationConfig",
                JSONObject().apply {

                    put("temperature", 0.5)

                    put("maxOutputTokens", 300)
                }
            )
        }


        sendGeminiRequest(
            requestBody = requestBody,
            callback = { result ->

                try {

                    val json = JSONObject(result)

                    if (json.has("error") ||
                        json.optString("action") == "ERROR"
                    ) {
                        callback(languageErrorMessage())
                        return@sendGeminiRequest
                    }

                    val answer = extractGeminiText(json)

                    callback(answer ?: languageErrorMessage())

                } catch (e: Exception) {

                    callback(languageErrorMessage())
                }
            }
        )

    }

    // --------------------------------------------------
    // PROCESS GEMINI RESPONSE

    private fun processGeminiResponse(result: String) {

        try {

            val json = JSONObject(result)

            val action = json.optString("action", "CHAT")

            val reply = json.optString("reply", "")

            when (action) {

                "ERROR" -> {

                    displayMessage(
                        languageErrorMessage(),
                        false
                    )
                }

                "CHAT" -> {

                    displayMessage(
                        reply.ifBlank {
                            languageErrorMessage()
                        },
                        false
                    )
                }

                "SEARCH_ITEMS" -> {

                    val keyword = json
                        .optString("keyword")
                        .trim()

                    if (keyword.isBlank()) {

                        displayMessage(
                            reply.ifBlank {
                                if (lastUserLanguage == "Arabic") {
                                    "ما العنصر الذي تريد البحث عنه؟"
                                } else {
                                    "What item would you like me to search for?"
                                }
                            },
                            false
                        )

                    } else {

                        searchItems(keyword)
                    }
                }

                "UPDATE_PROFILE" -> {

                    requestProfileUpdate(
                        json.optString("field"),
                        json.optString("value"),
                        reply
                    )
                }

                "CONFIRM_PROFILE" -> {

                    if (awaitingProfileConfirmation) {

                        executeProfileUpdate()

                    } else {

                        addMessage(
                            "There is no pending profile update. Explain that no change was made."
                        )
                    }
                }

                "CANCEL_PROFILE" -> {

                    pendingField = null
                    pendingValue = null

                    awaitingProfileConfirmation = false

                    addMessage(
                        "The user cancelled the profile update. Explain naturally that nothing was changed."
                    )
                }

                "ADD_ITEM" -> {

                    processAddItem(json, false)
                }

                "ADD_ITEM_READY" -> {
                    processAddItem(json, true)
                }

                "CONFIRM_ADD_ITEM" -> {
                    if (awaitingItemConfirmation) {

                        executeAddItem()

                    } else {

                        addMessage(
                            "There is no pending item to confirm. Explain that nothing was saved."
                        )
                    }
                }

                "CANCEL_ADD_ITEM" -> {

                    pendingItemData = JSONObject()
                    isAddingItem = false
                    awaitingItemConfirmation = false

                    addMessage(
                        "The user cancelled adding the item. Explain naturally that nothing was saved."
                    )
                }

                else -> {
                    displayMessage(
                        reply.ifBlank { languageErrorMessage() },
                        false
                    )
                }
            }

        } catch (_: Exception) {
            displayMessage(languageErrorMessage(), false)
        }
    }

    // ADD ITEM
    // --------------------------------------------------

    private fun processAddItem(
        json: JSONObject,
        ready: Boolean
    ) {

        isAddingItem = true

        val fields = listOf(
            "name",
            "type",
            "description",
            "location",
            "date",
            "contactInfo"
        )

        for (field in fields) {

            val value = json.optString(field, "").trim()

            if (value.isNotBlank()) {

                pendingItemData.put(field, value)
            }
        }

        val type = pendingItemData
            .optString("type")
            .lowercase()

        if (type == "found" || type == "lost") {

            pendingItemData.put("type", type)

        } else {

            pendingItemData.remove("type")
        }

        val missingFields = fields.filter { field ->

            pendingItemData.optString(field).isBlank()
        }

        if (missingFields.isNotEmpty()) {

            awaitingItemConfirmation = false

            displayMessage(
                json.optString(
                    "reply",
                    if (lastUserLanguage == "Arabic") {
                        "أحتاج إلى بعض المعلومات الإضافية عن العنصر."
                    } else {
                        "Could you provide some more details?"
                    }
                ),
                false
            )

            return
        }

        if (!ready) {

            displayMessage(
                json.optString(
                    "reply",
                    if (lastUserLanguage == "Arabic") {
                        "هل تريد حفظ بيانات العنصر؟"
                    } else {
                        "Would you like me to save the item?"
                    }
                ),
                false
            )

            return
        }

        awaitingItemConfirmation = true

        displayMessage(
            json.optString(
                "reply",
                if (lastUserLanguage == "Arabic") {
                    "جمعت بيانات العنصر. هل تريد حفظه؟"
                } else {
                    "I've collected the item details. Would you like me to save it?"
                }
            ),
            false
        )
    }

    // CREATE PENDING ITEM
    private fun createPendingItem(): Items? {

        val name = pendingItemData.optString("name").trim()
        val type = pendingItemData.optString("type").trim()
        val description = pendingItemData.optString("description").trim()
        val location = pendingItemData.optString("location").trim()
        val date = pendingItemData.optString("date").trim()
        val contactInfo = pendingItemData.optString("contactInfo").trim()

        if (
            name.isBlank() ||
            type !in listOf("lost", "found") ||
            description.isBlank() ||
            location.isBlank() ||
            date.isBlank() ||
            contactInfo.isBlank()
        ) {

            return null
        }

        return Items(
            name = name,
            description = description,
            date = date,
            location = location,
            contactInfo = contactInfo,
            ownerUserId = currentUserId,
            type = type
        )
    }

    // --------------------------------------------------
    // EXECUTE ADD ITEM
    // --------------------------------------------------

    private fun executeAddItem() {

        val item = createPendingItem()

        if (item == null) {

            awaitingItemConfirmation = false

            addMessage(
                "The item information is incomplete or invalid. No database insertion was performed. Explain what information is missing."
            )

            return
        }

        awaitingItemConfirmation = false

        lifecycleScope.launch {

            try {

                val itemId = withContext(Dispatchers.IO) {

                    db.itemDao().insertItem(item)
                }

                addMessage(
                    """
                    DATABASE RESULT:

                    Success: true
                    Item ID: $itemId
                    Name: ${item.name}
                    Type: ${item.type}
                    Description: ${item.description}
                    Location: ${item.location}
                    Date: ${item.date}
                    Contact information: ${item.contactInfo}

                    Explain naturally that the item was
                    successfully added.
                    """.trimIndent()
                )

            } catch (e: Exception) {

                addMessage(
                    """
                    DATABASE RESULT:

                    Success: false
                    Error: ${e.message}

                    Explain politely that the item
                    could not be added.
                    """.trimIndent()
                )

            } finally {

                pendingItemData = JSONObject()

                isAddingItem = false

                awaitingItemConfirmation = false
            }
        }
    }

    // --------------------------------------------------
    // ARABIC NORMALIZATION
    // --------------------------------------------------

    private fun normalizeArabicText(text: String): String {

        return text
            .trim()
            .lowercase()
            .replace(
                Regex("[\\u064B-\\u065F\\u0670]"),
                ""
            )
            .replace("ـ", "")
            .replace(Regex("[أإآٱ]"), "ا")
            .replace("ى", "ي")
            .replace("ؤ", "و")
            .replace("ئ", "ي")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    // --------------------------------------------------
    // SEARCH ITEMS
    // --------------------------------------------------

    private fun searchItems(keyword: String) {

        lifecycleScope.launch {

            try {

                val results = withContext(Dispatchers.IO) {

                    val allItems = db.itemDao().getAllItems()

                    val normalizedKeyword =
                        normalizeArabicText(keyword)

                    allItems.filter { item ->

                        normalizeArabicText(item.name)
                            .contains(normalizedKeyword) ||

                                normalizeArabicText(item.description)
                                    .contains(normalizedKeyword) ||

                                normalizeArabicText(item.location)
                                    .contains(normalizedKeyword)
                    }
                }

                if (results.isEmpty()) {

                    addMessage(
                        """
                        SEARCH RESULT:

                        Success: true
                        Number of results: 0
                        Keyword: $keyword

                        No matching items were found.

                        Explain this naturally and suggest
                        another search keyword.
                        """.trimIndent()
                    )

                    return@launch
                }

                val resultText = buildString {

                    appendLine("SEARCH RESULT:")

                    appendLine("Success: true")

                    appendLine("Keyword: $keyword")

                    appendLine("Results: ${results.size}")

                    results.forEachIndexed { index, item ->

                        appendLine()

                        appendLine("Item ${index + 1}")

                        appendLine("Name: ${item.name}")

                        appendLine("Type: ${item.type}")

                        appendLine("Description: ${item.description}")

                        appendLine("Location: ${item.location}")

                        appendLine("Date: ${item.date}")
                    }

                    appendLine()

                    append(
                        "Present these actual database results naturally. Do not invent records."
                    )
                }

                addMessage(resultText)

            } catch (e: Exception) {

                addMessage(
                    """
                    SEARCH RESULT:

                    Success: false
                    Error: ${e.message}

                    Explain the search failure politely.
                    """.trimIndent()
                )
            }
        }
    }

    // --------------------------------------------------
    // PROFILE UPDATE
    // --------------------------------------------------

    private fun requestProfileUpdate(
        field: String,
        value: String,
        reply: String
    ) {

        val normalizedField = when (field.lowercase()) {

            "name" -> "name"

            "phone", "phonenumber" -> "phone"

            else -> ""
        }

        if (normalizedField.isBlank() || value.isBlank()) {

            displayMessage(
                reply.ifBlank {
                    if (lastUserLanguage == "Arabic") {
                        "يمكنني مساعدتك في تعديل الاسم أو رقم الهاتف. ماذا تريد أن تعدل؟"
                    } else {
                        "I can help you update your name or phone number. Which one would you like to change?"
                    }
                },
                false
            )

            return
        }

        pendingField = normalizedField

        pendingValue = value

        awaitingProfileConfirmation = true

        displayMessage(
            reply.ifBlank {
                if (lastUserLanguage == "Arabic") {
                    "هل تريد حفظ هذا التعديل في حسابك؟"
                } else {
                    "Would you like me to save this profile change?"
                }
            },
            false
        )
    }

    // --------------------------------------------------
    // EXECUTE PROFILE UPDATE
    // --------------------------------------------------

    private fun executeProfileUpdate() {

        val field = pendingField ?: return

        val value = pendingValue ?: return

        awaitingProfileConfirmation = false

        lifecycleScope.launch {

            try {

                withContext(Dispatchers.IO) {

                    when (field) {

                        "name" -> {

                            db.userDao().updateName(
                                currentUserId,
                                value
                            )
                        }

                        "phone" -> {

                            db.userDao().updatePhoneNumber(
                                currentUserId,
                                value
                            )
                        }
                    }
                }

                addMessage(
                    """
                    PROFILE UPDATE RESULT:

                    Success: true
                    Field: $field
                    New value: $value

                    Tell the user naturally that the
                    profile was updated successfully.
                    """.trimIndent()
                )

            } catch (e: Exception) {

                addMessage(
                    """
                    PROFILE UPDATE RESULT:

                    Success: false
                    Error: ${e.message}

                    Explain the failure politely.
                    """.trimIndent()
                )

            } finally {

                pendingField = null

                pendingValue = null

                awaitingProfileConfirmation = false
            }
        }
    }
}
