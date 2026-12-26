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
import kotlinx.coroutines.tasks.await

class ChatAgent : AppCompatActivity() {

    // GEMINI CONFIGURATION
    // private val API_KEY = ""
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
    //    private lateinit var db: AppDatabase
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

    private var currentUserId = ""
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

    // CLAIM STATE
    private var awaitingClaimConfirmation = false
    private var pendingClaimItemId = ""
    private var pendingClaimMessage = ""
    private var pendingClaimType = "OWNERSHIP_CLAIM"
    private var claimSearchType = "found"
    private var claimSearchResults: List<Items> = emptyList()

    // FIRESTORE HELPERS
    private suspend fun myClaims(): List<Claim> =
        FirebaseManager.claims
            .whereEqualTo("claimantUserId", currentUserId)
            .get().await().documents
            .mapNotNull { it.toObject(Claim::class.java)?.copy(id = it.id) }

    private suspend fun findClaim(itemId: String, type: String): Claim? {
        val list = myClaims().filter { it.itemId == itemId && it.claimType == type }
        return list.firstOrNull { it.status != "REJECTED" } ?: list.firstOrNull()
    }



    private suspend fun requestClaimSubmission(
        // itemId: Int,
        itemId: String,
        message: String
    ) {
        // Save the received values
        // if (itemId > 0) {
        if (itemId.isNotEmpty()) {
            pendingClaimItemId = itemId
        }

        if (message.isNotBlank()) {
            pendingClaimMessage = message
        }

        // Validate claim type
        if (pendingClaimType != "OWNERSHIP_CLAIM" &&
            pendingClaimType != "FOUND_REPORT"
        ) {
            displayMessage(
                if (lastUserLanguage == "Arabic") {
                    "نوع الطلب غير صحيح. حاولي البحث عن العنصر مرة أخرى."
                } else {
                    "Invalid request type. Please search for the item again."
                },
                false
            )
            return
        }

        // Ask for item ID if missing
        // if (pendingClaimItemId <= 0) {
        if (pendingClaimItemId.isEmpty()) {
            displayMessage(
                if (lastUserLanguage == "Arabic") {
                    "من فضلك اختاري العنصر الذي تريدين تقديم الطلب بشأنه."
                } else {
                    "Please select an item for your request."
                },
                false
            )
            return
        }

        // Ask for the message if missing
        if (pendingClaimMessage.isBlank()) {
            displayMessage(
                if (lastUserLanguage == "Arabic") {
                    if (pendingClaimType == "FOUND_REPORT") {
                        "من فضلك وضحي أين وكيف عثرتِ على هذا العنصر."
                    } else {
                        "من فضلك وضحي لماذا تعتقدين أن هذا العنصر يخصك."
                    }
                } else {
                    if (pendingClaimType == "FOUND_REPORT") {
                        "Please explain where and how you found this item."
                    } else {
                        "Please explain why you believe this item belongs to you."
                    }
                },
                false
            )
            return
        }

        val item =
            ItemActivity.loadItem(pendingClaimItemId)


        if (item == null) {
            pendingClaimItemId = ""
            pendingClaimMessage = ""

            displayMessage(
                if (lastUserLanguage == "Arabic") {
                    "لم يتم العثور على هذا العنصر. اختاري عنصرًا من نتائج البحث."
                } else {
                    "This item was not found. Please select an item from the search results."
                },
                false
            )
            return
        }

        // Validate that the item type matches the requested operation
        val expectedItemType = if (pendingClaimType == "FOUND_REPORT") {
            "lost"
        } else {
            "found"
        }

        if (item.type.lowercase() != expectedItemType) {
            // pendingClaimItemId = -1
            pendingClaimItemId = ""
            pendingClaimMessage = ""

            displayMessage(
                if (lastUserLanguage == "Arabic") {
                    "نوع العنصر لا يتوافق مع نوع الطلب. من فضلك ابحثي واختاري العنصر الصحيح."
                } else {
                    "This item does not match the request type. Please search again and select the correct item."
                },
                false
            )
            return
        }

        // Prevent users from submitting requests for their own items
        if (item.ownerUserId == currentUserId) {
            // pendingClaimItemId = -1
            pendingClaimItemId = ""
            pendingClaimMessage = ""

            displayMessage(
                if (lastUserLanguage == "Arabic") {
                    "لا يمكنك تقديم طلب على عنصر تملكينه."
                } else {
                    "You cannot submit a request for your own item."
                },
                false
            )
            return
        }

        // Check for an existing request of the same type
        // val existingClaim = withContext(Dispatchers.IO) {
        // db.claimDao().getClaimByUserAndItem(
        // pendingClaimItemId,
        // currentUserId,
        // pendingClaimType
        // )
        // }
        val existingClaim = findClaim(pendingClaimItemId, pendingClaimType)

        if (existingClaim != null &&
            existingClaim.status != "REJECTED"
        ) {
            // pendingClaimItemId = -1
            pendingClaimItemId = ""
            pendingClaimMessage = ""

            displayMessage(
                if (lastUserLanguage == "Arabic") {
                    "لقد قدمتِ طلبًا بالفعل على هذا العنصر."
                } else {
                    "You have already submitted a request for this item."
                },
                false
            )
            return
        }

        // Wait for user's confirmation
        awaitingClaimConfirmation = true

        val isFoundReport = pendingClaimType == "FOUND_REPORT"

        displayMessage(
            if (lastUserLanguage == "Arabic") {
                if (isFoundReport) {
                    """
                تأكدي من بيانات بلاغ العثور:

                اسم العنصر: ${item.name}
                رقم العنصر: ${item.id}

                رسالتك:
                $pendingClaimMessage

                هل تريدين تأكيد إرسال البلاغ لصاحب العنصر؟
                اكتبي Yes للتأكيد أو No للإلغاء.
                """.trimIndent()
                } else {
                    """
                تأكدي من بيانات المطالبة بالملكية:

                اسم العنصر: ${item.name}
                رقم العنصر: ${item.id}

                رسالة المطالبة:
                $pendingClaimMessage

                هل تريدين تأكيد إرسال المطالبة؟
                اكتبي Yes للتأكيد أو No للإلغاء.
                """.trimIndent()
                }
            } else {
                if (isFoundReport) {
                    """
                Please confirm your found item report:

                Item: ${item.name}
                Item ID: ${item.id}

                Your message:
                $pendingClaimMessage

                Do you want to send this report to the owner?
                Reply YES to confirm or NO to cancel.
                """.trimIndent()
                } else {
                    """
                Please confirm your ownership claim:

                Item: ${item.name}
                Item ID: ${item.id}

                Your message:
                $pendingClaimMessage

                Do you want to submit this ownership claim?
                Reply YES to confirm or NO to cancel.
                """.trimIndent()
                }
            },
            false
        )
    }




