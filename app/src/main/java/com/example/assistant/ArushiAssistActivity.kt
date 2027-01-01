package com.example.assistant

import android.Manifest
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.example.ui.theme.ArushiTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Transparent floating bottom-sheet fallback for Android OEMs or shortcuts that invoke
 * android.intent.action.ASSIST instead of VoiceInteractionSession.
 * Stays open until the user taps outside, swipes down, presses Back, or opens the full app.
 */
class ArushiAssistActivity : ComponentActivity() {

    private lateinit var overlayController: ArushiOverlayController
    private var isOverlayShown by mutableStateOf(false)
    private var isClosing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureTransparentWindow()
        enableEdgeToEdge()

        overlayController = ArushiOverlayController(this)
        extractIntentContext(intent)

        setContent {
            val scope = rememberCoroutineScope()
            val micLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { granted ->
                if (granted) overlayController.onMicPermissionGranted()
            }

            val dismissAndFinish: () -> Unit = {
                if (!isClosing) {
                    isClosing = true
                    isOverlayShown = false
                    overlayController.onOverlayHidden()
                    scope.launch {
                        delay(190)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
                            finish()
                        } else {
                            finish()
                            @Suppress("DEPRECATION")
                            overridePendingTransition(0, 0)
                        }
                    }
                }
            }

            BackHandler { dismissAndFinish() }

            LaunchedEffect(Unit) {
                isClosing = false
                isOverlayShown = true
                overlayController.onOverlayShown()
            }

            ArushiTheme {
                ArushiAssistantOverlayContent(
                    controller = overlayController,
                    isVisible = isOverlayShown,
                    onDismiss = dismissAndFinish,
                    onRequestMicPermission = {
                        micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    onOpenFullApp = { sessionId, draftText ->
                        overlayController.openFullApp(
                            sessionId = sessionId,
                            draftText = draftText
                        ) { dismissAndFinish() }
                    },
                    onOpenAssistantSettings = {
                        overlayController.openAssistantSettings { dismissAndFinish() }
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractIntentContext(intent)
        isClosing = false
        isOverlayShown = true
        overlayController.onOverlayShown()
    }

    private fun configureTransparentWindow() {
        window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        @Suppress("DEPRECATION")
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        window.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        window.setGravity(Gravity.BOTTOM)
    }

    private fun extractIntentContext(assistIntent: Intent?) {
        if (assistIntent == null) return
        val parts = listOfNotNull(
            assistIntent.getStringExtra(Intent.EXTRA_SUBJECT)?.takeIf { it.isNotBlank() },
            assistIntent.getStringExtra(Intent.EXTRA_TEXT)?.takeIf { it.isNotBlank() }
        )
        if (parts.isNotEmpty()) {
            overlayController.onAssistContextReceived(parts.joinToString("\n"))
        }
    }

    override fun onDestroy() {
        overlayController.release()
        super.onDestroy()
    }
}
