package com.example.ui.dispatch

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.example.core.FahrStrings
import com.example.data.RideMessage
import com.example.ui.theme.FahrRadius
import com.example.ui.theme.LocalFahrExtras
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RideChatSheet(
    riderName: String,
    messages: List<RideMessage>,
    strings: FahrStrings,
    isSending: Boolean,
    onSendMessage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val extras = LocalFahrExtras.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var draft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val timeFormatter = remember { SimpleDateFormat("HH:mm", Locale.GERMAN) }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = extras.cardContainer,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = strings.chatTitle,
                        style = MaterialTheme.typography.titleLarge,
                    )
                    if (riderName.isNotBlank()) {
                        Text(
                            text = riderName,
                            style = MaterialTheme.typography.bodySmall.copy(color = extras.mutedForeground),
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("chat_close_button"),
                ) {
                    Icon(Icons.Filled.Close, contentDescription = strings.closeLabel)
                }
            }

            Spacer(Modifier.height(8.dp))

            if (messages.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(horizontal = 24.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ChatBubbleOutline,
                            contentDescription = null,
                            tint = extras.mutedForeground,
                            modifier = Modifier.size(34.dp),
                        )
                        Text(
                            text = strings.chatEmpty,
                            style = MaterialTheme.typography.bodyMedium.copy(color = extras.mutedForeground),
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 180.dp, max = 340.dp),
                ) {
                    items(messages, key = { it.id }) { msg ->
                        val isDriver = msg.senderRole.equals("driver", ignoreCase = true)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (isDriver) Arrangement.End else Arrangement.Start,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(
                                    topStart = FahrRadius.control,
                                    topEnd = FahrRadius.control,
                                    bottomStart = if (isDriver) FahrRadius.control else 4.dp,
                                    bottomEnd = if (isDriver) 4.dp else FahrRadius.control,
                                ),
                                color = if (isDriver) extras.signFill else extras.secondaryContainer,
                                border = if (isDriver) null else extras.depthBorder,
                                modifier = Modifier.widthIn(max = 280.dp),
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                    Text(
                                        text = if (isDriver) strings.driverRole else msg.senderName.ifBlank { strings.riderRole },
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = if (isDriver) extras.signInk.copy(alpha = 0.72f) else extras.mutedForeground,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = msg.text,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            color = if (isDriver) extras.signInk else MaterialTheme.colorScheme.onBackground,
                                        ),
                                    )
                                    msg.createdAt?.toDate()?.let { date ->
                                        Text(
                                            text = timeFormatter.format(date),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = if (isDriver) extras.signInk.copy(alpha = 0.58f) else extras.mutedForeground,
                                            ),
                                            modifier = Modifier.align(Alignment.End),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { if (it.length <= 500) draft = it },
                    placeholder = { Text(strings.chatPlaceholder) },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_input_field"),
                )
                Spacer(Modifier.width(8.dp))
                val canSend = draft.trim().isNotEmpty() && !isSending
                Surface(
                    onClick = {
                        if (canSend) {
                            onSendMessage(draft.trim())
                            draft = ""
                        }
                    },
                    enabled = canSend,
                    shape = CircleShape,
                    color = if (canSend) extras.signFill else extras.secondaryContainer,
                    border = if (canSend) BorderStroke(1.dp, extras.signInk) else null,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("chat_send_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = strings.send,
                            tint = if (canSend) extras.signInk else extras.mutedForeground,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}
