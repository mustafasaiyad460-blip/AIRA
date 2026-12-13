package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.firebase.configureAppCheck
import com.example.ui.ArushiScreen
import com.example.ui.theme.ArushiTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI or Firebase calls
        configureAppCheck(this, intent)

        // STEP 2: Enable edge-to-edge and render Arushi / Yhwach voice-first UI
        enableEdgeToEdge()
        setContent {
            val arushiViewModel: ArushiViewModel = viewModel()
            val activePersona by arushiViewModel.activePersona.collectAsStateWithLifecycle()
            ArushiTheme(persona = activePersona) {
                ArushiScreen(viewModel = arushiViewModel)
            }
        }
    }
}
