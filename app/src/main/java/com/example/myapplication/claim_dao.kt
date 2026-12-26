
package com.example.myapplication

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update

@Dao
interface claim_dao {
//
//    @Insert
//    suspend fun insertClaim(claim: Claim)
//
//    @Query("SELECT * FROM claims ORDER BY id DESC")
//    suspend fun getAllClaims(): List<Claim>
//
//    @Query("SELECT * FROM claims WHERE status = :status")
//    suspend fun getClaimsByStatus(status: String): List<Claim>
//
//    @Query("SELECT * FROM claims WHERE itemId = :itemId")
//    suspend fun getClaimsForItem(itemId: Int): List<Claim>
//
//    @Query("""
//            SELECT * FROM claims
//            WHERE claimantUserId = :userId
//            ORDER BY id DESC
//        """)
//    suspend fun getClaimsByUser(userId: Int): List<Claim>
//
//    @Query("SELECT * FROM claims WHERE id = :claimId")
//    suspend fun getClaimById(claimId: Int): Claim?
//
//    // Get all claims and found reports received by an item owner
//    @Query("""
//        SELECT claims.*
//        FROM claims
//        JOIN items ON claims.itemId = items.id
//        WHERE items.ownerUserId = :userId
//        ORDER BY claims.id DESC
//    """)
//    suspend fun getClaimsForOwner(userId: Int): List<Claim>
//
//    // Reject only other pending claims of the same type
//    @Query("""
//        UPDATE claims
//        SET status = 'REJECTED'
//        WHERE itemId = :itemId
//        AND claimType = :claimType
//        AND status = 'PENDING'
//        AND id != :claimId
//    """)
//    suspend fun rejectOther(
//        itemId: Int,
//        claimId: Int,
//        claimType: String
//    )
//
//    @Update
//    suspend fun updateClaim(claim: Claim)
//
//    @Query("UPDATE claims SET status = :status WHERE id = :claimId")
//    suspend fun updateClaimStatus(claimId: Int, status: String)
//
//    @Delete
//    suspend fun deleteClaim(claim: Claim)
//
//    // Check duplicate requests of the same type
//    @Query("""
//        SELECT * FROM claims
//        WHERE itemId = :itemId
//        AND claimantUserId = :userId
//        AND claimType = :claimType
//        LIMIT 1
//    """)
//    suspend fun getClaimByUserAndItem(
//        itemId: Int,
//        userId: Int,
//        claimType: String
//    ): Claim?
}
