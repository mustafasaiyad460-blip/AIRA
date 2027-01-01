package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.firebase.configureAppCheck
import com.example.ui.ArushiScreen
import com.example.ui.theme.ArushiTheme
import kotlinx.coroutines.flow.MutableStateFlow

data class AssistantLaunchHandoff(
    val sessionId: String? = null,
    val draftText: String? = null,
    val openChat: Boolean = false,
    val token: Long = System.nanoTime()
)

class MainActivity : ComponentActivity() {

    private val incomingHandoffFlow = MutableStateFlow<AssistantLaunchHandoff?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI or Firebase calls
        configureAppCheck(this, intent)
        extractHandoffIntent(intent)

        // STEP 2: Enable edge-to-edge and render Arushi voice-first UI
        enableEdgeToEdge()
        setContent {
            val arushiViewModel: ArushiViewModel = viewModel()
            val pendingLaunch by incomingHandoffFlow.collectAsState()

            LaunchedEffect(pendingLaunch?.token) {
                val handoff = pendingLaunch ?: return@LaunchedEffect
                arushiViewModel.handleIncomingHandoff(
                    sessionId = handoff.sessionId,
                    draftText = handoff.draftText,
                    openChat = handoff.openChat
                )
                incomingHandoffFlow.value = null
            }

            ArushiTheme {
                ArushiScreen(viewModel = arushiViewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractHandoffIntent(intent)
    }

    private fun extractHandoffIntent(launchIntent: Intent?) {
        if (launchIntent == null) return
        val openChat = launchIntent.getBooleanExtra(EXTRA_OPEN_CHAT, false)
        val sessionId = launchIntent.getStringExtra(EXTRA_SESSION_ID)?.takeIf { it.isNotBlank() }
        val draftText = launchIntent.getStringExtra(EXTRA_DRAFT_TEXT)?.takeIf { it.isNotBlank() }
        if (openChat || sessionId != null || draftText != null) {
            incomingHandoffFlow.value = AssistantLaunchHandoff(
                sessionId = sessionId,
                draftText = draftText,
                openChat = openChat || sessionId != null || draftText != null
            )
            // Clear consumed extras so rotation doesn't re-trigger handoff
            launchIntent.removeExtra(EXTRA_OPEN_CHAT)
            launchIntent.removeExtra(EXTRA_SESSION_ID)
            launchIntent.removeExtra(EXTRA_DRAFT_TEXT)
        }
    }

    companion object {
        const val EXTRA_OPEN_CHAT = "com.aistudio.arushivoice.EXTRA_OPEN_CHAT"
        const val EXTRA_SESSION_ID = "com.aistudio.arushivoice.EXTRA_SESSION_ID"
        const val EXTRA_DRAFT_TEXT = "com.aistudio.arushivoice.EXTRA_DRAFT_TEXT"
    }
}
