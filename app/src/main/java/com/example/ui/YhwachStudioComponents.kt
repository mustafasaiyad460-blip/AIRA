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
import androidx.compose.material.icons.rounded.Visibility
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.actions.DeviceActionResult
import com.example.data.AssistantPersona
import com.example.data.PersonaPalette
import com.example.live.AssistantState
import com.example.media.ArushiAttachment
import com.example.media.AttachmentKind
import com.example.ui.theme.AmberConnecting
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.LocalPersonaPalette

enum class YhwachTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Home),
    CHAT("Chat", Icons.AutoMirrored.Rounded.Chat),
    TASKS("Tasks", Icons.Rounded.TaskAlt),
    COMPANION("Companion", Icons.Rounded.Groups),
    SETTINGS("Settings", Icons.Rounded.Settings),
    ABOUT("About", Icons.Rounded.Info)
}

@Composable
fun PersonaSwitcherPill(
    activePersona: AssistantPersona,
    onSelectPersona: (AssistantPersona) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPersonaPalette.current
    Surface(
        color = palette.backgroundDeep.copy(alpha = 0.92f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, palette.cardBorder.copy(alpha = 0.85f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            AssistantPersona.entries.forEach { persona ->
                val selected = persona == activePersona
                val personaTheme = PersonaPalette.forPersona(persona)
                Surface(
                    color = if (selected) personaTheme.primaryAccent.copy(alpha = 0.22f) else Color.Transparent,
                    shape = RoundedCornerShape(13.dp),
                    border = if (selected) {
                        BorderStroke(1.dp, personaTheme.brightAccent.copy(alpha = 0.88f))
                    } else {
                        null
                    },
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(13.dp))
                        .clickable { onSelectPersona(persona) }
                        .minimumInteractiveComponentSize()
                        .testTag("switch_persona_${persona.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (persona == AssistantPersona.ARUSHI) {
                                Icons.Rounded.AutoAwesome
                            } else {
                                Icons.Rounded.Visibility
                            },
                            contentDescription = null,
                            tint = if (selected) personaTheme.brightAccent else palette.textMuted,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = persona.displayName,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) personaTheme.brightAccent else palette.textSecondary,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun YhwachLeftSidebar(
    activePersona: AssistantPersona,
    selectedTab: YhwachTab,
    assistantState: AssistantState,
    hasCredentials: Boolean,
    onSelectPersona: (AssistantPersona) -> Unit,
    onSelectTab: (YhwachTab) -> Unit,
    onOpenDiagnostics: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPersonaPalette.current
    Column(
        modifier = modifier
            .width(204.dp)
            .fillMaxHeight()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Surface(
            color = palette.surface.copy(alpha = 0.88f),
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, palette.cardBorder.copy(alpha = 0.72f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                PersonaEmblem(persona = activePersona, modifier = Modifier.size(48.dp))

                Text(
                    text = activePersona.displayName,
                    style = if (activePersona == AssistantPersona.YHWACH) {
                        MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = FontFamily.Serif,
                            fontStyle = FontStyle.Italic,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 24.sp
                        )
                    } else {
                        MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 24.sp
                        )
                    },
                    color = palette.brightAccent
                )
                Text(
                    text = activePersona.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(2.dp))
                PersonaSwitcherPill(
                    activePersona = activePersona,
                    onSelectPersona = onSelectPersona,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(4.dp))

                YhwachTab.entries.forEach { tab ->
                    val selected = tab == selectedTab
                    Surface(
                        color = if (selected) palette.primaryAccent.copy(alpha = 0.16f) else Color.Transparent,
                        shape = RoundedCornerShape(14.dp),
                        border = if (selected) {
                            BorderStroke(
                                1.2.dp,
                                Brush.linearGradient(listOf(palette.brightAccent, palette.primaryAccent, palette.dimAccent))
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
                                        ambientColor = palette.primaryAccent,
                                        spotColor = palette.primaryAccent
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
                                tint = if (selected) palette.brightAccent else palette.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (selected) palette.textPrimary else palette.textSecondary
                            )
                        }
                    }
                }
            }
        }

        YhwachStatusPill(
            assistantState = assistantState,
            hasCredentials = hasCredentials,
            onClick = onOpenDiagnostics,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun YhwachCompactTopBar(
    activePersona: AssistantPersona,
    selectedTab: YhwachTab,
    assistantState: AssistantState,
    hasCredentials: Boolean,
    hasSavedHistory: Boolean,
    onSelectPersona: (AssistantPersona) -> Unit,
    onSelectTab: (YhwachTab) -> Unit,
    onOpenHistory: () -> Unit,
    onOpenApiKey: () -> Unit
) {
    val palette = LocalPersonaPalette.current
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
                PersonaEmblem(persona = activePersona, modifier = Modifier.size(38.dp))
                Column {
                    Text(
                        text = activePersona.displayName,
                        style = if (activePersona == AssistantPersona.YHWACH) {
                            MaterialTheme.typography.titleLarge.copy(
                                fontFamily = FontFamily.Serif,
                                fontStyle = FontStyle.Italic,
                                fontWeight = FontWeight.SemiBold
                            )
                        } else {
                            MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        },
                        color = palette.brightAccent
                    )
                    Text(
                        text = activePersona.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                YhwachCompactStatusBadge(
                    assistantState = assistantState,
                    hasCredentials = hasCredentials
                )
                IconButton(
                    onClick = onOpenHistory,
                    modifier = Modifier
                        .size(40.dp)
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(palette.card.copy(alpha = 0.85f))
                        .border(
                            1.dp,
                            if (hasSavedHistory) palette.primaryAccent.copy(alpha = 0.55f) else palette.cardBorder,
                            CircleShape
                        )
                        .testTag("history_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = stringResource(R.string.open_history_desc),
                        tint = if (hasSavedHistory) palette.brightAccent else palette.textSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(
                    onClick = onOpenApiKey,
                    modifier = Modifier
                        .size(40.dp)
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(palette.card.copy(alpha = 0.85f))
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
                        tint = if (hasCredentials) palette.brightAccent else AmberConnecting,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        // Instant Persona Switcher on Phone Screen (Arushi ⇄ Yhwach)
        PersonaSwitcherPill(
            activePersona = activePersona,
            onSelectPersona = onSelectPersona,
            modifier = Modifier.fillMaxWidth()
        )

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(YhwachTab.entries) { tab ->
                val selected = tab == selectedTab
                Surface(
                    color = if (selected) palette.primaryAccent.copy(alpha = 0.18f) else palette.card.copy(alpha = 0.76f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        1.dp,
                        if (selected) palette.brightAccent else palette.cardBorder.copy(alpha = 0.75f)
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
                            tint = if (selected) palette.brightAccent else palette.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) palette.textPrimary else palette.textSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun YhwachCompactStatusBadge(
    assistantState: AssistantState,
    hasCredentials: Boolean
) {
    val palette = LocalPersonaPalette.current
    val (dotColor, text) = when {
        !hasCredentials -> AmberConnecting to "Keys Needed"
        assistantState == AssistantState.LISTENING -> EmeraldOnline to "Listening"
        assistantState == AssistantState.SPEAKING -> palette.brightAccent to "Speaking"
        assistantState == AssistantState.CONNECTING -> AmberConnecting to "Connecting"
        assistantState == AssistantState.ERROR -> CrimsonError to "Error"
        else -> EmeraldOnline to "Online"
    }
    Surface(
        color = palette.card.copy(alpha = 0.85f),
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
                color = palette.textPrimary
            )
        }
    }
}

@Composable
fun YhwachStatusPill(
    assistantState: AssistantState,
    hasCredentials: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPersonaPalette.current
    val (dotColor, title, sub) = when {
        !hasCredentials -> Triple(AmberConnecting, "Setup Required", "Add Gemini / Voice key")
        assistantState == AssistantState.LISTENING -> Triple(EmeraldOnline, "Online", "Listening to you…")
        assistantState == AssistantState.SPEAKING -> Triple(palette.brightAccent, "Online", "Speaking aloud…")
        assistantState == AssistantState.CONNECTING -> Triple(AmberConnecting, "Connecting", "Awakening voice…")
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
        color = palette.card.copy(alpha = 0.88f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, palette.dimAccent.copy(alpha = 0.7f)),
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
                tint = palette.brightAccent,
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
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun YhwachQuickActionsPanel(
    onAskAnything: () -> Unit,
    onSetTask: () -> Unit,
    onExplainSomething: () -> Unit,
    onSummonCompanion: () -> Unit,
    onJustTalk: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPersonaPalette.current
    val actions = listOf(
        Triple("Ask Anything", Icons.Rounded.ChatBubbleOutline, onAskAnything),
        Triple("Set a Task", Icons.Rounded.EditNote, onSetTask),
        Triple("Explain Something", Icons.Rounded.School, onExplainSomething),
        Triple("Summon Companion", Icons.Rounded.Groups, onSummonCompanion),
        Triple("Just Talk", Icons.Rounded.StarOutline, onJustTalk)
    )

    Surface(
        color = palette.surface.copy(alpha = 0.88f),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, palette.dimAccent.copy(alpha = 0.72f)),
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
                    tint = palette.brightAccent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Quick Actions",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.brightAccent,
                    fontWeight = FontWeight.SemiBold
                )
            }

            actions.forEach { (title, icon, onClick) ->
                Surface(
                    color = palette.card.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, palette.cardBorder.copy(alpha = 0.65f)),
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
                            tint = palette.brightAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textPrimary,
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
fun YhwachPersonalityPanel(
    activePersona: AssistantPersona,
    modifier: Modifier = Modifier
) {
    val palette = LocalPersonaPalette.current
    Surface(
        color = palette.surface.copy(alpha = 0.88f),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, palette.dimAccent.copy(alpha = 0.72f)),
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
                    tint = palette.brightAccent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "My Personality",
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.brightAccent,
                    fontWeight = FontWeight.SemiBold
                )
            }

            activePersona.traits.forEach { trait ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircleOutline,
                        contentDescription = null,
                        tint = palette.primaryAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = trait,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textPrimary
                    )
                }
            }
        }
    }
}

@Composable
fun YhwachCommandBar(
    activePersona: AssistantPersona,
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
    val palette = LocalPersonaPalette.current
    val isLive = assistantState == AssistantState.CONNECTING ||
        assistantState == AssistantState.LISTENING ||
        assistantState == AssistantState.SPEAKING

    val voiceBorderColor = when {
        assistantState == AssistantState.LISTENING -> EmeraldOnline
        assistantState == AssistantState.SPEAKING -> palette.brightAccent
        assistantState == AssistantState.CONNECTING -> AmberConnecting
        else -> palette.dimAccent
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (isProcessingAttachment || attachment != null) {
            Surface(
                color = palette.card.copy(alpha = 0.94f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, palette.primaryAccent.copy(alpha = 0.6f)),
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
                            color = palette.brightAccent
                        )
                        Text(
                            text = "Preparing file for ${activePersona.displayName}…",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.brightAccent
                        )
                    } else if (attachment != null) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.backgroundDeep),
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
                                    tint = palette.brightAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Text(
                            text = attachment.displayName,
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onExplainAttachment) {
                            Text(stringResource(R.string.explain_attachment), color = palette.brightAccent)
                        }
                        IconButton(
                            onClick = onClearAttachment,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.clear_attachment_desc),
                                tint = palette.textMuted,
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
                color = palette.surface.copy(alpha = 0.92f),
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(
                    1.2.dp,
                    Brush.horizontalGradient(
                        listOf(
                            palette.primaryAccent.copy(alpha = 0.78f),
                            palette.dimAccent.copy(alpha = 0.55f),
                            palette.primaryAccent.copy(alpha = 0.78f)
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
                            tint = palette.brightAccent,
                            modifier = Modifier.size(21.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(22.dp)
                            .background(palette.cardBorder.copy(alpha = 0.7f))
                    )

                    Spacer(modifier = Modifier.width(10.dp))

                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (messageText.isEmpty()) {
                            Text(
                                text = "Message ${activePersona.displayName}…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = messageText,
                            onValueChange = onMessageChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.textPrimary),
                            cursorBrush = SolidColor(palette.brightAccent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { onSendMessage() }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("command_message_input")
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    Surface(
                        color = palette.card,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, palette.primaryAccent.copy(alpha = 0.75f)),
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
                                    color = palette.brightAccent
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "Send message",
                                    tint = if (messageText.isNotBlank() || attachment != null) {
                                        palette.brightAccent
                                    } else {
                                        palette.textMuted
                                    },
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            Surface(
                color = if (isLive) voiceBorderColor.copy(alpha = 0.22f) else palette.surface.copy(alpha = 0.92f),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.3.dp, voiceBorderColor),
                modifier = Modifier
                    .height(54.dp)
                    .width(96.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(onClick = onVoiceToggleClick)
                    .minimumInteractiveComponentSize()
                    .testTag("mic_power_button")
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = if (isLive) {
                            stringResource(R.string.mic_button_stop)
                        } else {
                            stringResource(R.string.mic_button_start)
                        },
                        tint = if (isLive) voiceBorderColor else palette.brightAccent,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = when {
                            !hasCredentials -> "Setup Keys"
                            !hasMicPermission -> "Allow Mic"
                            isLive -> stringResource(R.string.mic_button_stop)
                            else -> stringResource(R.string.mic_button_start)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun YhwachAlertBannerStrip(
    activePersona: AssistantPersona,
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
    val palette = LocalPersonaPalette.current
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        AnimatedVisibility(visible = needsApiKeyCard, enter = fadeIn(), exit = fadeOut()) {
            AlertCardRow(
                icon = Icons.Rounded.Key,
                accent = AmberConnecting,
                text = "Add your Gemini key (and optional ElevenLabs key) to talk with ${activePersona.displayName}.",
                ctaLabel = "Enter Keys",
                onCta = onOpenApiKey,
                testTag = "open_api_key_card_button"
            )
        }

        AnimatedVisibility(visible = !hasMicPermission && needsApiKeyCard.not(), enter = fadeIn(), exit = fadeOut()) {
            AlertCardRow(
                icon = Icons.Rounded.GraphicEq,
                accent = palette.primaryAccent,
                text = if (micPermissionPermanentlyDenied) {
                    "Microphone is blocked in Android settings. Open Settings so ${activePersona.displayName} can hear you."
                } else {
                    "Microphone access is required so ${activePersona.displayName} can hear your voice commands."
                },
                ctaLabel = if (micPermissionPermanentlyDenied) "Settings" else stringResource(R.string.grant_mic_permission),
                onCta = if (micPermissionPermanentlyDenied) onOpenAppSettings else onRequestMic,
                testTag = "grant_mic_button"
            )
        }

        AnimatedVisibility(visible = showVoiceSetupBanner, enter = fadeIn(), exit = fadeOut()) {
            AlertCardRow(
                icon = Icons.Rounded.VerifiedUser,
                accent = palette.brightAccent,
                text = "Set up your Voice ID so ${activePersona.displayName} confirms your voice first and ignores crowd voices.",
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
                accent = palette.brightAccent,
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
                            color = palette.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        AnimatedVisibility(visible = !errorMessage.isNullOrBlank(), enter = fadeIn(), exit = fadeOut()) {
            Surface(
                color = CrimsonError.copy(alpha = 0.14f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, CrimsonError.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = CrimsonError,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFFECACA),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onOpenApiKey) {
                        Text("Keys", color = palette.brightAccent)
                    }
                }
            }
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
    val palette = LocalPersonaPalette.current
    Surface(
        color = palette.card.copy(alpha = 0.92f),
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
                color = palette.textPrimary,
                modifier = Modifier.weight(1f)
            )
            if (secondaryLabel != null && onSecondary != null) {
                TextButton(onClick = onSecondary) {
                    Text(secondaryLabel, color = palette.textMuted)
                }
            }
            Button(
                onClick = onCta,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = Color(0xFF060508)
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
