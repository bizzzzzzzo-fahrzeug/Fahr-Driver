package com.example.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AppLanguage
import com.example.core.DriverLocationService
import com.example.core.FcmTokenManager
import com.example.core.GeoPoint
import com.example.core.GeoUtils
import com.example.core.LocationTracker
import com.example.core.MapboxDirectionsClient
import com.example.core.PinnedCoordinate
import com.example.core.RouteResult
import com.example.core.stringsFor
import com.example.data.AppFeatures
import com.example.data.DriverCancelReason
import com.example.data.DriverProfile
import com.example.data.FahrRepository
import com.example.data.Ride
import com.example.data.RideAlreadyTakenException
import com.example.data.RideMessage
import com.example.data.RideStatus
import com.example.data.VehicleKind
import com.example.ui.earnings.EarningsSummary
import com.google.firebase.firestore.FirebaseFirestore
import kotlin.math.roundToLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.Calendar

data class DriverUiState(
    val isLoadingProfile: Boolean = true,
    val profile: DriverProfile? = null,
    val features: AppFeatures = AppFeatures(),
    val driverLocation: GeoPoint = GeoUtils.DEFAULT_MOENCHENGLADBACH,
    val driverBearing: Float = 0f,
    val hasLocationPermission: Boolean = false,
    val nearbyRides: List<Ride> = emptyList(),
    val showAllAreas: Boolean = false,
    val within8KmCount: Int = 0,
    val outside8KmCount: Int = 0,
    val pinnedCoords: Map<String, PinnedCoordinate> = emptyMap(),
    val selectedRideId: String? = null,
    val activeRide: Ride? = null,
    val completedRides: List<Ride> = emptyList(),
    val earnings: EarningsSummary = EarningsSummary(),
    val approachRoute: RouteResult? = null,
    val bookedRoute: RouteResult? = null,
    val chatMessages: List<RideMessage> = emptyList(),
    val fitNonce: Int = 0,
    val isActionInFlight: Boolean = false,
    val isSendingMessage: Boolean = false,
    val errorMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class FahrDriverViewModel(
    private val appContext: Context,
    private val db: FirebaseFirestore,
    private val uid: String,
    private val displayName: String,
    private val email: String,
    private val repository: FahrRepository,
    private val locationTracker: LocationTracker,
    private val directionsClient: MapboxDirectionsClient,
    private val languageProvider: () -> AppLanguage
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        DriverUiState(hasLocationPermission = locationTracker.hasLocationPermission())
    )
    val uiState: StateFlow<DriverUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private var locationJob: Job? = null
    private var routeFetchJob: Job? = null
    private var lastBroadcastTimeMs: Long = 0L
    private var lastBroadcastPoint: GeoPoint? = null
    private var lastRoutedKey: String? = null
    private var lastPreferredLangSynced: String? = null
    private var lastFgsSignature: String? = null
    private var allRawOpenRides: List<Ride> = emptyList()

    init {
        viewModelScope.launch {
            kotlinx.coroutines.delay(150L)
            launch {
                repository.ensureDriverProfileExists(uid, displayName, email)
                val initialLang = languageProvider()
                repository.updatePreferredLanguage(initialLang)
                lastPreferredLangSynced = initialLang.code
            }
            launch { FcmTokenManager.syncCurrentToken(appContext, db, uid) }
            observeFeatures()
            observeProfile()
            observeDriverRides()
            observeApprovedOpenRequests()
            observeActiveRideChat()
            if (locationTracker.hasLocationPermission()) {
                startLocationUpdates()
            }
        }
    }

    private fun strings() = stringsFor(languageProvider())

    private fun observeFeatures() {
        viewModelScope.launch {
            repository.observeAppFeatures()
                .catch { e ->
                    if (e is CancellationException) throw e
                    emit(AppFeatures())
                }
                .collect { features ->
                    val current = _uiState.value
                    val updatedLoc = if (!current.hasLocationPermission &&
                        current.driverLocation == GeoUtils.DEFAULT_MOENCHENGLADBACH
                    ) {
                        GeoUtils.cityDefaultCenter(features.cityId)
                    } else {
                        current.driverLocation
                    }
                    _uiState.value = current.copy(
                        features = features,
                        driverLocation = updatedLoc
                    )
                    enforceTierOfflineGuard()
                    recomputeNearbyAndRoutes(forceFit = false)
                }
        }
    }

    private fun observeProfile() {
        viewModelScope.launch {
            repository.observeDriverProfile(uid)
                .catch { e ->
                    if (e is CancellationException) throw e
                    _uiState.value = _uiState.value.copy(
                        isLoadingProfile = false,
                        errorMessage = e.localizedMessage ?: strings().genericError
                    )
                }
                .collect { profile ->
                    val prev = _uiState.value
                    val fallbackLoc = if (profile?.driverLat != null && profile.driverLng != null &&
                        !prev.hasLocationPermission
                    ) {
                        GeoPoint(profile.driverLat, profile.driverLng)
                    } else {
                        prev.driverLocation
                    }
                    val resolvedProfile = profile ?: DriverProfile(uid = uid, fullName = displayName, email = email)
                    val kindChanged = prev.profile?.vehicleKindEnum != resolvedProfile.vehicleKindEnum
                    _uiState.value = prev.copy(
                        isLoadingProfile = false,
                        profile = resolvedProfile,
                        driverLocation = fallbackLoc
                    )
                    enforceTierOfflineGuard()
                    syncLocationService()
                    val currentLang = languageProvider()
                    if (resolvedProfile.preferredLang != currentLang.code && lastPreferredLangSynced != currentLang.code) {
                        lastPreferredLangSynced = currentLang.code
                        viewModelScope.launch { repository.updatePreferredLanguage(currentLang) }
                    }
                    if (kindChanged) {
                        recomputeNearbyAndRoutes(forceFit = false)
                    }
                }
        }
    }

    private fun enforceTierOfflineGuard() {
        val state = _uiState.value
        val profile = state.profile ?: return
        if (profile.online && (profile.isPendingDeletion || !profile.driverApproved)) {
            viewModelScope.launch {
                repository.updatePresence(
                    driverApproved = false,
                    online = false,
                    returningToBase = false,
                    location = state.driverLocation
                )
            }
            return
        }
        if (profile.online && state.activeRide == null) {
            val noTiers = state.features.enabledVehicleKinds().isEmpty()
            val ownTierOff = !state.features.isKindEnabled(profile.vehicleKindEnum)
            if (noTiers || ownTierOff) {
                viewModelScope.launch {
                    repository.updatePresence(
                        driverApproved = profile.driverApproved,
                        online = false,
                        returningToBase = false,
                        location = state.driverLocation
                    )
                }
            }
        }
    }

    private fun syncLocationService() {
        val state = _uiState.value
        val profile = state.profile
        val shouldRun = profile != null &&
            state.hasLocationPermission &&
            profile.driverApproved &&
            !profile.isPendingDeletion &&
            (profile.online || state.activeRide != null)

        val lang = languageProvider()
        val signature = if (shouldRun) {
            "ON|${uid}|${state.activeRide?.id ?: ""}|${lang.code}"
        } else {
            "OFF"
        }
        if (signature == lastFgsSignature) return
        lastFgsSignature = signature

        if (shouldRun) {
            DriverLocationService.start(
                context = appContext,
                uid = uid,
                activeRideId = state.activeRide?.id,
                language = lang
            )
        } else {
            DriverLocationService.stop(appContext)
        }
    }

    /**
     * ONLY attaches open ride requests listener when driverApproved == true && online == true
     * and the account is NOT pending_deletion and the driver's own vehicle tier is enabled!
     */
    private fun observeApprovedOpenRequests() {
        viewModelScope.launch {
            _uiState
                .map { state ->
                    val profile = state.profile
                    profile?.driverApproved == true &&
                        !profile.isPendingDeletion &&
                        profile.online &&
                        state.features.isKindEnabled(profile.vehicleKindEnum)
                }
                .distinctUntilChanged()
                .flatMapLatest { eligible ->
                    if (eligible) {
                        repository.observeOpenRequests(uid)
                    } else {
                        allRawOpenRides = emptyList()
                        recomputeNearbyAndRoutes(forceFit = false)
                        flowOf(emptyList())
                    }
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    emit(emptyList())
                }
                .collect { rawRides ->
                    allRawOpenRides = rawRides
                    recomputeNearbyAndRoutes(forceFit = false)
                }
        }
    }

    private fun observeDriverRides() {
        viewModelScope.launch {
            repository.observeDriverRides(uid)
                .catch { e ->
                    if (e is CancellationException) throw e
                    emit(emptyList())
                }
                .collect { rides ->
                    val active = rides
                        .filter {
                            it.statusEnum == RideStatus.ACCEPTED || it.statusEnum == RideStatus.ONBOARD
                        }
                        .maxByOrNull { it.acceptedAt?.seconds ?: it.updatedAt?.seconds ?: 0L }

                    val completed = rides
                        .filter { it.statusEnum == RideStatus.COMPLETED }
                        .sortedByDescending { it.completedAt?.seconds ?: it.createdAt?.seconds ?: 0L }

                    val summary = computeEarnings(completed)
                    val prevActiveId = _uiState.value.activeRide?.id

                    _uiState.value = _uiState.value.copy(
                        activeRide = active,
                        completedRides = completed,
                        earnings = summary,
                        fitNonce = if (active?.id != prevActiveId) _uiState.value.fitNonce + 1 else _uiState.value.fitNonce
                    )
                    syncLocationService()
                    recomputeNearbyAndRoutes(forceFit = active?.id != prevActiveId)
                }
        }
    }

    private fun observeActiveRideChat() {
        viewModelScope.launch {
            _uiState
                .map { it.activeRide?.id }
                .distinctUntilChanged()
                .flatMapLatest { rideId ->
                    if (rideId.isNullOrBlank()) {
                        flowOf(emptyList())
                    } else {
                        repository.observeRideMessages(rideId)
                    }
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    emit(emptyList())
                }
                .collect { messages ->
                    _uiState.value = _uiState.value.copy(chatMessages = messages)
                }
        }
    }

    fun onLocationPermissionResult(granted: Boolean) {
        _uiState.value = _uiState.value.copy(hasLocationPermission = granted)
        if (granted) {
            startLocationUpdates()
        }
        syncLocationService()
    }

    private fun startLocationUpdates() {
        locationJob?.cancel()
        locationJob = viewModelScope.launch {
            locationTracker.locationUpdates(intervalMs = 3000L)
                .catch { e ->
                    if (e is CancellationException) throw e
                }
                .collect { loc ->
                    val prev = _uiState.value
                    val computedBearing = if (loc.speedMps > 1.0f && loc.bearing != 0f) {
                        loc.bearing
                    } else if (GeoUtils.haversineKm(prev.driverLocation, loc.point) > 0.015) {
                        GeoUtils.bearingDegrees(prev.driverLocation, loc.point).toFloat()
                    } else {
                        prev.driverBearing
                    }

                    _uiState.value = prev.copy(
                        hasLocationPermission = true,
                        driverLocation = loc.point,
                        driverBearing = computedBearing
                    )
                    maybeBroadcastLocation(loc.point)
                    recomputeNearbyAndRoutes(forceFit = false)
                }
        }
    }

    private fun maybeBroadcastLocation(point: GeoPoint) {
        val state = _uiState.value
        val profile = state.profile ?: return
        val activeRide = state.activeRide
        if (!profile.online && activeRide == null) return

        val now = System.currentTimeMillis()
        val elapsedMs = now - lastBroadcastTimeMs
        val movedKm = lastBroadcastPoint?.let { GeoUtils.haversineKm(it, point) } ?: 1.0
        if (elapsedMs < 5000L && movedKm < 0.015) return

        lastBroadcastTimeMs = now
        lastBroadcastPoint = point

        viewModelScope.launch {
            repository.updatePresence(
                driverApproved = profile.driverApproved,
                online = profile.online,
                returningToBase = profile.returningToBase,
                location = point
            )
            if (activeRide != null) {
                repository.updateRideDriverLocation(activeRide.id, point)
            }
        }
    }

    private fun recomputeNearbyAndRoutes(forceFit: Boolean) {
        val state = _uiState.value
        val driverLoc = state.driverLocation
        val driverKind = state.profile?.vehicleKindEnum ?: VehicleKind.TAXI
        val matchingSorted = allRawOpenRides
            .filter { it.kindEnum == driverKind }
            .map { ride -> ride to GeoUtils.haversineKm(driverLoc, ride.pickupPoint) }
            .sortedBy { it.second }

        val within8Km = matchingSorted.filter { it.second <= DISPATCH_RADIUS_KM }.map { it.first }
        val outside8Km = matchingSorted.filter { it.second > DISPATCH_RADIUS_KM }.map { it.first }
        val displayed = if (state.showAllAreas) {
            within8Km + outside8Km
        } else {
            within8Km
        }
        val pinned = GeoUtils.spreadOverlappingPins(displayed.map { it.id to it.pickupPoint })

        val nextSelectedId = when {
            state.activeRide != null -> null
            state.selectedRideId != null && displayed.any { it.id == state.selectedRideId } -> state.selectedRideId
            else -> displayed.firstOrNull()?.id
        }

        val hadNoRides = state.nearbyRides.isEmpty()
        val nextFit = if (forceFit || (hadNoRides && displayed.isNotEmpty() && state.profile?.online == true)) {
            state.fitNonce + 1
        } else {
            state.fitNonce
        }

        _uiState.value = state.copy(
            nearbyRides = displayed,
            within8KmCount = within8Km.size,
            outside8KmCount = outside8Km.size,
            pinnedCoords = pinned,
            selectedRideId = nextSelectedId,
            fitNonce = nextFit
        )

        val focusRide = state.activeRide ?: displayed.firstOrNull { it.id == nextSelectedId }
        if (focusRide == null) {
            routeFetchJob?.cancel()
            routeFetchJob = null
            if (lastRoutedKey != null) {
                lastRoutedKey = null
                _uiState.value = _uiState.value.copy(approachRoute = null, bookedRoute = null)
            }
            return
        }

        // Quantize driver coordinate so we don't spam Directions API on tiny GPS jitter
        val key = "${focusRide.id}|${focusRide.status}|${"%.3f".format(driverLoc.lat)},${"%.3f".format(driverLoc.lng)}"
        if (key == lastRoutedKey) return
        lastRoutedKey = key

        routeFetchJob?.cancel()
        routeFetchJob = viewModelScope.launch {
            val approach = directionsClient.getDrivingRoute(driverLoc, focusRide.pickupPoint)
            val booked = directionsClient.getDrivingRoute(focusRide.pickupPoint, focusRide.destPoint)
            if (lastRoutedKey == key) {
                _uiState.value = _uiState.value.copy(
                    approachRoute = approach,
                    bookedRoute = booked
                )
            }
        }
    }

    fun setShowAllAreas(showAll: Boolean) {
        if (_uiState.value.showAllAreas == showAll) return
        _uiState.value = _uiState.value.copy(showAllAreas = showAll)
        recomputeNearbyAndRoutes(forceFit = true)
    }

    fun selectRide(rideId: String) {
        if (_uiState.value.selectedRideId == rideId) return
        _uiState.value = _uiState.value.copy(
            selectedRideId = rideId,
            fitNonce = _uiState.value.fitNonce + 1
        )
        recomputeNearbyAndRoutes(forceFit = true)
    }

    fun recenterMap() {
        _uiState.value = _uiState.value.copy(fitNonce = _uiState.value.fitNonce + 1)
    }

    fun setOnline(online: Boolean) {
        val state = _uiState.value
        val profile = state.profile ?: return
        if (online && profile.isPendingDeletion) {
            _events.tryEmit(strings().pendingDeletionOfflineNote)
            return
        }
        if (online && !profile.driverApproved) {
            _events.tryEmit(strings().dispatchLockedNotice)
            return
        }
        if (online && state.features.enabledVehicleKinds().isEmpty()) {
            _events.tryEmit(strings().noActiveTiersTitle)
            return
        }
        if (online && !state.features.isKindEnabled(profile.vehicleKindEnum)) {
            _events.tryEmit(strings().driverTierDisabledTitle)
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isActionInFlight = true)
            val result = repository.updatePresence(
                driverApproved = profile.driverApproved,
                online = online,
                returningToBase = if (online) profile.returningToBase else false,
                location = state.driverLocation
            )
            _uiState.value = _uiState.value.copy(
                isActionInFlight = false,
                fitNonce = _uiState.value.fitNonce + 1
            )
            result.onSuccess {
                syncLocationService()
            }.onFailure {
                _events.tryEmit(strings().genericError)
            }
        }
    }

    fun syncPreferredLanguage(language: AppLanguage) {
        lastPreferredLangSynced = language.code
        viewModelScope.launch {
            repository.updatePreferredLanguage(language)
        }
        syncLocationService()
    }

    fun syncFcmToken() {
        viewModelScope.launch {
            FcmTokenManager.syncCurrentToken(appContext, db, uid)
        }
    }

    fun requestAccountDeletion(onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isActionInFlight = true)
            DriverLocationService.stop(appContext)
            lastFgsSignature = "OFF"
            val result = repository.requestAccountDeletion()
            _uiState.value = _uiState.value.copy(isActionInFlight = false)
            result.onSuccess {
                _events.tryEmit(strings().accountDeletionRequestedToast)
                onSuccess()
            }.onFailure {
                _events.tryEmit(strings().genericError)
            }
        }
    }

    fun restoreAccount() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isActionInFlight = true)
            val result = repository.restoreAccount()
            _uiState.value = _uiState.value.copy(isActionInFlight = false)
            result.onSuccess {
                _events.tryEmit(strings().accountRestoredToast)
            }.onFailure {
                _events.tryEmit(strings().genericError)
            }
        }
    }

    fun cancelRideByDriver(ride: Ride, reason: DriverCancelReason, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isActionInFlight = true)
            val result = repository.cancelRideByDriver(ride.id, reason)
            _uiState.value = _uiState.value.copy(isActionInFlight = false)
            result.onSuccess {
                _events.tryEmit(strings().rideCancelledToast)
                onSuccess()
            }.onFailure {
                _events.tryEmit(strings().genericError)
            }
        }
    }

    fun setReturningToBase(returning: Boolean) {
        val state = _uiState.value
        val profile = state.profile ?: return
        if (!profile.driverApproved) return
        viewModelScope.launch {
            val result = repository.updatePresence(
                driverApproved = true,
                online = profile.online,
                returningToBase = returning,
                location = state.driverLocation
            )
            result.onFailure { _events.tryEmit(strings().genericError) }
        }
    }

    fun submitVerification(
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
        onSuccess: () -> Unit = {}
    ) {
        val profile = _uiState.value.profile ?: return
        if (profile.driverApproved) {
            _events.tryEmit(strings().approvedFieldsLockedNote)
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isActionInFlight = true)
            val result = repository.submitVerification(
                fullName = fullName,
                phone = phone,
                car = car,
                plate = plate,
                vehicleKind = vehicleKind,
                homeBase = homeBase,
                pScheinNumber = pScheinNumber,
                pScheinExpiry = pScheinExpiry,
                concessionNumber = concessionNumber,
                ordnungsnummer = ordnungsnummer,
                driverApproved = profile.driverApproved
            )
            _uiState.value = _uiState.value.copy(isActionInFlight = false)
            result.onSuccess {
                _events.tryEmit(strings().verificationSaved)
                onSuccess()
            }.onFailure {
                _events.tryEmit(strings().genericError)
            }
        }
    }

    fun updateProfile(
        fullName: String,
        phone: String,
        car: String,
        plate: String,
        vehicleKind: String,
        homeBase: String,
        ordnungsnummer: String
    ) {
        val profile = _uiState.value.profile ?: return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isActionInFlight = true)
            val result = repository.updateProfile(
                fullName = fullName,
                phone = phone,
                car = car,
                plate = plate,
                vehicleKind = vehicleKind,
                homeBase = homeBase,
                homeBaseLat = profile.homeBaseLat,
                homeBaseLng = profile.homeBaseLng,
                ordnungsnummer = ordnungsnummer,
                driverApproved = profile.driverApproved
            )
            _uiState.value = _uiState.value.copy(isActionInFlight = false)
            result.onSuccess {
                _events.tryEmit(strings().profileSaved)
            }.onFailure {
                _events.tryEmit(strings().genericError)
            }
        }
    }

    fun acceptRide(ride: Ride) {
        val state = _uiState.value
        val profile = state.profile ?: return
        if (!profile.driverApproved) {
            _events.tryEmit(strings().dispatchLockedNotice)
            return
        }
        if (!profile.online) {
            _events.tryEmit(strings().offlineBannerTitle)
            return
        }
        if (ride.kindEnum != profile.vehicleKindEnum) {
            _events.tryEmit(strings().rideTierMismatch)
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isActionInFlight = true)
            val result = repository.acceptRide(
                rideId = ride.id,
                driver = profile,
                driverLocation = state.driverLocation
            )
            _uiState.value = _uiState.value.copy(isActionInFlight = false)
            result.onSuccess {
                _events.tryEmit(strings().rideAcceptedToast)
            }.onFailure { err ->
                if (err is RideAlreadyTakenException) {
                    _events.tryEmit(strings().rideAlreadyTaken)
                } else {
                    _events.tryEmit(strings().genericError)
                }
            }
        }
    }

    fun declineRide(ride: Ride) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isActionInFlight = true)
            val result = repository.declineRide(ride.id)
            _uiState.value = _uiState.value.copy(isActionInFlight = false)
            result.onSuccess {
                allRawOpenRides = allRawOpenRides.filterNot { it.id == ride.id }
                recomputeNearbyAndRoutes(forceFit = true)
                _events.tryEmit(strings().rideDeclinedToast)
            }.onFailure {
                _events.tryEmit(strings().genericError)
            }
        }
    }

    fun markPassengerOnboard(ride: Ride) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isActionInFlight = true)
            val result = repository.markPassengerOnboard(ride.id)
            _uiState.value = _uiState.value.copy(isActionInFlight = false)
            result.onFailure { _events.tryEmit(strings().genericError) }
        }
    }

    fun completeTrip(ride: Ride) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isActionInFlight = true)
            val result = repository.completeTrip(ride.id)
            _uiState.value = _uiState.value.copy(isActionInFlight = false)
            result.onSuccess {
                _events.tryEmit(strings().tripCompletedToast)
            }.onFailure {
                _events.tryEmit(strings().genericError)
            }
        }
    }

    fun sendChatMessage(text: String) {
        val active = _uiState.value.activeRide ?: return
        val senderName = _uiState.value.profile?.fullName?.ifBlank { displayName } ?: displayName
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSendingMessage = true)
            val result = repository.sendMessage(active.id, senderName, text)
            _uiState.value = _uiState.value.copy(isSendingMessage = false)
            result.onFailure { _events.tryEmit(strings().genericError) }
        }
    }

    suspend fun goOfflineBeforeSignOut() {
        DriverLocationService.stop(appContext)
        lastFgsSignature = "OFF"
        val profile = _uiState.value.profile
        if (profile?.online == true) {
            repository.updatePresence(
                driverApproved = profile.driverApproved,
                online = false,
                returningToBase = false,
                location = _uiState.value.driverLocation
            )
        }
        FcmTokenManager.deleteCurrentToken(appContext, db, uid)
    }

    override fun onCleared() {
        locationJob?.cancel()
        routeFetchJob?.cancel()
        super.onCleared()
    }

    private fun computeEarnings(completed: List<Ride>): EarningsSummary {
        val now = Calendar.getInstance()
        val startOfToday = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val startOfWeek = now.timeInMillis - 7L * 24L * 60L * 60L * 1000L

        var todayCents = 0L
        var todayTrips = 0
        var weekCents = 0L
        var weekTrips = 0
        var totalCents = 0L

        completed.forEach { ride ->
            val grossCents = ride.cents.coerceAtLeast(0L)
            val netCents = if (ride.kindEnum == VehicleKind.TAXI) {
                grossCents
            } else {
                (grossCents * 0.85).roundToLong()
            }
            totalCents += netCents
            val tsMs = (ride.completedAt ?: ride.createdAt)?.toDate()?.time ?: 0L
            if (tsMs >= startOfToday) {
                todayCents += netCents
                todayTrips++
            }
            if (tsMs >= startOfWeek) {
                weekCents += netCents
                weekTrips++
            }
        }

        return EarningsSummary(
            todayCents = todayCents,
            todayTrips = todayTrips,
            weekCents = weekCents,
            weekTrips = weekTrips,
            totalCents = totalCents,
            totalTrips = completed.size
        )
    }

    companion object {
        const val DISPATCH_RADIUS_KM = 8.0
    }
}
