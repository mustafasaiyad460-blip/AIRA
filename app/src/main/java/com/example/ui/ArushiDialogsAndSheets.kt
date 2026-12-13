package com.example.ui

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.OpenInNew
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
import androidx.compose.ui.platform.LocalContext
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
import com.example.data.AssistantPersona
import com.example.data.memory.ConversationMessageEntity
import com.example.data.memory.MemoryFactEntity
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.LocalPersonaPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ShareWithArushiSheet(
    activePersona: AssistantPersona,
    onPickImageOrScreenshot: () -> Unit,
    onPickPdfDocument: () -> Unit,
    onClose: () -> Unit
) {
    val palette = LocalPersonaPalette.current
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
                        .background(Brush.linearGradient(listOf(palette.primaryAccent, palette.secondaryAccent))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = palette.buttonContentOnAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = "Show ${activePersona.displayName}",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary
                )
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.close_diagnostics_desc),
                    tint = palette.textSecondary
                )
            }
        }

        Text(
            text = "Upload a screenshot, photo, image, or PDF and ${activePersona.displayName} will inspect and explain everything inside.",
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary
        )

        ShareOptionCard(
            icon = Icons.Rounded.PhotoLibrary,
            accent = palette.primaryAccent,
            title = stringResource(R.string.pick_photo_screenshot_title),
            subtitle = stringResource(R.string.pick_photo_screenshot_sub),
            onClick = onPickImageOrScreenshot,
            testTag = "pick_image_button"
        )

        ShareOptionCard(
            icon = Icons.Rounded.PictureAsPdf,
            accent = palette.brightAccent,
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
    val palette = LocalPersonaPalette.current
    Surface(
        color = palette.card,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, palette.cardBorder),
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
                    color = palette.textPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = palette.textMuted
            )
        }
    }
}

@Composable
fun ApiKeySetupDialog(
    currentGeminiKey: String,
    currentElevenLabsKey: String,
    currentVoiceId: String,
    onDismiss: () -> Unit,
    onSaveConfig: (geminiKey: String, elevenLabsKey: String, voiceId: String, connectAfter: Boolean) -> Unit,
    onClearGeminiKey: () -> Unit,
    onClearElevenLabsKey: () -> Unit
) {
    val palette = LocalPersonaPalette.current
    val context = LocalContext.current
    var geminiInput by remember(currentGeminiKey) { mutableStateOf(currentGeminiKey) }
    var elevenKeyInput by remember(currentElevenLabsKey) { mutableStateOf(currentElevenLabsKey) }
    var voiceIdInput by remember(currentVoiceId) {
        mutableStateOf(currentVoiceId.ifBlank { ApiKeyRepository.DEFAULT_ELEVENLABS_VOICE_ID })
    }
    var revealGemini by remember { mutableStateOf(false) }
    var revealEleven by remember { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = palette.textPrimary,
        unfocusedTextColor = palette.textPrimary,
        focusedBorderColor = palette.primaryAccent,
        unfocusedBorderColor = palette.cardBorder,
        focusedLabelColor = palette.brightAccent,
        unfocusedLabelColor = palette.textMuted,
        cursorColor = palette.brightAccent
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Key,
                contentDescription = null,
                tint = palette.primaryAccent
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
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Add your Gemini API key for Arushi & Yhwach, plus optional ElevenLabs API key for Yhwach Voice ID 0hh7H4ZVAtaGpm1VZyEN.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )

                if (currentGeminiKey.isNotBlank()) {
                    Text(
                        text = "Gemini key: ${ApiKeyRepository.maskKey(currentGeminiKey)}",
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
                                tint = palette.textSecondary
                            )
                        }
                    },
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("api_key_input")
                )

                if (currentElevenLabsKey.isNotBlank()) {
                    Text(
                        text = "ElevenLabs Yhwach voice active: ${ApiKeyRepository.maskKey(currentElevenLabsKey)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.brightAccent
                    )
                }

                OutlinedTextField(
                    value = elevenKeyInput,
                    onValueChange = { elevenKeyInput = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.elevenlabs_key_placeholder)) },
                    visualTransformation = if (revealEleven) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { revealEleven = !revealEleven }) {
                            Icon(
                                imageVector = if (revealEleven) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (revealEleven) "Hide ElevenLabs key" else "Show ElevenLabs key",
                                tint = palette.textSecondary
                            )
                        }
                    },
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("elevenlabs_api_key_input")
                )

                OutlinedTextField(
                    value = voiceIdInput,
                    onValueChange = { voiceIdInput = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.elevenlabs_voice_placeholder)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = palette.primaryAccent
                        )
                    },
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("elevenlabs_voice_id_input")
                )

                val resolvedVoice = voiceIdInput.trim().ifEmpty { ApiKeyRepository.DEFAULT_ELEVENLABS_VOICE_ID }
                Surface(
                    color = palette.card,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, palette.cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            runCatching {
                                val intent = Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse("https://elevenlabs.io/voices/$resolvedVoice")
                                ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                                context.startActivity(intent)
                            }
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Preview Yhwach Voice on ElevenLabs",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.brightAccent
                            )
                            Text(
                                text = "elevenlabs.io/voices/$resolvedVoice",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.OpenInNew,
                            contentDescription = "Open ElevenLabs voice page",
                            tint = palette.primaryAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSaveConfig(
                        geminiInput,
                        elevenKeyInput,
                        voiceIdInput.ifBlank { ApiKeyRepository.DEFAULT_ELEVENLABS_VOICE_ID },
                        geminiInput.trim().isNotEmpty()
                    )
                },
                enabled = geminiInput.trim().isNotEmpty() || elevenKeyInput.trim().isNotEmpty() || voiceIdInput.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primaryAccent,
                    contentColor = palette.buttonContentOnAccent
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
                if (currentGeminiKey.isNotBlank() || currentElevenLabsKey.isNotBlank()) {
                    TextButton(
                        onClick = {
                            if (currentGeminiKey.isNotBlank()) {
                                onClearGeminiKey()
                                geminiInput = ""
                            }
                            if (currentElevenLabsKey.isNotBlank()) {
                                onClearElevenLabsKey()
                                elevenKeyInput = ""
                            }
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
                    Text("Cancel", color = palette.textSecondary)
                }
            }
        }
    )
}

