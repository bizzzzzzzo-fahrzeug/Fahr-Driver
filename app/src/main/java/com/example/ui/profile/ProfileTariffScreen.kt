package com.example.ui.profile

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.FlightTakeoff
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NightlightRound
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.AppLanguage
import com.example.core.CityTariff
import com.example.core.FahrStrings
import com.example.core.TariffCatalog
import com.example.data.AppFeatures
import com.example.data.ApprovalStatus
import com.example.data.DriverProfile
import com.example.data.VehicleKind
import com.example.ui.auth.LanguagePillToggle
import com.example.ui.components.LicensePlate
import com.example.ui.theme.FahrRadius
import com.example.ui.theme.FahrSpace
import com.example.ui.theme.LocalFahrExtras

@Composable
fun ProfileTariffScreen(
    profile: DriverProfile,
    features: AppFeatures,
    language: AppLanguage,
    strings: FahrStrings,
    isSaving: Boolean,
    onLanguageChange: (AppLanguage) -> Unit,
    onOpenVerification: () -> Unit,
    onSaveProfile: (
        fullName: String,
        phone: String,
        car: String,
        plate: String,
        vehicleKind: String,
        homeBase: String,
        ordnungsnummer: String,
    ) -> Unit,
    onSignOut: () -> Unit,
    onRequestAccountDeletion: () -> Unit,
) {
    val extras = LocalFahrExtras.current
    val enabledKinds = remember(features) { features.enabledVehicleKinds() }
    val tariff = remember(features.cityId) { TariffCatalog.forCity(features.cityId) }
    val isApproved = profile.driverApproved

    var fullName by remember(profile.uid) { mutableStateOf(profile.fullName) }
    var phone by remember(profile.uid) { mutableStateOf(profile.phone) }
    var car by remember(profile.uid) { mutableStateOf(profile.car) }
    var plate by remember(profile.uid) { mutableStateOf(profile.plate) }
    var vehicleKind by remember(profile.uid) { mutableStateOf(profile.vehicleKind) }
    var homeBase by remember(profile.uid) { mutableStateOf(profile.homeBase) }
    var ordnungsnummer by remember(profile.uid) { mutableStateOf(profile.ordnungsnummer) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var deleteConfirmText by remember { mutableStateOf("") }

    LaunchedEffect(profile.updatedAt) {
        if (fullName.isBlank()) fullName = profile.fullName
        if (phone.isBlank()) phone = profile.phone
        if (car.isBlank()) car = profile.car
        if (plate.isBlank()) plate = profile.plate
        if (homeBase.isBlank()) homeBase = profile.homeBase
        if (ordnungsnummer.isBlank()) ordnungsnummer = profile.ordnungsnummer
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = FahrSpace.margin, vertical = FahrSpace.inset),
            verticalArrangement = Arrangement.spacedBy(FahrSpace.inset),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = strings.profileTitle,
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                LanguagePillToggle(
                    selected = language,
                    onSelect = onLanguageChange,
                )
            }

            // Verification status summary card
            val statusBadgeBg = when (profile.approvalStatusEnum) {
                ApprovalStatus.APPROVED -> extras.signFill
                ApprovalStatus.PENDING -> extras.secondaryContainer
                ApprovalStatus.REJECTED -> MaterialTheme.colorScheme.error.copy(alpha = 0.14f)
                ApprovalStatus.NONE -> extras.secondaryContainer
            }
            val statusBadgeInk = when (profile.approvalStatusEnum) {
                ApprovalStatus.APPROVED -> extras.signInk
                ApprovalStatus.REJECTED -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.onBackground
            }
            val statusText = when (profile.approvalStatusEnum) {
                ApprovalStatus.APPROVED -> strings.statusApprovedTitle
                ApprovalStatus.PENDING -> strings.statusPendingTitle
                ApprovalStatus.REJECTED -> strings.statusRejectedTitle
                ApprovalStatus.NONE -> strings.statusNoneTitle
            }

            Surface(
                shape = RoundedCornerShape(FahrRadius.card),
                color = extras.cardContainer,
                border = extras.depthBorder,
                shadowElevation = extras.cardElevation,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(FahrSpace.inset),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = statusBadgeBg,
                            modifier = Modifier.size(44.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (profile.driverApproved) Icons.Outlined.CheckCircle else Icons.Outlined.Shield,
                                    contentDescription = null,
                                    tint = statusBadgeInk,
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    color = MaterialTheme.colorScheme.onBackground,
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                            Text(
                                text = profile.email.ifBlank { profile.fullName },
                                style = MaterialTheme.typography.bodySmall.copy(color = extras.mutedForeground),
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenVerification,
                            shape = RoundedCornerShape(FahrRadius.control),
                            border = extras.depthBorder,
                            modifier = Modifier.testTag("open_verification_button"),
                        ) {
                            Text(strings.editDocuments, style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    if (plate.isNotBlank()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            LicensePlate(value = plate, size = 22.sp)
                        }
                    }
                }
            }

            // Active City Tariff Card matching bizzzzzzzo-fahrzeug/Fahr
            ActiveCityTariffCard(
                tariff = tariff,
                features = features,
                language = language,
                strings = strings,
            )

            // Editable Driver Profile Form
            Surface(
                shape = RoundedCornerShape(FahrRadius.card),
                color = extras.cardContainer,
                border = extras.depthBorder,
                shadowElevation = extras.cardElevation,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text(strings.fieldFullName) },
                        leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_fullname_input"),
                    )

                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text(strings.fieldPhone) },
                        leadingIcon = { Icon(Icons.Outlined.Phone, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_phone_input"),
                    )

                    if (isApproved) {
                        Surface(
                            shape = RoundedCornerShape(FahrRadius.control),
                            color = extras.secondaryContainer,
                            border = extras.depthBorder,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_approved_locked_notice"),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = strings.approvedFieldsLockedNote,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = MaterialTheme.colorScheme.onBackground,
                                    ),
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(strings.fieldVehicleKind, style = MaterialTheme.typography.titleSmall)
                        val tierChoices = if (isApproved) listOf(profile.vehicleKindEnum) else enabledKinds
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
                                    val label = when (kind) {
                                        VehicleKind.TAXI -> strings.vehicleTaxi
                                        VehicleKind.FAHR -> strings.vehicleFahr
                                        VehicleKind.GREEN -> strings.vehicleGreen
                                        VehicleKind.XL -> strings.vehicleXl
                                    }
                                    FilterChip(
                                        selected = vehicleKind == kind.wireValue,
                                        onClick = { if (!isApproved) vehicleKind = kind.wireValue },
                                        enabled = !isApproved,
                                        label = { Text(label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = extras.signFill,
                                            selectedLabelColor = extras.signInk,
                                        ),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("profile_tier_${kind.wireValue}"),
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = car,
                        onValueChange = { car = it },
                        label = { Text(strings.fieldCar) },
                        leadingIcon = { Icon(Icons.Outlined.DirectionsCar, contentDescription = null) },
                        enabled = !isApproved,
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_car_input"),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedTextField(
                            value = plate,
                            onValueChange = { plate = it.uppercase() },
                            label = { Text(strings.fieldPlate) },
                            enabled = !isApproved,
                            singleLine = true,
                            modifier = Modifier
                                .weight(1.2f)
                                .testTag("profile_plate_input"),
                        )
                        OutlinedTextField(
                            value = ordnungsnummer,
                            onValueChange = { ordnungsnummer = it },
                            label = { Text(strings.fieldOrdnungsnummer) },
                            leadingIcon = { Icon(Icons.Outlined.Badge, contentDescription = null) },
                            enabled = !isApproved,
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_ordnung_input"),
                        )
                    }

                    OutlinedTextField(
                        value = homeBase,
                        onValueChange = { homeBase = it },
                        label = { Text(strings.fieldHomeBase) },
                        leadingIcon = { Icon(Icons.Outlined.LocationOn, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_homebase_input"),
                    )

                    Spacer(Modifier.height(4.dp))

                    Button(
                        onClick = {
                            onSaveProfile(fullName, phone, car, plate, vehicleKind, homeBase, ordnungsnummer)
                        },
                        enabled = !isSaving,
                        shape = RoundedCornerShape(FahrRadius.control),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = extras.signFill,
                            contentColor = extras.signInk,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("save_profile_button"),
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = extras.signInk, strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                strings.saveProfile,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                    }
                }
            }

            // Sign Out
            OutlinedButton(
                onClick = onSignOut,
                shape = RoundedCornerShape(FahrRadius.control),
                border = extras.depthBorder,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("sign_out_button"),
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(strings.signOut, style = MaterialTheme.typography.labelLarge)
            }

            // Two-stage Account Deletion card
            Surface(
                shape = RoundedCornerShape(FahrRadius.card),
                color = extras.cardContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(FahrSpace.inset),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = strings.deleteAccountTitle,
                            style = MaterialTheme.typography.titleSmall.copy(
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                    }
                    Text(
                        text = strings.deleteAccountBody,
                        style = MaterialTheme.typography.bodySmall.copy(color = extras.mutedForeground),
                    )
                    OutlinedButton(
                        onClick = {
                            deleteConfirmText = ""
                            showDeleteDialog = true
                        },
                        enabled = !isSaving,
                        shape = RoundedCornerShape(FahrRadius.control),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("delete_account_button"),
                    ) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.deleteAccountButton, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
        }
    }

    if (showDeleteDialog) {
        val matchesKeyword = deleteConfirmText.trim() == strings.deleteConfirmKeyword
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            containerColor = extras.cardContainer,
            title = {
                Text(
                    text = strings.deleteConfirmTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = strings.deleteConfirmBody,
                        style = MaterialTheme.typography.bodySmall.copy(color = extras.mutedForeground),
                    )
                    OutlinedTextField(
                        value = deleteConfirmText,
                        onValueChange = { deleteConfirmText = it },
                        label = { Text(strings.deleteConfirmHint) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("delete_confirm_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        deleteConfirmText = ""
                        onRequestAccountDeletion()
                    },
                    enabled = matchesKeyword && !isSaving,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier.testTag("confirm_delete_account_button"),
                ) {
                    Text(strings.deleteConfirmAction)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        deleteConfirmText = ""
                    },
                    modifier = Modifier.testTag("cancel_delete_account_button"),
                ) {
                    Text(strings.cancelLabel)
                }
            },
        )
    }
}

