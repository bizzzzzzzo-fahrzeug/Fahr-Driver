package com.example.data

import androidx.annotation.Keep
import com.example.core.GeoPoint
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.IgnoreExtraProperties

enum class VehicleKind(val wireValue: String) {
    TAXI("taxi"),
    FAHR("fahr"),
    GREEN("green"),
    XL("xl");

    companion object {
        fun fromWire(raw: String?): VehicleKind =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: TAXI
    }
}

enum class ApprovalStatus(val wireValue: String) {
    NONE("none"),
    PENDING("pending"),
    APPROVED("approved"),
    REJECTED("rejected");

    companion object {
        fun fromWire(raw: String?): ApprovalStatus =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: NONE
    }
}

enum class RideStatus(val wireValue: String) {
    REQUESTED("requested"),
    ACCEPTED("accepted"),
    ONBOARD("onboard"),
    COMPLETED("completed"),
    CANCELLED("cancelled");

    companion object {
        fun fromWire(raw: String?): RideStatus =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: REQUESTED
    }
}

enum class TariffMode(val wireValue: String) {
    METERED("metered"),
    FIXED("fixed"),
    AIRPORT_FLAT("airport_flat");

    companion object {
        fun fromWire(raw: String?): TariffMode =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: METERED
    }
}

enum class DriverCancelReason(val wireValue: String) {
    NO_SHOW("no_show"),
    VEHICLE_ISSUE("vehicle_issue"),
    UNREACHABLE("unreachable"),
    SAFETY("safety"),
    OTHER("other");

    companion object {
        fun fromWire(raw: String?): DriverCancelReason =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: OTHER
    }
}

