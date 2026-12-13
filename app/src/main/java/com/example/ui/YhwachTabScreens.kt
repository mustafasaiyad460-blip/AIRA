package com.example.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.rounded.VolumeUp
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.audio.VoiceProfile
import com.example.data.ApiKeyRepository
import com.example.data.AssistantPersona
import com.example.data.PersonaPalette
import com.example.data.memory.ConversationMessageEntity
import com.example.data.memory.MemoryFactEntity
import com.example.live.AssistantState
import com.example.live.LiveTranscriptSnapshot
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.LocalPersonaPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PersonaSelectionCards(
    activePersona: AssistantPersona,
    onSelectPersona: (AssistantPersona) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPersonaPalette.current
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Switch AI Companion",
            style = MaterialTheme.typography.labelLarge,
            color = palette.brightAccent
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AssistantPersona.entries.forEach { persona ->
                val selected = persona == activePersona
                val pTheme = PersonaPalette.forPersona(persona)
                Surface(
                    color = if (selected) pTheme.primaryAccent.copy(alpha = 0.20f) else palette.card,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) pTheme.brightAccent else palette.cardBorder.copy(alpha = 0.7f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onSelectPersona(persona) }
                        .minimumInteractiveComponentSize()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PersonaEmblem(persona = persona, modifier = Modifier.size(30.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = persona.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (selected) pTheme.brightAccent else palette.textPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (persona == AssistantPersona.ARUSHI) {
                                        "Voice: Leda (Female)"
                                    } else {
                                        "ElevenLabs / Charon"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Active",
                                    tint = pTheme.brightAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun YhwachChatTabView(
    activePersona: AssistantPersona,
    messages: List<ConversationMessageEntity>,
    transcript: LiveTranscriptSnapshot,
    assistantState: AssistantState,
    lastLeftOff: String?,
    onContinueFromLast: () -> Unit,
    onOpenHistorySheet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPersonaPalette.current
    val timeFormat = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.US) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${activePersona.displayName} • Conversation Log",
                style = MaterialTheme.typography.titleMedium,
                color = palette.brightAccent
            )
            TextButton(onClick = onOpenHistorySheet) {
                Icon(
                    imageVector = Icons.Rounded.History,
                    contentDescription = null,
                    tint = palette.brightAccent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Memories", color = palette.brightAccent)
            }
        }

        if (!lastLeftOff.isNullOrBlank()) {
            Surface(
                color = palette.primaryAccent.copy(alpha = 0.12f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, palette.primaryAccent.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Psychology,
                        contentDescription = null,
                        tint = palette.brightAccent
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Previous Session",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.brightAccent
                        )
                        Text(
                            text = lastLeftOff,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = onContinueFromLast,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primaryAccent,
                            contentColor = palette.buttonContentOnAccent
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Resume")
                    }
                }
            }
        }

        Surface(
            color = palette.surface.copy(alpha = 0.88f),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, palette.cardBorder.copy(alpha = 0.7f)),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            if (messages.isEmpty() && transcript.userHeard.isBlank() && transcript.arushiSaid.isBlank()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Speak using Voice On or type below to talk with ${activePersona.displayName}. Every exchange stays preserved here.",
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
                    if (assistantState == AssistantState.SPEAKING && transcript.arushiSaid.isNotBlank()) {
                        item(key = "live_assistant_stream") {
                            ChatBubbleCard(
                                speaker = "${activePersona.displayName} (Live)",
                                text = transcript.arushiSaid,
                                timeText = "Now",
                                isUser = false,
                                isAssistant = true
                            )
                        }
                    }
                    if (transcript.userHeard.isNotBlank() && assistantState == AssistantState.LISTENING) {
                        item(key = "live_user_stream") {
                            ChatBubbleCard(
                                speaker = "You (Live)",
                                text = transcript.userHeard,
                                timeText = "Now",
                                isUser = true,
                                isAssistant = false
                            )
                        }
                    }
                    items(messages.asReversed(), key = { it.id }) { msg ->
                        val isUser = msg.role == "user"
                        val isAssistant = msg.role == "arushi" || msg.role == "yhwach"
                        val speaker = when (msg.role) {
                            "user" -> "You"
                            "arushi" -> "Arushi"
                            "yhwach" -> "Yhwach"
                            "attachment" -> "Shared File"
                            "action" -> "Executed Action"
                            else -> msg.role
                        }
                        ChatBubbleCard(
                            speaker = speaker,
                            text = msg.text,
                            timeText = timeFormat.format(Date(msg.timestamp)),
                            isUser = isUser,
                            isAssistant = isAssistant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatBubbleCard(
    speaker: String,
    text: String,
    timeText: String,
    isUser: Boolean,
    isAssistant: Boolean
) {
    val palette = LocalPersonaPalette.current
    Surface(
        color = when {
            isUser -> palette.primaryAccent.copy(alpha = 0.16f)
            isAssistant -> palette.card
            else -> EmeraldOnline.copy(alpha = 0.14f)
        },
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            1.dp,
            if (isUser) palette.primaryAccent.copy(alpha = 0.55f) else palette.cardBorder.copy(alpha = 0.7f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = speaker,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isAssistant) palette.brightAccent else if (isUser) palette.textPrimary else EmeraldOnline
                )
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted
                )
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textPrimary
            )
        }
    }
}

@Composable
fun YhwachTasksTabView(
    activePersona: AssistantPersona,
    facts: List<MemoryFactEntity>,
    savedUserName: String?,
    onAddTask: (String) -> Unit,
    onDeleteFact: (String) -> Unit,
    onAskYhwachToReview: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPersonaPalette.current
    var draftTask by remember { mutableStateOf("") }
    val displayFacts = remember(facts) {
        facts.filter { it.factKey != "last_left_off" }
    }
    val taskFacts = remember(displayFacts) {
        displayFacts.filter {
            it.category.equals("task", ignoreCase = true) ||
                it.category.equals("reminder", ignoreCase = true)
        }
    }
    val memoryFacts = remember(displayFacts) {
        displayFacts.filterNot {
            it.category.equals("task", ignoreCase = true) ||
                it.category.equals("reminder", ignoreCase = true)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Tasks & Shared Memory",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.brightAccent
                )
                Text(
                    text = if (!savedUserName.isNullOrBlank()) {
                        "Active profile: $savedUserName • ${taskFacts.size} task(s)"
                    } else {
                        "${taskFacts.size} active task(s) • ${memoryFacts.size} saved memory fact(s)"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
            }
            Button(
                onClick = onAskYhwachToReview,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primaryAccent,
                    contentColor = palette.buttonContentOnAccent
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text("Brief Me")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = draftTask,
                onValueChange = { draftTask = it },
                singleLine = true,
                placeholder = { Text("Add a task or reminder for ${activePersona.displayName}…") },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = palette.textPrimary,
                    unfocusedTextColor = palette.textPrimary,
                    focusedBorderColor = palette.primaryAccent,
                    unfocusedBorderColor = palette.cardBorder,
                    cursorColor = palette.brightAccent
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("add_task_input")
            )
            Button(
                onClick = {
                    if (draftTask.isNotBlank()) {
                        onAddTask(draftTask)
                        draftTask = ""
                    }
                },
                enabled = draftTask.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primaryAccent,
                    contentColor = palette.buttonContentOnAccent
                ),
                modifier = Modifier
                    .height(54.dp)
                    .testTag("add_task_button")
            ) {
                Icon(imageVector = Icons.Rounded.Add, contentDescription = "Add task")
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (taskFacts.isEmpty() && memoryFacts.isEmpty()) {
                item {
                    Surface(
                        color = palette.card,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, palette.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No tasks or memories recorded yet. Add a task above or tell ${activePersona.displayName} anything to remember.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(24.dp)
                        )
                    }
                }
            }
            items(taskFacts, key = { it.factKey }) { task ->
                TaskOrMemoryCard(
                    title = task.category.uppercase(Locale.US),
                    value = task.factValue,
                    accent = palette.brightAccent,
                    onDelete = { onDeleteFact(task.factKey) }
                )
            }
            if (memoryFacts.isNotEmpty()) {
                item {
                    Text(
                        text = "Remembered Knowledge",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
                items(memoryFacts, key = { it.factKey }) { fact ->
                    TaskOrMemoryCard(
                        title = "${fact.category.uppercase(Locale.US)} • ${fact.factKey.replace('_', ' ')}",
                        value = fact.factValue,
                        accent = EmeraldOnline,
                        onDelete = { onDeleteFact(fact.factKey) }
                    )
                }
            }
        }
    }
}

@Composable
private fun TaskOrMemoryCard(
    title: String,
    value: String,
    accent: Color,
    onDelete: () -> Unit
) {
    val palette = LocalPersonaPalette.current
    Surface(
        color = palette.card,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, palette.cardBorder.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.TaskAlt,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textPrimary
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.minimumInteractiveComponentSize()) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Remove item",
                    tint = palette.textMuted
                )
            }
        }
    }
}