@Composable
private fun ActiveCityTariffCard(
    tariff: CityTariff,
    features: AppFeatures,
    language: AppLanguage,
    strings: FahrStrings,
) {
    val extras = LocalFahrExtras.current
    Surface(
        shape = RoundedCornerShape(FahrRadius.card),
        color = extras.secondaryContainer,
        border = extras.depthBorder,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("official_tariff_card"),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column {
                    Text(
                        text = strings.officialTariffTitle.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = extras.mutedForeground,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                    Text(
                        text = tariff.displayName,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = extras.signFill,
                ) {
                    Text(
                        text = "${strings.effectivePrefix} ${tariff.effectiveLabel}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = extras.signInk,
                            fontWeight = FontWeight.Bold,
                        ),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            if (tariff.hasDistinctNightBase) {
                TariffLine(
                    label = "${strings.baseFareLabel} · ${strings.dayRateLabel}",
                    value = TariffCatalog.formatEuro(tariff.baseDayCents, language),
                )
                TariffLine(
                    label = "${strings.baseFareLabel} · ${strings.nightRateLabel}",
                    value = TariffCatalog.formatEuro(tariff.baseNightCents, language),
                    highlight = true,
                )
            } else {
                TariffLine(
                    label = strings.baseFareLabel,
                    value = TariffCatalog.formatEuro(tariff.baseDayCents, language),
                )
            }

            if (tariff.hasDistinctNightRate) {
                TariffLine(
                    label = strings.dayRateLabel,
                    value = "${TariffCatalog.formatEuro(tariff.perKmDayCents, language)} / km",
                )
                TariffLine(
                    label = strings.nightRateLabel,
                    value = "${TariffCatalog.formatEuro(tariff.perKmNightCents, language)} / km",
                    highlight = true,
                )
            } else {
                TariffLine(
                    label = strings.dayNightRateLabel,
                    value = "${TariffCatalog.formatEuro(tariff.perKmDayCents, language)} / km",
                )
            }

            if (tariff.hasDistinctNightRate || tariff.hasDistinctNightBase) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        Icons.Outlined.NightlightRound,
                        contentDescription = null,
                        tint = extras.mutedForeground,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = strings.nightHoursNote,
                        style = MaterialTheme.typography.labelSmall.copy(color = extras.mutedForeground),
                    )
                }
            }

            // Feature-flag compliance badges
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (features.mindestentgeltEnabled && features.mindestentgeltCents > 0L) {
                    Surface(
                        shape = CircleShape,
                        color = extras.signFill.copy(alpha = 0.25f),
                        border = BorderStroke(1.dp, extras.signFill),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(Icons.Outlined.Gavel, contentDescription = null, tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(13.dp))
                            Text(
                                text = "${strings.minFareBadge}: ${TariffCatalog.formatEuro(features.mindestentgeltCents, language)}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = MaterialTheme.colorScheme.onBackground,
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                        }
                    }
                }
                if (features.rueckkehrpflichtEnabled) {
                    Surface(
                        shape = CircleShape,
                        color = extras.approachRoute.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, extras.approachRoute.copy(alpha = 0.55f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(Icons.Outlined.Home, contentDescription = null, tint = extras.approachRoute, modifier = Modifier.size(13.dp))
                            Text(
                                text = strings.returnDutyBadge,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = MaterialTheme.colorScheme.onBackground,
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                        }
                    }
                }
            }

            // Airport Flat Rates
            if (tariff.airportFlats.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        Icons.Outlined.FlightTakeoff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = strings.airportFlatsTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }

                if (features.airportFlatRatesEnabled) {
                    tariff.airportFlats.forEach { flat ->
                        TariffLine(
                            label = "${flat.code} · ${if (language == AppLanguage.DE) flat.nameDe else flat.nameEn}",
                            value = TariffCatalog.formatEuroCompact(flat.eur * 100L, language),
                        )
                    }
                    Text(
                        text = strings.airportMglMeteredNote,
                        style = MaterialTheme.typography.labelSmall.copy(color = extras.mutedForeground),
                    )
                } else {
                    Text(
                        text = strings.airportFlatsDisabledNote,
                        style = MaterialTheme.typography.bodySmall.copy(color = extras.mutedForeground),
                    )
                }
            }
        }
    }
}

@Composable
private fun TariffLine(
    label: String,
    value: String,
    highlight: Boolean = false,
) {
    val extras = LocalFahrExtras.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                color = if (highlight) MaterialTheme.colorScheme.onBackground else extras.mutedForeground,
                fontWeight = if (highlight) FontWeight.SemiBold else FontWeight.Normal,
            ),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Bold,
            ),
        )
    }
}