    private suspend fun executeClaimSubmission() {

        // if (!awaitingClaimConfirmation || pendingClaimItemId <= 0) {
        if (!awaitingClaimConfirmation || pendingClaimItemId.isEmpty()) {
            displayMessage("There is no pending request to confirm.", false)
            return
        }

        try {
            // Validate the request type
            if (pendingClaimType != "OWNERSHIP_CLAIM" &&
                pendingClaimType != "FOUND_REPORT"
            ) {
                awaitingClaimConfirmation = false
                displayMessage("Invalid request type.", false)
                return
            }

            // Make sure the message is not empty
            if (pendingClaimMessage.isBlank()) {
                awaitingClaimConfirmation = false
                displayMessage("Please provide a message before submitting.", false)
                return
            }

            // Get the item again from the database
            // val item = withContext(Dispatchers.IO) {
            // db.itemDao().getItemById(pendingClaimItemId)
            // }
            val item = ItemActivity.loadItem(pendingClaimItemId)

            if (item == null) {
                awaitingClaimConfirmation = false
                displayMessage("The item is unavailable.", false)
                return
            }

            // Validate that the item type matches the request type
            val expectedItemType = if (pendingClaimType == "FOUND_REPORT") {
                "lost"
            } else {
                "found"
            }

            if (item.type.lowercase() != expectedItemType) {
                awaitingClaimConfirmation = false
                displayMessage("The item type does not match this request.", false)
                return
            }

            // Prevent submitting a request for your own item
            if (item.ownerUserId == currentUserId) {
                awaitingClaimConfirmation = false
                displayMessage("You cannot submit a request for your own item.", false)
                return
            }

            // Check for an existing request of the same type
            // val existingClaim = withContext(Dispatchers.IO) {
            // db.claimDao().getClaimByUserAndItem(
            // pendingClaimItemId,
            // currentUserId,
            // pendingClaimType
            // )
            // }
            val existingClaim = findClaim(pendingClaimItemId, pendingClaimType)

            if (existingClaim != null &&
                existingClaim.status != "REJECTED"
            ) {
                awaitingClaimConfirmation = false
                displayMessage("You have already submitted a request for this item.", false)
                return
            }

            // Get current user information
            // val user = withContext(Dispatchers.IO) {
            // db.userDao().getUser(currentUserId)
            // }
            val user = FirebaseManager.users.document(currentUserId).get().await()
                .toObject(User::class.java)

            if (user == null) {
                awaitingClaimConfirmation = false
                displayMessage("Could not identify the current user.", false)
                return
            }

            // Submit the request with its correct type
            withContext(Dispatchers.IO) {
                ClaimActivity.submitClaim(
                    item = item,
                    userId = currentUserId,
                    userName = user.name,
                    message = pendingClaimMessage,
                    // claimDao = db.claimDao(),
                    // notificationDao = db.notificationDao(),
                    claimType = pendingClaimType
                )
            }

            // Show the correct success message
            val successMessage = if (pendingClaimType == "FOUND_REPORT") {
                "Your found item report has been submitted successfully!"
            } else {
                "Your ownership claim has been submitted successfully!"
            }

            displayMessage(successMessage, false)

            // Clear pending request data after successful submission
            awaitingClaimConfirmation = false
            // pendingClaimItemId = -1
            pendingClaimItemId = ""
            pendingClaimMessage = ""
            pendingClaimType = "OWNERSHIP_CLAIM"
            claimSearchType = "found"
            claimSearchResults = emptyList()

        } catch (e: Exception) {
            awaitingClaimConfirmation = false
            displayMessage(
                "Something went wrong while submitting your request.",
                false
            )
        }
    }

