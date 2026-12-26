package com.example.assistant

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.activity.compose.BackHandler
import com.example.ui.theme.ArushiTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Transparent fallback activity for devices or shortcuts invoking ACTION_ASSIST directly.
 * Shows the exact same floating bottom overlay without opening MainActivity.
 */
class ArushiAssistActivity : ComponentActivity() {

    private lateinit var overlayController: ArushiOverlayController
    private var isOverlayShown by mutableStateOf(false)
    private var isClosing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        overlayController = ArushiOverlayController(this)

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
                    onOpenFullApp = {
                        overlayController.openFullApp { dismissAndFinish() }
                    },
                    onOpenAssistantSettings = {
                        overlayController.openAssistantSettings { dismissAndFinish() }
                    }
                )
            }
        }
    }

    override fun onDestroy() {
        overlayController.release()
        super.onDestroy()
    }
}
