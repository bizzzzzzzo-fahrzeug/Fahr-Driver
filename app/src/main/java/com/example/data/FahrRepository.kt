package com.example.data

import com.example.core.AppLanguage
import com.example.core.GeoPoint
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale

class RideAlreadyTakenException : Exception("Ride already assigned or unavailable")

class FahrRepository(
    private val db: FirebaseFirestore,
    private val functions: FirebaseFunctions = FirebaseFunctions.getInstance(FUNCTIONS_REGION)
) {
    private val auth = Firebase.auth

    companion object {
        const val FUNCTIONS_REGION = "europe-west1"
    }

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun observeAppFeatures(): Flow<AppFeatures> = flow {
        val uid = requireUserId()
        val path = "config/app_features"
        emitAll(
            db.document(path)
                .snapshots()
                .map { snapshot -> AppFeatures.fromSnapshot(snapshot) }
                .catch { error ->
                    val firestoreError = unwrapFirestoreError(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeDriverProfile(uid: String): Flow<DriverProfile?> = flow {
        val activeUid = requireUserId()
        require(uid.isNotBlank() && uid == activeUid) { "UID mismatch" }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot -> DriverProfile.fromSnapshot(snapshot) }
                .catch { error ->
                    val firestoreError = unwrapFirestoreError(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == activeUid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureDriverProfileExists(
        uid: String,
        displayName: String,
        email: String
    ): Result<Unit> {
        val path = "users/$uid"
        return try {
            val activeUid = requireUserId()
            require(uid == activeUid) { "UID mismatch" }
            val ref = db.collection("users").document(uid)
            val snap = ref.get().await()
            if (!snap.exists()) {
                val initial = hashMapOf<String, Any>(
                    "fullName" to displayName.trim().ifBlank { "Fahr Partner" }.take(80),
                    "email" to email.trim(),
                    "car" to "",
                    "plate" to "",
                    "vehicleKind" to VehicleKind.TAXI.wireValue,
                    "driverApproved" to false,
                    "driverApprovalStatus" to ApprovalStatus.NONE.wireValue,
                    "online" to false,
                    "returningToBase" to false,
                    "preferredLang" to AppLanguage.DE.code,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(initial).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    /**
     * Sync user's preferred language ("de" | "en") to users/{uid}.preferredLang.
     */
    suspend fun updatePreferredLanguage(language: AppLanguage): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "users/$uid"
        return try {
            db.document(path).update(
                mapOf(
                    "preferredLang" to language.code,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Two-stage deletion callable (App Check enforced on backend).
     */
    suspend fun requestAccountDeletion(): Result<Unit> = try {
        requireUserId()
        functions
            .getHttpsCallable("requestAccountDeletion")
            .call()
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * Restore a pending-deletion account via callable in europe-west1.
     */
    suspend fun restoreAccount(): Result<Unit> = try {
        requireUserId()
        functions
            .getHttpsCallable("restoreAccount")
            .call()
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * Driver-side pre-boarding cancellation via callable in europe-west1.
     * Never writes cancelledByRole or cancelReason directly from the client.
     */
    suspend fun cancelRideByDriver(
        rideId: String,
        reason: DriverCancelReason
    ): Result<Unit> = try {
        requireUserId()
        val data = hashMapOf(
            "rideId" to rideId,
            "reason" to reason.wireValue
        )
        functions
            .getHttpsCallable("cancelRideByDriver")
            .call(data)
            .await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * Exact verification update allowlist (never touches driverApproved, approvalNote, approvalReviewedAt).
     */
    suspend fun submitVerification(
        fullName: String,
        phone: String,
        car: String,
        plate: String,
        vehicleKind: String,
        homeBase: String,
        pScheinNumber: String,
        pScheinExpiry: String,
        concessionNumber: String,
        ordnungsnummer: String,
        driverApproved: Boolean = false
    ): Result<Unit> {
        if (driverApproved) {
            return Result.failure(IllegalStateException("Approved driver fields are locked until an admin revokes approval."))
        }
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "users/$uid"
        return try {
            val payload = hashMapOf<String, Any>(
                "fullName" to fullName.trim().take(80),
                "phone" to phone.trim().take(40),
                "car" to car.trim().take(80),
                "plate" to plate.trim().uppercase(Locale.ROOT).take(24),
                "vehicleKind" to VehicleKind.fromWire(vehicleKind).wireValue,
                "homeBase" to homeBase.trim().take(140),
                "pScheinNumber" to pScheinNumber.trim().take(64),
                "pScheinExpiry" to pScheinExpiry.trim().take(32),
                "concessionNumber" to concessionNumber.trim().take(64),
                "ordnungsnummer" to ordnungsnummer.trim().take(32),
                "driverApprovalStatus" to ApprovalStatus.PENDING.wireValue,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.document(path).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Exact online/presence update allowlist.
     */
    suspend fun updatePresence(
        driverApproved: Boolean,
        online: Boolean,
        returningToBase: Boolean,
        location: GeoPoint?
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val safeOnline = if (driverApproved) online else false
        val path = "users/$uid"
        return try {
            val payload = hashMapOf<String, Any>(
                "online" to safeOnline,
                "returningToBase" to (safeOnline && returningToBase),
                "driverSeenAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (location != null) {
                payload["driverLat"] = location.lat
                payload["driverLng"] = location.lng
            }
            db.document(path).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Exact profile update allowlist.
     */
    suspend fun updateProfile(
        fullName: String,
        phone: String,
        car: String,
        plate: String,
        vehicleKind: String,
        homeBase: String,
        homeBaseLat: Double?,
        homeBaseLng: Double?,
        ordnungsnummer: String,
        driverApproved: Boolean = false
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "users/$uid"
        return try {
            val payload = mutableMapOf<String, Any>(
                "fullName" to fullName.trim().take(80),
                "phone" to phone.trim().take(40),
                "homeBase" to homeBase.trim().take(140),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!driverApproved) {
                payload["car"] = car.trim().take(80)
                payload["plate"] = plate.trim().uppercase(Locale.ROOT).take(24)
                payload["vehicleKind"] = VehicleKind.fromWire(vehicleKind).wireValue
                payload["ordnungsnummer"] = ordnungsnummer.trim().take(32)
            }
            if (homeBaseLat != null && homeBaseLng != null) {
                payload["homeBaseLat"] = homeBaseLat
                payload["homeBaseLng"] = homeBaseLng
            }
            db.document(path).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Open requested rides query — MUST only be called when driverApproved == true.
     * Excludes riderId == uid and declinedBy containing uid client-side.
     */
    fun observeOpenRequests(uid: String): Flow<List<Ride>> = flow {
        val activeUid = requireUserId()
        require(uid == activeUid) { "UID mismatch" }
        val path = "rides"
        emitAll(
            db.collection(path)
                .whereEqualTo("status", RideStatus.REQUESTED.wireValue)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents
                        .map { Ride.fromSnapshot(it) }
                        .filter { ride ->
                            ride.riderId != uid && !ride.declinedBy.contains(uid)
                        }
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreError(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == activeUid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    /**
     * Driver's own rides query (active + completed + cancelled history).
     */
    fun observeDriverRides(uid: String): Flow<List<Ride>> = flow {
        val activeUid = requireUserId()
        require(uid == activeUid) { "UID mismatch" }
        val path = "rides"
        emitAll(
            db.collection(path)
                .whereEqualTo("driverId", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.map { Ride.fromSnapshot(it) }
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreError(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == activeUid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    /**
     * Accept ride inside a Firestore transaction with exact field allowlist.
     * H5: driverRating is server-only and MUST NEVER be written by the client.
     * Verifies driverApproved == true, online == true, and ride.kind == profile.vehicleKind.
     */
    suspend fun acceptRide(
        rideId: String,
        driver: DriverProfile,
        driverLocation: GeoPoint
    ): Result<Unit> {
        val path = "rides/$rideId"
        return try {
            val uid = requireUserId()
            require(driver.driverApproved) { "Driver must be approved to accept rides." }
            require(driver.online) { "Driver must be online to accept rides." }
            val rideRef = db.collection("rides").document(rideId)

            db.runTransaction { tx ->
                val snap: DocumentSnapshot = tx.get(rideRef)
                if (!snap.exists()) {
                    throw RideAlreadyTakenException()
                }
                val currentStatus = snap.getString("status")
                val currentDriverId = snap.getString("driverId")
                val riderId = snap.getString("riderId")
                val rideKind = VehicleKind.fromWire(snap.getString("kind"))
                if (currentStatus != RideStatus.REQUESTED.wireValue ||
                    currentDriverId != null ||
                    riderId == uid
                ) {
                    throw RideAlreadyTakenException()
                }
                if (rideKind != driver.vehicleKindEnum) {
                    throw IllegalStateException("Ride tier does not match driver vehicle tier.")
                }

                val update = hashMapOf<String, Any>(
                    "status" to RideStatus.ACCEPTED.wireValue,
                    "driverId" to uid,
                    "driverName" to driver.fullName.take(80),
                    "driverCar" to driver.car.take(80),
                    "driverPlate" to driver.plate.take(24),
                    "driverLat" to driverLocation.lat,
                    "driverLng" to driverLocation.lng,
                    "acceptedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                tx.update(rideRef, update)
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Decline ride: updates ONLY declinedBy and updatedAt.
     */
    suspend fun declineRide(rideId: String): Result<Unit> {
        val path = "rides/$rideId"
        return try {
            val uid = requireUserId()
            db.document(path).update(
                mapOf(
                    "declinedBy" to FieldValue.arrayUnion(uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Live GPS during accepted/onboard ride: updates ONLY driverLat, driverLng, updatedAt.
     */
    suspend fun updateRideDriverLocation(rideId: String, location: GeoPoint): Result<Unit> {
        val path = "rides/$rideId"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "driverLat" to location.lat,
                    "driverLng" to location.lng,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Mark passenger onboard (accepted -> onboard): updates ONLY status, pickedUpAt, updatedAt.
     */
    suspend fun markPassengerOnboard(rideId: String): Result<Unit> {
        val path = "rides/$rideId"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "status" to RideStatus.ONBOARD.wireValue,
                    "pickedUpAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Complete trip (onboard -> completed): updates ONLY status, completedAt, updatedAt.
     */
    suspend fun completeTrip(rideId: String): Result<Unit> {
        val path = "rides/$rideId"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "status" to RideStatus.COMPLETED.wireValue,
                    "completedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Real-time in-ride chat ordered by createdAt ascending.
     */
    fun observeRideMessages(rideId: String): Flow<List<RideMessage>> = flow {
        val uid = requireUserId()
        val path = "rides/$rideId/messages"
        emitAll(
            db.collection("rides").document(rideId).collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot -> snapshot.documents.map { RideMessage.fromSnapshot(it) } }
                .catch { error ->
                    val firestoreError = unwrapFirestoreError(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    /**
     * Send chat message with exact allowlist: senderId, senderRole ("driver"), senderName, text (1..500), createdAt.
     */
    suspend fun sendMessage(rideId: String, senderName: String, text: String): Result<Unit> {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || trimmed.length > 500) {
            return Result.failure(IllegalArgumentException("Message must be between 1 and 500 characters."))
        }
        val path = "rides/$rideId/messages"
        return try {
            val uid = requireUserId()
            val payload = hashMapOf<String, Any>(
                "senderId" to uid,
                "senderRole" to "driver",
                "senderName" to senderName.trim().ifBlank { "Fahrer" }.take(80),
                "text" to trimmed,
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("rides").document(rideId).collection("messages")
                .add(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private fun unwrapFirestoreError(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
}