    private suspend fun showMyClaimsSummary() {

        try {

            // Get only the current user's claims
            // val myClaims = withContext(Dispatchers.IO) {
            // db.claimDao().getClaimsByUser(currentUserId)
            // }
            val myClaims = myClaims()

            // Check if the user has submitted any requests
            if (myClaims.isEmpty()) {
                displayMessage(
                    if (lastUserLanguage == "Arabic") {
                        "لسه معندكش أي طلبات Claim أو Found Report."
                    } else {
                        "You haven't submitted any claims or found reports yet."
                    },
                    false
                )
                return
            }

            // Count requests by status
            val pendingCount = myClaims.count {
                it.status == "PENDING"
            }

            val acceptedCount = myClaims.count {
                it.status == "ACCEPTED"
            }

            val rejectedCount = myClaims.count {
                it.status == "REJECTED"
            }

            // Start building the summary
            val summary = StringBuilder()

            if (lastUserLanguage == "Arabic") {

                summary.append("📋 ملخص طلباتك\n\n")
                summary.append("إجمالي الطلبات: ${myClaims.size}\n")
                summary.append("⏳ قيد الانتظار: $pendingCount\n")
                summary.append("✅ مقبولة: $acceptedCount\n")
                summary.append("❌ مرفوضة: $rejectedCount\n\n")
                summary.append("تفاصيل الطلبات:\n")

            } else {

                summary.append("📋 Your Requests Summary\n\n")
                summary.append("Total Requests: ${myClaims.size}\n")
                summary.append("⏳ Pending: $pendingCount\n")
                summary.append("✅ Accepted: $acceptedCount\n")
                summary.append("❌ Rejected: $rejectedCount\n\n")
                summary.append("Request Details:\n")
            }

            // Add details for each request
            for (claim in myClaims) {

                // val item = withContext(Dispatchers.IO) {
                // db.itemDao().getItemById(claim.itemId)
                // }
                val item = ItemActivity.loadItem(claim.itemId)

                val itemName = item?.name ?: "Unknown Item"

                val claimTypeName = if (claim.claimType == "FOUND_REPORT") {
                    "Found Item Report"
                } else {
                    "Ownership Claim"
                }

                summary.append("\n--------------------\n")
                summary.append("Claim ID: ${claim.id}\n")
                summary.append("Item: $itemName\n")
                summary.append("Type: $claimTypeName\n")
                summary.append("Status: ${claim.status}\n")
                summary.append("Message: ${claim.message}\n")
            }

            displayMessage(summary.toString(), false)

        } catch (e: Exception) {

            displayMessage(
                if (lastUserLanguage == "Arabic") {
                    "حصلت مشكلة أثناء تحميل طلباتك. حاولي مرة تانية."
                } else {
                    "Something went wrong while loading your requests. Please try again."
                },
                false
            )
        }
    }