@Keep
@IgnoreExtraProperties
data class AppFeatures(
    val taxiEnabled: Boolean = false,
    val mietwagenEnabled: Boolean = false,
    val greenEnabled: Boolean = false,
    val xlEnabled: Boolean = false,
    val rueckkehrpflichtEnabled: Boolean = true,
    val mindestentgeltEnabled: Boolean = false,
    val mindestentgeltCents: Long = 0L,
    val airportFlatRatesEnabled: Boolean = true,
    val cityId: String = "moenchengladbach"
) {
    fun enabledVehicleKinds(): List<VehicleKind> {
        val list = mutableListOf<VehicleKind>()
        if (taxiEnabled) list.add(VehicleKind.TAXI)
        if (mietwagenEnabled) list.add(VehicleKind.FAHR)
        if (greenEnabled) list.add(VehicleKind.GREEN)
        if (xlEnabled) list.add(VehicleKind.XL)
        return list
    }

    fun isKindEnabled(kind: VehicleKind): Boolean = when (kind) {
        VehicleKind.TAXI -> taxiEnabled
        VehicleKind.FAHR -> mietwagenEnabled
        VehicleKind.GREEN -> greenEnabled
        VehicleKind.XL -> xlEnabled
    }

    companion object {
        fun fromSnapshot(doc: DocumentSnapshot): AppFeatures {
            if (!doc.exists()) return AppFeatures()
            return AppFeatures(
                taxiEnabled = doc.getBoolean("taxiEnabled") ?: false,
                mietwagenEnabled = doc.getBoolean("mietwagenEnabled") ?: false,
                greenEnabled = doc.getBoolean("greenEnabled") ?: false,
                xlEnabled = doc.getBoolean("xlEnabled") ?: false,
                rueckkehrpflichtEnabled = doc.getBoolean("rueckkehrpflichtEnabled") ?: true,
                mindestentgeltEnabled = doc.getBoolean("mindestentgeltEnabled") ?: false,
                mindestentgeltCents = doc.safeLong("mindestentgeltCents"),
                airportFlatRatesEnabled = doc.getBoolean("airportFlatRatesEnabled") ?: true,
                cityId = doc.getString("cityId")?.ifBlank { "moenchengladbach" } ?: "moenchengladbach"
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class DriverProfile(
    val uid: String = "",
    val fullName: String = "",
    val email: String = "",
    val phone: String = "",
    val car: String = "",
    val plate: String = "",
    val vehicleKind: String = VehicleKind.TAXI.wireValue,
    val homeBase: String = "",
    val homeBaseLat: Double? = null,
    val homeBaseLng: Double? = null,
    val pScheinNumber: String = "",
    val pScheinExpiry: String = "",
    val concessionNumber: String = "",
    val ordnungsnummer: String = "",
    val driverApproved: Boolean = false,
    val driverApprovalStatus: String = ApprovalStatus.NONE.wireValue,
    val approvalNote: String = "",
    val approvalReviewedAt: Timestamp? = null,
    val online: Boolean = false,
    val returningToBase: Boolean = false,
    val driverLat: Double? = null,
    val driverLng: Double? = null,
    val driverSeenAt: Timestamp? = null,
    val accountStatus: String = "active",
    val purgeAfter: Timestamp? = null,
    val preferredLang: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val approvalStatusEnum: ApprovalStatus
        get() = if (driverApproved) ApprovalStatus.APPROVED else ApprovalStatus.fromWire(driverApprovalStatus)

    val vehicleKindEnum: VehicleKind
        get() = VehicleKind.fromWire(vehicleKind)

    val isMietwagen: Boolean
        get() = vehicleKindEnum == VehicleKind.FAHR ||
            vehicleKindEnum == VehicleKind.GREEN ||
            vehicleKindEnum == VehicleKind.XL

    val isPendingDeletion: Boolean
        get() = accountStatus.equals("pending_deletion", ignoreCase = true)

    companion object {
        fun fromSnapshot(doc: DocumentSnapshot): DriverProfile? {
            if (!doc.exists()) return null
            return DriverProfile(
                uid = doc.id,
                fullName = doc.getString("fullName") ?: "",
                email = doc.getString("email") ?: "",
                phone = doc.getString("phone") ?: "",
                car = doc.getString("car") ?: "",
                plate = doc.getString("plate") ?: "",
                vehicleKind = doc.getString("vehicleKind")?.ifBlank { "taxi" } ?: "taxi",
                homeBase = doc.getString("homeBase") ?: "",
                homeBaseLat = doc.safeDoubleOrNull("homeBaseLat"),
                homeBaseLng = doc.safeDoubleOrNull("homeBaseLng"),
                pScheinNumber = doc.getString("pScheinNumber") ?: "",
                pScheinExpiry = doc.getString("pScheinExpiry") ?: "",
                concessionNumber = doc.getString("concessionNumber") ?: "",
                ordnungsnummer = doc.getString("ordnungsnummer") ?: "",
                driverApproved = doc.getBoolean("driverApproved") ?: false,
                driverApprovalStatus = doc.getString("driverApprovalStatus")?.ifBlank { "none" } ?: "none",
                approvalNote = doc.getString("approvalNote") ?: "",
                approvalReviewedAt = doc.safeTimestamp("approvalReviewedAt"),
                online = doc.getBoolean("online") ?: false,
                returningToBase = doc.getBoolean("returningToBase") ?: false,
                driverLat = doc.safeDoubleOrNull("driverLat"),
                driverLng = doc.safeDoubleOrNull("driverLng"),
                driverSeenAt = doc.safeTimestamp("driverSeenAt"),
                accountStatus = doc.getString("accountStatus")?.ifBlank { "active" } ?: "active",
                purgeAfter = doc.safeTimestamp("purgeAfter"),
                preferredLang = doc.getString("preferredLang") ?: "",
                createdAt = doc.safeTimestamp("createdAt"),
                updatedAt = doc.safeTimestamp("updatedAt")
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class Ride(
    val id: String = "",
    val riderId: String = "",
    val riderName: String = "",
    val driverId: String? = null,
    val driverName: String = "",
    val driverCar: String = "",
    val driverPlate: String = "",
    val driverRating: String = "", // Server-only field; never written by client
    val driverLat: Double? = null,
    val driverLng: Double? = null,
    val status: String = RideStatus.REQUESTED.wireValue,
    val kind: String = VehicleKind.TAXI.wireValue,
    val tariffMode: String = TariffMode.METERED.wireValue,
    val nightTariff: Boolean = false,
    val pickupName: String = "",
    val pickupLat: Double = 0.0,
    val pickupLng: Double = 0.0,
    val destId: String = "",
    val destName: String = "",
    val destArea: String = "",
    val destLat: Double = 0.0,
    val destLng: Double = 0.0,
    val km: Double = 0.0,
    val minutes: Long = 0L,
    val cents: Long = 0L,
    val vatRate: Double = 0.07,
    val declinedBy: List<String> = emptyList(),
    val rating: Long = 0L,
    val createdAt: Timestamp? = null,
    val acceptedAt: Timestamp? = null,
    val pickedUpAt: Timestamp? = null,
    val completedAt: Timestamp? = null,
    val cancelledAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val statusEnum: RideStatus get() = RideStatus.fromWire(status)
    val kindEnum: VehicleKind get() = VehicleKind.fromWire(kind)
    val tariffModeEnum: TariffMode get() = TariffMode.fromWire(tariffMode)
    val pickupPoint: GeoPoint get() = GeoPoint(pickupLat, pickupLng)
    val destPoint: GeoPoint get() = GeoPoint(destLat, destLng)
    val vatPercent: Int get() = if (vatRate >= 0.15) 19 else 7

    companion object {
        fun fromSnapshot(doc: DocumentSnapshot): Ride {
            val rawDeclined = doc.get("declinedBy")
            val declinedList = if (rawDeclined is List<*>) {
                rawDeclined.filterIsInstance<String>()
            } else {
                emptyList()
            }
            // Safe String read for server-managed driverRating even if legacy doc stored a number
            val rawRating = doc.get("driverRating")
            val driverRatingStr = when (rawRating) {
                is String -> rawRating
                is Number -> String.format(java.util.Locale.GERMAN, "%.2f", rawRating.toDouble())
                else -> ""
            }
            return Ride(
                id = doc.id,
                riderId = doc.getString("riderId") ?: "",
                riderName = doc.getString("riderName") ?: "",
                driverId = doc.getString("driverId"),
                driverName = doc.getString("driverName") ?: "",
                driverCar = doc.getString("driverCar") ?: "",
                driverPlate = doc.getString("driverPlate") ?: "",
                driverRating = driverRatingStr,
                driverLat = doc.safeDoubleOrNull("driverLat"),
                driverLng = doc.safeDoubleOrNull("driverLng"),
                status = doc.getString("status")?.ifBlank { "requested" } ?: "requested",
                kind = doc.getString("kind")?.ifBlank { "taxi" } ?: "taxi",
                tariffMode = doc.getString("tariffMode")?.ifBlank { "metered" } ?: "metered",
                nightTariff = doc.getBoolean("nightTariff") ?: false,
                pickupName = doc.getString("pickupName") ?: "",
                pickupLat = doc.safeDoubleOrNull("pickupLat") ?: 0.0,
                pickupLng = doc.safeDoubleOrNull("pickupLng") ?: 0.0,
                destId = doc.getString("destId") ?: "",
                destName = doc.getString("destName") ?: "",
                destArea = doc.getString("destArea") ?: "",
                destLat = doc.safeDoubleOrNull("destLat") ?: 0.0,
                destLng = doc.safeDoubleOrNull("destLng") ?: 0.0,
                km = doc.safeDoubleOrNull("km") ?: 0.0,
                minutes = doc.safeLong("minutes"),
                cents = doc.safeLong("cents"),
                vatRate = doc.safeDoubleOrNull("vatRate") ?: 0.07,
                declinedBy = declinedList,
                rating = doc.safeLong("rating").coerceIn(0L, 5L),
                createdAt = doc.safeTimestamp("createdAt"),
                acceptedAt = doc.safeTimestamp("acceptedAt"),
                pickedUpAt = doc.safeTimestamp("pickedUpAt"),
                completedAt = doc.safeTimestamp("completedAt"),
                cancelledAt = doc.safeTimestamp("cancelledAt"),
                updatedAt = doc.safeTimestamp("updatedAt")
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class RideMessage(
    val id: String = "",
    val senderId: String = "",
    val senderRole: String = "driver",
    val senderName: String = "",
    val text: String = "",
    val createdAt: Timestamp? = null
) {
    companion object {
        fun fromSnapshot(doc: DocumentSnapshot): RideMessage = RideMessage(
            id = doc.id,
            senderId = doc.getString("senderId") ?: "",
            senderRole = doc.getString("senderRole") ?: "rider",
            senderName = doc.getString("senderName") ?: "",
            text = doc.getString("text") ?: "",
            createdAt = doc.safeTimestamp("createdAt")
        )
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

private fun DocumentSnapshot.safeLong(field: String): Long =
    (get(field) as? Number)?.toLong() ?: 0L

private fun DocumentSnapshot.safeDoubleOrNull(field: String): Double? =
    (get(field) as? Number)?.toDouble()

private fun DocumentSnapshot.safeTimestamp(field: String): Timestamp? =
    getTimestamp(field, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
