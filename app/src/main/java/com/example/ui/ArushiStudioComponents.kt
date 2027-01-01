package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.actions.DeviceActionResult
import com.example.live.AssistantState
import com.example.media.ArushiAttachment
import com.example.media.AttachmentKind
import com.example.ui.theme.AmberConnecting
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.LavenderGlow
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianCardBorder
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

enum class ArushiTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Home),
    CHAT("Chat", Icons.AutoMirrored.Rounded.Chat),
    TASKS("Tasks", Icons.Rounded.TaskAlt),
    COMPANION("Companion", Icons.Rounded.Groups),
    SETTINGS("Settings", Icons.Rounded.Settings),
    ABOUT("About", Icons.Rounded.Info)
}

@Composable
fun ArushiLeftSidebar(
    selectedTab: ArushiTab,
    assistantState: AssistantState,
    hasCredentials: Boolean,
    onSelectTab: (ArushiTab) -> Unit,
    onOpenDiagnostics: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .width(204.dp)
            .fillMaxHeight()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Surface(
            color = ObsidianSurface.copy(alpha = 0.88f),
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, ObsidianCardBorder.copy(alpha = 0.72f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                ArushiEmblem(modifier = Modifier.size(48.dp))

                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp
                    ),
                    color = LavenderGlow
                )
                Text(
                    text = stringResource(R.string.arushi_subtitle),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(6.dp))

                ArushiTab.entries.forEach { tab ->
                    val selected = tab == selectedTab
                    Surface(
                        color = if (selected) ElectricViolet.copy(alpha = 0.16f) else Color.Transparent,
                        shape = RoundedCornerShape(14.dp),
                        border = if (selected) {
                            BorderStroke(
                                1.2.dp,
                                Brush.linearGradient(listOf(LavenderGlow, ElectricViolet, NeonViolet))
                            )
                        } else {
                            null
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (selected) {
                                    Modifier.shadow(
                                        elevation = 10.dp,
                                        shape = RoundedCornerShape(14.dp),
                                        ambientColor = ElectricViolet,
                                        spotColor = ElectricViolet
                                    )
                                } else {
                                    Modifier
                                }
                            )
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectTab(tab) }
                            .minimumInteractiveComponentSize()
                            .testTag("nav_tab_${tab.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = null,
                                tint = if (selected) LavenderGlow else TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (selected) TextPrimary else TextSecondary
                            )
                        }
                    }
                }
            }
        }

        ArushiStatusPill(
            assistantState = assistantState,
            hasCredentials = hasCredentials,
            onClick = onOpenDiagnostics,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun ArushiCompactTopBar(
    selectedTab: ArushiTab,
    assistantState: AssistantState,
    hasCredentials: Boolean,
    hasSavedHistory: Boolean,
    onSelectTab: (ArushiTab) -> Unit,
    onOpenHistory: () -> Unit,
    onOpenApiKey: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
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
                ArushiEmblem(modifier = Modifier.size(38.dp))
                Column {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = LavenderGlow
                    )
                    Text(
                        text = stringResource(R.string.arushi_subtitle),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ArushiCompactStatusBadge(
                    assistantState = assistantState,
                    hasCredentials = hasCredentials
                )
                IconButton(
                    onClick = onOpenHistory,
                    modifier = Modifier
                        .size(40.dp)
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(ObsidianCard.copy(alpha = 0.85f))
                        .border(
                            1.dp,
                            if (hasSavedHistory) ElectricViolet.copy(alpha = 0.55f) else ObsidianCardBorder,
                            CircleShape
                        )
                        .testTag("history_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = stringResource(R.string.open_history_desc),
                        tint = if (hasSavedHistory) LavenderGlow else TextSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(
                    onClick = onOpenApiKey,
                    modifier = Modifier
                        .size(40.dp)
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(ObsidianCard.copy(alpha = 0.85f))
                        .border(
                            1.dp,
                            if (hasCredentials) EmeraldOnline.copy(alpha = 0.5f) else AmberConnecting.copy(alpha = 0.7f),
                            CircleShape
                        )
                        .testTag("api_key_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Key,
                        contentDescription = stringResource(R.string.api_key_update_desc),
                        tint = if (hasCredentials) LavenderGlow else AmberConnecting,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(ArushiTab.entries) { tab ->
                val selected = tab == selectedTab
                Surface(
                    color = if (selected) ElectricViolet.copy(alpha = 0.18f) else ObsidianCard.copy(alpha = 0.76f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        1.dp,
                        if (selected) LavenderGlow else ObsidianCardBorder.copy(alpha = 0.75f)
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectTab(tab) }
                        .minimumInteractiveComponentSize()
                        .testTag("nav_tab_${tab.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = null,
                            tint = if (selected) LavenderGlow else TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) TextPrimary else TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ArushiCompactStatusBadge(
    assistantState: AssistantState,
    hasCredentials: Boolean
) {
    val (dotColor, text) = when {
        !hasCredentials -> AmberConnecting to "Key Needed"
        assistantState == AssistantState.LISTENING -> EmeraldOnline to "Listening"
        assistantState == AssistantState.SPEAKING -> LavenderGlow to "Speaking"
        assistantState == AssistantState.STANDBY -> AmberConnecting to "Standby"
        assistantState == AssistantState.CONNECTING -> AmberConnecting to "Connecting"
        assistantState == AssistantState.ERROR -> CrimsonError to "Error"
        else -> EmeraldOnline to "Online"
    }
    Surface(
        color = ObsidianCard.copy(alpha = 0.85f),
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = TextPrimary
            )
        }
    }
}

@Composable
fun ArushiStatusPill(
    assistantState: AssistantState,
    hasCredentials: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (dotColor, title, sub) = when {
        !hasCredentials -> Triple(AmberConnecting, "Setup Required", "Add Gemini API key")
        assistantState == AssistantState.LISTENING -> Triple(EmeraldOnline, "Online", "Listening to you…")
        assistantState == AssistantState.SPEAKING -> Triple(LavenderGlow, "Speaking", "Tap voice or avatar to stop")
        assistantState == AssistantState.STANDBY -> Triple(AmberConnecting, "Standby", "Paused • Tap to resume")
        assistantState == AssistantState.CONNECTING -> Triple(AmberConnecting, "Connecting", "Waking Arushi…")
        assistantState == AssistantState.ERROR -> Triple(CrimsonError, "Issue", "Tap for audio logs")
        else -> Triple(EmeraldOnline, "Online", "Ready to assist…")
    }

    val pulse = rememberInfiniteTransition(label = "online_pulse")
    val dotAlpha by pulse.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "online_dot_alpha"
    )

    Surface(
        color = ObsidianCard.copy(alpha = 0.88f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, NeonViolet.copy(alpha = 0.7f)),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("pipeline_logs_button")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = null,
                tint = LavenderGlow,
                modifier = Modifier.size(26.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(dotColor.copy(alpha = dotAlpha))
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        color = dotColor
                    )
                }
                Text(
                    text = sub,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun ArushiQuickActionsPanel(
    onAskAnything: () -> Unit,
    onSetTask: () -> Unit,
    onExplainSomething: () -> Unit,
    onOpenCompanion: () -> Unit,
    onJustTalk: () -> Unit,
    modifier: Modifier = Modifier
) {
    val actions = listOf(
        Triple("Ask Anything", Icons.Rounded.ChatBubbleOutline, onAskAnything),
        Triple("Set a Task", Icons.Rounded.EditNote, onSetTask),
        Triple("Explain Something", Icons.Rounded.School, onExplainSomething),
        Triple("Live Vision", Icons.Rounded.Groups, onOpenCompanion),
        Triple("Just Talk", Icons.Rounded.StarOutline, onJustTalk)
    )

    Surface(
        color = ObsidianSurface.copy(alpha = 0.88f),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, NeonViolet.copy(alpha = 0.72f)),
        modifier = modifier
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
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = null,
                    tint = LavenderGlow,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Quick Actions",
                    style = MaterialTheme.typography.titleSmall,
                    color = LavenderGlow,
                    fontWeight = FontWeight.SemiBold
                )
            }

            actions.forEach { (title, icon, onClick) ->
                Surface(
                    color = ObsidianCard.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, ObsidianCardBorder.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onClick)
                        .minimumInteractiveComponentSize()
                        .testTag("quick_action_${title.lowercase().replace(' ', '_')}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = LavenderGlow,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ArushiPersonalityPanel(
    modifier: Modifier = Modifier
) {
    val traits = listOf(
        "Warm & Playful",
        "Expressive & Caring",
        "Smart Action Helper",
        "Always Remembering"
    )
    Surface(
        color = ObsidianSurface.copy(alpha = 0.88f),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, NeonViolet.copy(alpha = 0.72f)),
        modifier = modifier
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
                    imageVector = Icons.Rounded.WorkspacePremium,
                    contentDescription = null,
                    tint = LavenderGlow,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "My Personality",
                    style = MaterialTheme.typography.titleSmall,
                    color = LavenderGlow,
                    fontWeight = FontWeight.SemiBold
                )
            }

            traits.forEach { trait ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircleOutline,
                        contentDescription = null,
                        tint = ElectricViolet,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = trait,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                }
            }
        }
    }
}

@Composable
fun ArushiCommandBar(
    messageText: String,
    onMessageChange: (String) -> Unit,
    onSendMessage: () -> Unit,
    onAttachClick: () -> Unit,
    onVoiceToggleClick: () -> Unit,
    assistantState: AssistantState,
    hasCredentials: Boolean,
    hasMicPermission: Boolean,
    isSendingText: Boolean,
    attachment: ArushiAttachment?,
    isProcessingAttachment: Boolean,
    onExplainAttachment: () -> Unit,
    onClearAttachment: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLive = assistantState == AssistantState.CONNECTING ||
        assistantState == AssistantState.LISTENING ||
        assistantState == AssistantState.SPEAKING ||
        assistantState == AssistantState.STANDBY

    val voiceBorderColor = when {
        assistantState == AssistantState.LISTENING -> EmeraldOnline
        assistantState == AssistantState.SPEAKING -> LavenderGlow
        assistantState == AssistantState.STANDBY -> AmberConnecting
        assistantState == AssistantState.CONNECTING -> AmberConnecting
        else -> NeonViolet
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (isProcessingAttachment || attachment != null) {
            Surface(
                color = ObsidianCard.copy(alpha = 0.94f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, ElectricViolet.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isProcessingAttachment) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = LavenderGlow
                        )
                        Text(
                            text = "Preparing file for Arushi…",
                            style = MaterialTheme.typography.labelLarge,
                            color = LavenderGlow
                        )
                    } else if (attachment != null) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(ObsidianDeep),
                            contentAlignment = Alignment.Center
                        ) {
                            if (attachment.previewBitmap != null) {
                                Image(
                                    bitmap = attachment.previewBitmap,
                                    contentDescription = attachment.displayName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = if (attachment.kind == AttachmentKind.PDF) {
                                        Icons.Rounded.PictureAsPdf
                                    } else {
                                        Icons.Rounded.AttachFile
                                    },
                                    contentDescription = null,
                                    tint = LavenderGlow,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Text(
                            text = attachment.displayName,
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onExplainAttachment) {
                            Text(stringResource(R.string.explain_attachment), color = LavenderGlow)
                        }
                        IconButton(
                            onClick = onClearAttachment,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.clear_attachment_desc),
                                tint = TextMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                color = ObsidianSurface.copy(alpha = 0.92f),
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(
                    1.2.dp,
                    Brush.horizontalGradient(
                        listOf(
                            ElectricViolet.copy(alpha = 0.78f),
                            NeonViolet.copy(alpha = 0.55f),
                            ElectricViolet.copy(alpha = 0.78f)
                        )
                    )
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onAttachClick,
                        modifier = Modifier
                            .size(42.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("upload_media_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AttachFile,
                            contentDescription = stringResource(R.string.upload_media_desc),
                            tint = LavenderGlow,
                            modifier = Modifier.size(21.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(22.dp)
                            .background(ObsidianCardBorder.copy(alpha = 0.7f))
                    )

                    Spacer(modifier = Modifier.width(10.dp))

                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (messageText.isEmpty()) {
                            Text(
                                text = stringResource(R.string.type_message_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = messageText,
                            onValueChange = onMessageChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary),
                            cursorBrush = SolidColor(LavenderGlow),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { onSendMessage() }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("command_message_input")
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    Surface(
                        color = ObsidianCard,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, ElectricViolet.copy(alpha = 0.75f)),
                        modifier = Modifier
                            .size(40.dp)
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable(
                                enabled = !isSendingText && (messageText.isNotBlank() || attachment != null),
                                onClick = onSendMessage
                            )
                            .testTag("send_message_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (isSendingText) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = LavenderGlow
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "Send message",
                                    tint = if (messageText.isNotBlank() || attachment != null) {
                                        LavenderGlow
                                    } else {
                                        TextMuted
                                    },
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            Surface(
                color = if (isLive) voiceBorderColor.copy(alpha = 0.22f) else ObsidianSurface.copy(alpha = 0.92f),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.3.dp, voiceBorderColor),
                modifier = Modifier
                    .height(54.dp)
                    .widthIn(min = 104.dp, max = 160.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(onClick = onVoiceToggleClick)
                    .minimumInteractiveComponentSize()
                    .testTag("mic_power_button")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = when (assistantState) {
                            AssistantState.LISTENING -> stringResource(R.string.mic_button_listening)
                            AssistantState.SPEAKING -> stringResource(R.string.mic_button_speaking_stop)
                            AssistantState.STANDBY -> stringResource(R.string.mic_button_standby)
                            else -> stringResource(R.string.mic_button_start)
                        },
                        tint = if (isLive) voiceBorderColor else LavenderGlow,
                        modifier = Modifier.size(19.dp)
                    )
                    Text(
                        text = when {
                            !hasCredentials -> "Add Key"
                            !hasMicPermission -> "Allow Mic"
                            assistantState == AssistantState.CONNECTING -> "Connecting…"
                            assistantState == AssistantState.LISTENING -> stringResource(R.string.mic_button_listening)
                            assistantState == AssistantState.SPEAKING -> stringResource(R.string.mic_button_speaking_stop)
                            assistantState == AssistantState.STANDBY -> stringResource(R.string.mic_button_standby)
                            else -> stringResource(R.string.mic_button_start)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun ArushiAlertBannerStrip(
    needsApiKeyCard: Boolean,
    hasMicPermission: Boolean,
    micPermissionPermanentlyDenied: Boolean,
    hasContactsPermission: Boolean,
    needsContactsPrompt: Boolean,
    hasCallPermission: Boolean,
    needsCallPrompt: Boolean,
    hasSmsPermission: Boolean,
    needsSmsPrompt: Boolean,
    isWhatsAppAutoSendEnabled: Boolean,
    needsWhatsAppAutoSendPrompt: Boolean,
    isBackgroundRestricted: Boolean,
    showVoiceSetupBanner: Boolean,
    errorMessage: String?,
    lastAction: DeviceActionResult?,
    onOpenVoiceId: () -> Unit,
    onDismissVoiceBanner: () -> Unit,
    onOpenApiKey: () -> Unit,
    onRequestMic: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onRequestContacts: () -> Unit,
    onDismissContacts: () -> Unit,
    onRequestCall: () -> Unit,
    onDismissCall: () -> Unit,
    onRequestSms: () -> Unit,
    onDismissSms: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onDismissWhatsAppAutoSend: () -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        AnimatedVisibility(visible = needsApiKeyCard, enter = fadeIn(), exit = fadeOut()) {
            AlertCardRow(
                icon = Icons.Rounded.Key,
                accent = AmberConnecting,
                text = "Add your Gemini API key to talk with Arushi.",
                ctaLabel = "Enter Key",
                onCta = onOpenApiKey,
                testTag = "open_api_key_card_button"
            )
        }

        AnimatedVisibility(visible = !hasMicPermission && needsApiKeyCard.not(), enter = fadeIn(), exit = fadeOut()) {
            AlertCardRow(
                icon = Icons.Rounded.GraphicEq,
                accent = ElectricViolet,
                text = if (micPermissionPermanentlyDenied) {
                    "Microphone is blocked in Android settings. Open Settings so Arushi can hear you."
                } else {
                    stringResource(R.string.mic_permission_rationale)
                },
                ctaLabel = if (micPermissionPermanentlyDenied) "Settings" else stringResource(R.string.grant_mic_permission),
                onCta = if (micPermissionPermanentlyDenied) onOpenAppSettings else onRequestMic,
                testTag = "grant_mic_button"
            )
        }

        AnimatedVisibility(visible = showVoiceSetupBanner, enter = fadeIn(), exit = fadeOut()) {
            AlertCardRow(
                icon = Icons.Rounded.VerifiedUser,
                accent = LavenderGlow,
                text = stringResource(R.string.voice_id_setup_banner),
                ctaLabel = stringResource(R.string.voice_id_setup_cta),
                onCta = onOpenVoiceId,
                secondaryLabel = "Later",
                onSecondary = onDismissVoiceBanner,
                testTag = "setup_voice_id_banner_button"
            )
        }

        AnimatedVisibility(visible = needsContactsPrompt && !hasContactsPermission, enter = fadeIn(), exit = fadeOut()) {
            AlertCardRow(
                icon = Icons.Rounded.Contacts,
                accent = AmberConnecting,
                text = stringResource(R.string.contacts_permission_rationale),
                ctaLabel = stringResource(R.string.grant_contacts_permission),
                onCta = onRequestContacts,
                secondaryLabel = "Later",
                onSecondary = onDismissContacts,
                testTag = "grant_contacts_button"
            )
        }

        AnimatedVisibility(visible = needsCallPrompt && !hasCallPermission, enter = fadeIn(), exit = fadeOut()) {
            AlertCardRow(
                icon = Icons.Rounded.Call,
                accent = AmberConnecting,
                text = stringResource(R.string.call_permission_rationale),
                ctaLabel = stringResource(R.string.grant_call_permission),
                onCta = onRequestCall,
                secondaryLabel = "Dialer",
                onSecondary = onDismissCall,
                testTag = "grant_call_button"
            )
        }

        AnimatedVisibility(visible = needsSmsPrompt && !hasSmsPermission, enter = fadeIn(), exit = fadeOut()) {
            AlertCardRow(
                icon = Icons.Rounded.ChatBubbleOutline,
                accent = AmberConnecting,
                text = stringResource(R.string.sms_permission_rationale),
                ctaLabel = stringResource(R.string.grant_sms_permission),
                onCta = onRequestSms,
                secondaryLabel = "Open App",
                onSecondary = onDismissSms,
                testTag = "grant_sms_button"
            )
        }

        AnimatedVisibility(
            visible = needsWhatsAppAutoSendPrompt && !isWhatsAppAutoSendEnabled,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            AlertCardRow(
                icon = Icons.Rounded.AutoAwesome,
                accent = LavenderGlow,
                text = stringResource(R.string.whatsapp_autosend_rationale),
                ctaLabel = stringResource(R.string.enable_whatsapp_autosend_btn),
                onCta = onOpenAccessibility,
                secondaryLabel = "Later",
                onSecondary = onDismissWhatsAppAutoSend,
                testTag = "enable_whatsapp_autosend_button"
            )
        }

        AnimatedVisibility(visible = isBackgroundRestricted, enter = fadeIn(), exit = fadeOut()) {
            AlertCardRow(
                icon = Icons.Rounded.ErrorOutline,
                accent = AmberConnecting,
                text = stringResource(R.string.background_restricted_rationale),
                ctaLabel = stringResource(R.string.fix_background_button),
                onCta = onOpenAppSettings,
                testTag = "fix_background_button"
            )
        }

        AnimatedVisibility(visible = lastAction != null, enter = fadeIn(), exit = fadeOut()) {
            lastAction?.let { action ->
                val accent = if (action.success) EmeraldOnline else AmberConnecting
                Surface(
                    color = accent.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${action.toolName}: ${action.summary}",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        AnimatedVisibility(visible = !errorMessage.isNullOrBlank(), enter = fadeIn(), exit = fadeOut()) {
            AlertCardRow(
                icon = Icons.Rounded.ErrorOutline,
                accent = CrimsonError,
                text = errorMessage.orEmpty(),
                ctaLabel = "Fix Key",
                onCta = onOpenApiKey,
                testTag = "fix_error_api_key_button"
            )
        }
    }
}

@Composable
private fun AlertCardRow(
    icon: ImageVector,
    accent: Color,
    text: String,
    ctaLabel: String,
    onCta: () -> Unit,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
    testTag: String
) {
    Surface(
        color = ObsidianCard.copy(alpha = 0.92f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary,
                modifier = Modifier.weight(1f)
            )
            if (secondaryLabel != null && onSecondary != null) {
                TextButton(onClick = onSecondary) {
                    Text(secondaryLabel, color = TextMuted)
                }
            }
            Button(
                onClick = onCta,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = ObsidianDeep
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(testTag)
            ) {
                Text(ctaLabel, maxLines = 1)
            }
        }
    }
}
