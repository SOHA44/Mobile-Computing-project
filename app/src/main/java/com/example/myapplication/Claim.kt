package com.example.myapplication

data class Claim(
    val id: String = "",
    val itemId: String = "",
    val ownerUserId: String = "",
    val claimantUserId: String = "",
    val claimantName: String = "",
    val message: String = "",
    val status: String = "PENDING",
    val claimType: String = "OWNERSHIP_CLAIM"
)