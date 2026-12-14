package com.example.data

import androidx.annotation.DrawableRes
import com.example.R

data class FaceLandmarks(
    val leftEyeX: Float,
    val leftEyeY: Float,
    val rightEyeX: Float,
    val rightEyeY: Float,
    val mouthX: Float,
    val mouthY: Float,
    val mouthHalfWidth: Float,
    val tiltRadians: Float,
    val leftCheekX: Float,
    val leftCheekY: Float,
    val rightCheekX: Float,
    val rightCheekY: Float
)

data class CompanionAvatarOption(
    val id: String,
    val name: String,
    val tagline: String,
    val vibeLabel: String,
    @DrawableRes val previewRes: Int,
    @DrawableRes val shyRes: Int? = null,
    @DrawableRes val angryRes: Int? = null,
    val defaultLandmarks: FaceLandmarks,
    val shyLandmarks: FaceLandmarks? = null,
    val angryLandmarks: FaceLandmarks? = null,
    val supportsFacialShader: Boolean = true
)

data class CompanionVoiceOption(
    val voiceName: String,
    val title: String,
    val description: String,
    val badge: String
)

object AvatarCatalog {
    const val CLASSIC_ID = "arushi_classic"
    const val CYBER_ARIA_ID = "aria_cyber"
    const val COZY_MEERA_ID = "meera_cozy"
    const val ANIME_ZARA_ID = "zara_anime"
    const val CUSTOM_PHOTO_ID = "custom_photo"

    const val DEFAULT_AVATAR_ID = CLASSIC_ID
    const val DEFAULT_VOICE_NAME = "Zephyr"

    private val arushiNormalLandmarks = FaceLandmarks(
        leftEyeX = 0.348f,
        leftEyeY = 0.332f,
        rightEyeX = 0.470f,
        rightEyeY = 0.296f,
        mouthX = 0.440f,
        mouthY = 0.436f,
        mouthHalfWidth = 0.044f,
        tiltRadians = -0.287f,
        leftCheekX = 0.325f,
        leftCheekY = 0.392f,
        rightCheekX = 0.505f,
        rightCheekY = 0.352f
    )

    private val arushiAngryLandmarks = FaceLandmarks(
        leftEyeX = 0.352f,
        leftEyeY = 0.338f,
        rightEyeX = 0.474f,
        rightEyeY = 0.316f,
        mouthX = 0.448f,
        mouthY = 0.448f,
        mouthHalfWidth = 0.036f,
        tiltRadians = -0.178f,
        leftCheekX = 0.330f,
        leftCheekY = 0.398f,
        rightCheekX = 0.508f,
        rightCheekY = 0.370f
    )

    val builtInAvatars: List<CompanionAvatarOption> = listOf(
        CompanionAvatarOption(
            id = CLASSIC_ID,
            name = "Aarushi",
            tagline = "Neon violet studio • Dynamic shy & angry poses",
            vibeLabel = "Signature",
            previewRes = R.drawable.arushi_normal,
            shyRes = R.drawable.arushi_shy,
            angryRes = R.drawable.arushi_angry,
            defaultLandmarks = arushiNormalLandmarks,
            shyLandmarks = arushiNormalLandmarks,
            angryLandmarks = arushiAngryLandmarks
        ),
        CompanionAvatarOption(
            id = CYBER_ARIA_ID,
            name = "Aria",
            tagline = "Futuristic cyan & violet holographic look",
            vibeLabel = "Cyber Muse",
            previewRes = R.drawable.img_avatar_cyber_aria_1797227260683,
            defaultLandmarks = FaceLandmarks(
                leftEyeX = 0.402f,
                leftEyeY = 0.415f,
                rightEyeX = 0.598f,
                rightEyeY = 0.415f,
                mouthX = 0.500f,
                mouthY = 0.628f,
                mouthHalfWidth = 0.074f,
                tiltRadians = 0.0f,
                leftCheekX = 0.375f,
                leftCheekY = 0.525f,
                rightCheekX = 0.625f,
                rightCheekY = 0.525f
            )
        ),
        CompanionAvatarOption(
            id = COZY_MEERA_ID,
            name = "Meera",
            tagline = "Warm twilight cafe • Friendly best-friend vibe",
            vibeLabel = "Warm & Real",
            previewRes = R.drawable.img_avatar_cozy_meera_1797227261606,
            defaultLandmarks = FaceLandmarks(
                leftEyeX = 0.448f,
                leftEyeY = 0.348f,
                rightEyeX = 0.556f,
                rightEyeY = 0.344f,
                mouthX = 0.504f,
                mouthY = 0.446f,
                mouthHalfWidth = 0.046f,
                tiltRadians = -0.037f,
                leftCheekX = 0.430f,
                leftCheekY = 0.400f,
                rightCheekX = 0.576f,
                rightCheekY = 0.396f
            )
        ),
        CompanionAvatarOption(
            id = ANIME_ZARA_ID,
            name = "Zara",
            tagline = "Starlight anime • Bright expressive portrait",
            vibeLabel = "Anime Pop",
            previewRes = R.drawable.img_avatar_anime_zara_1797227261922,
            defaultLandmarks = FaceLandmarks(
                leftEyeX = 0.408f,
                leftEyeY = 0.412f,
                rightEyeX = 0.592f,
                rightEyeY = 0.412f,
                mouthX = 0.500f,
                mouthY = 0.574f,
                mouthHalfWidth = 0.056f,
                tiltRadians = 0.0f,
                leftCheekX = 0.382f,
                leftCheekY = 0.490f,
                rightCheekX = 0.618f,
                rightCheekY = 0.490f
            )
        )
    )

    val voiceOptions: List<CompanionVoiceOption> = listOf(
        CompanionVoiceOption(
            voiceName = "Zephyr",
            title = "Zephyr • Playful & Bright",
            description = "Lively, bubbly, expressive Hindi/Hinglish/English flow with natural giggles.",
            badge = "Playful"
        ),
        CompanionVoiceOption(
            voiceName = "Leda",
            title = "Leda • Warm & Youthful",
            description = "Soft, caring, natural companion tone with gentle teasing warmth.",
            badge = "Sweet"
        ),
        CompanionVoiceOption(
            voiceName = "Aoede",
            title = "Aoede • Breezy & Melodic",
            description = "Effortless conversational rhythm with rich vocal inflection.",
            badge = "Breezy"
        ),
        CompanionVoiceOption(
            voiceName = "Kore",
            title = "Kore • Crisp & Feisty",
            description = "Confident, sharp, expressive delivery for playful drama & clarity.",
            badge = "Bold"
        )
    )

    fun findById(id: String): CompanionAvatarOption {
        return builtInAvatars.firstOrNull { it.id == id } ?: builtInAvatars.first()
    }
}
