package com.example.core

import android.content.Context
import android.util.Log
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest

object FcmTokenManager {
    private const val TAG = "FcmTokenManager"
    private const val PREFS_NAME = "fahr_driver_fcm_prefs"
    private const val KEY_LAST_TOKEN_ID = "last_token_id"

    fun sha256Prefix(token: String, length: Int = 32): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(token.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }
        return hex.take(length)
    }

    suspend fun syncCurrentToken(
        context: Context,
        db: FirebaseFirestore,
        uid: String
    ): Result<Unit> = try {
        val token = FirebaseMessaging.getInstance().token.await()
        saveTokenForUser(context, db, uid, token)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "Unable to sync FCM token: ${e.message}")
        Result.failure(e)
    }

    suspend fun saveTokenForUser(
        context: Context,
        db: FirebaseFirestore,
        uid: String,
        token: String
    ): Result<Unit> {
        val cleanToken = token.trim()
        if (uid.isBlank() || cleanToken.isEmpty()) {
            return Result.success(Unit)
        }
        val tokenId = sha256Prefix(cleanToken)
        return try {
            val payload = hashMapOf<String, Any>(
                "token" to cleanToken,
                "app" to "driver",
                "platform" to "android",
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users")
                .document(uid)
                .collection("fcm_tokens")
                .document(tokenId)
                .set(payload)
                .await()
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_LAST_TOKEN_ID, tokenId)
                .apply()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid/fcm_tokens/$tokenId")
            Result.failure(e)
        }
    }

    suspend fun deleteCurrentToken(
        context: Context,
        db: FirebaseFirestore,
        uid: String
    ) {
        if (uid.isBlank()) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cachedId = prefs.getString(KEY_LAST_TOKEN_ID, null)
        val tokenIds = linkedSetOf<String>()
        if (!cachedId.isNullOrBlank()) tokenIds.add(cachedId)

        try {
            val liveToken = FirebaseMessaging.getInstance().token.await()
            if (liveToken.isNotBlank()) {
                tokenIds.add(sha256Prefix(liveToken.trim()))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Could not fetch current FCM token for cleanup: ${e.message}")
        }

        tokenIds.forEach { tokenId ->
            try {
                db.collection("users")
                    .document(uid)
                    .collection("fcm_tokens")
                    .document(tokenId)
                    .delete()
                    .await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Failed to delete FCM token $tokenId: ${e.message}")
            }
        }
        prefs.edit().remove(KEY_LAST_TOKEN_ID).apply()
    }
}
