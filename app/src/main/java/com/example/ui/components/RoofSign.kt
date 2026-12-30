package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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

/** The wordmark, set as a cab's roof sign: black condensed capitals on yellow. */
@Composable
fun RoofSign(
    modifier: Modifier = Modifier,
    size: TextUnit = 17.sp,
) {
    val extras = LocalFahrExtras.current
    val raw = size.value
    val borderWidth = (raw / 12f).coerceAtLeast(1.5f).dp
    val cornerRadius = (raw * 0.36f).dp
    val horizontalPad = (raw * 0.6f).dp
    val verticalPad = (raw * 0.08f).dp
    val cd = stringResource(R.string.cd_fahr_logo)
    Box(
        modifier = modifier
            .semantics(mergeDescendants = true) { contentDescription = cd }
            .clip(RoundedCornerShape(cornerRadius))
            .background(extras.signFill)
            .border(borderWidth, extras.signInk, RoundedCornerShape(cornerRadius))
            .padding(horizontal = horizontalPad, vertical = verticalPad),
    ) {
        Text(
            text = "FAHR",
            color = extras.signInk,
            fontFamily = BarlowCondensedFamily,
            fontWeight = FontWeight.Bold,
            fontSize = size,
            lineHeight = (raw * 1.25f).sp,
            letterSpacing = (raw * 0.16f).sp,
        )
    }
}