    // private suspend fun showClaimStatus(claimId: Int) {
    private suspend fun showClaimStatus(claimId: String) {

        try {

            // Validate Claim ID
            // if (claimId <= 0) {
            if (claimId.isEmpty()) {
                displayMessage(
                    "Please provide a valid Claim ID.",
                    false
                )
                return
            }

            // Get the claim from the database
            // val claim = withContext(Dispatchers.IO) {
            // db.claimDao().getClaimById(claimId)
            // }
            val claim = myClaims().find { it.id == claimId }

            // Check whether the claim exists
            if (claim == null) {
                displayMessage(
                    if (lastUserLanguage == "Arabic") {
                        "ملقتش طلب بالرقم ده."
                    } else {
                        "No request was found with this Claim ID."
                    },
                    false
                )
                return
            }

            // Make sure this claim belongs to the current user
            if (claim.claimantUserId != currentUserId) {
                displayMessage(
                    if (lastUserLanguage == "Arabic") {
                        "الطلب ده مش موجود ضمن طلباتك."
                    } else {
                        "This request does not belong to your account."
                    },
                    false
                )
                return
            }

            // Get the related item
            // val item = withContext(Dispatchers.IO) {
            // db.itemDao().getItemById(claim.itemId)
            // }
            val item = ItemActivity.loadItem(claim.itemId)

            val itemName = item?.name ?: "Unknown Item"

            val requestType = if (claim.claimType == "FOUND_REPORT") {
                "Found Item Report"
            } else {
                "Ownership Claim"
            }

            val statusText = when (claim.status) {
                "PENDING" -> if (lastUserLanguage == "Arabic") {
                    "⏳ قيد الانتظار"
                } else {
                    "⏳ Pending"
                }

                "ACCEPTED" -> if (lastUserLanguage == "Arabic") {
                    "✅ مقبول"
                } else {
                    "✅ Accepted"
                }

                "REJECTED" -> if (lastUserLanguage == "Arabic") {
                    "❌ مرفوض"
                } else {
                    "❌ Rejected"
                }

                else -> claim.status
            }

            val result = if (lastUserLanguage == "Arabic") {

                """
            📋 تفاصيل طلبك

            رقم الطلب: ${claim.id}
            العنصر: $itemName
            نوع الطلب: $requestType
            الحالة: $statusText
            الرسالة: ${claim.message}
            """.trimIndent()

            } else {

                """
            📋 Your Request Details

            Claim ID: ${claim.id}
            Item: $itemName
            Request Type: $requestType
            Status: $statusText
            Message: ${claim.message}
            """.trimIndent()
            }

            displayMessage(result, false)

        } catch (e: Exception) {

            displayMessage(
                if (lastUserLanguage == "Arabic") {
                    "حصلت مشكلة أثناء تحميل حالة الطلب."
                } else {
                    "Something went wrong while checking the request status."
                },
                false
            )
        }
    }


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
        
        
        8. SUBMIT_CLAIM
        
        The user wants to submit one of two request types:
        
        A. OWNERSHIP_CLAIM:
        - The user lost an item and found a matching record in Found Items.
        - The user wants to prove ownership and recover the item.
        
