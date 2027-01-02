package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.core.AppLanguage
import com.example.core.DeepLinkEvent
import com.example.core.DeepLinkType
import com.example.core.FahrNotificationChannels
import com.example.core.LanguageStore
import com.example.core.LocationTracker
import com.example.core.MapboxDirectionsClient
import com.example.core.stringsFor
import com.example.data.FahrRepository
import com.example.ui.account.PendingDeletionScreen
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.performSignOut
import com.example.ui.dispatch.DispatchScreen
import com.example.ui.dispatch.DriverCancelRideSheet
import com.example.ui.dispatch.RideChatSheet
import com.example.ui.earnings.EarningsScreen
import com.example.ui.profile.ProfileTariffScreen
import com.example.ui.theme.LocalFahrExtras
import com.example.ui.verification.VerificationScreen
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

enum class DriverTab {
    DISPATCH,
    EARNINGS,
    PROFILE
}

@Composable
fun FahrDriverApp(
    deepLinkEvent: DeepLinkEvent? = null,
    onDeepLinkConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val languageStore = remember(context) { LanguageStore(context.applicationContext) }
    val language by languageStore.languageFlow.collectAsStateWithLifecycle(initialValue = AppLanguage.DE)
    val strings = remember(language) { stringsFor(language) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val onLanguageChange: (AppLanguage) -> Unit = { newLang ->
        scope.launch { languageStore.setLanguage(newLang) }
        FahrNotificationChannels.ensureAll(context.applicationContext, newLang)
    }

    if (currentUser == null) {
        AuthScreen(
            language = language,
            strings = strings,
            onLanguageChange = onLanguageChange,
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        val user = currentUser!!
        key(user.uid) {
            val db = remember(context) {
                FirebaseFirestore.getInstance(
                    context.applicationContext.getString(R.string.firestore_database_id)
                )
            }
            val viewModel: FahrDriverViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        FahrDriverViewModel(
                            appContext = context.applicationContext,
                            db = db,
                            uid = user.uid,
                            displayName = user.displayName ?: "",
                            email = user.email ?: "",
                            repository = FahrRepository(db),
                            locationTracker = LocationTracker(context.applicationContext),
                            directionsClient = MapboxDirectionsClient(),
                            languageProvider = { language }
                        )
                    }
                }
            )
            AuthenticatedDriverShell(
                viewModel = viewModel,
                language = language,
                deepLinkEvent = deepLinkEvent,
                onDeepLinkConsumed = onDeepLinkConsumed,
                onLanguageChange = { newLang ->
                    onLanguageChange(newLang)
                    viewModel.syncPreferredLanguage(newLang)
                }
            )
        }
    }
}

