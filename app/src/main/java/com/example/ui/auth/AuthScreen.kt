package com.example.ui.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.outlined.LocalTaxi
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.core.AppLanguage
import com.example.core.FahrStrings
import com.example.ui.components.LicensePlate
import com.example.ui.components.RoofSign
import com.example.ui.components.rememberAsyncDrawableBitmap
import com.example.ui.theme.FahrRadius
import com.example.ui.theme.FahrSpace
import com.example.ui.theme.LocalFahrExtras
import kotlinx.coroutines.delay

@Composable
fun AuthScreen(
    language: AppLanguage,
    strings: FahrStrings,
    onLanguageChange: (AppLanguage) -> Unit,
    onAuthSuccess: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val extras = LocalFahrExtras.current
    val isDark = isSystemInDarkTheme()
    val background = MaterialTheme.colorScheme.background

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Wait until initial frame commits so Credential Manager IPC never stalls SurfaceSyncGroup
    LaunchedEffect(Unit) {
        withFrameNanos { }
        delay(600L)
        val cm = CredentialManager.create(context)
        attemptAutoSignIn(
            context = context,
            credentialManager = cm,
            scope = scope,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = {},
        )
    }

    val backdropRes = if (isDark) R.drawable.map_dark else R.drawable.map_light
    val backdropBitmap by rememberAsyncDrawableBitmap(backdropRes, sampleSize = 2)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(background),
    ) {
        // Subtle street map backdrop blended into RAL 1015 ivory / night street ground
        backdropBitmap?.let { bmp ->
            Image(
                bitmap = bmp,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(if (isDark) 0.34f else 0.42f),
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to background.copy(alpha = 0.58f),
                        0.40f to background.copy(alpha = 0.72f),
                        0.72f to background.copy(alpha = 0.94f),
                        1.0f to background,
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = FahrSpace.margin, vertical = FahrSpace.inset),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top bar: Driver badge left, DE/EN toggle right
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = extras.cardContainer.copy(alpha = 0.94f),
                    border = extras.depthBorder,
                    modifier = Modifier.align(Alignment.CenterStart),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(extras.approachRoute),
                        )
                        Text(
                            text = strings.brandSubtitle,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )
                    }
                }

                LanguagePillToggle(
                    selected = language,
                    onSelect = onLanguageChange,
                    modifier = Modifier.align(Alignment.CenterEnd),
                )
            }

            // Centered brand identity matching bizzzzzzzo-fahrzeug/Fahr
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp)
                    .padding(vertical = FahrSpace.pause),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(FahrSpace.inset),
            ) {
                RoofSign(size = 38.sp)

                Surface(
                    shape = CircleShape,
                    color = extras.cardContainer.copy(alpha = 0.92f),
                    border = extras.depthBorder,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LocalTaxi,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Mönchengladbach · NRW",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )
                    }
                }

                Text(
                    text = strings.signInHeadline,
                    style = MaterialTheme.typography.displayMedium.copy(
                        color = MaterialTheme.colorScheme.onBackground,
                    ),
                    textAlign = TextAlign.Center,
                )

                Text(
                    text = strings.signInSubtitle,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        color = extras.mutedForeground,
                    ),
                    textAlign = TextAlign.Center,
                )

                Spacer(Modifier.height(FahrSpace.inline))

                LicensePlate(
                    value = "MG TX 2026",
                    size = 24.sp,
                )
            }

            // Bottom action section
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp),
                verticalArrangement = Arrangement.spacedBy(FahrSpace.item),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (errorMessage != null) {
                    Surface(
                        shape = RoundedCornerShape(FahrRadius.control),
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = errorMessage ?: "",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.Medium,
                            ),
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }

                Button(
                    onClick = {
                        errorMessage = null
                        isLoading = true
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = CredentialManager.create(context),
                            scope = scope,
                            onAuthSuccess = {
                                isLoading = false
                                onAuthSuccess()
                            },
                            onAuthError = { msg ->
                                isLoading = false
                                errorMessage = "${strings.signInFailed}: $msg"
                            },
                            onAuthCancelled = {
                                isLoading = false
                                errorMessage = strings.signInCancelled
                            },
                        )
                    },
                    enabled = !isLoading,
                    shape = RoundedCornerShape(FahrRadius.control),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = extras.signFill,
                        contentColor = extras.signInk,
                        disabledContainerColor = extras.signFill.copy(alpha = 0.55f),
                        disabledContentColor = extras.signInk,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("google_signin_button"),
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = extras.signInk,
                            strokeWidth = 2.5.dp,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.AccountCircle,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = strings.signInGoogleButton,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(vertical = FahrSpace.inline),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.VerifiedUser,
                        contentDescription = null,
                        tint = extras.mutedForeground,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = strings.signInFooterNote,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = extras.mutedForeground,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
fun LanguagePillToggle(
    selected: AppLanguage,
    onSelect: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extras = LocalFahrExtras.current

    Surface(
        shape = CircleShape,
        color = extras.cardContainer,
        border = extras.depthBorder,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppLanguage.entries.forEach { lang ->
                val isSelected = lang == selected
                Surface(
                    shape = CircleShape,
                    color = if (isSelected) extras.signFill else Color.Transparent,
                    onClick = { onSelect(lang) },
                    modifier = Modifier.testTag("lang_toggle_${lang.code}"),
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = lang.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) extras.signInk else extras.mutedForeground,
                            ),
                        )
                    }
                }
            }
        }
    }
}
