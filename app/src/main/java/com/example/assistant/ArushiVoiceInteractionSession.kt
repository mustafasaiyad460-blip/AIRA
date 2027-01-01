package com.example.assistant

import android.app.assist.AssistContent
import android.app.assist.AssistStructure
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.service.voice.VoiceInteractionSession
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.annotation.RequiresApi
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.view.WindowCompat
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.ui.theme.ArushiTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Compact transparent bottom-sheet overlay (TYPE_VOICE_INTERACTION) shown directly over
 * whatever app the user is using when long-pressing the Power button or corner swipe.
 * Never launches MainActivity unless the user explicitly taps "Open Full App".
 */
class ArushiVoiceInteractionSession(context: Context) : VoiceInteractionSession(context) {

    private val lifecycleOwner = AssistantSessionLifecycleOwner()
    private val overlayController = ArushiOverlayController(context)
    private val isOverlayVisible = mutableStateOf(false)
    private val uiScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Volatile
    private var sheetTopPx: Int = 0
    private var isDismissing = false

    override fun onCreate() {
        super.onCreate()
        lifecycleOwner.onCreate()
        configureTransparentOverlayWindow()
        attachTreeOwnersToDecor()
    }

    override fun onCreateContentView(): View {
        configureTransparentOverlayWindow()
        // Attach owners to decorView BEFORE creating and attaching ComposeView
        attachTreeOwnersToDecor()

        val rootContainer = FrameLayout(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.TRANSPARENT)
        }
        attachTreeOwners(rootContainer)

        val composeView = ComposeView(context).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            attachTreeOwners(this)
            setContent {
                ArushiTheme {
                    ArushiAssistantOverlayContent(
                        controller = overlayController,
                        isVisible = isOverlayVisible.value,
                        onDismiss = { dismissSmoothly() },
                        onRequestMicPermission = {
                            val settingsIntent = Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", context.packageName, null)
                            ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                            runCatching { context.startActivity(settingsIntent) }
                            dismissSmoothly()
                        },
                        onOpenFullApp = { sessionId, draftText ->
                            overlayController.openFullApp(
                                sessionId = sessionId,
                                draftText = draftText
                            ) { dismissSmoothly() }
                        },
                        onOpenAssistantSettings = {
                            overlayController.openAssistantSettings { dismissSmoothly() }
                        },
                        onSheetTopChanged = { topY ->
                            sheetTopPx = topY.coerceAtLeast(0)
                        }
                    )
                }
            }
        }

        rootContainer.addView(composeView)
        return rootContainer
    }

    private fun attachTreeOwnersToDecor() {
        window?.window?.decorView?.let { decor ->
            attachTreeOwners(decor)
        }
    }

    private fun attachTreeOwners(view: View) {
        view.setViewTreeLifecycleOwner(lifecycleOwner)
        view.setViewTreeViewModelStoreOwner(lifecycleOwner)
        view.setViewTreeSavedStateRegistryOwner(lifecycleOwner)
    }

    private fun configureTransparentOverlayWindow() {
        val dlgWindow = window?.window ?: return
        dlgWindow.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dlgWindow.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        dlgWindow.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN)
        @Suppress("DEPRECATION")
        dlgWindow.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        dlgWindow.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        dlgWindow.setGravity(Gravity.BOTTOM)
        WindowCompat.setDecorFitsSystemWindows(dlgWindow, false)
    }

    override fun onComputeInsets(outInsets: Insets) {
        super.onComputeInsets(outInsets)
        val top = if (isOverlayVisible.value && sheetTopPx > 0) sheetTopPx else 0
        outInsets.contentInsets.top = top
        // Keep full-frame touchable while visible so tapping the transparent scrim above the sheet dismisses it cleanly
        outInsets.touchableInsets = if (isOverlayVisible.value) {
            Insets.TOUCHABLE_INSETS_FRAME
        } else {
            Insets.TOUCHABLE_INSETS_CONTENT
        }
    }

    override fun onShow(args: Bundle?, showFlags: Int) {
        super.onShow(args, showFlags)
        isDismissing = false
        sheetTopPx = 0
        configureTransparentOverlayWindow()
        attachTreeOwnersToDecor()
        lifecycleOwner.onShow()
        isOverlayVisible.value = true
        overlayController.onOverlayShown()
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    override fun onHandleAssist(state: AssistState) {
        runCatching {
            extractAndForwardAssistText(state.assistStructure, state.assistContent)
        }
    }

    @Suppress("DEPRECATION")
    override fun onHandleAssist(
        data: Bundle?,
        structure: AssistStructure?,
        content: AssistContent?
    ) {
        runCatching {
            extractAndForwardAssistText(structure, content)
        }
    }

    private fun extractAndForwardAssistText(
        structure: AssistStructure?,
        content: AssistContent?
    ) {
        val parts = mutableListOf<String>()
        content?.webUri?.toString()?.takeIf { it.isNotBlank() }?.let { uri ->
            parts += "Page URL: $uri"
        }
        structure?.let { struct ->
            val maxNodes = 80
            var visited = 0
            fun traverse(node: AssistStructure.ViewNode?) {
                if (node == null || visited >= maxNodes) return
                visited++
                val text = node.text?.toString()?.trim()
                if (!text.isNullOrEmpty() && text.length >= 2) {
                    parts += text.take(180)
                } else {
                    val desc = node.contentDescription?.toString()?.trim()
                    if (!desc.isNullOrEmpty() && desc.length >= 3) {
                        parts += desc.take(120)
                    }
                }
                for (i in 0 until node.childCount) {
                    if (visited >= maxNodes) break
                    traverse(node.getChildAt(i))
                }
            }
            for (w in 0 until struct.windowNodeCount) {
                traverse(struct.getWindowNodeAt(w)?.rootViewNode)
            }
        }
        val combined = parts.distinct().joinToString("\n").take(2500).takeIf { it.isNotBlank() }
        if (combined != null) {
            overlayController.onAssistContextReceived(combined)
        }
    }

    override fun onHandleScreenshot(screenshot: Bitmap?) {
        runCatching {
            overlayController.onScreenshotReceived(screenshot)
        }
    }

    override fun onBackPressed() {
        dismissSmoothly()
    }

    private fun dismissSmoothly() {
        if (isDismissing) return
        isDismissing = true
        isOverlayVisible.value = false
        uiScope.launch {
            delay(180)
            runCatching { hide() }
            runCatching { finish() }
            isDismissing = false
        }
    }

    override fun onHide() {
        isOverlayVisible.value = false
        sheetTopPx = 0
        overlayController.onOverlayHidden()
        lifecycleOwner.onHide()
        super.onHide()
    }

    override fun onDestroy() {
        isOverlayVisible.value = false
        overlayController.release()
        lifecycleOwner.onDestroy()
        uiScope.cancel()
        super.onDestroy()
    }
}