@Composable
private fun AuthenticatedDriverShell(
    viewModel: FahrDriverViewModel,
    language: AppLanguage,
    deepLinkEvent: DeepLinkEvent?,
    onDeepLinkConsumed: () -> Unit,
    onLanguageChange: (AppLanguage) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val strings = remember(language) { stringsFor(language) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by rememberSaveable { mutableStateOf(DriverTab.DISPATCH) }
    var showChatSheet by rememberSaveable { mutableStateOf(false) }
    var showCancelRideSheet by rememberSaveable { mutableStateOf(false) }
    var showVerificationOverride by rememberSaveable { mutableStateOf(false) }
    var requestedNotifPermission by rememberSaveable { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        viewModel.onLocationPermissionResult(granted)
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.syncFcmToken()
        }
    }

    // Lazy post-login POST_NOTIFICATIONS request on Android 13+ (API 33+)
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !requestedNotifPermission) {
            requestedNotifPermission = true
            val alreadyGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (alreadyGranted) {
                viewModel.syncFcmToken()
            } else {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    // Deep-link routing from FCM notifications
    LaunchedEffect(deepLinkEvent?.nonce, state.activeRide?.id) {
        val event = deepLinkEvent ?: return@LaunchedEffect
        when (event.type) {
            DeepLinkType.RIDE -> {
                showVerificationOverride = false
                selectedTab = DriverTab.DISPATCH
                onDeepLinkConsumed()
            }
            DeepLinkType.CHAT -> {
                showVerificationOverride = false
                selectedTab = DriverTab.DISPATCH
                if (state.activeRide != null) {
                    showChatSheet = true
                    onDeepLinkConsumed()
                }
            }
            DeepLinkType.ACCOUNT -> {
                showVerificationOverride = false
                selectedTab = DriverTab.PROFILE
                onDeepLinkConsumed()
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val extras = LocalFahrExtras.current
    val profile = state.profile
    val needsApprovalGate = profile != null && !profile.driverApproved

    if (state.isLoadingProfile || profile == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = extras.signFill)
        }
        return
    }

    if (profile.isPendingDeletion) {
        Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { padding ->
            Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                PendingDeletionScreen(
                    profile = profile,
                    language = language,
                    strings = strings,
                    isBusy = state.isActionInFlight,
                    onLanguageChange = onLanguageChange,
                    onRestoreAccount = { viewModel.restoreAccount() },
                    onSignOut = {
                        performSignOut(
                            credentialManager = CredentialManager.create(context),
                            scope = scope,
                            beforeSignOut = { viewModel.goOfflineBeforeSignOut() }
                        )
                    }
                )
            }
        }
        return
    }

    // Back handler for sub-screens / secondary tabs
    if (showVerificationOverride) {
        BackHandler { showVerificationOverride = false }
    } else if (selectedTab != DriverTab.DISPATCH) {
        BackHandler { selectedTab = DriverTab.DISPATCH }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        val navItems = listOf(
            Triple(DriverTab.DISPATCH, strings.tabDispatch, Pair(Icons.Filled.Map, Icons.Outlined.Map)),
            Triple(DriverTab.EARNINGS, strings.tabEarnings, Pair(Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet)),
            Triple(DriverTab.PROFILE, strings.tabProfile, Pair(Icons.Filled.Person, Icons.Outlined.Person))
        )

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail && !showVerificationOverride) {
                    NavigationBar(
                        containerColor = extras.cardContainer,
                        tonalElevation = 0.dp,
                    ) {
                        navItems.forEach { (tab, label, icons) ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) icons.first else icons.second,
                                        contentDescription = label,
                                    )
                                },
                                label = { Text(label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = extras.signInk,
                                    selectedTextColor = MaterialTheme.colorScheme.onBackground,
                                    unselectedIconColor = extras.mutedForeground,
                                    unselectedTextColor = extras.mutedForeground,
                                    indicatorColor = extras.signFill,
                                ),
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}"),
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = if (!useRail && !showVerificationOverride) innerPadding.calculateBottomPadding() else 0.dp),
            ) {
                if (useRail && !showVerificationOverride) {
                    NavigationRail(
                        containerColor = extras.cardContainer,
                    ) {
                        navItems.forEach { (tab, label, icons) ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) icons.first else icons.second,
                                        contentDescription = label,
                                    )
                                },
                                label = { Text(label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = extras.signInk,
                                    selectedTextColor = MaterialTheme.colorScheme.onBackground,
                                    unselectedIconColor = extras.mutedForeground,
                                    unselectedTextColor = extras.mutedForeground,
                                    indicatorColor = extras.signFill,
                                ),
                                modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}"),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when {
                        showVerificationOverride -> {
                            VerificationScreen(
                                profile = profile,
                                features = state.features,
                                strings = strings,
                                isSubmitting = state.isActionInFlight,
                                showBackButton = true,
                                onBack = { showVerificationOverride = false },
                                onSubmit = { fullName, phone, car, plate, kind, base, pNum, pExp, conc, ord ->
                                    viewModel.submitVerification(
                                        fullName, phone, car, plate, kind, base, pNum, pExp, conc, ord,
                                        onSuccess = { showVerificationOverride = false }
                                    )
                                }
                            )
                        }
                        selectedTab == DriverTab.DISPATCH && needsApprovalGate -> {
                            VerificationScreen(
                                profile = profile,
                                features = state.features,
                                strings = strings,
                                isSubmitting = state.isActionInFlight,
                                showBackButton = false,
                                onSubmit = { fullName, phone, car, plate, kind, base, pNum, pExp, conc, ord ->
                                    viewModel.submitVerification(
                                        fullName, phone, car, plate, kind, base, pNum, pExp, conc, ord
                                    )
                                }
                            )
                        }
                        selectedTab == DriverTab.DISPATCH -> {
                            DispatchScreen(
                                profile = profile,
                                features = state.features,
                                driverLocation = state.driverLocation,
                                driverBearing = state.driverBearing,
                                hasLocationPermission = state.hasLocationPermission,
                                nearbyRides = state.nearbyRides,
                                showAllAreas = state.showAllAreas,
                                within8KmCount = state.within8KmCount,
                                outside8KmCount = state.outside8KmCount,
                                pinnedCoords = state.pinnedCoords,
                                selectedRideId = state.selectedRideId,
                                activeRide = state.activeRide,
                                approachRoute = state.approachRoute,
                                bookedRoute = state.bookedRoute,
                                fitNonce = state.fitNonce,
                                language = language,
                                strings = strings,
                                isActionInFlight = state.isActionInFlight,
                                chatMessageCount = state.chatMessages.size,
                                onRequestLocationPermission = {
                                    permissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                        )
                                    )
                                },
                                onToggleOnline = { viewModel.setOnline(it) },
                                onToggleReturningToBase = { viewModel.setReturningToBase(it) },
                                onToggleShowAllAreas = { viewModel.setShowAllAreas(it) },
                                onSelectRide = { viewModel.selectRide(it) },
                                onRecenter = { viewModel.recenterMap() },
                                onAcceptRide = { viewModel.acceptRide(it) },
                                onDeclineRide = { viewModel.declineRide(it) },
                                onMarkOnboard = { viewModel.markPassengerOnboard(it) },
                                onCompleteTrip = { viewModel.completeTrip(it) },
                                onOpenChat = { showChatSheet = true },
                                onCancelRide = { showCancelRideSheet = true }
                            )
                        }
                        selectedTab == DriverTab.EARNINGS -> {
                            EarningsScreen(
                                summary = state.earnings,
                                completedRides = state.completedRides,
                                language = language,
                                strings = strings
                            )
                        }
                        selectedTab == DriverTab.PROFILE -> {
                            ProfileTariffScreen(
                                profile = profile,
                                features = state.features,
                                language = language,
                                strings = strings,
                                isSaving = state.isActionInFlight,
                                onLanguageChange = onLanguageChange,
                                onOpenVerification = { showVerificationOverride = true },
                                onSaveProfile = { fullName, phone, car, plate, kind, base, ord ->
                                    viewModel.updateProfile(fullName, phone, car, plate, kind, base, ord)
                                },
                                onSignOut = {
                                    performSignOut(
                                        credentialManager = CredentialManager.create(context),
                                        scope = scope,
                                        beforeSignOut = { viewModel.goOfflineBeforeSignOut() }
                                    )
                                },
                                onRequestAccountDeletion = {
                                    viewModel.requestAccountDeletion()
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    val activeRide = state.activeRide
    if (showChatSheet && activeRide != null) {
        RideChatSheet(
            riderName = activeRide.riderName,
            messages = state.chatMessages,
            strings = strings,
            isSending = state.isSendingMessage,
            onSendMessage = { viewModel.sendChatMessage(it) },
            onDismiss = { showChatSheet = false }
        )
    }

    if (showCancelRideSheet && activeRide != null) {
        DriverCancelRideSheet(
            strings = strings,
            isBusy = state.isActionInFlight,
            onConfirm = { reason ->
                viewModel.cancelRideByDriver(activeRide, reason) {
                    showCancelRideSheet = false
                }
            },
            onDismiss = { showCancelRideSheet = false }
        )
    }
}