@Composable
fun PipelineDiagnosticsSheet(
    logs: List<PipelineLogEntry>,
    onTestSpeaker: () -> Unit,
    onClear: () -> Unit,
    onClose: () -> Unit
) {
    val palette = LocalPersonaPalette.current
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
                color = palette.textPrimary
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onTestSpeaker) {
                    Text("440Hz Test", color = palette.brightAccent)
                }
                TextButton(onClick = onClear) {
                    Text(stringResource(R.string.clear_logs), color = palette.textSecondary)
                }
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.close_diagnostics_desc),
                        tint = palette.textSecondary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Surface(
            color = palette.backgroundDeep,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, palette.cardBorder),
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
                        color = palette.textMuted,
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
                            color = if (entry.isError) Color(0xFFFCA5A5) else palette.brightAccent
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ArushiHistorySheet(
    activePersona: AssistantPersona,
    messages: List<ConversationMessageEntity>,
    facts: List<MemoryFactEntity>,
    lastLeftOff: String?,
    onContinueFromLast: () -> Unit,
    onDeleteFact: (String) -> Unit,
    onClearAll: () -> Unit,
    onClose: () -> Unit
) {
    val palette = LocalPersonaPalette.current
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
                        .background(Brush.linearGradient(listOf(palette.primaryAccent, palette.secondaryAccent))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = null,
                        tint = palette.buttonContentOnAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = stringResource(R.string.history_sheet_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary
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
                        tint = palette.textSecondary
                    )
                }
            }
        }

        Surface(
            color = palette.backgroundDeep,
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.dp, palette.cardBorder),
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
                        color = if (active) palette.primaryAccent.copy(alpha = 0.24f) else Color.Transparent,
                        shape = RoundedCornerShape(50),
                        border = if (active) BorderStroke(1.dp, palette.primaryAccent.copy(alpha = 0.75f)) else null,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(50))
                            .clickable { selectedTab = index }
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (active) palette.brightAccent else palette.textSecondary,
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
                            color = palette.primaryAccent.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, palette.primaryAccent.copy(alpha = 0.55f)),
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
                                        tint = palette.brightAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Where We Left Off",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = palette.brightAccent
                                    )
                                }
                                Text(
                                    text = lastLeftOff,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textPrimary,
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Button(
                                    onClick = onContinueFromLast,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.primaryAccent,
                                        contentColor = palette.buttonContentOnAccent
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
                                text = "${activePersona.displayName} automatically remembers your name, tasks, preferences, and where you left off across restarts.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textMuted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                } else {
                    items(displayFacts, key = { it.factKey }) { fact ->
                        Surface(
                            color = palette.card,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, palette.cardBorder),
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
                                        color = palette.brightAccent
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = fact.factValue,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.textPrimary
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteFact(fact.factKey) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete memory",
                                        tint = palette.textMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            Surface(
                color = palette.backgroundDeep,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, palette.cardBorder),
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
                            color = palette.textMuted,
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
                                isUser -> palette.primaryAccent.copy(alpha = 0.16f)
                                isAssistant -> palette.card
                                else -> EmeraldOnline.copy(alpha = 0.14f)
                            }
                            val speakerLabel = when (msg.role) {
                                "user" -> "You"
                                "arushi" -> "Arushi"
                                "yhwach" -> "Yhwach"
                                "attachment" -> "Shared File"
                                "action" -> "Action"
                                else -> msg.role
                            }
                            Surface(
                                color = bubbleColor,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, palette.cardBorder),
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
                                            color = if (isAssistant) palette.brightAccent else EmeraldOnline
                                        )
                                        Text(
                                            text = timeFormat.format(Date(msg.timestamp)),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textMuted
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = msg.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.textPrimary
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
