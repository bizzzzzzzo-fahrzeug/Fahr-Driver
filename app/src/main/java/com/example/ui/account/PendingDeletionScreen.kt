package com.example.ui.account

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.AppLanguage
import com.example.core.FahrStrings
import com.example.data.DriverProfile
import com.example.ui.auth.LanguagePillToggle
import com.example.ui.components.RoofSign
import com.example.ui.theme.FahrRadius
import com.example.ui.theme.FahrSpace
import com.example.ui.theme.LocalFahrExtras
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun PendingDeletionScreen(
    profile: DriverProfile,
    language: AppLanguage,
    strings: FahrStrings,
    isBusy: Boolean,
    onLanguageChange: (AppLanguage) -> Unit,
    onRestoreAccount: () -> Unit,
    onSignOut: () -> Unit,
) {
    val extras = LocalFahrExtras.current
    val purgeDateText = remember(profile.purgeAfter, language) {
        val formatter = if (language == AppLanguage.DE) {
            SimpleDateFormat("dd.MM.yyyy · HH:mm", Locale.GERMAN)
        } else {
            SimpleDateFormat("dd MMM yyyy · HH:mm", Locale.ENGLISH)
        }
        profile.purgeAfter?.toDate()?.let { formatter.format(it) } ?: "—"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = FahrSpace.margin, vertical = FahrSpace.inset),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoofSign(size = 16.sp)
            LanguagePillToggle(
                selected = language,
                onSelect = onLanguageChange,
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .widthIn(max = 460.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(FahrSpace.inset),
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                modifier = Modifier.size(68.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(34.dp),
                    )
                }
            }

            Text(
                text = strings.pendingDeletionTitle,
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )

            Text(
                text = strings.pendingDeletionBody,
                style = MaterialTheme.typography.bodyMedium.copy(color = extras.mutedForeground),
                textAlign = TextAlign.Center,
            )

            Surface(
                shape = RoundedCornerShape(FahrRadius.card),
                color = extras.cardContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(FahrSpace.inset),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = strings.purgeAfterLabel.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                    Text(
                        text = purgeDateText,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.testTag("pending_deletion_purge_date"),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = extras.mutedForeground,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = strings.pendingDeletionOfflineNote,
                            style = MaterialTheme.typography.labelSmall.copy(color = extras.mutedForeground),
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            Button(
                onClick = onRestoreAccount,
                enabled = !isBusy,
                shape = RoundedCornerShape(FahrRadius.control),
                colors = ButtonDefaults.buttonColors(
                    containerColor = extras.signFill,
                    contentColor = extras.signInk,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("restore_account_button"),
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = extras.signInk,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = strings.restoreAccountButton,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }

            OutlinedButton(
                onClick = onSignOut,
                enabled = !isBusy,
                shape = RoundedCornerShape(FahrRadius.control),
                border = extras.depthBorder,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("pending_deletion_signout_button"),
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(strings.signOut, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
