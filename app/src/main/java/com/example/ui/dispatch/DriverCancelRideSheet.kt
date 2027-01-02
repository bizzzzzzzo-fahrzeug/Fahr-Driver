package com.example.ui.dispatch

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.FahrStrings
import com.example.data.DriverCancelReason
import com.example.ui.theme.FahrRadius
import com.example.ui.theme.FahrSpace
import com.example.ui.theme.LocalFahrExtras

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DriverCancelRideSheet(
    strings: FahrStrings,
    isBusy: Boolean,
    onConfirm: (DriverCancelReason) -> Unit,
    onDismiss: () -> Unit,
) {
    val extras = LocalFahrExtras.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedReason by remember { mutableStateOf<DriverCancelReason?>(null) }

    val options = listOf(
        DriverCancelReason.NO_SHOW to strings.cancelReasonNoShow,
        DriverCancelReason.VEHICLE_ISSUE to strings.cancelReasonVehicleIssue,
        DriverCancelReason.UNREACHABLE to strings.cancelReasonUnreachable,
        DriverCancelReason.SAFETY to strings.cancelReasonSafety,
        DriverCancelReason.OTHER to strings.cancelReasonOther
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = extras.cardContainer,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = FahrSpace.margin, vertical = FahrSpace.stack),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = strings.cancelRideSheetTitle,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = strings.cancelRideSheetSubtitle,
                style = MaterialTheme.typography.bodySmall.copy(color = extras.mutedForeground),
            )

            options.forEach { (reason, label) ->
                val isSelected = selectedReason == reason
                Surface(
                    onClick = { selectedReason = reason },
                    shape = RoundedCornerShape(FahrRadius.control),
                    color = if (isSelected) MaterialTheme.colorScheme.error.copy(alpha = 0.1f) else extras.secondaryContainer,
                    border = if (isSelected) {
                        BorderStroke(1.5.dp, MaterialTheme.colorScheme.error)
                    } else {
                        extras.depthBorder
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cancel_reason_${reason.wireValue}"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = { selectedReason = reason },
                            colors = RadioButtonDefaults.colors(
                                selectedColor = MaterialTheme.colorScheme.error,
                            ),
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onBackground,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            ),
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            Button(
                onClick = { selectedReason?.let(onConfirm) },
                enabled = selectedReason != null && !isBusy,
                shape = RoundedCornerShape(FahrRadius.control),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("confirm_cancel_ride_button"),
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onError,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Text(
                        text = strings.confirmCancelRide,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}