        B. FOUND_REPORT:
        - The user found an item and found a matching record in Lost Items.
        - The user wants to inform the owner that they found the item.
        
        Rules:
        - itemId must be an integer.
        - claimType must be either "OWNERSHIP_CLAIM" or "FOUND_REPORT".
        - Ask for the item ID if it is missing.
        - Ask for a claim message if it is missing.
        - Never invent item IDs or claim messages.
        - Never submit a claim yourself.
        - Return SUBMIT_CLAIM when the user requests a claim or found report and provides the required information.
        - Preserve the correct claimType throughout the operation.
        
        9. CONFIRM_CLAIM
        
        The user explicitly confirms the pending claim or found report.
        
        Rules:
        - Use the current application state to identify the pending request.
        - Never confirm if there is no pending request.
        - Never interpret unclear messages as confirmation.
        
        10. CANCEL_CLAIM
        
        The user cancels the pending claim or found report.
        
        11. FIND_CLAIM_ITEM
        
        The user wants to find an item in Found Items to submit an OWNERSHIP_CLAIM.
        
        Rules:
        - Ask for the item name or description if missing.
        - Return FIND_CLAIM_ITEM with the keyword.
        - Set claimType to "OWNERSHIP_CLAIM".
        - Search results will be provided from the database.
        - Never invent item records or IDs.
        
        12. FIND_LOST_ITEM_TO_REPORT
        
        The user found an item and wants to find its matching record in Lost Items to submit a FOUND_REPORT.
        
        Rules:
        - Ask for the item name or description if missing.
        - Return FIND_LOST_ITEM_TO_REPORT with the keyword.
        - Set claimType to "FOUND_REPORT".
        - Search results will be provided from the database.
        - Never invent item records or IDs.
        
        13. SELECT_CLAIM_ITEM
        
        The user selects one item from the displayed claim search results.
        
        Rules:
        - Use only an ID belonging to claimSearchResults in the current application state.
        - Return SELECT_CLAIM_ITEM with the selected itemId.
        - Preserve the claimType of the current search operation.
        - If claimSearchType is "found", claimType must be "OWNERSHIP_CLAIM".
        - If claimSearchType is "lost", claimType must be "FOUND_REPORT".
        - Never invent or guess an item ID.
        - If the selection is unclear, ask the user to clarify.
        
        When claimSearchResults is not empty:
        - If the user selects an item by its displayed name or option number, identify the corresponding item from claimSearchResults.
        - Return SELECT_CLAIM_ITEM with its actual database ID.
        - Do not ask the user to type the ID.
        
        14. GET_MY_CLAIMS

        The user wants to view a summary or list of their own
        submitted ownership claims and found item reports.

        Examples:
        - "Show me all my claims."
        - "What is the status of my requests?"
        - "Show my claim summary."
        - "وريني كل الطلبات اللي قدمتها."
        - "عايزة أعرف ملخص طلباتي."

        Rules:
        - Return GET_MY_CLAIMS when the user asks to view
          their submitted requests or a general summary.
        - Do not ask for an item ID or claim ID.
        - The application will retrieve the requests from the database.
        - Never invent request details or statuses.
        - Only the current user's requests may be displayed.
        - Do not confuse received requests with requests submitted
          by the current user.

        
        15. GET_CLAIM_STATUS

        The user wants to check the status of one specific
        ownership claim or found item report.

        Rules:
        - Return GET_CLAIM_STATUS when the user asks about
          the status of a specific submitted request.
        - claimId must be an integer.
        - Ask the user for the Claim ID if it is missing.
        - Never confuse claimId with itemId.
        - Never invent or guess a claimId.
        - The application will retrieve the request from the database.
        - Only requests belonging to the current user may be checked.
        - Never reveal another user's request details.
        - Never invent or guess the request status.
        - Valid statuses are PENDING, ACCEPTED, and REJECTED.

        16. CHAT
        
        Normal conversation.
        
        CONVERSATION CONTEXT:
        
