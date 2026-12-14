package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.PipelineLogEntry
import com.example.data.ApiKeyRepository
import com.example.data.memory.ConversationMessageEntity
import com.example.data.memory.MemoryFactEntity
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.LavenderGlow
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianCardBorder
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ShareWithArushiSheet(
    onPickImageOrScreenshot: () -> Unit,
    onPickPdfDocument: () -> Unit,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 26.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Brush.linearGradient(listOf(ElectricViolet, NeonMagenta))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = stringResource(R.string.share_with_arushi_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.close_diagnostics_desc),
                    tint = TextSecondary
                )
            }
        }

        Text(
            text = stringResource(R.string.share_with_arushi_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )

        ShareOptionCard(
            icon = Icons.Rounded.PhotoLibrary,
            accent = ElectricViolet,
            title = stringResource(R.string.pick_photo_screenshot_title),
            subtitle = stringResource(R.string.pick_photo_screenshot_sub),
            onClick = onPickImageOrScreenshot,
            testTag = "pick_image_button"
        )

        ShareOptionCard(
            icon = Icons.Rounded.PictureAsPdf,
            accent = LavenderGlow,
            title = stringResource(R.string.pick_pdf_title),
            subtitle = stringResource(R.string.pick_pdf_sub),
            onClick = onPickPdfDocument,
            testTag = "pick_pdf_button"
        )
    }
}

@Composable
private fun ShareOptionCard(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        color = ObsidianCard,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, ObsidianCardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = TextMuted
            )
        }
    }
}

@Composable
fun ApiKeySetupDialog(
    currentGeminiKey: String,
    onDismiss: () -> Unit,
    onSaveKey: (geminiKey: String, connectAfter: Boolean) -> Unit,
    onClearGeminiKey: () -> Unit
) {
    var geminiInput by remember(currentGeminiKey) { mutableStateOf(currentGeminiKey) }
    var revealGemini by remember { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        focusedBorderColor = ElectricViolet,
        unfocusedBorderColor = ObsidianCardBorder,
        focusedLabelColor = LavenderGlow,
        unfocusedLabelColor = TextMuted,
        cursorColor = LavenderGlow
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Key,
                contentDescription = null,
                tint = ElectricViolet
            )
        },
        title = {
            Text(
                text = stringResource(R.string.api_key_title),
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.api_key_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )

                if (currentGeminiKey.isNotBlank()) {
                    Text(
                        text = "Saved key: ${ApiKeyRepository.maskKey(currentGeminiKey)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = EmeraldOnline
                    )
                }

                OutlinedTextField(
                    value = geminiInput,
                    onValueChange = { geminiInput = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.api_key_placeholder)) },
                    visualTransformation = if (revealGemini) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { revealGemini = !revealGemini }) {
                            Icon(
                                imageVector = if (revealGemini) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (revealGemini) "Hide Gemini key" else "Show Gemini key",
                                tint = TextSecondary
                            )
                        }
                    },
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("api_key_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSaveKey(geminiInput, true)
                },
                enabled = geminiInput.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricViolet,
                    contentColor = TextPrimary
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("save_api_key_button")
            ) {
                Text(stringResource(R.string.api_key_save_connect))
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (currentGeminiKey.isNotBlank()) {
                    TextButton(
                        onClick = {
                            onClearGeminiKey()
                            geminiInput = ""
                        },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text(stringResource(R.string.api_key_clear), color = CrimsonError)
                    }
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        }
    )
}

