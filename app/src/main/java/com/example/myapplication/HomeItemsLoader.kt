package com.example.myapplication

import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import kotlinx.coroutines.tasks.await

class HomeItemsLoader {

    suspend fun load(userId: String, filterType: String, searchText: String = ""): List<Items> {
        val query = searchText.trim()
        val snapshot = buildRequest(userId, filterType, query).get().await()
        return toItems(snapshot, query, userId, filterType)
    }

    fun listen(
        userId: String,
        filterType: String,
        searchText: String,
        onResult: (List<Items>) -> Unit,
        onError: (Exception) -> Unit
    ): ListenerRegistration {
        val query = searchText.trim()

        return buildRequest(userId, filterType, query).addSnapshotListener { snapshot, error ->
            if (error != null) onError(error)
            else if (snapshot != null) onResult(toItems(snapshot, query, userId, filterType))
        }
    }

    private fun buildRequest(userId: String, filterType: String, query: String): Query {
        val items = FirebaseManager.items

        return if (query.isNotEmpty()) items else when (filterType) {
            "MY_LOST" -> items.whereEqualTo("ownerUserId", userId).whereEqualTo("type", "lost")
            "MY_FOUND" -> items.whereEqualTo("ownerUserId", userId).whereEqualTo("type", "found")
            "ALL_FOUND" -> items.whereEqualTo("type", "found")
            "ALL_LOST" -> items.whereEqualTo("type", "lost")
            else -> items
        }
    }

    private fun toItems(
        snapshot: QuerySnapshot,
        query: String,
        userId: String,
        filterType: String
    ): List<Items> {
        val isMyList = filterType == "MY_LOST" || filterType == "MY_FOUND"

        return snapshot.documents
            .filter {
                it.getBoolean("resolved") != true ||
                        (isMyList && it.getString("ownerUserId") == userId)
            }
            .mapNotNull { it.toObject(Items::class.java)?.copy(id = it.id) }
            .filter {
                it.name.contains(query, true) ||
                        it.description.contains(query, true) ||
                        it.location.contains(query, true)
            }
    }
}