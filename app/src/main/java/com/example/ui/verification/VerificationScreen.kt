package com.example.ui.verification

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.FahrStrings
import com.example.data.AppFeatures
import com.example.data.ApprovalStatus
import com.example.data.DriverProfile
import com.example.data.VehicleKind
import com.example.ui.components.LicensePlate
import com.example.ui.components.RoofSign
import com.example.ui.theme.FahrRadius
import com.example.ui.theme.FahrSpace
import com.example.ui.theme.LocalFahrExtras

@Composable
fun VerificationScreen(
    profile: DriverProfile,
    features: AppFeatures,
    strings: FahrStrings,
    isSubmitting: Boolean,
    showBackButton: Boolean = false,
    onBack: () -> Unit = {},
    onSubmit: (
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
    ) -> Unit,
) {
    val extras = LocalFahrExtras.current
    val enabledKinds = remember(features) { features.enabledVehicleKinds() }
    val isApproved = profile.driverApproved

    var fullName by remember(profile.uid) { mutableStateOf(profile.fullName) }
    var phone by remember(profile.uid) { mutableStateOf(profile.phone) }
    var car by remember(profile.uid) { mutableStateOf(profile.car) }
    var plate by remember(profile.uid) { mutableStateOf(profile.plate) }
    var vehicleKind by remember(profile.uid, enabledKinds) {
        val initial = profile.vehicleKindEnum
        mutableStateOf(
            when {
                isApproved -> initial.wireValue
                enabledKinds.contains(initial) -> initial.wireValue
                else -> profile.vehicleKind.ifBlank { VehicleKind.TAXI.wireValue }
            }
        )
    }
    var homeBase by remember(profile.uid) { mutableStateOf(profile.homeBase) }
    var pScheinNumber by remember(profile.uid) { mutableStateOf(profile.pScheinNumber) }
    var pScheinExpiry by remember(profile.uid) { mutableStateOf(profile.pScheinExpiry) }
    var concessionNumber by remember(profile.uid) { mutableStateOf(profile.concessionNumber) }
    var ordnungsnummer by remember(profile.uid) { mutableStateOf(profile.ordnungsnummer) }
    var formError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(profile.updatedAt) {
        if (fullName.isBlank() && profile.fullName.isNotBlank()) fullName = profile.fullName
        if (phone.isBlank() && profile.phone.isNotBlank()) phone = profile.phone
        if (car.isBlank() && profile.car.isNotBlank()) car = profile.car
        if (plate.isBlank() && profile.plate.isNotBlank()) plate = profile.plate
        if (homeBase.isBlank() && profile.homeBase.isNotBlank()) homeBase = profile.homeBase
        if (pScheinNumber.isBlank() && profile.pScheinNumber.isNotBlank()) pScheinNumber = profile.pScheinNumber
        if (pScheinExpiry.isBlank() && profile.pScheinExpiry.isNotBlank()) pScheinExpiry = profile.pScheinExpiry
        if (concessionNumber.isBlank() && profile.concessionNumber.isNotBlank()) concessionNumber = profile.concessionNumber
        if (ordnungsnummer.isBlank() && profile.ordnungsnummer.isNotBlank()) ordnungsnummer = profile.ordnungsnummer
    }

    val status = profile.approvalStatusEnum

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = FahrSpace.margin, vertical = FahrSpace.inset),
            verticalArrangement = Arrangement.spacedBy(FahrSpace.inset),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (showBackButton) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("verification_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = strings.backToDispatch,
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (!showBackButton) {
                        RoofSign(size = 15.sp, modifier = Modifier.padding(bottom = 4.dp))
                    }
                    Text(
                        text = strings.verificationTitle,
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = strings.verificationSubtitle,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = extras.mutedForeground,
                        ),
                    )
                }
            }

            // Approval Status Banner
            StatusBanner(
                status = status,
                approvalNote = profile.approvalNote,
                strings = strings,
            )

            // All-tiers-off or driver's own tier disabled banner
            if (enabledKinds.isEmpty() || !features.isKindEnabled(profile.vehicleKindEnum)) {
                Surface(
                    shape = RoundedCornerShape(FahrRadius.control),
                    color = extras.signFill.copy(alpha = 0.22f),
                    border = BorderStroke(1.dp, extras.signFill),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("verification_tier_disabled_banner"),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(18.dp),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (enabledKinds.isEmpty()) strings.noActiveTiersTitle else strings.driverTierDisabledTitle,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            )
                            Text(
                                text = if (enabledKinds.isEmpty()) strings.noActiveTiersBody else strings.driverTierDisabledBody,
                                style = MaterialTheme.typography.bodySmall.copy(color = extras.mutedForeground),
                            )
                        }
                    }
                }
            }

            // H3 locked approved fields notice OR dispatch-locked notice
            if (isApproved) {
                Surface(
                    shape = RoundedCornerShape(FahrRadius.control),
                    color = extras.secondaryContainer,
                    border = extras.depthBorder,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("verification_approved_locked_banner"),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = strings.approvedFieldsLockedNote,
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.Medium,
                            ),
                        )
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(FahrRadius.control),
                    color = extras.secondaryContainer,
                    border = extras.depthBorder,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = strings.dispatchLockedNotice,
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.Medium,
                            ),
                        )
                    }
                }
            }

            // Form Card
            Surface(
                shape = RoundedCornerShape(FahrRadius.card),
                color = extras.cardContainer,
                border = extras.depthBorder,
                shadowElevation = extras.cardElevation,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Live German license plate preview matching bizzzzzzzo-fahrzeug/Fahr
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        LicensePlate(
                            value = plate.ifBlank { "MG TX 2026" },
                            size = 26.sp,
                        )
                    }

                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it; formError = null },
                        label = { Text(strings.fieldFullName) },
                        leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null) },
                        enabled = !isApproved,
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("verify_fullname_input"),
                    )

                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it; formError = null },
                        label = { Text(strings.fieldPhone) },
                        leadingIcon = { Icon(Icons.Outlined.Phone, contentDescription = null) },
                        enabled = !isApproved,
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("verify_phone_input"),
                    )

                    // Fleet Tier Chips (filtered by enabled feature flags; read-only while approved)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = strings.fieldVehicleKind,
                            style = MaterialTheme.typography.titleSmall,
                        )
                        val tierChoices = if (isApproved) {
                            listOf(profile.vehicleKindEnum)
                        } else {
                            enabledKinds
                        }
                        if (tierChoices.isEmpty()) {
                            Text(
                                text = strings.tierDisabledFallback,
                                style = MaterialTheme.typography.bodySmall.copy(color = extras.mutedForeground),
                            )
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                tierChoices.forEach { kind ->
                                    val selected = vehicleKind == kind.wireValue
                                    val label = when (kind) {
                                        VehicleKind.TAXI -> strings.vehicleTaxi
                                        VehicleKind.FAHR -> strings.vehicleFahr
                                        VehicleKind.GREEN -> strings.vehicleGreen
                                        VehicleKind.XL -> strings.vehicleXl
                                    }
                                    FilterChip(
                                        selected = selected,
                                        onClick = { if (!isApproved) vehicleKind = kind.wireValue },
                                        enabled = !isApproved,
                                        label = { Text(label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = extras.signFill,
                                            selectedLabelColor = extras.signInk,
                                        ),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("verify_tier_${kind.wireValue}"),
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = car,
                        onValueChange = { car = it; formError = null },
                        label = { Text(strings.fieldCar) },
                        leadingIcon = { Icon(Icons.Outlined.DirectionsCar, contentDescription = null) },
                        enabled = !isApproved,
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("verify_car_input"),
                    )

                    OutlinedTextField(
                        value = plate,
                        onValueChange = { plate = it.uppercase(); formError = null },
                        label = { Text(strings.fieldPlate) },
                        enabled = !isApproved,
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("verify_plate_input"),
                    )

                    OutlinedTextField(
                        value = homeBase,
                        onValueChange = { homeBase = it; formError = null },
                        label = { Text(strings.fieldHomeBase) },
                        leadingIcon = { Icon(Icons.Outlined.LocationOn, contentDescription = null) },
                        enabled = !isApproved,
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("verify_homebase_input"),
                    )

                    OutlinedTextField(
                        value = pScheinNumber,
                        onValueChange = { pScheinNumber = it; formError = null },
                        label = { Text(strings.fieldPScheinNumber) },
                        leadingIcon = { Icon(Icons.Outlined.Badge, contentDescription = null) },
                        enabled = !isApproved,
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("verify_pschein_input"),
                    )

                    OutlinedTextField(
                        value = pScheinExpiry,
                        onValueChange = { pScheinExpiry = it; formError = null },
                        label = { Text(strings.fieldPScheinExpiry) },
                        enabled = !isApproved,
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("verify_pschein_expiry_input"),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedTextField(
                            value = concessionNumber,
                            onValueChange = { concessionNumber = it; formError = null },
                            label = { Text(strings.fieldConcessionNumber) },
                            enabled = !isApproved,
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("verify_concession_input"),
                        )
                        OutlinedTextField(
                            value = ordnungsnummer,
                            onValueChange = { ordnungsnummer = it; formError = null },
                            label = { Text(strings.fieldOrdnungsnummer) },
                            enabled = !isApproved,
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("verify_ordnung_input"),
                        )
                    }

                    if (formError != null) {
                        Text(
                            text = formError ?: "",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.Medium,
                            ),
                        )
                    }

                    Button(
                        onClick = {
                            if (fullName.isBlank() || phone.isBlank() || car.isBlank() ||
                                plate.isBlank() || homeBase.isBlank() || pScheinNumber.isBlank() ||
                                pScheinExpiry.isBlank() || concessionNumber.isBlank() || ordnungsnummer.isBlank()
                            ) {
                                formError = strings.validationRequiredFields
                            } else {
                                onSubmit(
                                    fullName, phone, car, plate, vehicleKind,
                                    homeBase, pScheinNumber, pScheinExpiry,
                                    concessionNumber, ordnungsnummer,
                                )
                            }
                        },
                        enabled = !isSubmitting && !isApproved,
                        shape = RoundedCornerShape(FahrRadius.control),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = extras.signFill,
                            contentColor = extras.signInk,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("submit_verification_button"),
                    ) {
                        if (isSubmitting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = extras.signInk,
                                strokeWidth = 2.5.dp,
                            )
                        } else {
                            Icon(
                                imageVector = if (isApproved) Icons.Outlined.Lock else Icons.Outlined.Shield,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = when {
                                    isApproved -> strings.statusApprovedTitle
                                    status == ApprovalStatus.REJECTED || status == ApprovalStatus.PENDING -> strings.resubmitVerification
                                    else -> strings.submitVerification
                                },
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun StatusBanner(
    status: ApprovalStatus,
    approvalNote: String,
    strings: FahrStrings,
) {
    val extras = LocalFahrExtras.current
    val bg: Color
    val contentInk: Color
    val accent: Color
    val title: String
    val body: String
    val icon = when (status) {
        ApprovalStatus.APPROVED -> {
            bg = extras.approachRoute.copy(alpha = 0.14f)
            accent = extras.approachRoute
            contentInk = MaterialTheme.colorScheme.onBackground
            title = strings.statusApprovedTitle
            body = strings.statusApprovedBody
            Icons.Outlined.CheckCircle
        }
        ApprovalStatus.PENDING -> {
            bg = extras.signFill.copy(alpha = 0.22f)
            accent = extras.signFill
            contentInk = MaterialTheme.colorScheme.onBackground
            title = strings.statusPendingTitle
            body = strings.statusPendingBody
            Icons.Outlined.HourglassTop
        }
        ApprovalStatus.REJECTED -> {
            bg = MaterialTheme.colorScheme.error.copy(alpha = 0.12f)
            accent = MaterialTheme.colorScheme.error
            contentInk = MaterialTheme.colorScheme.onBackground
            title = strings.statusRejectedTitle
            body = strings.statusRejectedBody
            Icons.Outlined.ErrorOutline
        }
        ApprovalStatus.NONE -> {
            bg = extras.cardContainer
            accent = extras.signFill
            contentInk = MaterialTheme.colorScheme.onBackground
            title = strings.statusNoneTitle
            body = strings.statusNoneBody
            Icons.Outlined.Shield
        }
    }

    Surface(
        shape = RoundedCornerShape(FahrRadius.card),
        color = bg,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("verification_status_banner"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (status == ApprovalStatus.PENDING) MaterialTheme.colorScheme.onBackground else accent,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = contentInk,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall.copy(color = extras.mutedForeground),
            )
            if (status == ApprovalStatus.REJECTED && approvalNote.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(FahrRadius.control),
                    color = extras.cardContainer,
                    border = extras.depthBorder,
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = strings.adminNoteLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                        Text(
                            text = approvalNote,
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onBackground,
                            ),
                        )
                    }
                }
            }
        }
    }
}