@Composable
fun PipelineDiagnosticsSheet(
    logs: List<PipelineLogEntry>,
    lastLatencyMs: Long?,
    onTestSpeaker: () -> Unit,
    onClear: () -> Unit,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.diagnostics_label),
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onTestSpeaker) {
                    Text("440Hz Test", color = LavenderGlow)
                }
                TextButton(onClick = onClear) {
                    Text(stringResource(R.string.clear_logs), color = TextSecondary)
                }
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.close_diagnostics_desc),
                        tint = TextSecondary
                    )
                }
            }
        }

        Surface(
            color = ObsidianCard,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, ObsidianCardBorder),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
        ) {
            Text(
                text = if (lastLatencyMs != null) {
                    "Last Turn Latency: ${lastLatencyMs}ms (${if (lastLatencyMs < 1100L) "Fast network & audio pipeline" else "Delayed by mobile network / Gemini round-trip"})"
                } else {
                    "Turn Latency: Speak or send a message to measure real-time network & Gemini round-trip time."
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (lastLatencyMs != null && lastLatencyMs < 1100L) EmeraldOnline else TextSecondary,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Surface(
            color = ObsidianDeep,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, ObsidianCardBorder),
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp)
        ) {
            if (logs.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Tap Voice On or 440Hz Test to trace live audio pipeline events.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(24.dp)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(logs.asReversed()) { entry ->
                        Text(
                            text = "${entry.timestamp} [${entry.stage}] ${entry.message}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (entry.isError) Color(0xFFFCA5A5) else LavenderGlow
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ArushiHistorySheet(
    messages: List<ConversationMessageEntity>,
    facts: List<MemoryFactEntity>,
    lastLeftOff: String?,
    onContinueFromLast: () -> Unit,
    onDeleteFact: (String) -> Unit,
    onClearAll: () -> Unit,
    onClose: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val timeFormat = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.US) }
    val displayFacts = remember(facts) {
        facts.filter { it.factKey != "last_left_off" }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Brush.linearGradient(listOf(ElectricViolet, NeonMagenta))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = null,
                        tint = TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = stringResource(R.string.history_sheet_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (messages.isNotEmpty() || facts.isNotEmpty()) {
                    TextButton(
                        onClick = onClearAll,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text(stringResource(R.string.clear_logs), color = CrimsonError)
                    }
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.close_diagnostics_desc),
                        tint = TextSecondary
                    )
                }
            }
        }

        Surface(
            color = ObsidianDeep,
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.dp, ObsidianCardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    "${stringResource(R.string.history_tab_memories)} (${displayFacts.size})",
                    "${stringResource(R.string.history_tab_chats)} (${messages.size})"
                ).forEachIndexed { index, label ->
                    val active = selectedTab == index
                    Surface(
                        color = if (active) ElectricViolet.copy(alpha = 0.24f) else Color.Transparent,
                        shape = RoundedCornerShape(50),
                        border = if (active) BorderStroke(1.dp, ElectricViolet.copy(alpha = 0.75f)) else null,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(50))
                            .clickable { selectedTab = index }
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (active) LavenderGlow else TextSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 10.dp)
                        )
                    }
                }
            }
        }

        if (selectedTab == 0) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!lastLeftOff.isNullOrBlank()) {
                    item {
                        Surface(
                            color = ElectricViolet.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, ElectricViolet.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Psychology,
                                        contentDescription = null,
                                        tint = LavenderGlow,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Where We Left Off",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = LavenderGlow
                                    )
                                }
                                Text(
                                    text = lastLeftOff,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary,
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Button(
                                    onClick = onContinueFromLast,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ElectricViolet,
                                        contentColor = TextPrimary
                                    ),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("continue_last_chat_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.continue_where_left_off))
                                }
                            }
                        }
                    }
                }

                if (displayFacts.isEmpty() && lastLeftOff.isNullOrBlank()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Arushi automatically remembers your name, tasks, preferences, and where you left off across restarts.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextMuted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                } else {
                    items(displayFacts, key = { it.factKey }) { fact ->
                        Surface(
                            color = ObsidianCard,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, ObsidianCardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${fact.category.uppercase(Locale.US)} • ${fact.factKey.replace('_', ' ')}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LavenderGlow
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = fact.factValue,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextPrimary
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteFact(fact.factKey) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete memory",
                                        tint = TextMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            Surface(
                color = ObsidianDeep,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, ObsidianCardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
            ) {
                if (messages.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No past conversations saved yet. Speak or type a command and every turn stays saved here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(24.dp)
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp),
                        reverseLayout = true,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(messages.asReversed(), key = { it.id }) { msg ->
                            val isUser = msg.role == "user"
                            val isAssistant = msg.role == "arushi" || msg.role == "yhwach"
                            val bubbleColor = when {
                                isUser -> ElectricViolet.copy(alpha = 0.16f)
                                isAssistant -> ObsidianCard
                                else -> EmeraldOnline.copy(alpha = 0.14f)
                            }
                            val speakerLabel = when (msg.role) {
                                "user" -> "You"
                                "arushi", "yhwach" -> "Arushi"
                                "attachment" -> "Shared File"
                                "action" -> "Action"
                                else -> msg.role
                            }
                            Surface(
                                color = bubbleColor,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, ObsidianCardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = speakerLabel,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isAssistant) LavenderGlow else EmeraldOnline
                                        )
                                        Text(
                                            text = timeFormat.format(Date(msg.timestamp)),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextMuted
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = msg.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