@Composable
fun YhwachCompanionTabView(
    activePersona: AssistantPersona,
    assistantState: AssistantState,
    emotion: ArushiEmotion,
    micLevel: Float,
    speakerLevel: Float,
    isCameraActive: Boolean,
    isFrontCamera: Boolean,
    voiceProfile: VoiceProfile?,
    onSelectPersona: (AssistantPersona) -> Unit,
    onToggleCamera: () -> Unit,
    onFlipCamera: () -> Unit,
    onCloseCamera: () -> Unit,
    onFrameCaptured: (ByteArray) -> Unit,
    onSelectEmotion: (ArushiEmotion) -> Unit,
    onOpenVoiceId: () -> Unit,
    onExecuteHint: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPersonaPalette.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PersonaSelectionCards(
            activePersona = activePersona,
            onSelectPersona = onSelectPersona
        )

        Surface(
            color = palette.surface.copy(alpha = 0.88f),
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, palette.dimAccent.copy(alpha = 0.7f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.35f)
                        .clip(RoundedCornerShape(18.dp))
                ) {
                    if (isCameraActive) {
                        ArushiLiveCameraPreview(
                            isFrontCamera = isFrontCamera,
                            onFrameCaptured = onFrameCaptured,
                            onFlipCamera = onFlipCamera,
                            onCloseCamera = onCloseCamera,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        ArushiLivePortrait(
                            assistantState = assistantState,
                            emotion = emotion,
                            micLevel = micLevel,
                            speakerLevel = speakerLevel,
                            persona = activePersona,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                ArushiAudioWaveform(
                    assistantState = assistantState,
                    emotion = emotion,
                    micLevel = micLevel,
                    speakerLevel = speakerLevel
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onToggleCamera,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isCameraActive) EmeraldOnline else palette.primaryAccent,
                            contentColor = if (isCameraActive) Color(0xFF060508) else palette.buttonContentOnAccent
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("camera_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (isCameraActive) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isCameraActive) "Camera Active" else "Open Live Camera")
                    }

                    Button(
                        onClick = onOpenVoiceId,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.card,
                            contentColor = palette.brightAccent
                        ),
                        border = BorderStroke(1.dp, palette.dimAccent),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("voice_id_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (voiceProfile?.enabled == true) "Voice Shield ON" else "Voice ID")
                    }
                }
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(ArushiEmotion.entries) { stance ->
                val selected = stance == emotion
                Surface(
                    color = if (selected) palette.primaryAccent.copy(alpha = 0.24f) else palette.card,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, if (selected) palette.brightAccent else palette.cardBorder),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { onSelectEmotion(stance) }
                ) {
                    Text(
                        text = stance.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) palette.brightAccent else palette.textSecondary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }

        Text(
            text = "Device & Automation Commands",
            style = MaterialTheme.typography.labelLarge,
            color = palette.textSecondary
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val commands = listOf(
                "Open WhatsApp" to "WhatsApp kholo",
                "Message on WhatsApp" to "Mom ko WhatsApp pe message likho ki main ghar pahunch kar call karunga",
                "Call Mom" to "Call Mom",
                "Open YouTube" to "YouTube open karo"
            )
            items(commands) { (label, prompt) ->
                Surface(
                    color = palette.card,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, palette.dimAccent.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { onExecuteHint(prompt) }
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.brightAccent,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun YhwachSettingsTabView(
    activePersona: AssistantPersona,
    savedGeminiKey: String,
    savedElevenLabsKey: String,
    savedVoiceId: String,
    voiceProfile: VoiceProfile?,
    hasMicPermission: Boolean,
    hasCameraPermission: Boolean,
    hasContactsPermission: Boolean,
    hasCallPermission: Boolean,
    hasSmsPermission: Boolean,
    isWhatsAppAutoSendEnabled: Boolean,
    isBackgroundRestricted: Boolean,
    onSelectPersona: (AssistantPersona) -> Unit,
    onOpenApiConfig: () -> Unit,
    onOpenVoiceId: () -> Unit,
    onRequestMic: () -> Unit,
    onRequestCamera: () -> Unit,
    onRequestContacts: () -> Unit,
    onRequestCall: () -> Unit,
    onRequestSms: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onTestSpeaker: () -> Unit,
    onOpenLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPersonaPalette.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PersonaSelectionCards(
            activePersona = activePersona,
            onSelectPersona = onSelectPersona
        )

        Text(
            text = "Settings & Voice Engine",
            style = MaterialTheme.typography.titleMedium,
            color = palette.brightAccent
        )

        SettingsActionCard(
            icon = Icons.Rounded.Key,
            title = "AI & ElevenLabs Voice Keys",
            subtitle = buildString {
                append(if (savedGeminiKey.isNotBlank()) "Gemini: ${ApiKeyRepository.maskKey(savedGeminiKey)}" else "Gemini: Not set")
                append(" • Yhwach Voice: $savedVoiceId")
                if (savedElevenLabsKey.isNotBlank()) {
                    append(" • ElevenLabs ACTIVE")
                }
            },
            actionLabel = "Configure",
            isHealthy = savedGeminiKey.isNotBlank() && savedElevenLabsKey.isNotBlank(),
            onClick = onOpenApiConfig
        )

        SettingsActionCard(
            icon = Icons.Rounded.VerifiedUser,
            title = "Voice ID & Crowd Shield",
            subtitle = when {
                voiceProfile == null -> "Not enrolled — train ${activePersona.displayName} on your voice"
                voiceProfile.enabled -> "Active • Ignoring other voices in background"
                else -> "Enrolled but paused"
            },
            actionLabel = if (voiceProfile == null) "Enroll" else "Manage",
            isHealthy = voiceProfile?.enabled == true,
            onClick = onOpenVoiceId
        )

        Text(
            text = "Permissions & Automation",
            style = MaterialTheme.typography.labelLarge,
            color = palette.textSecondary
        )

        SettingsActionCard(
            icon = Icons.Rounded.Mic,
            title = "Microphone",
            subtitle = if (hasMicPermission) "Granted for real-time voice" else "Required to hear commands",
            actionLabel = if (hasMicPermission) "Ready" else "Allow",
            isHealthy = hasMicPermission,
            onClick = onRequestMic
        )

        SettingsActionCard(
            icon = Icons.Rounded.Videocam,
            title = "Live Camera Vision",
            subtitle = if (hasCameraPermission) "Granted for live visual analysis" else "Required for Companion Vision",
            actionLabel = if (hasCameraPermission) "Ready" else "Allow",
            isHealthy = hasCameraPermission,
            onClick = onRequestCamera
        )

        SettingsActionCard(
            icon = Icons.Rounded.Contacts,
            title = "Contacts Lookup",
            subtitle = if (hasContactsPermission) "Granted for Call & WhatsApp lookup" else "Needed to find contacts by name",
            actionLabel = if (hasContactsPermission) "Ready" else "Allow",
            isHealthy = hasContactsPermission,
            onClick = onRequestContacts
        )

        SettingsActionCard(
            icon = Icons.Rounded.Call,
            title = "Direct Auto-Call",
            subtitle = if (hasCallPermission) "Granted — places calls immediately" else "Needed for automatic dialing",
            actionLabel = if (hasCallPermission) "Ready" else "Allow",
            isHealthy = hasCallPermission,
            onClick = onRequestCall
        )

        SettingsActionCard(
            icon = Icons.Rounded.ChatBubbleOutline,
            title = "Direct Auto-SMS",
            subtitle = if (hasSmsPermission) "Granted — sends SMS directly" else "Needed for automatic SMS",
            actionLabel = if (hasSmsPermission) "Ready" else "Allow",
            isHealthy = hasSmsPermission,
            onClick = onRequestSms
        )

        SettingsActionCard(
            icon = Icons.Rounded.AutoAwesome,
            title = "WhatsApp Auto-Send Accessibility",
            subtitle = if (isWhatsAppAutoSendEnabled) "Enabled — taps Send automatically" else "Enable in Android Accessibility",
            actionLabel = if (isWhatsAppAutoSendEnabled) "Active" else "Enable",
            isHealthy = isWhatsAppAutoSendEnabled,
            onClick = onOpenAccessibility
        )

        SettingsActionCard(
            icon = Icons.Rounded.BatteryChargingFull,
            title = "Background Voice Persistence",
            subtitle = if (!isBackgroundRestricted) "Unrestricted background operation" else "Restricted by battery optimization",
            actionLabel = if (!isBackgroundRestricted) "Optimal" else "Fix",
            isHealthy = !isBackgroundRestricted,
            onClick = onOpenAppSettings
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onTestSpeaker,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.card,
                    contentColor = palette.brightAccent
                ),
                border = BorderStroke(1.dp, palette.dimAccent),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("test_speaker_button")
            ) {
                Icon(imageVector = Icons.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("440Hz Speaker")
            }
            Button(
                onClick = onOpenLogs,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.card,
                    contentColor = palette.brightAccent
                ),
                border = BorderStroke(1.dp, palette.dimAccent),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
            ) {
                Icon(imageVector = Icons.Rounded.Terminal, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Pipeline Logs")
            }
        }
    }
}

@Composable
private fun SettingsActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String,
    isHealthy: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalPersonaPalette.current
    Surface(
        color = palette.card,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            1.dp,
            if (isHealthy) EmeraldOnline.copy(alpha = 0.4f) else palette.cardBorder.copy(alpha = 0.7f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isHealthy) EmeraldOnline else palette.brightAccent,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
            Surface(
                color = if (isHealthy) EmeraldOnline.copy(alpha = 0.16f) else palette.primaryAccent.copy(alpha = 0.2f),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, if (isHealthy) EmeraldOnline else palette.primaryAccent)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (isHealthy) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = EmeraldOnline,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isHealthy) EmeraldOnline else palette.brightAccent
                    )
                }
            }
        }
    }
}

