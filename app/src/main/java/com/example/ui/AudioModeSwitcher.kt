package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.HeadsetMic
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.audio.AudioOutputMode
import com.example.audio.AudioRouteState
import com.example.audio.AudioToastEvent
import com.example.ui.theme.AmberConnecting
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
import kotlinx.coroutines.delay

@Composable
fun AudioModeSwitcherPill(
    routeState: AudioRouteState,
    onSelectMode: (AudioOutputMode) -> Unit,
    onSelectManualMic: (Int?) -> Unit,
    onRefreshDevices: () -> Unit,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }

    val pulse = rememberInfiniteTransition(label = "audio_mic_pulse")
    val dotAlpha by pulse.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "active_mic_dot_alpha"
    )

    val dotColor = when {
        routeState.mode == AudioOutputMode.EARPHONE && !routeState.earphoneConnected -> AmberConnecting
        else -> EmeraldOnline
    }

    Surface(
        color = ObsidianSurface.copy(alpha = 0.90f),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(
            1.dp,
            if (routeState.earphoneConnected && routeState.mode == AudioOutputMode.EARPHONE) {
                EmeraldOnline.copy(alpha = 0.55f)
            } else {
                NeonViolet.copy(alpha = 0.65f)
            }
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("audio_mode_switcher_pill")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Segmented Speaker vs Earphone selector
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(ObsidianDeep.copy(alpha = 0.85f))
                        .border(1.dp, ObsidianCardBorder.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ModeSegmentButton(
                        selected = routeState.mode == AudioOutputMode.SPEAKER,
                        label = "Speaker",
                        icon = Icons.Rounded.VolumeUp,
                        accent = LavenderGlow,
                        onClick = { onSelectMode(AudioOutputMode.SPEAKER) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("audio_mode_speaker_button")
                    )
                    ModeSegmentButton(
                        selected = routeState.mode == AudioOutputMode.EARPHONE,
                        label = "Earphone",
                        icon = if (routeState.earphoneConnected) {
                            Icons.Rounded.HeadsetMic
                        } else {
                            Icons.Rounded.Headphones
                        },
                        accent = if (routeState.earphoneConnected) EmeraldOnline else LavenderGlow,
                        showConnectedDot = routeState.earphoneConnected,
                        onClick = { onSelectMode(AudioOutputMode.EARPHONE) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("audio_mode_earphone_button")
                    )
                }

                // Audio Settings dropdown anchor
                Box {
                    IconButton(
                        onClick = {
                            onRefreshDevices()
                            menuExpanded = true
                        },
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(ObsidianCard.copy(alpha = 0.92f))
                            .border(
                                1.dp,
                                if (routeState.manualMicOverrideId != null) EmeraldOnline.copy(alpha = 0.65f) else ObsidianCardBorder,
                                RoundedCornerShape(14.dp)
                            )
                            .testTag("audio_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Audio settings and microphone selector",
                            tint = if (routeState.manualMicOverrideId != null) EmeraldOnline else LavenderGlow,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        containerColor = ObsidianCard,
                        modifier = Modifier.border(
                            1.dp,
                            NeonViolet.copy(alpha = 0.6f),
                            RoundedCornerShape(12.dp)
                        )
                    ) {
                        Text(
                            text = "Select Microphone",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = LavenderGlow,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )

                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(
                                        text = "Auto (Match Mode)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = "Uses headset when plugged in",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted
                                    )
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = LavenderGlow,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            trailingIcon = {
                                if (routeState.manualMicOverrideId == null) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Active",
                                        tint = EmeraldOnline,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            },
                            onClick = {
                                menuExpanded = false
                                onSelectManualMic(null)
                            }
                        )

                        HorizontalDivider(color = ObsidianCardBorder.copy(alpha = 0.6f))

                        if (routeState.availableInputs.isEmpty()) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "No microphones detected",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextMuted
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Mic,
                                        contentDescription = null,
                                        tint = TextMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = { menuExpanded = false }
                            )
                        } else {
                            routeState.availableInputs.forEach { device ->
                                val isActive = device.id == routeState.activeMicId &&
                                    (routeState.manualMicOverrideId == device.id || routeState.manualMicOverrideId == null)
                                val icon = when {
                                    device.isBluetooth -> Icons.Rounded.BluetoothAudio
                                    device.isWiredOrUsb && device.label.contains("USB", ignoreCase = true) -> Icons.Rounded.Usb
                                    device.isWiredOrUsb -> Icons.Rounded.HeadsetMic
                                    else -> Icons.Rounded.PhoneAndroid
                                }
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(
                                                text = device.label,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = if (isActive) TextPrimary else TextSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = if (device.isExternal) "External input" else "Built-in phone mic",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextMuted
                                            )
                                        }
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = null,
                                            tint = if (device.isExternal) EmeraldOnline else LavenderGlow,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    trailingIcon = {
                                        if (isActive) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = "Active microphone",
                                                tint = EmeraldOnline,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onSelectManualMic(device.id)
                                    }
                                )
                            }
                        }

                        HorizontalDivider(color = ObsidianCardBorder.copy(alpha = 0.6f))

                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "Refresh Devices",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = LavenderGlow
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    tint = LavenderGlow,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            onClick = {
                                onRefreshDevices()
                            }
                        )
                    }
                }
            }

            // Live status indicator row showing the active microphone name
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
                    .testTag("audio_active_mic_badge"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor.copy(alpha = dotAlpha))
                )
                Text(
                    text = "Active Mic: ${routeState.activeMicLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (routeState.earphoneConnected) {
                    Surface(
                        color = EmeraldOnline.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, EmeraldOnline.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = "Headset Ready",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldOnline,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            if (!routeState.outputRoutingHint.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = AmberConnecting,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = routeState.outputRoutingHint,
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberConnecting,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun ModeSegmentButton(
    selected: Boolean,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    showConnectedDot: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) ElectricViolet.copy(alpha = 0.28f) else Color.Transparent,
        animationSpec = tween(180),
        label = "audio_segment_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) accent.copy(alpha = 0.85f) else Color.Transparent,
        animationSpec = tween(180),
        label = "audio_segment_border"
    )

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(11.dp),
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(11.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = "$label audio mode",
                tint = if (selected) accent else TextSecondary,
                modifier = Modifier.size(17.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) TextPrimary else TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (showConnectedDot) {
                Spacer(modifier = Modifier.width(5.dp))
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(EmeraldOnline)
                )
            }
        }
    }
}

@Composable
fun AudioRouteToastBanner(
    toastEvent: AudioToastEvent?,
    onDismiss: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(toastEvent?.id) {
        if (toastEvent != null) {
            delay(2_800L)
            onDismiss(toastEvent.id)
        }
    }

    AnimatedVisibility(
        visible = toastEvent != null,
        enter = fadeIn(tween(200)) + slideInVertically { -it / 2 },
        exit = fadeOut(tween(220)) + slideOutVertically { -it / 2 },
        modifier = modifier
    ) {
        val event = toastEvent ?: return@AnimatedVisibility
        val accent = if (event.isWarning) AmberConnecting else EmeraldOnline
        Surface(
            color = ObsidianCard.copy(alpha = 0.96f),
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.2.dp, accent.copy(alpha = 0.8f)),
            shadowElevation = 8.dp,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .clickable { onDismiss(event.id) }
                .testTag("audio_route_toast")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                Text(
                    text = event.message,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
