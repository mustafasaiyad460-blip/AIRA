package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.VoiceEnrollmentUiState
import com.example.audio.VoiceLockStrictness
import com.example.audio.VoiceProfile
import com.example.audio.VoiceprintEngine
import com.example.data.AssistantPersona
import com.example.ui.theme.AmberConnecting
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.LocalPersonaPalette
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianCardBorder
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun VoiceIdShieldSheet(
    activePersona: AssistantPersona,
    voiceProfile: VoiceProfile?,
    enrollmentState: VoiceEnrollmentUiState,
    hasMicPermission: Boolean,
    micLevel: Float,
    onRequestMicPermission: () -> Unit,
    onRecordSample: () -> Unit,
    onToggleTestVoice: () -> Unit,
    onSetLockEnabled: (Boolean) -> Unit,
    onSetRequireConfirmation: (Boolean) -> Unit,
    onSetStrictness: (VoiceLockStrictness) -> Unit,
    onRestartEnrollment: () -> Unit,
    onDeleteProfile: () -> Unit,
    onClose: () -> Unit
) {
    val palette = LocalPersonaPalette.current
    val ElectricViolet = palette.primaryAccent
    val LavenderGlow = palette.brightAccent
    val NeonMagenta = palette.secondaryAccent
    var forceEnrollMode by remember(voiceProfile) { mutableStateOf(voiceProfile == null) }
    val showingEnrollment = forceEnrollMode || voiceProfile == null

    val enrollmentPrompts = remember(activePersona) {
        listOf(
            "\"${activePersona.displayName}, meri awaaz pehchano — ab se sirf meri hi baat sunna.\"",
            "\"Mera naam yaad rakhna aur WhatsApp par mere commands maanna.\"",
            "\"Aas paas log bole toh ignore karna, sirf meri awaaz confirm karke reply dena.\""
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 26.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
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
                        .size(36.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(
                            Brush.linearGradient(
                                if (voiceProfile?.enabled == true) {
                                    listOf(EmeraldOnline, ElectricViolet)
                                } else {
                                    listOf(ElectricViolet, NeonMagenta)
                                }
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column {
                    Text(
                        text = stringResource(R.string.voice_id_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = if (voiceProfile != null && voiceProfile.enabled) {
                            val threshPct = (VoiceprintEngine.effectiveThreshold(voiceProfile) * 100).toInt()
                            if (voiceProfile.calibratedThreshold != null) {
                                "Voice Lock ON • Calibrated ($threshPct%)"
                            } else {
                                "Voice Lock ON • Tap Re-record for upgraded ID"
                            }
                        } else if (voiceProfile != null) {
                            "Voice ID saved (currently paused)"
                        } else {
                            "3 quick voice samples • 10 sec setup"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (voiceProfile?.enabled == true) EmeraldOnline else LavenderGlow
                    )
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

        Text(
            text = stringResource(R.string.voice_id_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )

        if (!hasMicPermission) {
            Surface(
                color = ObsidianCard,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, AmberConnecting.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.mic_permission_rationale),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = onRequestMicPermission,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricViolet,
                            contentColor = palette.buttonContentOnAccent
                        ),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text(stringResource(R.string.grant_mic_permission))
                    }
                }
            }
        } else if (showingEnrollment) {
            // 3-step voice enrollment flow
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                repeat(enrollmentState.totalSteps) { index ->
                    val done = index < enrollmentState.completedSteps
                    val active = index == enrollmentState.currentStep
                    Surface(
                        color = when {
                            done -> EmeraldOnline.copy(alpha = 0.22f)
                            active -> ElectricViolet.copy(alpha = 0.28f)
                            else -> ObsidianDeep
                        },
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(
                            1.dp,
                            when {
                                done -> EmeraldOnline.copy(alpha = 0.7f)
                                active -> ElectricViolet
                                else -> ObsidianCardBorder
                            }
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            if (done) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = EmeraldOnline,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            Text(
                                text = "Sample ${index + 1}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (done) EmeraldOnline else if (active) TextPrimary else TextMuted
                            )
                        }
                    }
                }
            }

            Surface(
                color = ObsidianCard,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(
                    1.2.dp,
                    if (enrollmentState.isRecordingStep) EmeraldOnline.copy(alpha = 0.7f) else ElectricViolet.copy(alpha = 0.45f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Step ${enrollmentState.currentStep + 1} of ${enrollmentState.totalSteps} — Read aloud naturally:",
                        style = MaterialTheme.typography.labelLarge,
                        color = LavenderGlow
                    )
                    Text(
                        text = enrollmentPrompts[enrollmentState.currentStep.coerceIn(0, 2)],
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        textAlign = TextAlign.Center
                    )

                    if (enrollmentState.isRecordingStep) {
                        LinearProgressIndicator(
                            progress = { enrollmentState.stepProgress },
                            color = EmeraldOnline,
                            trackColor = ObsidianDeep,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(50))
                        )
                        LinearProgressIndicator(
                            progress = { micLevel.coerceIn(0f, 1f) },
                            color = NeonMagenta,
                            trackColor = ObsidianDeep,
                            modifier = Modifier
                                .fillMaxWidth(0.65f)
                                .height(5.dp)
                                .clip(RoundedCornerShape(50))
                        )
                    }

                    Button(
                        onClick = onRecordSample,
                        enabled = !enrollmentState.isRecordingStep,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (enrollmentState.isRecordingStep) EmeraldOnline else ElectricViolet,
                            contentColor = if (enrollmentState.isRecordingStep) ObsidianDeep else palette.buttonContentOnAccent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("record_voice_sample_button")
                    ) {
                        Icon(
                            imageVector = if (enrollmentState.isRecordingStep) Icons.Rounded.GraphicEq else Icons.Rounded.Mic,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (enrollmentState.isRecordingStep) {
                                stringResource(R.string.voice_id_recording_btn)
                            } else {
                                stringResource(R.string.voice_id_record_btn)
                            }
                        )
                    }

                    AnimatedVisibility(
                        visible = !enrollmentState.statusMessage.isNullOrBlank(),
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Text(
                            text = enrollmentState.statusMessage.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = LavenderGlow,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            if (voiceProfile != null) {
                TextButton(
                    onClick = { forceEnrollMode = false },
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text("Back to Voice Shield Settings", color = TextSecondary)
                }
            }
        } else {
            // Enrolled Voice Profile & Crowd Shield controls
            Surface(
                color = ObsidianCard,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(
                    1.dp,
                    if (voiceProfile.enabled) EmeraldOnline.copy(alpha = 0.55f) else ObsidianCardBorder
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Listen Only to My Voice",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "Blocks background crowd chatter & other people's commands",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = voiceProfile.enabled,
                            onCheckedChange = onSetLockEnabled,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = TextPrimary,
                                checkedTrackColor = EmeraldOnline
                            ),
                            modifier = Modifier.testTag("voice_lock_enable_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Voice Confirmation First",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "Confirm your voice at session start before unlocking commands",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = voiceProfile.requireStartConfirmation,
                            onCheckedChange = onSetRequireConfirmation,
                            enabled = voiceProfile.enabled,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = TextPrimary,
                                checkedTrackColor = ElectricViolet
                            ),
                            modifier = Modifier.testTag("voice_confirm_first_switch")
                        )
                    }

                    // Strictness Selector
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Crowd Protection Level",
                            style = MaterialTheme.typography.labelLarge,
                            color = LavenderGlow
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            VoiceLockStrictness.entries.forEach { level ->
                                val selected = voiceProfile.strictness == level
                                Surface(
                                    color = if (selected) ElectricViolet.copy(alpha = 0.28f) else ObsidianDeep,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) ElectricViolet else ObsidianCardBorder
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onSetStrictness(level) }
                                        .testTag("strictness_${level.name.lowercase()}")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 12.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = level.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (selected) TextPrimary else TextSecondary
                                        )
                                        Text(
                                            text = if (level == VoiceLockStrictness.BALANCED) {
                                                "Natural & fast"
                                            } else {
                                                "Heavy crowd lock"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextMuted
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Live Voice Test card
            Surface(
                color = ObsidianCard,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(
                    1.dp,
                    when (enrollmentState.liveTestMatched) {
                        true -> EmeraldOnline.copy(alpha = 0.65f)
                        false -> CrimsonError.copy(alpha = 0.65f)
                        null -> ObsidianCardBorder
                    }
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = LavenderGlow,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Test Voice Confirmation",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                    }

                    if (enrollmentState.isTestingVoice) {
                        LinearProgressIndicator(
                            progress = { enrollmentState.liveTestScore.coerceIn(0f, 1f) },
                            color = when (enrollmentState.liveTestMatched) {
                                true -> EmeraldOnline
                                false -> CrimsonError
                                null -> LavenderGlow
                            },
                            trackColor = ObsidianDeep,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(50))
                        )
                    }

                    if (!enrollmentState.statusMessage.isNullOrBlank()) {
                        Text(
                            text = enrollmentState.statusMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = when (enrollmentState.liveTestMatched) {
                                true -> EmeraldOnline
                                false -> Color(0xFFFCA5A5)
                                null -> LavenderGlow
                            }
                        )
                    }

                    Button(
                        onClick = onToggleTestVoice,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (enrollmentState.isTestingVoice) CrimsonError else ElectricViolet,
                            contentColor = if (enrollmentState.isTestingVoice) TextPrimary else palette.buttonContentOnAccent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("test_voice_id_button")
                    ) {
                        Icon(
                            imageVector = if (enrollmentState.isTestingVoice) Icons.Rounded.Stop else Icons.Rounded.Mic,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (enrollmentState.isTestingVoice) {
                                stringResource(R.string.voice_id_stop_test_btn)
                            } else {
                                stringResource(R.string.voice_id_test_btn)
                            }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onRestartEnrollment()
                        forceEnrollMode = true
                    },
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.voice_id_rerecord_btn))
                }

                OutlinedButton(
                    onClick = onDeleteProfile,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("delete_voice_id_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.voice_id_delete_btn),
                        tint = CrimsonError,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