@Composable
fun YhwachAboutTabView(
    activePersona: AssistantPersona,
    savedVoiceId: String,
    onSelectPersona: (AssistantPersona) -> Unit,
    onOpenApiConfig: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPersonaPalette.current
    val context = LocalContext.current
    val resolvedVoice = savedVoiceId.ifBlank { ApiKeyRepository.DEFAULT_ELEVENLABS_VOICE_ID }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        PersonaSelectionCards(
            activePersona = activePersona,
            onSelectPersona = onSelectPersona
        )

        Surface(
            color = palette.surface.copy(alpha = 0.9f),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, palette.dimAccent.copy(alpha = 0.75f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PersonaEmblem(persona = activePersona, modifier = Modifier.size(72.dp))
                Text(
                    text = activePersona.displayName,
                    style = if (activePersona == AssistantPersona.YHWACH) {
                        MaterialTheme.typography.headlineLarge.copy(
                            fontFamily = FontFamily.Serif,
                            fontStyle = FontStyle.Italic,
                            fontWeight = FontWeight.SemiBold
                        )
                    } else {
                        MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold)
                    },
                    color = palette.brightAccent
                )
                Text(
                    text = activePersona.subtitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textSecondary
                )
                Text(
                    text = if (activePersona == AssistantPersona.YHWACH) {
                        "Sovereign AI companion with ElevenLabs custom voice synthesis, persistent memory, all-seeing live vision, and direct Android automation."
                    } else {
                        "Expressive animated AI companion with real-time lip-sync & blush expressions, Leda female voice, live camera vision, persistent memory, and Android automation."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }

        Surface(
            color = palette.card,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, palette.primaryAccent.copy(alpha = 0.6f)),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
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
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = palette.brightAccent,
                    modifier = Modifier.size(26.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Yhwach ElevenLabs Custom Voice",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.brightAccent
                    )
                    Text(
                        text = "Voice ID: $resolvedVoice",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "https://elevenlabs.io/voices/$resolvedVoice",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.OpenInNew,
                    contentDescription = "Open ElevenLabs link",
                    tint = palette.primaryAccent
                )
            }
        }

        Button(
            onClick = onOpenApiConfig,
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.primaryAccent,
                contentColor = palette.buttonContentOnAccent
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Configure API & ElevenLabs Keys")
        }
    }
}
