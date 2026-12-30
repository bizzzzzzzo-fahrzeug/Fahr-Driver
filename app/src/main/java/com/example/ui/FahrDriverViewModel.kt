package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AppLanguage
import com.example.core.GeoPoint
import com.example.core.GeoUtils
import com.example.core.LocationTracker
import com.example.core.MapboxDirectionsClient
import com.example.core.PinnedCoordinate
import com.example.core.RouteResult
import com.example.core.stringsFor
import com.example.data.AppFeatures
import com.example.data.DriverProfile
import com.example.data.FahrRepository
import com.example.data.Ride
import com.example.data.RideAlreadyTakenException
import com.example.data.RideMessage
import com.example.data.RideStatus
import com.example.ui.earnings.EarningsSummary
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
    private var lastBroadcastTimeMs: Long = 0L
    private var lastBroadcastPoint: GeoPoint? = null
    private var lastRoutedKey: String? = null
    private var allRawOpenRides: List<Ride> = emptyList()

    init {
        viewModelScope.launch {
            kotlinx.coroutines.delay(150L)
            launch { repository.ensureDriverProfileExists(uid, displayName, email) }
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
                    _uiState.value = prev.copy(
                        isLoadingProfile = false,
                        profile = profile ?: DriverProfile(uid = uid, fullName = displayName, email = email),
                        driverLocation = fallbackLoc
                    )
                }
        }
    }

    /**
     * ONLY attaches open ride requests listener when driverApproved == true!
     */
    private fun observeApprovedOpenRequests() {
        viewModelScope.launch {
            _uiState
                .map { it.profile?.driverApproved == true }
                .distinctUntilChanged()
                .flatMapLatest { approved ->
                    if (approved) {
                        repository.observeOpenRequests(uid)
                    } else {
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
        val sorted = allRawOpenRides.sortedBy { GeoUtils.haversineKm(driverLoc, it.pickupPoint) }
        val pinned = GeoUtils.spreadOverlappingPins(sorted.map { it.id to it.pickupPoint })

        val nextSelectedId = when {
            state.activeRide != null -> null
            state.selectedRideId != null && sorted.any { it.id == state.selectedRideId } -> state.selectedRideId
            else -> sorted.firstOrNull()?.id
        }

        val hadNoRides = state.nearbyRides.isEmpty()
        val nextFit = if (forceFit || (hadNoRides && sorted.isNotEmpty() && state.profile?.online == true)) {
            state.fitNonce + 1
        } else {
            state.fitNonce
        }

        _uiState.value = state.copy(
            nearbyRides = sorted,
            pinnedCoords = pinned,
            selectedRideId = nextSelectedId,
            fitNonce = nextFit
        )

        val focusRide = state.activeRide ?: sorted.firstOrNull { it.id == nextSelectedId }
        if (focusRide == null) {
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

        viewModelScope.launch {
            val approach = directionsClient.getDrivingRoute(driverLoc, focusRide.pickupPoint)
            val booked = directionsClient.getDrivingRoute(focusRide.pickupPoint, focusRide.destPoint)
            _uiState.value = _uiState.value.copy(
                approachRoute = approach,
                bookedRoute = booked
            )
        }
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
        if (online && !profile.driverApproved) {
            _events.tryEmit(strings().dispatchLockedNotice)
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
            result.onFailure {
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
                ordnungsnummer = ordnungsnummer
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
                ordnungsnummer = ordnungsnummer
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
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isActionInFlight = true)
            val result = repository.acceptRide(
                rideId = ride.id,
                driver = profile,
                driverLocation = state.driverLocation,
                driverRating = "4,95"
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
        val profile = _uiState.value.profile ?: return
        if (profile.online) {
            repository.updatePresence(
                driverApproved = profile.driverApproved,
                online = false,
                returningToBase = false,
                location = _uiState.value.driverLocation
            )
        }
    }

    override fun onCleared() {
        locationJob?.cancel()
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
            val cents = ride.cents.coerceAtLeast(0L)
            totalCents += cents
            val tsMs = (ride.completedAt ?: ride.createdAt)?.toDate()?.time ?: 0L
            if (tsMs >= startOfToday) {
                todayCents += cents
                todayTrips++
            }
            if (tsMs >= startOfWeek) {
                weekCents += cents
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
}
