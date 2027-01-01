package com.example.ui

import android.graphics.BitmapFactory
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FaceRetouchingNatural
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AvatarCatalog
import com.example.data.AvatarWardrobeSnapshot
import com.example.data.CompanionCustomizationPrefs
import com.example.data.WardrobeLook
import com.example.ui.theme.AmberConnecting
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldOnline
import com.example.ui.theme.LavenderGlow
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianCardBorder
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun AvatarStudioSheet(
    customization: CompanionCustomizationPrefs,
    currentEmotion: ArushiEmotion,
    wardrobeState: AvatarWardrobeSnapshot,
    isGeneratingAvatar: Boolean,
    avatarNotice: String?,
    onGenerateAvatarLook: (stylePrompt: String) -> Unit,
    onSelectWardrobeLook: (WardrobeLook) -> Unit,
    onDeleteWardrobeLook: (String) -> Unit,
    onResetDefaultLook: () -> Unit,
    onSelectBuiltInAvatar: (String) -> Unit,
    onPickCustomAvatarPhoto: () -> Unit,
    onSelectVoiceName: (String) -> Unit,
    onSelectEmotion: (ArushiEmotion) -> Unit,
    onToggleFaceAnimation: (Boolean) -> Unit,
    onClose: () -> Unit
) {
    var stylePromptInput by remember { mutableStateOf("") }
    val customPreview by produceState<ImageBitmap?>(initialValue = null, customization.customAvatarPath) {
        value = customization.customAvatarPath?.let { path ->
            withContext(Dispatchers.IO) {
                val f = File(path)
                if (!f.exists()) null
                else runCatching {
                    val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                    BitmapFactory.decodeFile(path, opts)?.asImageBitmap()
                }.getOrNull()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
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
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Brush.linearGradient(listOf(ElectricViolet, NeonMagenta))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FaceRetouchingNatural,
                        contentDescription = null,
                        tint = TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column {
                    Text(
                        text = "Avatar & Voice Studio",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "Switch companion look, upload your own photo, & tune voice vibe",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close studio",
                    tint = TextSecondary
                )
            }
        }

        // AI Avatar Wardrobe & Dynamic Generator
        Surface(
            color = ObsidianCard.copy(alpha = 0.92f),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, NeonViolet.copy(alpha = 0.65f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = LavenderGlow,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "AI Wardrobe",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Surface(
                        color = if (wardrobeState.canGenerateToday) {
                            EmeraldOnline.copy(alpha = 0.16f)
                        } else {
                            AmberConnecting.copy(alpha = 0.18f)
                        },
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "${wardrobeState.remainingToday} / ${wardrobeState.dailyLimit} left today",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (wardrobeState.canGenerateToday) EmeraldOnline else AmberConnecting,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = stylePromptInput,
                        onValueChange = { stylePromptInput = it },
                        singleLine = true,
                        enabled = !isGeneratingAvatar,
                        placeholder = {
                            Text(
                                text = "e.g., Cozy pastel hoodie at night cafe",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted
                            )
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = LavenderGlow,
                            unfocusedBorderColor = ObsidianCardBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            cursorColor = LavenderGlow
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("wardrobe_prompt_input")
                    )
                    Button(
                        onClick = {
                            val trimmed = stylePromptInput.trim()
                            if (trimmed.isNotEmpty()) {
                                onGenerateAvatarLook(trimmed)
                                stylePromptInput = ""
                            }
                        },
                        enabled = !isGeneratingAvatar && stylePromptInput.isNotBlank() && wardrobeState.canGenerateToday,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricViolet,
                            contentColor = TextPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("wardrobe_generate_button")
                    ) {
                        if (isGeneratingAvatar) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = TextPrimary
                            )
                        } else {
                            Text("Style")
                        }
                    }
                }

                val quickStyles = listOf(
                    "Cozy Hoodie" to "cozy oversized lavender hoodie, warm studio lighting",
                    "Cyberpunk Neon" to "futuristic dark jacket with subtle violet neon rim lights",
                    "Festive Saree" to "elegant pastel silk saree with delicate gold jewelry, warm festive bokeh",
                    "Cafe Casual" to "stylish casual cream sweater at a cozy evening cafe"
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(quickStyles, key = { it.first }) { (chipLabel, promptText) ->
                        Surface(
                            color = ObsidianDeep.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, ObsidianCardBorder),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(50))
                                .clickable(enabled = !isGeneratingAvatar && wardrobeState.canGenerateToday) {
                                    onGenerateAvatarLook(promptText)
                                }
                        ) {
                            Text(
                                text = chipLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (wardrobeState.canGenerateToday && !isGeneratingAvatar) LavenderGlow else TextMuted,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                if (!avatarNotice.isNullOrBlank()) {
                    Text(
                        text = avatarNotice,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (avatarNotice.startsWith("Updated look")) EmeraldOnline else AmberConnecting
                    )
                }

                if (wardrobeState.looks.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Saved Looks (${wardrobeState.looks.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                        TextButton(onClick = onResetDefaultLook) {
                            Icon(
                                imageVector = Icons.Rounded.Restore,
                                contentDescription = null,
                                tint = LavenderGlow,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Default Look", color = LavenderGlow)
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(wardrobeState.looks, key = { it.id }) { look ->
                            val isActive = wardrobeState.activeWardrobeLookId == look.id
                            val lookThumb by produceState<ImageBitmap?>(initialValue = null, look.filePath) {
                                value = withContext(Dispatchers.IO) {
                                    val file = File(look.filePath)
                                    if (!file.exists()) null
                                    else runCatching {
                                        val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                                        BitmapFactory.decodeFile(look.filePath, opts)?.asImageBitmap()
                                    }.getOrNull()
                                }
                            }
                            Surface(
                                color = if (isActive) ElectricViolet.copy(alpha = 0.22f) else ObsidianDeep,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    1.5.dp,
                                    if (isActive) EmeraldOnline else ObsidianCardBorder
                                ),
                                modifier = Modifier
                                    .width(106.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSelectWardrobeLook(look) }
                                    .testTag("wardrobe_look_${look.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(92.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(ObsidianCard)
                                    ) {
                                        if (lookThumb != null) {
                                            Image(
                                                bitmap = lookThumb!!,
                                                contentDescription = look.label,
                                                contentScale = ContentScale.Crop,
                                                alignment = Alignment.TopCenter,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        IconButton(
                                            onClick = { onDeleteWardrobeLook(look.id) },
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .minimumInteractiveComponentSize()
                                                .size(28.dp)
                                                .background(ObsidianDeep.copy(alpha = 0.72f), CircleShape)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = "Delete look",
                                                tint = CrimsonError,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                        if (isActive) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = "Active",
                                                tint = EmeraldOnline,
                                                modifier = Modifier
                                                    .align(Alignment.TopStart)
                                                    .padding(4.dp)
                                                    .size(16.dp)
                                                    .background(ObsidianDeep.copy(alpha = 0.75f), CircleShape)
                                            )
                                        }
                                    }
                                    Text(
                                        text = look.label,
                                        style = MaterialTheme.typography.labelSmall,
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
        }

        Text(
            text = "Choose Avatar",
            style = MaterialTheme.typography.labelLarge,
            color = LavenderGlow
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(AvatarCatalog.builtInAvatars, key = { it.id }) { option ->
                val selected = customization.selectedAvatarId == option.id
                Surface(
                    color = if (selected) ElectricViolet.copy(alpha = 0.22f) else ObsidianCard,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(
                        1.5.dp,
                        if (selected) LavenderGlow else ObsidianCardBorder
                    ),
                    modifier = Modifier
                        .width(122.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onSelectBuiltInAvatar(option.id) }
                        .testTag("avatar_option_${option.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(104.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(ObsidianDeep)
                        ) {
                            Image(
                                painter = painterResource(id = option.previewRes),
                                contentDescription = option.name,
                                contentScale = ContentScale.Crop,
                                alignment = Alignment.TopCenter,
                                modifier = Modifier.fillMaxSize()
                            )
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Selected",
                                    tint = EmeraldOnline,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                        .size(20.dp)
                                        .background(ObsidianDeep.copy(alpha = 0.75f), CircleShape)
                                )
                            }
                        }
                        Text(
                            text = option.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = option.vibeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) LavenderGlow else TextMuted,
                            maxLines = 1
                        )
                    }
                }
            }

            item(key = "custom_photo_card") {
                val customSelected = customization.selectedAvatarId == AvatarCatalog.CUSTOM_PHOTO_ID &&
                    customPreview != null
                Surface(
                    color = if (customSelected) ElectricViolet.copy(alpha = 0.22f) else ObsidianCard,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(
                        1.5.dp,
                        if (customSelected) LavenderGlow else NeonViolet.copy(alpha = 0.65f)
                    ),
                    modifier = Modifier
                        .width(122.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(onClick = onPickCustomAvatarPhoto)
                        .testTag("avatar_option_custom")
                ) {
                    Column(
                        modifier = Modifier.padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(104.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(ObsidianDeep)
                                .border(1.dp, ObsidianCardBorder, RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (customPreview != null) {
                                Image(
                                    bitmap = customPreview!!,
                                    contentDescription = "Custom avatar photo",
                                    contentScale = ContentScale.Crop,
                                    alignment = Alignment.TopCenter,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.AddPhotoAlternate,
                                    contentDescription = "Upload photo",
                                    tint = LavenderGlow,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                            if (customSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Selected",
                                    tint = EmeraldOnline,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                        .size(20.dp)
                                        .background(ObsidianDeep.copy(alpha = 0.75f), CircleShape)
                                )
                            }
                        }
                        Text(
                            text = if (customPreview != null) "Your Photo" else "Upload Photo",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            maxLines = 1
                        )
                        Text(
                            text = "Tap to pick",
                            style = MaterialTheme.typography.labelSmall,
                            color = LavenderGlow,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Surface(
            color = ObsidianCard,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, ObsidianCardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Mouth Lip-Sync & Eye Blink",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary
                    )
                    Text(
                        text = if (customization.selectedAvatarId == AvatarCatalog.CUSTOM_PHOTO_ID) {
                            "Custom photos animate smoothly with breathing & voice aura"
                        } else {
                            "Calibrated lip parting & skin-matched blinking when speaking"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Switch(
                    checked = customization.faceAnimationEnabled,
                    onCheckedChange = onToggleFaceAnimation,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = TextPrimary,
                        checkedTrackColor = ElectricViolet
                    )
                )
            }
        }

        Text(
            text = "Playful & Natural Voice Mood",
            style = MaterialTheme.typography.labelLarge,
            color = LavenderGlow
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(ArushiEmotion.entries, key = { it.name }) { mood ->
                val active = mood == currentEmotion
                Surface(
                    color = if (active) ElectricViolet.copy(alpha = 0.28f) else ObsidianCard,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, if (active) LavenderGlow else ObsidianCardBorder),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { onSelectEmotion(mood) }
                ) {
                    Text(
                        text = mood.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (active) TextPrimary else TextSecondary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.RecordVoiceOver,
                contentDescription = null,
                tint = LavenderGlow,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "Gemini Live Voice Character",
                style = MaterialTheme.typography.labelLarge,
                color = LavenderGlow
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AvatarCatalog.voiceOptions.forEach { voice ->
                val selected = customization.selectedVoiceName == voice.voiceName
                Surface(
                    color = if (selected) ElectricViolet.copy(alpha = 0.18f) else ObsidianCard,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(
                        1.dp,
                        if (selected) LavenderGlow else ObsidianCardBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onSelectVoiceName(voice.voiceName) }
                        .testTag("voice_preset_${voice.voiceName.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = if (selected) EmeraldOnline else LavenderGlow,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = voice.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = TextPrimary
                            )
                            Text(
                                text = voice.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Surface(
                            color = ElectricViolet.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = voice.badge,
                                style = MaterialTheme.typography.labelSmall,
                                color = LavenderGlow,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
