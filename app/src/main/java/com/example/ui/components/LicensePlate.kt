package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.LocalFahrExtras

/** A German Euro number plate matching bizzzzzzzo-fahrzeug/Fahr. */
@Composable
fun LicensePlate(
    value: String,
    modifier: Modifier = Modifier,
    size: TextUnit = 34.sp,
) {
    val extras = LocalFahrExtras.current
    val raw = size.value
    val bandWidth = (raw * 0.62f).dp
    val borderWidth = (raw / 18f).coerceAtLeast(1.5f).dp
    val cornerRadius = (raw * 0.24f).dp
    val cd = stringResource(R.string.cd_number_plate, value)
    Row(
        modifier = modifier
            .height(IntrinsicSize.Min)
            .semantics(mergeDescendants = true) { contentDescription = cd }
            .clip(RoundedCornerShape(cornerRadius))
            .background(extras.plateFace)
            .border(borderWidth, extras.plateInk, RoundedCornerShape(cornerRadius)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .width(bandWidth)
                .fillMaxHeight()
                .background(extras.plateBand)
                .padding(bottom = (raw * 0.12f).dp),
            verticalArrangement = Arrangement.Bottom,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "D",
                color = extras.plateBandInk,
                fontFamily = BarlowCondensedFamily,
                fontWeight = FontWeight.Bold,
                fontSize = (raw * 0.4f).sp,
                lineHeight = (raw * 0.5f).sp,
            )
        }
        Box(
            modifier = Modifier.padding(
                horizontal = (raw * 0.34f).dp,
                vertical = (raw * 0.1f).dp,
            ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = value,
                color = extras.plateInk,
                fontFamily = BarlowCondensedFamily,
                fontWeight = FontWeight.Bold,
                fontSize = size,
                lineHeight = (raw * 1.2f).sp,
                letterSpacing = (raw * 0.06f).sp,
            )
        }
    }
}