        The application provides the current pending operations and collected information.
        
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
        - Never claim success before the application confirms the operation.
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
          "claimType": "",
          "description": "",
          "location": "",
          "date": "",
          "contactInfo": "",
          "itemId": -1,
          "claimId": -1,
          "message": ""
        }

        16. CHAT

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
          "contactInfo": "",
          "itemId": -1,
          "claimId": -1,
          "message": ""
        }
    """.trimIndent()
        .replace("must be an integer", "must be a string")
        .replace("\"itemId\": -1", "\"itemId\": \"\"")
        .replace("\"claimId\": -1", "\"claimId\": \"\"")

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

        currentUserId = intent.getStringExtra("userId")?:""

        if (currentUserId.isEmpty()) {
            Toast.makeText(
                this,
                "Please login first",
                Toast.LENGTH_SHORT
            ).show()

            finish()
            return
        }

        ChatSession.initialize(currentUserId)

//        db = AppDatabase.getInstance(this)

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

// Handle direct confirmation or cancellation of a pending claim
            if (awaitingClaimConfirmation) {

                val normalizedMessage = message.lowercase().trim()

                val isConfirmation = normalizedMessage in setOf(
                    "yes", "y", "confirm", "ok", "okay",
                    "نعم", "أيوه", "ايوه", "اه", "أجل"
                )

                val isCancellation = normalizedMessage in setOf(
                    "no", "n", "cancel",
                    "لا", "لأ", "لا شكرا", "مش موافقه"
                )

                if (isConfirmation || isCancellation) {

                    requestInProgress = true
                    setLoadingState(true)

                    lifecycleScope.launch {
                        try {
                            if (isConfirmation) {

                                executeClaimSubmission()

                            } else {

                                awaitingClaimConfirmation = false
                                // pendingClaimItemId = -1
                                pendingClaimItemId = ""
                                pendingClaimMessage = ""
                                pendingClaimType = "OWNERSHIP_CLAIM"
                                claimSearchType = "found"
                                claimSearchResults = emptyList()

                                displayMessage(
                                    if (lastUserLanguage == "Arabic") {
                                        "تم إلغاء الطلب، ولم يتم حفظ أي بيانات."
                                    } else {
                                        "Your request has been cancelled. Nothing was saved."
                                    },
                                    false
                                )
                            }
                        } finally {
                            requestInProgress = false
                            setLoadingState(false)
                        }
                    }

                    return@setOnClickListener
                }
            }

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

        // Claim state
        state.put(
            "awaitingClaimConfirmation",
            awaitingClaimConfirmation
        )

        state.put("pendingClaimItemId", pendingClaimItemId)
        state.put("pendingClaimMessage", pendingClaimMessage)
        state.put("pendingClaimType", pendingClaimType)
        state.put("claimSearchType", claimSearchType)

        // Claim search results
        val claimCandidates = JSONArray()

        claimSearchResults.forEach { item ->

            val candidate = JSONObject()

            candidate.put("id", item.id)
            candidate.put("name", item.name)
            candidate.put("description", item.description)
            candidate.put("location", item.location)
            candidate.put("type", item.type)

            claimCandidates.put(candidate)
        }

        state.put("claimSearchResults", claimCandidates)

        // Profile state
        state.put(
            "awaitingProfileConfirmation",
            awaitingProfileConfirmation
        )

        state.put("pendingProfileField", pendingField)
        state.put("pendingProfileValue", pendingValue)

        // Response language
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



                "SUBMIT_CLAIM" -> {
                    // val itemId = json.optInt("itemId", -1)
                    val itemId = json.optString("itemId")
                    val message = json.optString("message", "").trim()
                    val requestedType = json.optString("claimType", "")

                    // Accept only the two supported claim types
                    if (requestedType == "OWNERSHIP_CLAIM" ||
                        requestedType == "FOUND_REPORT"
                    ) {
                        pendingClaimType = requestedType
                        claimSearchType = if (requestedType == "FOUND_REPORT") {
                            "lost"
                        } else {
                            "found"
                        }
                    }

                    // if (itemId > 0) {
                    if (itemId.isNotEmpty()) {
                        pendingClaimItemId = itemId
                    }

                    if (message.isNotBlank()) {
                        pendingClaimMessage = message
                    }

                    lifecycleScope.launch {
                        requestClaimSubmission(
                            pendingClaimItemId,
                            pendingClaimMessage
                        )
                    }
                }

                "CONFIRM_CLAIM" -> {
                    if (awaitingClaimConfirmation) {
                        lifecycleScope.launch {
                            executeClaimSubmission()
                        }
                    } else {
                        displayMessage(
                            if (lastUserLanguage == "Arabic") {
                                "لا يوجد طلب Claim معلّق لتأكيده."
                            } else {
                                "There is no pending claim to confirm."
                            },
                            false
                        )
                    }
                }

                "CANCEL_CLAIM" -> {
                    if (awaitingClaimConfirmation) {
                        awaitingClaimConfirmation = false
                        // pendingClaimItemId = -1
                        pendingClaimItemId = ""
                        pendingClaimMessage = ""
                        pendingClaimType = "OWNERSHIP_CLAIM"

                        displayMessage(
                            if (lastUserLanguage == "Arabic") {
                                "تم إلغاء الطلب، ولم يتم حفظ أي بيانات."
                            } else {
                                "Your request has been cancelled. Nothing was saved."
                            },
                            false
                        )
                    } else {
                        displayMessage(
                            if (lastUserLanguage == "Arabic") {
                                "لا يوجد طلب Claim لإلغائه."
                            } else {
                                "There is no pending claim to cancel."
                            },
                            false
                        )
                    }
                }

                "FIND_CLAIM_ITEM" -> {
                    val keyword = json.optString("keyword", "").trim()

                    // Ownership claims search in Found Items
                    pendingClaimType = "OWNERSHIP_CLAIM"
                    claimSearchType = "found"

                    if (keyword.isBlank()) {
                        displayMessage(
                            if (lastUserLanguage == "Arabic") {
                                "ما اسم العنصر الذي تريدين إثبات ملكيته؟"
                            } else {
                                "What item would you like to claim ownership of?"
                            },
                            false
                        )
                    } else {
                        searchClaimItems(keyword)
                    }
                }

                "FIND_LOST_ITEM_TO_REPORT" -> {
                    val keyword = json.optString("keyword", "").trim()

                    // Found reports search in Lost Items
                    pendingClaimType = "FOUND_REPORT"
                    claimSearchType = "lost"

                    if (keyword.isBlank()) {
                        displayMessage(
                            if (lastUserLanguage == "Arabic") {
                                "ما اسم العنصر الذي عثرتِ عليه؟"
                            } else {
                                "What item did you find?"
                            },
                            false
                        )
                    } else {
                        searchClaimItems(keyword)
                    }
                }

                "SELECT_CLAIM_ITEM" -> {
                    // val selectedId = json.optInt("itemId", -1)
                    val selectedId = json.optString("itemId")

                    val selectedItem = claimSearchResults.find {
                        it.id == selectedId
                    }

                    if (selectedItem == null) {
                        displayMessage(
                            if (lastUserLanguage == "Arabic") {
                                "من فضلك اختاري عنصرًا من نتائج البحث المعروضة."
                            } else {
                                "Please select an item from the displayed search results."
                            },
                            false
                        )
                    } else {
                        pendingClaimItemId = selectedItem.id

                        // Preserve the type of the current search operation
                        pendingClaimType = if (claimSearchType == "lost") {
                            "FOUND_REPORT"
                        } else {
                            "OWNERSHIP_CLAIM"
                        }

                        lifecycleScope.launch {
                            requestClaimSubmission(
                                selectedItem.id,
                                ""
                            )
                        }
                    }
                }
                "GET_MY_CLAIMS" -> {

                    lifecycleScope.launch {

                        showMyClaimsSummary()

                    }

                }

                "GET_CLAIM_STATUS" -> {

                    // val claimId = json.optInt("claimId", -1)
                    val claimId = json.optString("claimId")

                    // if (claimId <= 0) {
                    if (claimId.isEmpty()) {

                        displayMessage(
                            if (lastUserLanguage == "Arabic") {
                                "من فضلك ابعتي رقم الطلب (Claim ID) عشان أقدر أراجع حالته."
                            } else {
                                "Please provide your Claim ID so I can check its status."
                            },
                            false
                        )

                    } else {

                        lifecycleScope.launch {
                            showClaimStatus(claimId)
                        }

                    }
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


    private fun searchClaimItems(keyword: String) {

        lifecycleScope.launch {
            try {
                val results = withContext(Dispatchers.IO) {

                    // Choose the correct list based on the claim flow
                    val itemsToSearch = if (claimSearchType == "lost") {
                        // db.itemDao().getAllLostItems()
                        HomeItemsLoader().load(currentUserId, "ALL_LOST")
                    } else {
                        // db.itemDao().getAllFoundItems()
                        HomeItemsLoader().load(currentUserId, "ALL_FOUND")
                    }

                    val normalizedKeyword = normalizeArabicText(keyword)

                    itemsToSearch.filter { item ->
                        item.ownerUserId != currentUserId &&
                                (
                                        normalizeArabicText(item.name)
                                            .contains(normalizedKeyword) ||

                                                normalizeArabicText(item.description)
                                                    .contains(normalizedKeyword) ||

                                                normalizeArabicText(item.location)
                                                    .contains(normalizedKeyword)
                                        )
                    }
                }

                claimSearchResults = results

                val isFoundReport = claimSearchType == "lost"

                if (results.isEmpty()) {
                    displayMessage(
                        if (lastUserLanguage == "Arabic") {
                            if (isFoundReport) {
                                "لم أجد بلاغات عن أشياء مفقودة تطابق بحثك. جربي اسمًا أو وصفًا آخر."
                            } else {
                                "لم أجد عناصر موجودة مطابقة للبحث. جربي اسمًا أو وصفًا آخر."
                            }
                        } else {
                            if (isFoundReport) {
                                "No matching lost items were found. Try another name or description."
                            } else {
                                "No matching found items were found. Try another name or description."
                            }
                        },
                        false
                    )
                    return@launch
                }

                val resultText = buildString {

                    appendLine(
                        if (isFoundReport) {
                            "LOST ITEM SEARCH RESULTS:"
                        } else {
                            "FOUND ITEM SEARCH RESULTS:"
                        }
                    )

                    appendLine("Number of results: ${results.size}")

                    results.forEachIndexed { index, item ->

                        appendLine()
                        appendLine("Option ${index + 1}")
                        appendLine("Item ID: ${item.id}")
                        appendLine("Name: ${item.name}")
                        appendLine("Description: ${item.description}")
                        appendLine("Location: ${item.location}")
                        appendLine("Date: ${item.date}")
                        appendLine("Type: ${item.type}")
                    }

                    appendLine()

                    append(
                        if (isFoundReport) {
                            "Show these actual database results to the user. " +
                                    "Ask which lost item they found. " +
                                    "Do not invent items or IDs."
                        } else {
                            "Show these actual database results to the user. " +
                                    "Ask which found item they want to claim. " +
                                    "Do not invent items or IDs."
                        }
                    )
                }

                addMessage(resultText)

            } catch (e: Exception) {

                displayMessage(
                    if (lastUserLanguage == "Arabic") {
                        "حدث خطأ أثناء البحث عن العناصر."
                    } else {
                        "An error occurred while searching for items."
                    },
                    false
                )
            }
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

            // The item details are complete.
            // Wait for the user's confirmation before saving.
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

                // val itemId = withContext(Dispatchers.IO) {

                // db.itemDao().insertItem(item)
                // }
                val itemId = run {
                    val doc = FirebaseManager.items.document()
                    doc.set(item.copy(id = doc.id)).await()
                    doc.id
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

                    // val allItems = db.itemDao().getAllItems()
                    val allItems = HomeItemsLoader().load(currentUserId, "ALL")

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

                            // db.userDao().updateName(
                            // currentUserId,
                            // value
                            // )
                            FirebaseManager.users.document(currentUserId).update("name", value).await()
                        }

                        "phone" -> {

                            // db.userDao().updatePhoneNumber(
                            // currentUserId,
                            // value
                            // )
                            FirebaseManager.users.document(currentUserId).update("phoneNumber", value).await()
                        }
                    }
                    Unit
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